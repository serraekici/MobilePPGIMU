package com.mobileppgimu.signal

import com.mobileppgimu.SyntheticSignal
import com.mobileppgimu.domain.model.ProcessingConfig
import com.mobileppgimu.signal.analysis.RhythmEstimator
import com.mobileppgimu.signal.analysis.beatIntervals
import com.mobileppgimu.signal.filtering.BandPassFilter
import com.mobileppgimu.signal.peakdetection.PeakDetector
import com.mobileppgimu.signal.peakdetection.pulsePolarity
import com.mobileppgimu.signal.preprocessing.resample
import com.mobileppgimu.signal.preprocessing.splitAtGaps
import com.mobileppgimu.signal.preprocessing.uniformGrid
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bütün sinyaller SENTETİKTİR. */
class SignalProcessingTest {
    private val rate = 30.0
    private val filter = BandPassFilter(rate, 0.7, 4.0)

    private fun sine(hz: Double) = DoubleArray(1800) { sin(2 * PI * hz * it / rate) }

    private fun assertNear(expected: Double, actual: Double, tolerance: Double) =
        assertTrue(abs(expected - actual) <= tolerance, "beklenen=$expected, bulunan=$actual")

    /** Kenar etkisi olmayan orta bölümdeki en büyük değer. */
    private fun amplitude(signal: DoubleArray) = signal.copyOfRange(300, 1500).maxOf { abs(it) }

    @Test
    fun longGapsSplitSignalInsteadOfBeingFilled() {
        val times = listOf(0L, 33, 66, 100, 900, 933, 966)
        assertEquals(listOf(0..3, 4..6), splitAtGaps(times, maxGapNanos = 250))
        assertEquals(emptyList(), splitAtGaps(emptyList(), 250))
    }

    @Test
    fun resamplingInterpolatesLinearly() {
        val times = listOf(0L, 100_000_000L, 400_000_000L)
        val grid = uniformGrid(0, 400_000_000L, rateHz = 10.0)
        val values = resample(times, doubleArrayOf(0.0, 10.0, 40.0), grid)
        listOf(0.0, 10.0, 20.0, 30.0, 40.0).forEachIndexed { i, expected -> assertNear(expected, values[i], 1e-6) }
    }

    @Test
    fun filterPassesPulseBandAndRemovesTheRest() {
        assertTrue(amplitude(filter.apply(sine(1.5))) > 0.9)
        assertTrue(amplitude(filter.apply(sine(0.1))) < 0.02)
        assertTrue(amplitude(filter.apply(sine(10.0))) < 0.05)
        assertTrue(amplitude(filter.apply(DoubleArray(1800) { 200.0 })) < 1e-9)
    }

    @Test
    fun filterDoesNotShiftPeaksInTime() {
        val input = sine(1.5)
        val output = filter.apply(input)
        // 1,5 Hz sinüsün 45. saniyeye en yakın tepesi süzgeçten sonra da aynı örnekte olmalı.
        val range = 900..919
        assertEquals(range.maxBy { input[it] }, range.maxBy { output[it] })
    }

    @Test
    fun rhythmIsFoundAndNoiseIsNotPeriodic() {
        val estimator = RhythmEstimator(0.7, 4.0)
        val rhythm = estimator.estimate(sine(1.37), rate)!!
        assertNear(1.37, rhythm.frequencyHz, 0.02)
        assertTrue(rhythm.periodicity > 0.95)

        val noise = Random(3).let { random -> DoubleArray(1800) { random.nextDouble() - 0.5 } }
        assertTrue(estimator.estimate(filter.apply(noise), rate)!!.periodicity < 0.5)
        assertNull(estimator.estimate(DoubleArray(1800), rate))
    }

    @Test
    fun strongSecondHarmonicDoesNotDoubleTheRate() {
        val signal = DoubleArray(1800) { sin(2 * PI * 1.0 * it / rate) + 1.3 * sin(2 * PI * 2.0 * it / rate) }
        assertNear(1.0, RhythmEstimator(0.7, 4.0).estimate(signal, rate)!!.frequencyHz, 0.02)
    }

    @Test
    fun peaksMatchKnownBeatsAtSeveralHeartRates() {
        for (heartHz in listOf(1.0, 1.2, 1.5, 2.0)) {
            val source = SyntheticSignal(heartHz = heartHz)
            val samples = source.recording().samples
            val intensity = filter.apply(DoubleArray(samples.size) { samples[it].red })
            assertEquals(-1.0, pulsePolarity(intensity), "Işık nabızla ters yönde değişir")

            val pulse = DoubleArray(intensity.size) { -intensity[it] }
            val peaks = PeakDetector().detect(pulse, rate) { rate / heartHz }
            val expected = source.beats.count { it + 0.15 in 0.0..60.0 }
            assertTrue(abs(peaks.size - expected) <= 1, "$heartHz Hz: beklenen=$expected, bulunan=${peaks.size}")
            val meanPeriod = (peaks.last() - peaks.first()) / (peaks.size - 1) / rate
            assertNear(1 / heartHz, meanPeriod, 0.005)
        }
    }

    @Test
    fun missedAndExtraBeatsAreRejected() {
        // 800 ms'lik düzenli atımlar; 8. atım kaçırılmış, 15. atımdan sonra sahte bir atım var.
        val beats = (0L..25L).filter { it != 8L }.map { it * 800 }.toMutableList().apply { add(15 * 800 + 300L) }.sorted()
        val intervals = beatIntervals(beats.map { it * 1_000_000 }, ProcessingConfig())
        val rejected = intervals.filterNot { it.isValid }.map { it.millis }
        assertEquals(listOf(1600.0, 300.0, 500.0), rejected)
        assertTrue(intervals.filter { it.isValid }.all { it.millis == 800.0 })
    }
}