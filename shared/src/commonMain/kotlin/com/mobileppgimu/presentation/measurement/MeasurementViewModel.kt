package com.mobileppgimu.presentation.measurement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.domain.model.isActive
import com.mobileppgimu.sensor.CameraPermissionException
import com.mobileppgimu.sensor.MotionSensors
import com.mobileppgimu.sensor.PpgCamera
import com.mobileppgimu.sensor.PpgCameraException
import com.mobileppgimu.signal.MeasurementSession
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.getOrElse
import kotlinx.coroutines.coroutineScope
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
import kotlinx.coroutines.withTimeoutOrNull

data class MeasurementUiState(
    val state: MeasurementState = MeasurementState.Idle,
    /** İlk kare gelene kadar `null`. */
    val contact: FingerContact? = null,
    /** Grafikte gösterilen son saniyelerin ham örnekleri. */
    val recentSamples: List<PpgSample> = emptyList(),
    /** Hareket sensörü yoksa veya veri henüz gelmediyse `null`. */
    val motionLevel: MotionLevel? = null,
)

/** Kamera akışını [MeasurementSession] ile işler ve ekranın çizeceği durumu yayımlar. */
class MeasurementViewModel(
    private val camera: PpgCamera,
    private val motionSensors: MotionSensors,
    private val config: MeasurementConfig,
) : ViewModel() {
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
                    _uiState.value = MeasurementUiState(
                        state = state,
                        contact = session.contact,
                        recentSamples = session.samples.takeLast(CHART_SECONDS * config.targetCameraFps),
                        motionLevel = session.liveMotion()?.level,
                    )
                }
            motionJob.cancel()
        }
    }

    /** Kullanıcı iptal ettiğinde veya uygulama arka plana geçtiğinde çağrılır. */
    fun cancel() {
        if (!_uiState.value.state.isActive) return
        job?.cancel()
        _uiState.value = MeasurementUiState(state = MeasurementState.Cancelled)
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
