package com.mobileppgimu.domain.model

/** Bir ölçümün neden geçersiz sayıldığı. Kullanıcıya gösterilecek metin UI katmanında seçilir. */
enum class InvalidReason {
    LOW_SIGNAL_QUALITY,
    EXCESSIVE_MOTION,
    INSUFFICIENT_BEATS,
    DATA_GAPS,
    OUT_OF_PHYSIOLOGICAL_RANGE,

    /** Cihaz, nabız dalgasını çözemeyecek kadar az kare üretti. */
    LOW_SAMPLING_RATE,
}

/**
 * Tamamlanmış bir ölçümün özeti.
 *
 * Hesaplanamayan değerler `null` olur, asla 0 değildir: 0 gerçek bir ölçüm gibi
 * görünürdü, `null` ise derleyicinin "değer yok" durumunu ele almamızı zorunlu kılmasını sağlar.
 */
data class MeasurementResult(
    val id: String,
    /** Takvim zamanı (Unix epoch, ms). Yalnızca gösterim ve sıralama içindir. */
    val timestampMillis: Long,
    val durationSeconds: Int,
    val bpm: Double?,
    val meanPpiMs: Double?,
    val rmssdMs: Double?,
    val sdnnMs: Double?,
    val signalQualityScore: Double?,
    val validBeatCount: Int,
    val rejectedBeatCount: Int,
    val motionLevel: MotionLevel?,
    /** `null` ise ölçüm geçerlidir. */
    val invalidReason: InvalidReason?,
    /** Deneylerin tekrarlanabilmesi için sonucu üreten algoritmanın sürümü. */
    val algorithmVersion: String,
) {
    /** Ayrı bir alan yerine türetilir; böylece "geçerli ama hata nedeni var" çelişkisi oluşamaz. */
    val isValid: Boolean
        get() = invalidReason == null
}
