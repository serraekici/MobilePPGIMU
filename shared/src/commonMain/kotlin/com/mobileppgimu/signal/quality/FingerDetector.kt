package com.mobileppgimu.signal.quality

import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.FingerThresholds
import com.mobileppgimu.domain.model.PpgFrame

/**
 * Tek bir kareye bakarak parmağın kamerayı kapatıp kapatmadığını tahmin eder.
 *
 * Fikir: kan ve doku yeşil ile maviyi kırmızıdan daha çok soğurur, bu yüzden parmaktan geçen ışık
 * kırmızı ağırlıklıdır. Kural deneysel bir tasarım tercihidir; kırmızı bir yüzey de kuralı geçebilir.
 */
class FingerDetector(private val thresholds: FingerThresholds) {
    fun classify(frame: PpgFrame): FingerContact {
        val (_, red, green, blue) = frame.sample
        val total = red + green + blue
        return when {
            red < thresholds.minRed && total < 3 * thresholds.minRed -> FingerContact.TOO_DARK
            red / total < thresholds.minRedShare -> FingerContact.NONE
            frame.saturatedFraction > thresholds.maxSaturatedFraction -> FingerContact.SATURATED
            else -> FingerContact.GOOD
        }
    }
}
