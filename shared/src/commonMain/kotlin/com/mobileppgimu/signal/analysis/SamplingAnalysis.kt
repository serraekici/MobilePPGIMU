package com.mobileppgimu.signal.analysis

import com.mobileppgimu.domain.model.SamplingStats

const val NANOS_PER_SECOND = 1_000_000_000L
private const val NANOS_PER_MILLI = 1_000_000.0

/**
 * Gerçek örnekleme hızını zaman damgalarından hesaplar. Kameradan 30 FPS istemek 30 FPS alındığı
 * anlamına gelmez; Faz 4'teki filtre katsayıları burada ölçülen hıza göre belirlenecek.
 *
 * N örnek arasında N−1 aralık vardır: hız = (N − 1) / süre.
 *
 * @param timestampsNanos kesin artan sırada zaman damgaları
 */
fun computeSamplingStats(timestampsNanos: List<Long>): SamplingStats {
    if (timestampsNanos.size < 2) {
        return SamplingStats(timestampsNanos.size, 0.0, samplesPerSecond = null, longestGapMillis = null)
    }
    val gaps = timestampsNanos.zipWithNext { previous, next -> next - previous }
    require(gaps.all { it > 0 }) { "Zaman damgaları kesin artan sırada olmalı" }

    val durationSeconds = (timestampsNanos.last() - timestampsNanos.first()).toDouble() / NANOS_PER_SECOND
    return SamplingStats(
        sampleCount = timestampsNanos.size,
        durationSeconds = durationSeconds,
        samplesPerSecond = gaps.size / durationSeconds,
        longestGapMillis = gaps.max() / NANOS_PER_MILLI,
    )
}
