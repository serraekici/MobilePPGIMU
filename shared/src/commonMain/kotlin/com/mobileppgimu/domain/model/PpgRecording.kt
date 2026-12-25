package com.mobileppgimu.domain.model

/** Bir kameranın karesinden çıkarılan her şey. Görüntünün kendisi saklanmaz. */
data class PpgFrame(
    val sample: PpgSample,
    /** ROI içinde en az bir rengi üst sınıra dayanmış piksellerin oranı (0–1). */
    val saturatedFraction: Double,
    /** Zaman damgası, hareket sensörleriyle aynı saate çevrilebildi mi? */
    val clockAligned: Boolean = true,
)

enum class FingerContact {
    /** Görüntü, parmak olup olmadığı anlaşılamayacak kadar karanlık. */
    TOO_DARK,
    NONE,

    /** Parmak var ama görüntü aşırı parlak; sinyalin tepesi kesilebilir. */
    SATURATED,
    GOOD,
    ;

    val isTouching: Boolean
        get() = this == SATURATED || this == GOOD
}

/** Zaman damgalarından hesaplanan gerçek örnekleme bilgisi. */
data class SamplingStats(
    val sampleCount: Int,
    val durationSeconds: Double,
    /** En az iki örnek yoksa hesaplanamaz ve `null` olur. */
    val samplesPerSecond: Double?,
    val longestGapMillis: Double?,
)

/** Tamamlanmış ham kayıt. Henüz filtrelenmemiştir ve BPM içermez. */
data class PpgRecording(
    val samples: List<PpgSample>,
    /** Her örneğin parmak teması; [samples] ile aynı uzunlukta ve sıradadır. */
    val contacts: List<FingerContact>,
    val stats: SamplingStats,
    /** Aynı süredeki ivmeölçer ve jiroskop örnekleri, zaman sırasında. */
    val motion: List<MotionSample> = emptyList(),
    /** Kamera ve hareket sensörü saatleri ortak eksene getirilebildi mi? */
    val clocksAligned: Boolean = true,
) {
    init {
        require(samples.size == contacts.size) { "Her örneğin bir temas bilgisi olmalı" }
    }

    /** Parmağın iyi veya doymuş biçimde algılandığı karelerin oranı (0–1). */
    val contactFraction: Double
        get() = contacts.count { it.isTouching }.toDouble() / contacts.size

    /** Görüntünün aşırı parlak olduğu karelerin oranı (0–1). */
    val saturatedFrameFraction: Double
        get() = contacts.count { it == FingerContact.SATURATED }.toDouble() / contacts.size
}
