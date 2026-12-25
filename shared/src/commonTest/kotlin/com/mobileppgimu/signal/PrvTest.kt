package com.mobileppgimu.signal

import com.mobileppgimu.SyntheticSignal
import com.mobileppgimu.domain.model.BeatInterval
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.domain.model.PrvResult
import com.mobileppgimu.signal.analysis.MeasurementAnalyzer
import com.mobileppgimu.signal.analysis.prv
import com.mobileppgimu.signal.analysis.prvOf
import com.mobileppgimu.signal.analysis.toMeasurementResult
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bütün sinyaller SENTETİKTİR. */
class PrvTest {
    private val config = MeasurementConfig()
    private val analyzer = MeasurementAnalyzer(config)

    private fun intervals(millis: List<Int>, invalid: Set<Int> = emptySet()): List<BeatInterval> {
        var time = 0L
        return millis.mapIndexed { i, ms ->
            val start = time
            time += ms * 1_000_000L
            BeatInterval(start, time, isValid = i !in invalid)
        }
    }

    @Test
    fun matchesHandCalculation() {
        // Farklar: +20, −40, +20 → RMSSD = sqrt((400+1600+400)/3) = 28,28. Ortalama 800, SDNN = sqrt(800/3) = 16,33.
        val result = prvOf(intervals(listOf(800, 820, 780, 800)), minIntervals = 4)
        assertEquals(sqrt(800.0), result.rmssdMs!!, 1e-9)
        assertEquals(sqrt(800.0 / 3), result.sdnnMs!!, 1e-9)
    }

    @Test
    fun differenceIsNotTakenAcrossRejectedBeat() {
        // 1600 ms'lik hatalı aralığın iki yanındaki 800 ve 900 komşu değildir; aralarındaki 100 ms sayılmaz.
        val data = intervals(listOf(800, 800, 1600, 900, 900), invalid = setOf(2))
        assertEquals(0.0, prvOf(data, minIntervals = 4).rmssdMs!!, 1e-9)
    }

    @Test
    fun tooFewIntervalsGiveNoValue() {
        assertEquals(PrvResult.Unavailable, prvOf(intervals(List(29) { 800 }), minIntervals = 30))
        assertEquals(PrvResult.Unavailable, prvOf(emptyList(), minIntervals = 0))
    }

    @Test
    fun cleanSignalReproducesKnownVariability() {
        val source = SyntheticSignal(1.2, variability = 0.06)
        val beats = source.beats.filter { it + 0.15 in 0.0..60.0 }
        val truth = prvOf(intervals(beats.zipWithNext { a, b -> ((b - a) * 1000).toInt() }), 30)
        val measured = analyzer.analyze(source.recording()).prv(config.processing)
        assertTrue(abs(truth.rmssdMs!! - assertNotNull(measured.rmssdMs)) < 5, "gerçek=$truth ölçülen=$measured")
        assertTrue(abs(truth.sdnnMs!! - assertNotNull(measured.sdnnMs)) < 5, "gerçek=$truth ölçülen=$measured")
    }

    @Test
    fun slowCameraGivesBpmButNoPrv() {
        val analysis = analyzer.analyze(SyntheticSignal(1.2, fps = 15.0).recording())
        assertNotNull(analysis.bpm)
        assertEquals(PrvResult.Unavailable, analysis.prv(config.processing))
    }

    @Test
    fun invalidAnalysisBecomesResultWithoutValues() {
        val analysis = analyzer.analyze(SyntheticSignal(pulseAmplitude = 0.0, noise = 1.0).recording())
        val result = analysis.toMeasurementResult("s", 0, 60, MeasurementKind.NORMAL, config.processing)
        assertNotNull(result.invalidReason)
        assertNull(result.bpm)
        assertNull(result.rmssdMs)
        assertNull(result.sdnnMs)
    }
}