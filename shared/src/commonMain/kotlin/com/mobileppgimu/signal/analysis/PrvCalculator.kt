package com.mobileppgimu.signal.analysis

import com.mobileppgimu.domain.model.AnalysisResult
import com.mobileppgimu.domain.model.BeatInterval
import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.model.ProcessingConfig
import com.mobileppgimu.domain.model.PrvResult
import kotlin.math.sqrt

/** Sonucu üreten hesaplamaların sürümü. Süzgeç, eşik veya ağırlık değişince artırılır. */
const val ALGORITHM_VERSION = "1.0-deneysel"

/**
 * ```
 * RMSSD = sqrt( ortalama( (PPI[i+1] − PPI[i])² ) )      ardışık aralıkların farkı
 * SDNN  = sqrt( Σ (PPI[i] − ortalamaPPI)² / (N − 1) )   bütün aralıkların dağılımı
 * ```
 * RMSSD farkı yalnızca gerçekten art arda gelen iki geçerli aralıkta alınır. Araya reddedilen bir atım veya
 * veri boşluğu girdiyse o iki aralık komşu değildir.
 */
fun prvOf(intervals: List<BeatInterval>, minIntervals: Int): PrvResult {
    val valid = intervals.filter { it.isValid }.map { it.millis }
    if (valid.size < maxOf(minIntervals, 2)) return PrvResult.Unavailable

    val mean = valid.average()
    val sdnn = sqrt(valid.sumOf { (it - mean) * (it - mean) } / (valid.size - 1))

    val differences = intervals.zipWithNext()
        .filter { (a, b) -> a.isValid && b.isValid && a.endNanos == b.startNanos }
        .map { (a, b) -> b.millis - a.millis }
    val rmssd = if (differences.size < minIntervals / 2) {
        null
    } else {
        sqrt(differences.sumOf { it * it } / differences.size)
    }
    return PrvResult(rmssd, sdnn)
}

/** Analizin PRV için yeterince temiz ve hızlı örneklenmiş olup olmadığını denetler. */
fun AnalysisResult.prv(config: ProcessingConfig): PrvResult {
    val isReliable = isValid &&
        (signalQualityScore ?: 0.0) >= config.minPrvQuality &&
        (samplingRateHz ?: 0.0) >= config.minPrvSamplingRateHz
    return if (isReliable) prvOf(intervals, config.minPrvIntervals) else PrvResult.Unavailable
}

/** Analizi, saklanabilecek ölçüm özetine çevirir. */
fun AnalysisResult.toMeasurementResult(
    id: String,
    timestampMillis: Long,
    durationSeconds: Int,
    kind: MeasurementKind,
    config: ProcessingConfig,
): MeasurementResult {
    val prv = prv(config)
    return MeasurementResult(
        id = id,
        timestampMillis = timestampMillis,
        durationSeconds = durationSeconds,
        bpm = bpm,
        meanPpiMs = meanPpiMs,
        rmssdMs = prv.rmssdMs,
        sdnnMs = prv.sdnnMs,
        signalQualityScore = signalQualityScore,
        validBeatCount = validBeatCount,
        rejectedBeatCount = rejectedBeatCount,
        motionLevel = motionLevel,
        invalidReason = invalidReason,
        algorithmVersion = ALGORITHM_VERSION,
        kind = kind,
        coverage = coverage,
        samplingRateHz = samplingRateHz,
        waveform = waveform,
    )
}