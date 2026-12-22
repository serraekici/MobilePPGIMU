package com.mobileppgimu.domain.model

import com.mobileppgimu.syntheticResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DomainModelTest {
    @Test
    fun magnitudeFollowsEuclideanNorm() {
        assertEquals(7.0, Vector3(2.0, -3.0, 6.0).magnitude, absoluteTolerance = 1e-9)
        assertEquals(0.0, Vector3(0.0, 0.0, 0.0).magnitude)
    }

    @Test
    fun qualityThresholdsIncludeTheirLowerBound() {
        val config = MeasurementConfig()
        assertEquals(QualityLevel.LOW, config.qualityLevelOf(0.0))
        assertEquals(QualityLevel.LOW, config.qualityLevelOf(59.9))
        assertEquals(QualityLevel.MEDIUM, config.qualityLevelOf(60.0))
        assertEquals(QualityLevel.MEDIUM, config.qualityLevelOf(79.9))
        assertEquals(QualityLevel.HIGH, config.qualityLevelOf(80.0))
        assertEquals(QualityLevel.HIGH, config.qualityLevelOf(100.0))
    }

    @Test
    fun scoresOutsideRangeAreRejected() {
        val config = MeasurementConfig()
        assertFailsWith<IllegalArgumentException> { config.qualityLevelOf(-0.1) }
        assertFailsWith<IllegalArgumentException> { config.qualityLevelOf(100.1) }
        assertFailsWith<IllegalArgumentException> { config.qualityLevelOf(Double.NaN) }
    }

    @Test
    fun inconsistentConfigIsRejected() {
        assertFailsWith<IllegalArgumentException> { MeasurementConfig(durationSeconds = 0) }
        assertFailsWith<IllegalArgumentException> { MeasurementConfig(analysisWindowSeconds = 61) }
        assertFailsWith<IllegalArgumentException> { MeasurementConfig(bandPassLowHz = 4.0) }
        assertFailsWith<IllegalArgumentException> { MeasurementConfig(targetCameraFps = 8) }
        assertFailsWith<IllegalArgumentException> { MeasurementConfig(mediumQualityThreshold = 80.0) }
    }

    @Test
    fun resultIsValidOnlyWithoutInvalidReason() {
        assertTrue(syntheticResult("a").isValid)
        assertFalse(syntheticResult("b").copy(invalidReason = InvalidReason.EXCESSIVE_MOTION).isValid)
    }

    @Test
    fun onlyRunningStatesAreActive() {
        val active = listOf(
            MeasurementState.Preparing,
            MeasurementState.WaitingForFinger,
            MeasurementState.Stabilizing,
            MeasurementState.Measuring(elapsedSeconds = 1, totalSeconds = 60),
            MeasurementState.Analyzing,
        )
        val inactive = listOf(
            MeasurementState.Idle,
            MeasurementState.PermissionRequired,
            MeasurementState.Completed(syntheticResult("a")),
            MeasurementState.PoorQuality(InvalidReason.LOW_SIGNAL_QUALITY),
            MeasurementState.Cancelled,
            MeasurementState.Error(MeasurementError.NO_FINGER),
        )
        assertTrue(active.all { it.isActive })
        assertTrue(inactive.none { it.isActive })
    }
}
