package com.mobileppgimu.signal.preprocessing

/**
 * Kameranın verdiği YUV_420_888 görüntüsünün bellekteki hali.
 *
 * Y parlaklığı, U ve V rengi taşır. "420", her 2×2 piksellik bloğun tek bir U ve V değerini paylaştığı
 * anlamına gelir. Satırların sonunda boşluk olabilir (rowStride) ve U/V değerleri bellekte aralıklı
 * durabilir (pixelStride); bu yüzden konum hesabında genişlik yerine bu değerler kullanılır.
 */
class YuvImage(
    val width: Int,
    val height: Int,
    val y: ByteArray,
    val u: ByteArray,
    val v: ByteArray,
    val yRowStride: Int,
    val yPixelStride: Int,
    val uvRowStride: Int,
    val uvPixelStride: Int,
)

data class RoiColor(
    val red: Double,
    val green: Double,
    val blue: Double,
    val saturatedFraction: Double,
)

/**
 * Görüntünün merkez bölgesindeki (ROI) ortalama kırmızı, yeşil ve maviyi hesaplar.
 *
 * Dönüşüm tam aralıklı BT.601 formülüdür (standart yöntem):
 * ```
 * R = Y + 1.402 (V − 128)
 * G = Y − 0.344136 (U − 128) − 0.714136 (V − 128)
 * B = Y + 1.772 (U − 128)
 * ```
 * Y kanalı kırmızı değildir: üç rengin karışımıdır, bu yüzden dönüşüm şarttır.
 *
 * @param roiFraction ROI'nin her kenarda görüntüye oranı. 0,5 ortadaki dörtte birlik alan demektir.
 */
class YuvRoiAverager(private val roiFraction: Double = 0.5) {
    init {
        require(roiFraction > 0 && roiFraction <= 1) { "ROI oranı 0–1 aralığında olmalı" }
    }

    fun average(image: YuvImage): RoiColor {
        val roiWidth = (image.width * roiFraction).toInt().coerceAtLeast(1)
        val roiHeight = (image.height * roiFraction).toInt().coerceAtLeast(1)
        val left = (image.width - roiWidth) / 2
        val top = (image.height - roiHeight) / 2

        var redSum = 0.0
        var greenSum = 0.0
        var blueSum = 0.0
        var saturated = 0

        for (row in top until top + roiHeight) {
            for (column in left until left + roiWidth) {
                val uvIndex = (row / 2) * image.uvRowStride + (column / 2) * image.uvPixelStride
                val y = image.y.unsigned(row * image.yRowStride + column * image.yPixelStride)
                val u = image.u.unsigned(uvIndex) - 128
                val v = image.v.unsigned(uvIndex) - 128

                // Kırpma piksel piksel yapılır. Önce ortalama alınıp sonra dönüştürülseydi doymuş
                // piksellerin taşan kısmı ortalamayı bozardı.
                val red = (y + 1.402 * v).coerceIn(0.0, 255.0)
                val green = (y - 0.344136 * u - 0.714136 * v).coerceIn(0.0, 255.0)
                val blue = (y + 1.772 * u).coerceIn(0.0, 255.0)

                redSum += red
                greenSum += green
                blueSum += blue
                if (red >= SATURATION_LEVEL || green >= SATURATION_LEVEL || blue >= SATURATION_LEVEL) {
                    saturated++
                }
            }
        }

        val count = (roiWidth * roiHeight).toDouble()
        return RoiColor(redSum / count, greenSum / count, blueSum / count, saturated / count)
    }

    // Kotlin'de Byte işaretlidir (−128..127); kamera değeri 0..255 olduğu için dönüştürülür.
    private fun ByteArray.unsigned(index: Int): Int = this[index].toInt() and 0xFF

    private companion object {
        const val SATURATION_LEVEL = 250.0
    }
}
