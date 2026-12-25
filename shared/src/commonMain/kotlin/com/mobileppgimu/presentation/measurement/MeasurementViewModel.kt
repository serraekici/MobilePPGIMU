package com.mobileppgimu.presentation.measurement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.domain.model.QualityLevel
import com.mobileppgimu.domain.model.isActive
import com.mobileppgimu.domain.repository.MeasurementRepository
import com.mobileppgimu.sensor.CameraPermissionException
import com.mobileppgimu.sensor.MotionSensors
import com.mobileppgimu.sensor.PpgCamera
import com.mobileppgimu.sensor.PpgCameraException
import com.mobileppgimu.signal.MeasurementSession
import com.mobileppgimu.signal.analysis.MeasurementAnalyzer
import com.mobileppgimu.signal.analysis.toMeasurementResult
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.getOrElse
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class MeasurementUiState(
    val state: MeasurementState = MeasurementState.Idle,
    /** İlk kare gelene kadar `null`. */
    val contact: FingerContact? = null,
    /** Grafikte gösterilen son saniyelerin ham örnekleri. */
    val recentSamples: List<PpgSample> = emptyList(),
    /** Hareket sensörü yoksa veya veri henüz gelmediyse `null`. */
    val motionLevel: MotionLevel? = null,
    /** Son 10 saniyenin deneysel kalitesi. Yeterli kayıt birikene kadar `null`. */
    val quality: QualityLevel? = null,
    val isSaved: Boolean = false,
    /** Biten ham kayıt. Yalnızca bellekte durur, ekran kapanınca silinir. */
    val recording: PpgRecording? = null,
)

/**
 * Kamera akışını [MeasurementSession] ile kaydeder, kaydı [MeasurementAnalyzer] ile analiz eder ve ekranın
 * çizeceği durumu yayımlar.
 */
