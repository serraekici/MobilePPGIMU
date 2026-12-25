package com.mobileppgimu.domain.model

/**
 * Nabız hızı değişkenliği (PRV), ms. PPG'den hesaplandığı için HRV değildir ve 60 saniyelik bir ölçüm
 * standart 5 dakikalık ölçümün yerini tutmaz. Koşullar sağlanmazsa değerler `null` olur.
 */
data class PrvResult(val rmssdMs: Double?, val sdnnMs: Double?) {
    companion object {
        val Unavailable = PrvResult(rmssdMs = null, sdnnMs = null)
    }
}