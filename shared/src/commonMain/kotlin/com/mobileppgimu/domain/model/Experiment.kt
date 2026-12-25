package com.mobileppgimu.domain.model

import kotlin.math.abs
import kotlin.math.sqrt

enum class ExperimentScenario { STEADY, LIGHT_MOTION, ROTATION, CONTACT_CHANGE, DATA_LOSS, LOW_QUALITY }

/** Bir yöntemin tek kayıttaki sonucu. */
data class MethodResult(
    val method: AnalysisMethod,
    val bpm: Double?,
    val signalQualityScore: Double?,
    /** Aynı pencerelerin füzyondan önceki ortalama kalitesi. */
    val qualityBeforeFusion: Double?,
    val validBeatCount: Int,
    val rejectedBeatCount: Int,
    val coverage: Double,
    val invalidReason: InvalidReason?,
    val analysisMillis: Double,
)

/** Tek ham kayıt üzerinde bütün yöntemlerin sonucu. Karşılaştırma ancak aynı kayıtla adil olur. */
data class Experiment(
    val id: String,
    val timestampMillis: Long,
    val scenario: ExperimentScenario,
    val deviceName: String,
    val algorithmVersion: String,
    /** Aynı anda referans cihazda okunan nabız. Yoksa hata hesaplanamaz. */
    val referenceBpm: Double?,
    val referenceDevice: String,
    val samplingRateHz: Double?,
    /** Beklenen karelerin kayıp oranı (0–1). */
    val frameLoss: Double,
    val results: List<MethodResult>,
)

/** Bir yöntemin bütün deneylerdeki özeti. */
data class MethodEvaluation(
    val method: AnalysisMethod,
    val total: Int,
    val valid: Int,
    /** Hem referansı hem sonucu olan deney sayısı; hatalar yalnızca bunlardan hesaplanır. */
    val compared: Int,
    val mae: Double?,
    val rmse: Double?,
    val mapePercent: Double?,
    val meanAnalysisMillis: Double,
    val meanQualityChange: Double?,
) {
    /** Geçerli sonuç oranı. Zor kayıtları reddeden yöntemin hatası düşük görünür; ikisi birlikte okunmalıdır. */
    val validFraction: Double
        get() = valid.toDouble() / total
}

/**
 * ```
 * MAE  = ortalama(|tahmin − referans|)
 * RMSE = √ortalama((tahmin − referans)²)
 * MAPE = 100 × ortalama(|tahmin − referans| / referans)
 * ```
 */
fun evaluateMethods(experiments: List<Experiment>): List<MethodEvaluation> =
    AnalysisMethod.entries.mapNotNull { method ->
        val pairs = experiments.mapNotNull { experiment ->
            experiment.results.firstOrNull { it.method == method }?.let { experiment to it }
        }
        if (pairs.isEmpty()) return@mapNotNull null
        val errors = pairs.mapNotNull { (experiment, result) ->
            val reference = experiment.referenceBpm ?: return@mapNotNull null
            result.bpm?.let { (it - reference) to reference }
        }
        MethodEvaluation(
            method = method,
            total = pairs.size,
            valid = pairs.count { it.second.bpm != null },
            compared = errors.size,
            mae = errors.averageOrNull { abs(it.first) },
            rmse = errors.averageOrNull { it.first * it.first }?.let(::sqrt),
            mapePercent = errors.averageOrNull { 100 * abs(it.first) / it.second },
            meanAnalysisMillis = pairs.map { it.second.analysisMillis }.average(),
            meanQualityChange = pairs.mapNotNull { (_, result) ->
                val before = result.qualityBeforeFusion ?: return@mapNotNull null
                result.signalQualityScore?.minus(before)
            }.averageOrNull { it },
        )
    }

private fun <T> List<T>.averageOrNull(value: (T) -> Double): Double? =
    if (isEmpty()) null else sumOf(value) / size