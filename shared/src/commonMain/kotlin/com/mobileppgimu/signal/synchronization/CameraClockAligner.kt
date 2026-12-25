package com.mobileppgimu.signal.synchronization

/**
 * Kamera zaman damgalarını hareket sensörlerinin saatine çevirir.
 *
 * Android'de sensörler "açılıştan beri geçen süre" saatini kullanır (telefon uykudayken de ilerler).
 * Kamera ise cihaza göre bu saati veya uykuda duran monotonik saati kullanabilir. Telefon uzun süre
 * uyuduysa iki saat arasında saatler olabilir. Hangi saatin kullanıldığı varsayılmaz, doğrulanır: bir kare
 * henüz çekilmiş olduğuna göre yaşı kısa olmalıdır. Kareyi "yeni" gösteren saat doğru saattir.
 */
class CameraClockAligner(private val maxFrameAgeNanos: Long = 1_000_000_000L) {
    private var offsetNanos: Long? = null
    private var decided = false

    /** Saat eşlenebildi mi? İlk kareden önce `false`. */
    val isAligned: Boolean
        get() = offsetNanos != null

    /**
     * @param sensorClockNow hareket sensörlerinin saatinde şu an
     * @param monotonicNow uykuda duran monotonik saatte şu an
     * @return ortak eksendeki zaman; saat belirlenemediyse değişmemiş zaman damgası
     */
    fun align(cameraTimestamp: Long, sensorClockNow: Long, monotonicNow: Long): Long {
        // Karar ilk karede bir kez verilir; sonradan değişseydi sinyalde zaman sıçraması olurdu.
        if (!decided) {
            decided = true
            offsetNanos = when {
                sensorClockNow - cameraTimestamp in 0..maxFrameAgeNanos -> 0L
                monotonicNow - cameraTimestamp in 0..maxFrameAgeNanos -> sensorClockNow - monotonicNow
                else -> null
            }
        }
        return cameraTimestamp + (offsetNanos ?: 0L)
    }
}
