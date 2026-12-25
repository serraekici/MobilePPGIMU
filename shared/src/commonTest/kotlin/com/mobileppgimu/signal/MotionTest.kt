package com.mobileppgimu.signal

import com.mobileppgimu.domain.model.AccelerometerSample
import com.mobileppgimu.domain.model.GyroscopeSample
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.MotionThresholds
import com.mobileppgimu.domain.model.Vector3
import com.mobileppgimu.signal.motion.MotionAnalyzer
import com.mobileppgimu.signal.motion.removeGravity
import com.mobileppgimu.signal.synchronization.CameraClockAligner
import com.mobileppgimu.syntheticFinger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Hareket verileri SENTETİKTİR: 50 Hz, yer çekimi z ekseninde. */
class MotionTest {
    private val analyzer = MotionAnalyzer(MotionThresholds())

    private fun acceleration(amplitude: Double, seconds: Int = 10) = List(seconds * 50) { i ->
        AccelerometerSample(i * 20_000_000L, Vector3(amplitude * sin(2 * PI * 2 * i / 50.0), 0.0, 9.81))
    }

    private fun rotation(speed: Double) = List(500) { i -> GyroscopeSample(i * 20_000_000L, Vector3(0.0, speed, 0.0)) }

    @Test
    fun gravityIsNotMotion() {
        assertTrue(removeGravity(acceleration(0.0)).all { it.acceleration.magnitude < 1e-9 })
        val result = analyzer.analyze(acceleration(0.0))!!
        assertEquals(MotionLevel.LOW, result.level)
        assertNull(result.rotationRms)
    }

    @Test
    fun levelsFollowEitherSensor() {
        assertEquals(MotionLevel.MODERATE, analyzer.analyze(acceleration(1.0))!!.level)
        assertEquals(MotionLevel.HIGH, analyzer.analyze(acceleration(4.0))!!.level)
        assertEquals(MotionLevel.MODERATE, analyzer.analyze(acceleration(0.0) + rotation(0.4))!!.level)
        assertEquals(MotionLevel.HIGH, analyzer.analyze(rotation(1.5))!!.level)
        assertNull(analyzer.analyze(emptyList()))
    }

    @Test
    fun rmsOfShakingMatchesTheory() {
        // Sinüsün RMS değeri genlik / √2'dir; süzgeç 2 Hz bileşenini yalnızca biraz değiştirir.
        val rms = analyzer.analyze(acceleration(2.0))!!.accelerationRms!!
        assertTrue(abs(rms - 1.414) < 0.1, "rms=$rms")
    }

    @Test
    fun cameraClockIsVerifiedInsteadOfAssumed() {
        val same = CameraClockAligner()
        assertEquals(990L, same.align(990, sensorClockNow = 1_000, monotonicNow = 400))
        assertTrue(same.isAligned)

        // Telefon uyumuş: monotonik saat 5 saat geride.
        val sleep = 5 * 3_600_000_000_000L
        val shifted = CameraClockAligner()
        assertEquals(sleep + 990, shifted.align(990, sensorClockNow = sleep + 1_000, monotonicNow = 1_000))
        assertTrue(shifted.isAligned)

        val unknown = CameraClockAligner()
        unknown.align(77, sensorClockNow = sleep, monotonicNow = 2 * sleep)
        assertFalse(unknown.isAligned)
    }

    @Test
    fun recordingContainsOnlyMotionFromSameInterval() {
        val session = MeasurementSession(MeasurementConfig())
        for (tenth in 0..700) {
            val now = tenth * 100_000_000L
            session.onMotion(AccelerometerSample(now, Vector3(0.0, 0.0, 9.81)))
            session.onFrame(syntheticFinger(now))
        }
        assertEquals(MotionLevel.LOW, session.liveMotion()?.level)
        val recording = assertIs<MeasurementState.Recorded>(session.state).recording
        assertEquals(recording.samples.first().timestampNanos, recording.motion.first().timestampNanos)
        assertEquals(recording.samples.last().timestampNanos, recording.motion.last().timestampNanos)
        assertEquals(recording.samples.size, recording.motion.size)
    }
}
