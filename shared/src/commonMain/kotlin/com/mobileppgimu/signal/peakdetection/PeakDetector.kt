package com.mobileppgimu.signal.peakdetection

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/** Süzülmüş nabız sinyalindeki atım tepelerini bulur. */
class PeakDetector {
    /**
     * @param periodSamples verilen indeks çevresinde beklenen atım aralığı (örnek sayısı)
     * @return tepelerin kesirli indeksleri, artan sırada
     */
    fun detect(signal: DoubleArray, rateHz: Double, periodSamples: (Int) -> Double): List<Double> {
        val level = localRms(signal, (LEVEL_SECONDS * rateHz).toInt().coerceAtLeast(1))
        val candidates = (1 until signal.lastIndex).filter { i ->
            signal[i] > signal[i - 1] && signal[i] >= signal[i + 1] && signal[i] > level[i] * MIN_RELATIVE_HEIGHT
        }
        // Yüksek tepeler önce seçilir. Seçilen tepeye fazla yakın küçük tepeler (ör. dikrotik dalga) elenir.
        val accepted = mutableListOf<Int>()
        for (candidate in candidates.sortedByDescending { signal[it] / level[it] }) {
            val minDistance = periodSamples(candidate) * MIN_DISTANCE_RATIO
            if (accepted.none { abs(it - candidate) < minDistance }) accepted += candidate
        }
        return accepted.sorted().map { refine(signal, it) }
    }

    /**
     * 30 karede bir atımın yeri yaklaşık 33 ms belirsizdir. Tepe ile iki komşusundan geçen parabolün
     * tepe noktası, gerçek zamana daha yakın bir tahmin verir.
     */
    private fun refine(signal: DoubleArray, i: Int): Double {
        val curvature = signal[i - 1] - 2 * signal[i] + signal[i + 1]
        if (curvature >= 0) return i.toDouble()
        return i + 0.5 * (signal[i - 1] - signal[i + 1]) / curvature
    }

    /** Eşik, sinyalin yerel gücüne uyum sağlar; parmak basıncı değişince genlik de değişir. */
    private fun localRms(signal: DoubleArray, radius: Int): DoubleArray {
        val cumulative = DoubleArray(signal.size + 1)
        for (i in signal.indices) cumulative[i + 1] = cumulative[i] + signal[i] * signal[i]
        return DoubleArray(signal.size) { i ->
            val from = (i - radius).coerceAtLeast(0)
            val to = (i + radius + 1).coerceAtMost(signal.size)
            sqrt((cumulative[to] - cumulative[from]) / (to - from)).coerceAtLeast(1e-12)
        }
    }

    private companion object {
        const val LEVEL_SECONDS = 2.0
        const val MIN_RELATIVE_HEIGHT = 0.3
        const val MIN_DISTANCE_RATIO = 0.6
    }
}

/**
 * Kan hacmi artınca (sistol) dokudan dönen ışık azalır, yani ham parlaklık nabzın tersidir. Varsayılan olarak
 * sinyal ters çevrilir. Nabız dalgası hızlı yükselip yavaş indiği için türevinin çarpıklığı pozitif olmalıdır;
 * belirgin biçimde negatifse yön yanlıştır ve düzeltilir.
 *
 * @return sinyalin çarpılacağı işaret: −1 veya +1
 */
fun pulsePolarity(filteredIntensity: DoubleArray): Double {
    val slope = DoubleArray((filteredIntensity.size - 1).coerceAtLeast(0)) {
        filteredIntensity[it] - filteredIntensity[it + 1]
    }
    if (slope.isEmpty()) return -1.0
    val mean = slope.average()
    val deviation = sqrt(slope.sumOf { (it - mean).pow(2) } / slope.size)
    if (deviation == 0.0) return -1.0
    val skewness = slope.sumOf { ((it - mean) / deviation).pow(3) } / slope.size
    return if (skewness < -0.2) 1.0 else -1.0
}