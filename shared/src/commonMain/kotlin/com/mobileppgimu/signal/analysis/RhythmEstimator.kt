package com.mobileppgimu.signal.analysis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Bir sinyal parçasındaki baskın tekrar. */
data class Rhythm(
    val frequencyHz: Double,
    /** Sinyalin bir periyot sonrasına benzerliği (−1…1). Düzenli nabızda 1'e yakındır, gürültüde düşüktür. */
    val periodicity: Double,
) {
    val bpm: Double
        get() = frequencyHz * 60
}

/**
 * Baskın nabız frekansını iki bağımsız bakışla bulur: spektrum "en güçlü frekans hangisi?" sorusunu,
 * otokorelasyon "sinyal gerçekten bu aralıkla tekrar ediyor mu?" sorusunu yanıtlar.
 */
class RhythmEstimator(private val lowHz: Double, private val highHz: Double) {
    /** Sinyal düzse veya aranan en yavaş ritmin iki periyodundan kısaysa `null` döner. */
    fun estimate(signal: DoubleArray, rateHz: Double): Rhythm? {
        if (signal.size < 2 * rateHz / lowHz) return null
        val windowed = applyHann(signal)
        val frequencies = List(((highHz - lowHz) / STEP_HZ).roundToInt() + 1) { lowHz + it * STEP_HZ }
        val powers = frequencies.map { powerAt(windowed, it, rateHz) }
        val peak = powers.indices.maxBy { powers[it] }
        if (powers[peak] <= 1e-12) return null

        val frequency = frequencies[peak]
        val similarity = similarityAfter(signal, rateHz / frequency)
        // Nabız dalgasının ikinci harmoniği temel frekanstan güçlü olabilir. O durumda sinyal, bulunan
        // periyodun iki katı sonrasına belirgin biçimde daha çok benzer ve temel frekansta da güç bulunur.
        // İkinci koşul olmasaydı, nabza karışan başka bir ritim nabzı yarıya düşmüş gösterebilirdi.
        val half = frequency / 2
        if (half >= lowHz && powerAt(windowed, half, rateHz) >= 0.1 * powers[peak]) {
            val halfSimilarity = similarityAfter(signal, rateHz / half)
            if (halfSimilarity > similarity + 0.2) return Rhythm(half, halfSimilarity)
        }
        return Rhythm(frequency, similarity)
    }

    /** [reference] spektrumunun [frequencyHz] noktasındaki gücünün, bant içindeki en yüksek gücüne oranı (0–1). */
    fun relativePower(reference: DoubleArray, frequencyHz: Double, rateHz: Double): Double {
        val windowed = applyHann(reference)
        val steps = ((highHz - lowHz) / COARSE_STEP_HZ).roundToInt()
        val strongest = (0..steps).maxOf { powerAt(windowed, lowHz + it * COARSE_STEP_HZ, rateHz) }
        if (strongest <= 1e-12) return 0.0
        return (powerAt(windowed, frequencyHz, rateHz) / strongest).coerceAtMost(1.0)
    }

    /** Hann penceresi uçları yumuşatır; aksi halde kesilen dalga sahte frekanslar üretir. */
    private fun applyHann(signal: DoubleArray): DoubleArray {
        val mean = signal.average()
        return DoubleArray(signal.size) { i ->
            (signal[i] - mean) * (0.5 - 0.5 * cos(2 * PI * i / (signal.size - 1)))
        }
    }

    /** Goertzel algoritması: tek bir frekansın gücünü tam FFT hesaplamadan bulur. */
    private fun powerAt(signal: DoubleArray, frequencyHz: Double, rateHz: Double): Double {
        val coefficient = 2 * cos(2 * PI * frequencyHz / rateHz)
        var s1 = 0.0
        var s2 = 0.0
        for (value in signal) {
            val s0 = value + coefficient * s1 - s2
            s2 = s1
            s1 = s0
        }
        return s1 * s1 + s2 * s2 - coefficient * s1 * s2
    }

    /** Beklenen periyodun ±%10 çevresindeki en yüksek normalize otokorelasyon. */
    private fun similarityAfter(signal: DoubleArray, periodSamples: Double): Double {
        val from = (periodSamples * 0.9).toInt().coerceAtLeast(1)
        val to = (periodSamples * 1.1).roundToInt().coerceAtMost(signal.size / 2)
        return (from..to).maxOfOrNull { lag ->
            var product = 0.0
            var energyA = 0.0
            var energyB = 0.0
            for (i in 0 until signal.size - lag) {
                product += signal[i] * signal[i + lag]
                energyA += signal[i] * signal[i]
                energyB += signal[i + lag] * signal[i + lag]
            }
            val energy = sqrt(energyA * energyB)
            if (energy > 0) product / energy else 0.0
        } ?: 0.0
    }

    private companion object {
        const val STEP_HZ = 0.01
        const val COARSE_STEP_HZ = 0.05
    }
}