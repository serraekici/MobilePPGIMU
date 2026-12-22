package com.mobileppgimu.sensor

import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.PpgFrame
import kotlinx.coroutines.flow.Flow

/**
 * Kameranın ortak sözleşmesi. Android bunu CameraX ile gerçekler, testler ise sahte bir kamera verir.
 * Ölçüm kodu karelerin nereden geldiğini bilmez.
 */
interface PpgCamera {
    val hasRearCamera: Boolean

    /** Bazı tabletlerde arka flaş yoktur; bu durumda ölçüm yalnızca ortam ışığıyla denenebilir. */
    val hasFlash: Boolean

    /**
     * Kare akışı. Akış "soğuktur": dinlenmeye başlanınca kamera ve varsa flaş açılır, dinleme
     * bittiğinde (tamamlanma, iptal veya hata) ikisi de kapanır. Böylece kapatmayı unutmak mümkün değildir.
     *
     * Hata durumunda [PpgCameraException] veya [CameraPermissionException] ile sonlanır.
     */
    fun frames(): Flow<PpgFrame>

    /**
     * Otomatik pozlama ve beyaz dengesini sabitler. Kilitlenmezse kamera, nabızla değişen parlaklığı
     * "düzeltmeye" çalışarak sinyali bozabilir. Desteklemeyen cihazda etkisizdir.
     */
    fun setExposureLocked(locked: Boolean)
}

class PpgCameraException(val reason: MeasurementError, cause: Throwable? = null) :
    Exception("Kamera hatası: $reason", cause)

class CameraPermissionException : Exception("Kamera izni verilmemiş")
