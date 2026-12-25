package com.mobileppgimu.signal

import com.mobileppgimu.SyntheticSignal
import com.mobileppgimu.domain.model.AnalysisMethod
import com.mobileppgimu.domain.model.AnalysisResult
import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.FusionReference
import com.mobileppgimu.domain.model.InvalidReason
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.signal.analysis.MeasurementAnalyzer
import com.mobileppgimu.signal.analysis.averageScore
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bütün kayıtlar SENTETİKTİR; sonuçlar insan ölçümü doğrulaması değildir. */
class MeasurementAnalyzerTest {
    private val analyzer = MeasurementAnalyzer(MeasurementConfig())

    private fun AnalysisResult.summary() = "bpm=$bpm sqi=$signalQualityScore neden=$invalidReason kapsama=$coverage " +
        "pencereler=${windows.map { "${it.motionLevel}/${it.reference}/${it.quality.score.toInt()}/${it.spectralBpm?.toInt()}" }}"

    private fun assertBpm(expected: Double, result: AnalysisResult, tolerance: Double = 1.0) {
        val bpm = assertNotNull(result.bpm, result.summary())
        assertTrue(abs(bpm - expected) <= tolerance, "beklenen=$expected ${result.summary()}")
    }

    @Test
    fun knownHeartRatesAreFound() {
        for (heartHz in listOf(1.0, 1.2, 1.5, 2.0)) {
            val result = analyzer.analyze(SyntheticSignal(heartHz, jitter = 0.004, noise = 0.2).recording())
            assertBpm(heartHz * 60, result)
            assertTrue(result.signalQualityScore!! >= 80, result.summary())
            assertEquals(MotionLevel.LOW, result.motionLevel)
            assertTrue(result.windows.all { it.reference == FusionReference.NONE })
        }
    }

    @Test
    fun averageOfPerfectWindowsStaysWithinScale() {
        // Pencere süreleri tam eşit olmadığında yuvarlama hatası ortalamayı 100'ün üstüne çıkarabiliyordu.
        val window = analyzer.analyze(SyntheticSignal(1.2).recording()).windows.first()
        for (count in 1..60) {
            val windows = List(count) { window.copy(endNanos = window.startNanos + 9_966_666_667L + it * 33_333_333L) }
            assertTrue(windows.averageScore { 100.0 } in 0.0..100.0)
        }
    }

    @Test
    fun variableRhythmAndLowFrameRateStillGiveMeanRate() {
        assertBpm(72.0, analyzer.analyze(SyntheticSignal(1.2, variability = 0.08).recording()), tolerance = 1.5)
        val slowCamera = analyzer.analyze(SyntheticSignal(1.2, fps = 15.0).recording())
        assertBpm(72.0, slowCamera)
        assertEquals(15.0, slowCamera.samplingRateHz!!, 0.1)
    }

    @Test
    fun pureNoiseGivesNoResult() {
        for (seed in 1..100) {
            val result = analyzer.analyze(SyntheticSignal(pulseAmplitude = 0.0, noise = 1.0, seed = seed).recording())
            assertEquals(InvalidReason.LOW_SIGNAL_QUALITY, result.invalidReason, result.summary())
            assertNull(result.bpm)
            assertNull(result.meanPpiMs)
        }
    }

    @Test
    fun fusionRecoversPulseHiddenByModerateMotion() {
        val source = SyntheticSignal(
            heartHz = 1.2,
            motionHz = 1.75,
            acceleration = { if (it > 20) 0.8 else 0.0 },
            accelerationArtifact = 4.0,
        )
        val recording = source.recording()
        val result = analyzer.analyze(recording)
        assertBpm(72.0, result)
        assertTrue(result.windows.any { it.reference != FusionReference.NONE }, result.summary())
        assertTrue(result.windows.all { it.quality.score >= it.qualityBeforeFusion.score }, result.summary())

        val baseline = analyzer.analyze(recording, AnalysisMethod.PPG_ONLY)
        assertTrue(abs(baseline.bpm!! - 72) > abs(result.bpm!! - 72), "A=${baseline.summary()} E=${result.summary()}")
    }

