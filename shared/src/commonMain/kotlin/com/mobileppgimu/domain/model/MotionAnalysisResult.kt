package com.mobileppgimu.domain.model

/** Bir zaman aralığındaki hareketin özeti. */
data class MotionAnalysisResult(
    val level: MotionLevel,
    /** Yer çekimi çıkarılmış ivmenin RMS değeri (m/s²). İvmeölçer yoksa `null`. */
    val accelerationRms: Double?,
    /** Açısal hızın RMS değeri (rad/s). Jiroskop yoksa `null`. */
    val rotationRms: Double?,
    /** Birimsiz hareket şiddeti: 0 hareketsiz, 1 ve üzeri "yüksek" eşiğine ulaşmış demektir. */
    val intensity: Double,
)
