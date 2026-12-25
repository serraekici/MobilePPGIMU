package com.mobileppgimu.signal.filtering

import com.mobileppgimu.domain.model.NlmsConfig

/**
 * Normalize edilmiş en küçük ortalama kareler (NLMS) süzgeci ile hareket etkisini azaltır.
 *
 * Fikir: ölçülen PPG = nabız + hareket bozulması. Bozulma, hareket sensörünün gördüğüyle ilişkilidir; nabız ise
 * değildir. Süzgeç sensör verisinden PPG'yi tahmin etmeyi öğrenir. Tahmin edebildiği kısım harekettir ve çıkarılır:
 * ```
 * y = wᵀx                      (hareket tahmini)
 * e = d − y                    (temizlenmiş PPG)
 * w ← w + μ e x / (ε + ‖x‖²)
 * ```
 * Kayıt sonradan işlendiği için ileri zamandaki hareket örnekleri de kullanılabilir.
 *
 * @param signal süzülmüş PPG (`d`)
 * @param references aynı eksendeki, aynı bantla süzülmüş ve ölçeklenmiş hareket eksenleri (`x`)
 */
fun cancelMotion(signal: DoubleArray, references: List<DoubleArray>, config: NlmsConfig): DoubleArray {
    require(references.all { it.size == signal.size }) { "PPG ve hareket aynı eksende olmalı" }
    val taps = 2 * config.tapRadius + 1
    val weights = DoubleArray(references.size * taps)
    val x = DoubleArray(weights.size)
    val cleaned = DoubleArray(signal.size)

    repeat(config.passes) {
        for (n in signal.indices) {
            var estimate = 0.0
            var energy = 0.0
            for (k in x.indices) {
                x[k] = references[k / taps].getOrElse(n + k % taps - config.tapRadius) { 0.0 }
                estimate += weights[k] * x[k]
                energy += x[k] * x[k]
            }
            val error = signal[n] - estimate
            cleaned[n] = error
            // ε = 1: referanslar birim güçte olduğundan, hareketin çok zayıf olduğu anlarda ağırlıklar oynamaz.
            val gain = config.stepSize * error / (1.0 + energy)
            for (k in x.indices) weights[k] += gain * x[k]
        }
    }
    return cleaned
}