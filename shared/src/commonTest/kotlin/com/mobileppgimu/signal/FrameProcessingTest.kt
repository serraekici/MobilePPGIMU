package com.mobileppgimu.signal

import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.FingerThresholds
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.presentation.components.toChartPoints
import com.mobileppgimu.signal.analysis.computeSamplingStats
import com.mobileppgimu.signal.preprocessing.YuvImage
import com.mobileppgimu.signal.preprocessing.YuvRoiAverager
import com.mobileppgimu.signal.quality.FingerDetector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrameProcessingTest {
    /** 8×8 tek renk görüntü. Satır sonu dolgusu ve U/V aralıkları bilerek 255 ile doldurulur. */
    private fun solid(y: Int, u: Int, v: Int): YuvImage {
        val noise = 255.toByte()
        val luma = ByteArray(8 * 10) { if (it % 10 < 8) y.toByte() else noise }
        fun chroma(value: Int) = ByteArray(4 * 10) { if (it % 10 < 8 && it % 2 == 0) value.toByte() else noise }
        return YuvImage(8, 8, luma, chroma(u), chroma(v), 10, 1, 10, 2)
    }

    private fun assertColor(red: Double, green: Double, blue: Double, image: YuvImage) {
        val color = YuvRoiAverager().average(image)
        assertEquals(red, color.red, absoluteTolerance = 2.0)
        assertEquals(green, color.green, absoluteTolerance = 2.0)
        assertEquals(blue, color.blue, absoluteTolerance = 2.0)
    }

    // Beklenen YUV değerleri BT.601 tablosundaki saf renklerdir.
    @Test
    fun knownColorsAreConverted() {
        assertColor(255.0, 0.0, 0.0, solid(y = 76, u = 85, v = 255))
        assertColor(0.0, 255.0, 0.0, solid(y = 150, u = 44, v = 21))
        assertColor(0.0, 0.0, 255.0, solid(y = 29, u = 255, v = 107))
        assertColor(128.0, 128.0, 128.0, solid(y = 128, u = 128, v = 128))
    }

    @Test
    fun onlyCentralRegionIsAveraged() {
        val image = solid(y = 0, u = 128, v = 128)
        for (row in 2..5) for (column in 2..5) image.y[row * 10 + column] = 100
        assertColor(100.0, 100.0, 100.0, image)
    }

    @Test
    fun saturationIsReported() {
        assertEquals(1.0, YuvRoiAverager().average(solid(255, 128, 128)).saturatedFraction)
        assertEquals(0.0, YuvRoiAverager().average(solid(128, 128, 128)).saturatedFraction)
    }

    @Test
    fun fingerIsRecognizedByRedDominance() {
        val detector = FingerDetector(FingerThresholds())
        fun classify(r: Double, g: Double, b: Double, saturated: Double = 0.0) =
            detector.classify(PpgFrame(PpgSample(0, r, g, b), saturated))

        assertEquals(FingerContact.GOOD, classify(200.0, 30.0, 20.0))
        assertEquals(FingerContact.SATURATED, classify(254.0, 40.0, 20.0, saturated = 0.9))
        assertEquals(FingerContact.NONE, classify(200.0, 200.0, 200.0))
        assertEquals(FingerContact.NONE, classify(10.0, 200.0, 30.0))
        assertEquals(FingerContact.TOO_DARK, classify(8.0, 2.0, 1.0))
        assertEquals(FingerContact.TOO_DARK, classify(0.0, 0.0, 0.0))
    }

    @Test
    fun samplingRateComesFromTimestamps() {
        // 100 ms aralıklı 5 kare, ardından 600 ms boşluk: 1 saniyede 5 aralık.
        val stats = computeSamplingStats(listOf(0L, 100, 200, 300, 400, 1000).map { it * 1_000_000 })
        assertEquals(5.0, stats.samplesPerSecond!!, absoluteTolerance = 1e-9)
        assertEquals(600.0, stats.longestGapMillis!!, absoluteTolerance = 1e-9)
        assertNull(computeSamplingStats(listOf(5L)).samplesPerSecond)
        assertFailsWith<IllegalArgumentException> { computeSamplingStats(listOf(1L, 1L)) }
    }

    @Test
    fun chartScalesSignalButDoesNotMagnifyNoise() {
        fun samples(vararg red: Double) = red.mapIndexed { i, r -> PpgSample(i * 10L, r, 0.0, 0.0) }

        val scaled = toChartPoints(samples(100.0, 110.0, 105.0))
        assertEquals(listOf(1f, 0f, 0.5f), scaled.map { it.y })
        assertEquals(listOf(0f, 0.5f, 1f), scaled.map { it.x })

        val flat = toChartPoints(samples(100.0, 100.01, 100.0))
        assertTrue(flat.all { it.y in 0.48f..0.52f })
        assertTrue(toChartPoints(samples(1.0)).isEmpty())
    }
}
