package com.mobileppgimu.domain.model

/**
 * Kişisel referans profili. Değerler, yeterli sayıda geçerli dinlenme ölçümü
 * toplanana kadar `null` kalır. Hesaplama Faz 6'da eklenecek.
 */
data class BaselineProfile(
    val validMeasurementCount: Int,
    val bpm: Double?,
    val rmssdMs: Double?,
    val sdnnMs: Double?,
) {
    companion object {
        val Empty = BaselineProfile(
            validMeasurementCount = 0,
            bpm = null,
            rmssdMs = null,
            sdnnMs = null,
        )
    }
}
