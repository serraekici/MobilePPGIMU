package com.mobileppgimu.signal

import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.syntheticFinger
import com.mobileppgimu.syntheticTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Kareler SENTETİKTİR; saniyede 10 kare varsayılır. */
class MeasurementSessionTest {
    private val config = MeasurementConfig()
    private val session = MeasurementSession(config)
    private var tenths = 0

    private fun finger(seconds: Double) = feed(seconds) { syntheticFinger(it) }
    private fun table(seconds: Double) = feed(seconds) { syntheticTable(it) }

    private fun feed(seconds: Double, frame: (Long) -> com.mobileppgimu.domain.model.PpgFrame) {
        repeat((seconds * 10).toInt()) { session.onFrame(frame(tenths++ * 100_000_000L)) }
    }

    @Test
    fun recordsSixtySecondsAfterStabilization() {
        table(2.0)
        assertEquals(MeasurementState.WaitingForFinger, session.state)
        finger(3.0)
        assertEquals(MeasurementState.Stabilizing, session.state)
        assertTrue(session.samples.isEmpty())
        finger(60.0)
        assertEquals(MeasurementState.Measuring(59, 60), session.state)
        finger(1.0)

        val recording = assertIs<MeasurementState.Recorded>(session.state).recording
        assertEquals(60.0, recording.stats.durationSeconds, absoluteTolerance = 1e-9)
        assertEquals(601, recording.samples.size)
        assertEquals(10.0, recording.stats.samplesPerSecond!!, absoluteTolerance = 1e-9)
        assertEquals(1.0, recording.contactFraction)
    }

    @Test
    fun stopsWhenFingerNeverArrives() {
        table(29.0)
        assertEquals(MeasurementState.WaitingForFinger, session.state)
        table(2.0)
        assertEquals(MeasurementState.Error(MeasurementError.NO_FINGER), session.state)
    }

    @Test
    fun shortContactLossIsToleratedButCounted() {
        finger(10.0)
        table(0.5)
        assertIs<MeasurementState.Measuring>(session.state)
        assertEquals(FingerContact.NONE, session.contact)
        finger(60.0)
        val recording = assertIs<MeasurementState.Recorded>(session.state).recording
        assertTrue(recording.contactFraction < 1.0)
    }

    @Test
    fun longContactLossDiscardsRecordingAndStartsOver() {
        finger(10.0)
        table(1.5)
        assertEquals(MeasurementState.WaitingForFinger, session.state)
        assertTrue(session.samples.isEmpty())
        assertFalse(session.shouldLockExposure)
        finger(5.0)
        val state = assertIs<MeasurementState.Measuring>(session.state)
        assertTrue(state.elapsedSeconds < 3)
    }

    @Test
    fun exposureLocksInSecondHalfOfStabilization() {
        finger(1.0)
        assertFalse(session.shouldLockExposure)
        finger(1.0)
        assertTrue(session.shouldLockExposure)
        finger(5.0)
        assertTrue(session.shouldLockExposure)
    }

    @Test
    fun repeatedAndBackwardTimestampsAreIgnored() {
        finger(5.0)
        val before = session.samples.size
        val last = (tenths - 1) * 100_000_000L
        session.onFrame(syntheticFinger(last))
        session.onFrame(syntheticFinger(last - 1))
        assertEquals(before, session.samples.size)
    }
}
