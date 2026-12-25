package com.mobileppgimu.signal.analysis

import com.mobileppgimu.domain.model.AnalysisMethod
import com.mobileppgimu.domain.model.MethodResult
import com.mobileppgimu.domain.model.PpgRecording
import kotlin.time.DurationUnit
import kotlin.time.TimeSource

/** Bütün yöntemleri aynı kayıtta çalıştırır ve sürelerini ölçer. */
fun MeasurementAnalyzer.compareMethods(recording: PpgRecording): List<MethodResult> {
    // İlk çalıştırma, kod henüz ısınmadığı için yavaştır. Ölçülmezse ilk yöntem haksız yere yavaş görünür.
    analyze(recording)
    return AnalysisMethod.entries.map { method ->
        val start = TimeSource.Monotonic.markNow()
        val result = analyze(recording, method)
        val elapsed = start.elapsedNow().toDouble(DurationUnit.MILLISECONDS)
        // Füzyon etkisi, sonucun kalitesiyle aynı pencereler üzerinden karşılaştırılır.
        val scored = if (result.isValid) result.windows.filter { it.isAccepted } else result.windows
        MethodResult(
            method = method,
            bpm = result.bpm,
            signalQualityScore = result.signalQualityScore,
            qualityBeforeFusion = if (scored.isEmpty()) null
            else scored.sumOf { it.qualityBeforeFusion.score * it.durationSeconds } /
                scored.sumOf { it.durationSeconds },
            validBeatCount = result.validBeatCount,
            rejectedBeatCount = result.rejectedBeatCount,
            coverage = result.coverage,
            invalidReason = result.invalidReason,
            analysisMillis = elapsed,
        )
    }
}

/** Gelmesi beklenen karelerin ne kadarı gelmedi (0–1). */
fun frameLossOf(recording: PpgRecording): Double {
    val times = recording.samples.map { it.timestampNanos }
    if (times.size < 2) return 1.0
    val period = times.zipWithNext { a, b -> (b - a).toDouble() }.median()
    val expected = (times.last() - times.first()) / period + 1
    return (1 - times.size / expected).coerceIn(0.0, 1.0)
}