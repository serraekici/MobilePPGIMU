package com.mobileppgimu.presentation.experiment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobileppgimu.domain.model.Experiment
import com.mobileppgimu.domain.model.ExperimentScenario
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MethodResult
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.repository.ExperimentRepository
import com.mobileppgimu.presentation.measurement.newId
import com.mobileppgimu.signal.analysis.ALGORITHM_VERSION
import com.mobileppgimu.signal.analysis.MeasurementAnalyzer
import com.mobileppgimu.signal.analysis.compareMethods
import com.mobileppgimu.signal.analysis.frameLossOf
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Son kaydın yöntem karşılaştırması. */
data class ExperimentDraft(
    val recording: PpgRecording,
    /** Hesaplama sürerken `null`. */
    val results: List<MethodResult>? = null,
    val isSaved: Boolean = false,
)

/** Bir kayıtta A–E yöntemlerini çalıştırır, deneyi saklar ve bütün deneylerin listesini sunar. */
class ExperimentViewModel(
    private val repository: ExperimentRepository,
    config: MeasurementConfig,
    private val deviceName: String,
    private val analysisDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val analyzer = MeasurementAnalyzer(config)

    val experiments: StateFlow<List<Experiment>?> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000), null)

    private val _draft = MutableStateFlow<ExperimentDraft?>(null)
    val draft: StateFlow<ExperimentDraft?> = _draft.asStateFlow()

    /** Aynı kayıt için ikinci çağrı yok sayılır (ör. ekran yeniden çizildiğinde). */
    fun compare(recording: PpgRecording) {
        if (_draft.value?.recording === recording) return
        _draft.value = ExperimentDraft(recording)
        viewModelScope.launch {
            val results = withContext(analysisDispatcher) { analyzer.compareMethods(recording) }
            // Bu arada yeni bir kayıt başladıysa eski sonuç gösterilmez.
            if (_draft.value?.recording === recording) _draft.value = ExperimentDraft(recording, results)
        }
    }

    fun save(scenario: ExperimentScenario, referenceBpm: Double?, referenceDevice: String) {
        val draft = _draft.value ?: return
        val results = draft.results ?: return
        if (draft.isSaved) return
        _draft.value = draft.copy(isSaved = true)
        viewModelScope.launch {
            repository.save(
                Experiment(
                    id = newId(),
                    timestampMillis = Clock.System.now().toEpochMilliseconds(),
                    scenario = scenario,
                    deviceName = deviceName,
                    algorithmVersion = ALGORITHM_VERSION,
                    referenceBpm = referenceBpm,
                    referenceDevice = referenceDevice.trim(),
                    samplingRateHz = draft.recording.stats.samplesPerSecond,
                    frameLoss = frameLossOf(draft.recording),
                    results = results,
                ),
            )
        }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }
}

/** Referans nabız alanı: boş olabilir, doluysa 30–240 arasında bir sayı olmalıdır. */
fun parseReferenceBpm(text: String): Result<Double?> {
    if (text.isBlank()) return Result.success(null)
    val value = text.trim().replace(',', '.').toDoubleOrNull()
    return if (value != null && value in 30.0..240.0) Result.success(value)
    else Result.failure(IllegalArgumentException("Geçersiz nabız"))
}