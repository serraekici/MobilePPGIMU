package com.mobileppgimu.domain.model

import kotlin.math.sqrt

/** Üç eksenli bir sensör okuması. Birimi, onu taşıyan örnek sınıfı belirler. */
data class Vector3(
    val x: Double,
    val y: Double,
    val z: Double,
) {
    /** Vektörün yönden bağımsız büyüklüğü: sqrt(x² + y² + z²). */
    val magnitude: Double
        get() = sqrt(x * x + y * y + z * z)
}

/**
 * Tek bir kamera karesinden elde edilen ham PPG örneği.
 *
 * [timestampNanos] monotonik saatten gelir: kullanıcı telefonun saatini değiştirse bile
 * geriye gitmez. Bu yüzden takvim tarihi olarak kullanılamaz.
 * Renk değerleri, karenin merkezindeki bölgenin (ROI) ortalama yoğunluğudur (0–255).
 */
data class PpgSample(
    val timestampNanos: Long,
    val red: Double,
    val green: Double,
    val blue: Double,
)

/** İki hareket sensörünün ortak yönü. Sensörler farklı hız ve zamanlarda veri üretir. */
sealed interface MotionSample {
    val timestampNanos: Long
}

/** İvmeölçer örneği, birim m/s². Yer çekimi etkisini de içerir. */
data class AccelerometerSample(
    override val timestampNanos: Long,
    val acceleration: Vector3,
) : MotionSample

/** Jiroskop örneği (açısal hız), birim rad/s. */
data class GyroscopeSample(
    override val timestampNanos: Long,
    val angularVelocity: Vector3,
) : MotionSample
