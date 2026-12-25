package com.mobileppgimu.signal.filtering

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * İkinci dereceden (biquad) IIR süzgeç. Her çıkış, son üç giriş ile son iki çıkışın ağırlıklı toplamıdır:
 * `y[n] = b0 x[n] + b1 x[n−1] + b2 x[n−2] − a1 y[n−1] − a2 y[n−2]`
 */
private class Biquad(val b0: Double, val b1: Double, val b2: Double, val a1: Double, val a2: Double) {
    fun apply(input: DoubleArray): DoubleArray {
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        return DoubleArray(input.size) { i ->
            val x = input[i]
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            y
        }
    }
}

/**
 * 0,7–4 Hz gibi bir bandı geçiren Butterworth süzgeç: bir yüksek geçiren (yavaş ışık değişimini atar) ve bir
 * alçak geçiren (gürültüyü atar) biquad art arda uygulanır.
 *
 * Süzgeç sinyali önce ileri, sonra geri yönde geçirir. Tek yönde süzmek tepeleri zamanda kaydırır; ters
 * yöndeki ikinci geçiş bu kaymayı geri alır. Bunun için kaydın tamamı gerekir, canlı ekranda kullanılamaz.
 */
class BandPassFilter(private val rateHz: Double, private val lowHz: Double, highHz: Double) {
    init {
        require(lowHz > 0 && lowHz < highHz && highHz < rateHz / 2) {
            "Süzgeç bandı 0 ile örnekleme hızının yarısı arasında olmalı"
        }
    }

    private val sections = listOf(design(lowHz, highPass = true), design(highHz, highPass = false))

    fun apply(input: DoubleArray): DoubleArray {
        if (input.size < 3) return DoubleArray(input.size)
        val mean = input.average()
        // Süzgecin başlangıç salınımı gerçek veriye taşmasın diye uçlar yansıtılarak uzatılır.
        val pad = min(input.size - 1, (3 * rateHz / lowHz).toInt())
        val last = input.lastIndex
        val padded = DoubleArray(input.size + 2 * pad) { i ->
            val k = i - pad
            when {
                k < 0 -> 2 * input[0] - input[-k]
                k > last -> 2 * input[last] - input[2 * last - k]
                else -> input[k]
            } - mean
        }
        val forward = sections.fold(padded) { signal, section -> section.apply(signal) }
        val backward = sections.fold(forward.reversedArray()) { signal, section -> section.apply(signal) }
        return backward.reversedArray().copyOfRange(pad, pad + input.size)
    }

    /** Bilinear dönüşümle Butterworth katsayıları (Q = 1/√2). */
    private fun design(cutoffHz: Double, highPass: Boolean): Biquad {
        val omega = 2 * PI * cutoffHz / rateHz
        val alpha = sin(omega) / sqrt(2.0)
        val cosine = cos(omega)
        val a0 = 1 + alpha
        val edge = (if (highPass) 1 + cosine else 1 - cosine) / 2 / a0
        return Biquad(
            b0 = edge,
            b1 = if (highPass) -2 * edge else 2 * edge,
            b2 = edge,
            a1 = -2 * cosine / a0,
            a2 = (1 - alpha) / a0,
        )
    }
}