class MeasurementViewModel(
    private val camera: PpgCamera,
    private val motionSensors: MotionSensors,
    private val repository: MeasurementRepository,
    private val config: MeasurementConfig,
    private val kind: MeasurementKind = MeasurementKind.NORMAL,
    private val analysisDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val analyzer = MeasurementAnalyzer(config)
    private val _uiState = MutableStateFlow(MeasurementUiState())
    val uiState: StateFlow<MeasurementUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    /** Ölçüm sürerken yapılan ikinci çağrı yok sayılır; aynı anda tek ölçüm çalışır. */
    fun start() {
        if (_uiState.value.state.isActive) return
        _uiState.value = MeasurementUiState(state = MeasurementState.Preparing)

        val previous = job
        job = viewModelScope.launch {
            previous?.join() // Önceki ölçümün kamerası tamamen kapansın.
            val session = MeasurementSession(config)
            var exposureLocked = false
            var recording: PpgRecording? = null
            val liveQuality = LiveQuality(session, this)
            // İki akış da ana iş parçacığında işlenir, bu yüzden oturum için kilit gerekmez.
            val motionJob = launch { motionSensors.samples().collect(session::onMotion) }

            camera.frames()
                .failWhenFramesStop()
                // Oturum bitince akış da biter ve kamera ile flaş kapanır.
                .transformWhile { frame ->
                    emit(session.onFrame(frame))
                    session.state.isActive
                }
                .catch { error -> _uiState.update { it.copy(state = error.toMeasurementState()) } }
                .collect { state ->
                    if (session.shouldLockExposure != exposureLocked) {
                        exposureLocked = session.shouldLockExposure
                        camera.setExposureLocked(exposureLocked)
                    }
                    if (state is MeasurementState.Recorded) recording = state.recording
                    liveQuality.update()
                    _uiState.value = MeasurementUiState(
                        // Kamera kapanırken analiz ekranı görünür.
                        state = if (state is MeasurementState.Recorded) MeasurementState.Analyzing(0f) else state,
                        contact = session.contact,
                        recentSamples = session.samples.takeLast(CHART_SECONDS * config.targetCameraFps),
                        motionLevel = session.liveMotion()?.level,
                        quality = liveQuality.level,
                    )
                }
            // Buraya gelindiğinde kamera ve flaş kapanmıştır; analiz onları açık tutmaz.
            motionJob.cancel()
            liveQuality.stop()
            recording?.let { analyze(it) }
        }
    }

    private suspend fun analyze(recording: PpgRecording) {
        val result = withContext(analysisDispatcher) {
            analyzer.analyze(recording) { progress ->
                ensureActive() // İptal edildiyse hesaplama burada durur.
                _uiState.update { it.copy(state = MeasurementState.Analyzing(progress.toFloat())) }
            }.toMeasurementResult(
                id = newId(),
                timestampMillis = Clock.System.now().toEpochMilliseconds(),
                durationSeconds = config.durationSeconds,
                kind = kind,
                config = config.processing,
            )
        }
        _uiState.update {
            it.copy(
                state = if (result.isValid) MeasurementState.Completed(result) else MeasurementState.PoorQuality(result),
                recording = recording,
            )
        }
    }

    /** Sonucu geçmişe ekler. Kullanıcı istemedikçe hiçbir ölçüm saklanmaz. */
    fun save() {
        val result = _uiState.value.result ?: return
        if (_uiState.value.isSaved) return
        _uiState.update { it.copy(isSaved = true) }
        viewModelScope.launch { repository.save(result) }
    }

    /** Kullanıcı iptal ettiğinde veya uygulama arka plana geçtiğinde çağrılır. */
    fun cancel() {
        if (!_uiState.value.state.isActive) return
        job?.cancel()
        _uiState.value = MeasurementUiState(state = MeasurementState.Cancelled)
    }

    /**
     * Canlı kaliteyi iki saniyede bir, arayüzü bekletmeden hesaplar. Yalnızca yön gösterir; kesin kaliteyi
     * kayıt bitince yapılan analiz belirler.
     */
    private inner class LiveQuality(private val session: MeasurementSession, private val scope: CoroutineScope) {
        private var job: Job? = null
        private var lastSecond = 0
        var level: QualityLevel? = null
            private set

        fun update() {
            val second = (session.state as? MeasurementState.Measuring)?.elapsedSeconds
            if (second == null || second < lastSecond) {
                level = null
                lastSecond = 0
                return
            }
            if (second < lastSecond + 2 || job?.isActive == true) return
            val recent = session.recentRecording(config.analysisWindowSeconds) ?: return
            lastSecond = second
            job = scope.launch {
                level = withContext(analysisDispatcher) { analyzer.analyze(recent).signalQualityScore }
                    ?.let(config::qualityLevelOf) ?: QualityLevel.LOW
            }
        }

        fun stop() {
            job?.cancel()
        }
    }

    /** Kamera açılamıyor veya takılıyorsa ölçümü sonsuza kadar bekletmez. */
    private fun <T> Flow<T>.failWhenFramesStop(): Flow<T> = flow {
        coroutineScope {
            val frames = produceIn(this)
            var limit = config.cameraStartTimeoutSeconds.seconds
            while (true) {
                val result = withTimeoutOrNull(limit) { frames.receiveCatching() }
                    ?: throw PpgCameraException(MeasurementError.NO_FRAMES)
                val frame = result.getOrElse { error -> if (error != null) throw error else return@coroutineScope }
                emit(frame)
                limit = config.frameTimeoutSeconds.seconds
            }
        }
    }

    private fun Throwable.toMeasurementState(): MeasurementState = when (this) {
        is CameraPermissionException -> MeasurementState.PermissionRequired
        is PpgCameraException -> MeasurementState.Error(reason)
        else -> throw this // Beklenmeyen hata bir programlama hatasıdır, gizlenmez.
    }

    private companion object {
        const val CHART_SECONDS = 8
    }
}

/** Ekranda sonuç varsa o sonuç. */
val MeasurementUiState.result: MeasurementResult?
    get() = when (state) {
        is MeasurementState.Completed -> state.result
        is MeasurementState.PoorQuality -> state.result
        else -> null
    }

@OptIn(ExperimentalUuidApi::class)
internal fun newId(): String = Uuid.random().toString()
