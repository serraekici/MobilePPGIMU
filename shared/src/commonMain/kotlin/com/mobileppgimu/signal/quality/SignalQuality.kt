package com.mobileppgimu.signal.quality

import com.mobileppgimu.domain.model.QualityWeights
import com.mobileppgimu.domain.model.SignalQualityResult

/**
 * Sinyal kalite indeksi: `SQI = 100 × Σ(w_k × s_k) / Σw_k`, bütün `s_k` değerleri 0–1 arasındadır.
 * Sonuç, ritim bileşenlerine bağlı bir üst sınırla kısıtlanır. Ağırlıklar deneyseldir; SQI klinik doğruluk veya istatistiksel güven anlamına gelmez.
 */
class SignalQualityCalculator(private val weights: QualityWeights) {
    /**
     * @param periodicity sinyalin bir periyot sonrasına benzerliği (−1…1)
     * @param motionOverlap bulunan ritmin hareketin ritmiyle çakışması (0–1)
     * @param validIntervalFraction kabul edilen atım aralıklarının oranı
     * @param goodContactFraction parmağın iyi (doymamış) göründüğü karelerin oranı
     * @param motionIntensity hareket şiddeti; 1 "yüksek" eşiğidir, veri yoksa `null`
     * @param completeness beklenen karelerin ne kadarı geldi
     */
    fun calculate(
        periodicity: Double,
        motionOverlap: Double,
        validIntervalFraction: Double,
        goodContactFraction: Double,
        motionIntensity: Double?,
        completeness: Double,
    ): SignalQualityResult {
        // Ritim hareketle aynı frekanstaysa kaynağının nabız olduğu söylenemez. Tepeler düzenli görünse bile
        // hem periyodiklik hem tepe tutarlılığı puanı bu ölçüde düşer.
        val trust = 1 - ((motionOverlap - 0.5) / 0.5).coerceIn(0.0, 1.0)
        // Rastgele gürültü de süzgeçten geçince biraz periyodik ve tutarlı görünür; bu taban çıkarılır.
        val rhythmScore = ((periodicity - 0.3) / 0.5).coerceIn(0.0, 1.0) * trust
        val beatScore = ((validIntervalFraction - 0.5) / 0.5).coerceIn(0.0, 1.0) * trust
        val motionScore = motionIntensity?.let { (1 - it).coerceIn(0.0, 1.0) }

        val parts = listOfNotNull(
            weights.periodicity to rhythmScore,
            weights.beatConsistency to beatScore,
            weights.optical to goodContactFraction,
            weights.completeness to completeness,
            motionScore?.let { weights.motion to it },
        )
        val weighted = parts.sumOf { (weight, value) -> weight * value } / parts.sumOf { it.first }
        // Hareketsiz ve iyi temaslı bir kayıtta bile nabız olmayabilir. İyi koşullar, bulunamayan ritmin
        // yerini tutamaz: ritim puanı düşükken toplam puan ona bağlı bir üst sınırı geçemez.
        val rhythmShare = (weights.periodicity * rhythmScore + weights.beatConsistency * beatScore) /
            (weights.periodicity + weights.beatConsistency)
        val score = 100 * minOf(weighted, RHYTHM_CAP * rhythmShare)
        return SignalQualityResult(
            score = score.coerceIn(0.0, 100.0),
            periodicity = rhythmScore,
            beatConsistency = beatScore,
            optical = goodContactFraction,
            motion = motionScore,
            completeness = completeness,
        )
    }

    private companion object {
        /** Ritim puanı yarının altındaysa SQI 60'ı (orta kalite) geçemez. */
        const val RHYTHM_CAP = 1.2
    }
}