package com.mobileppgimu.signal.analysis

import com.mobileppgimu.domain.model.BeatInterval
import com.mobileppgimu.domain.model.ProcessingConfig
import kotlin.math.abs

/**
 * Kesintisiz tek bir parçadaki atım zamanlarından aralıkları çıkarır ve hatalı olanları işaretler.
 * Farklı parçaların atımları birlikte verilmemelidir; yoksa veri boşluğu bir atım aralığı sanılır.
 *
 * Kaçırılan atım aralığı iki katına çıkarır, fazladan bulunan atım ise ikiye böler. İkisi de komşu aralıkların
 * medyanından belirgin sapar ve bu yolla yakalanır.
 */
fun beatIntervals(beatNanos: List<Long>, config: ProcessingConfig): List<BeatInterval> {
    val lengths = beatNanos.zipWithNext { a, b -> (b - a) / 1e6 }
    return lengths.mapIndexed { i, length ->
        val neighbours = lengths.subList((i - 3).coerceAtLeast(0), (i + 4).coerceAtMost(lengths.size))
        val typical = neighbours.median()
        BeatInterval(
            startNanos = beatNanos[i],
            endNanos = beatNanos[i + 1],
            isValid = length in config.minIntervalMillis..config.maxIntervalMillis &&
                abs(length - typical) <= config.maxIntervalDeviation * typical,
        )
    }
}

/** Sıralı orta değer. Ortalamadan farklı olarak birkaç aşırı değerden etkilenmez. */
fun List<Double>.median(): Double {
    require(isNotEmpty()) { "Boş listenin medyanı yoktur" }
    val sorted = sorted()
    val middle = size / 2
    return if (size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}