    @Test
    fun gyroscopeIsChosenForRotationArtifacts() {
        val recording = SyntheticSignal(rotation = { 0.7 }, rotationArtifact = 5.0).recording()
        val result = analyzer.analyze(recording)
        assertBpm(72.0, result)
        assertTrue(
            result.windows.all { it.reference in setOf(FusionReference.GYROSCOPE, FusionReference.BOTH) },
            result.summary(),
        )
    }

    @Test
    fun motionAtPulseFrequencyIsNotTrusted() {
        // Yalnızca hareket var, nabız yok: düzenli görünen sinyal nabız sanılmamalı.
        val recording = SyntheticSignal(
            pulseAmplitude = 0.0,
            motionHz = 1.3,
            acceleration = { 0.8 },
            accelerationArtifact = 4.0,
        ).recording()
        val result = analyzer.analyze(recording)
        assertNull(result.bpm, result.summary())
        assertEquals(InvalidReason.EXCESSIVE_MOTION, result.invalidReason, result.summary())
    }

    @Test
    fun highMotionWindowsAreRejected() {
        fun shaking(from: Double) = SyntheticSignal(
            acceleration = { if (it > from) 4.0 else 0.0 },
            accelerationArtifact = 3.0,
        ).recording()

        val partly = analyzer.analyze(shaking(from = 40.0))
        assertBpm(72.0, partly)
        assertEquals(4.0 / 6, partly.coverage, 0.02)

        val mostly = analyzer.analyze(shaking(from = 10.0))
        assertEquals(InvalidReason.EXCESSIVE_MOTION, mostly.invalidReason)
        assertNull(mostly.bpm)
    }

    @Test
    fun beatsAreNotPairedAcrossGaps() {
        val result = analyzer.analyze(SyntheticSignal(isLost = { it in 25.0..28.0 }).recording())
        assertBpm(72.0, result)
        assertTrue(result.intervals.all { it.millis < 1500 }, "Boşluk atım aralığı sayılmamalı")

        val broken = analyzer.analyze(SyntheticSignal(isLost = { it % 4 < 1 }).recording())
        assertEquals(InvalidReason.DATA_GAPS, broken.invalidReason)
    }

    @Test
    fun lostFingerAndSlowCameraAreExplained() {
        val source = SyntheticSignal()
        val lifted = analyzer.analyze(source.recording { if (it < 45) FingerContact.NONE else FingerContact.GOOD })
        assertEquals(InvalidReason.DATA_GAPS, lifted.invalidReason)
        val slow = analyzer.analyze(SyntheticSignal(fps = 7.0).recording())
        assertEquals(InvalidReason.LOW_SAMPLING_RATE, slow.invalidReason)
    }

    @Test
    fun missingSensorsOrUnalignedClocksDisableFusionOnly() {
        val recording = SyntheticSignal(acceleration = { 0.8 }, accelerationArtifact = 0.2).recording()
        val withoutSensors = analyzer.analyze(recording.copy(motion = emptyList()))
        assertBpm(72.0, withoutSensors)
        assertNull(withoutSensors.motionLevel)
        assertTrue(withoutSensors.windows.all { it.quality.motion == null })

        val unaligned = analyzer.analyze(recording.copy(clocksAligned = false))
        assertTrue(unaligned.windows.all { it.reference == FusionReference.NONE })
    }

    @Test
    fun everyMethodRunsOnSameRecording() {
        val recording = SyntheticSignal(
            acceleration = { 0.5 }, rotation = { 0.4 }, accelerationArtifact = 1.0, rotationArtifact = 1.0,
        ).recording()
        for (method in AnalysisMethod.entries) {
            val result = analyzer.analyze(recording, method)
            assertEquals(method, result.method)
            assertEquals(6, result.windows.size)
            // A, B ve C bu bozulmada yanılabilir; karşılaştırmanın amacı zaten budur.
            if (method == AnalysisMethod.ADAPTIVE_FUSION || method == AnalysisMethod.PROPOSED) assertBpm(72.0, result)
        }
    }
}