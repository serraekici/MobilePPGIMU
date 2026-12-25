package com.mobileppgimu.signal.preprocessing

import com.mobileppgimu.signal.analysis.NANOS_PER_SECOND
import kotlin.math.roundToLong

/** Eşit aralıklı, kesintisiz bir zaman ekseni. Sinyal işleme bu eksendeki diziler üzerinde yapılır. */
data class UniformGrid(val startNanos: Long, val rateHz: Double, val size: Int) {
    val durationSeconds: Double
        get() = (size - 1) / rateHz

    /** Kesirli indeksin zamanı. Tepe konumu iki örnek arasında olabildiği için indeks tam sayı değildir. */
    fun timeNanosAt(index: Double): Long = startNanos + (index / rateHz * NANOS_PER_SECOND).roundToLong()
}

/**
 * Zaman damgalarını, aralarında [maxGapNanos] değerinden uzun boşluk olan yerlerden böler.
 * Uzun boşluk doldurulsaydı, gerçekte ölçülmemiş atımlar uydurulmuş olurdu.
 */
fun splitAtGaps(timestampsNanos: List<Long>, maxGapNanos: Long): List<IntRange> {
    if (timestampsNanos.isEmpty()) return emptyList()
    val segments = mutableListOf<IntRange>()
    var start = 0
    for (i in 1..timestampsNanos.lastIndex) {
        if (timestampsNanos[i] - timestampsNanos[i - 1] > maxGapNanos) {
            segments += start until i
            start = i
        }
    }
    segments += start..timestampsNanos.lastIndex
    return segments
}

/** İki zaman arasını [rateHz] hızıyla örnekleyen eksen. */
fun uniformGrid(startNanos: Long, endNanos: Long, rateHz: Double): UniformGrid =
    UniformGrid(startNanos, rateHz, ((endNanos - startNanos) * rateHz / NANOS_PER_SECOND).toInt() + 1)

/**
 * Düzensiz aralıklı ölçümü doğrusal interpolasyonla [grid] eksenine taşır:
 * `v(t) = v0 + (v1 − v0) × (t − t0) / (t1 − t0)`. Kayıt dışındaki zamanlarda en yakın uç değer kullanılır.
 *
 * Kamera ve hareket sensörü aynı eksene taşındığında senkronize olur.
 */
fun resample(timestampsNanos: List<Long>, values: DoubleArray, grid: UniformGrid): DoubleArray {
    require(timestampsNanos.size == values.size && values.isNotEmpty()) { "Her değerin bir zamanı olmalı" }
    var next = 0
    return DoubleArray(grid.size) { i ->
        val time = grid.timeNanosAt(i.toDouble())
        while (next < values.size && timestampsNanos[next] < time) next++
        when (next) {
            0 -> values.first()
            values.size -> values.last()
            else -> {
                val t0 = timestampsNanos[next - 1]
                val ratio = (time - t0).toDouble() / (timestampsNanos[next] - t0)
                values[next - 1] + (values[next] - values[next - 1]) * ratio
            }
        }
    }
}