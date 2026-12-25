package com.mobileppgimu.domain.model

import kotlin.math.abs

/**
 * Kişisel referans profili. Değerler, yeterli sayıda geçerli dinlenme ölçümü
 * toplanana kadar `null` kalır.
 */
data class BaselineProfile(
    val validMeasurementCount: Int,
    val bpm: Double?,
    val rmssdMs: Double?,
    val sdnnMs: Double?,
) {
    companion object {
        val Empty = BaselineProfile(
            validMeasurementCount = 0,
            bpm = null,
            rmssdMs = null,
            sdnnMs = null,
        )
    }
}

/**
 * Geçerli referans ölçümlerinin medyanını alır. Medyan, tek bir alışılmadık ölçümün referansı kaydırmasını
 * engeller. RMSSD ve SDNN her ölçümde hesaplanamayabildiği için yeterlilik her değer için ayrı aranır.
 */
fun baselineProfileOf(measurements: List<MeasurementResult>, requiredCount: Int): BaselineProfile {
    val valid = measurements.filter { it.kind == MeasurementKind.BASELINE && it.isValid }
    fun medianOf(value: (MeasurementResult) -> Double?): Double? {
        val values = valid.mapNotNull(value).sorted()
        if (values.size < requiredCount) return null
        return (values[(values.size - 1) / 2] + values[values.size / 2]) / 2
    }
    return BaselineProfile(valid.size, medianOf { it.bpm }, medianOf { it.rmssdMs }, medianOf { it.sdnnMs })
}

enum class BaselineTrend { BELOW, SIMILAR, ABOVE }

/** Bir değerin kişisel referanstan farkı. Yalnızca farkı söyler; nedeni (stres, kahve, uyku…) söyleyemez. */
data class BaselineDifference(val difference: Double, val trend: BaselineTrend)

data class BaselineComparison(
    val bpm: BaselineDifference?,
    val rmssd: BaselineDifference?,
    val sdnn: BaselineDifference?,
)

/** Farkın "benzer" sayıldığı sınırlar. DENEYSEL tasarım tercihidir, klinik anlamı yoktur. */
private const val SIMILAR_BPM = 5.0
private const val SIMILAR_PRV_RATIO = 0.2

fun MeasurementResult.compareWith(baseline: BaselineProfile): BaselineComparison {
    fun difference(value: Double?, reference: Double?, tolerance: (Double) -> Double): BaselineDifference? {
        if (value == null || reference == null) return null
        val difference = value - reference
        val trend = when {
            abs(difference) <= tolerance(reference) -> BaselineTrend.SIMILAR
            difference > 0 -> BaselineTrend.ABOVE
            else -> BaselineTrend.BELOW
        }
        return BaselineDifference(difference, trend)
    }
    return BaselineComparison(
        bpm = difference(bpm, baseline.bpm) { SIMILAR_BPM },
        rmssd = difference(rmssdMs, baseline.rmssdMs) { it * SIMILAR_PRV_RATIO },
        sdnn = difference(sdnnMs, baseline.sdnnMs) { it * SIMILAR_PRV_RATIO },
    )
}