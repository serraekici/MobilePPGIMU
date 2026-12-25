package com.mobileppgimu.domain.model

import com.mobileppgimu.syntheticResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BaselineTest {
    private fun baseline(id: String, bpm: Double, rmssd: Double? = 40.0) =
        syntheticResult(id).copy(kind = MeasurementKind.BASELINE, bpm = bpm, rmssdMs = rmssd)

    @Test
    fun onlyValidBaselineMeasurementsCount() {
        val measurements = listOf(
            baseline("1", 60.0),
            baseline("2", 64.0, rmssd = null),
            baseline("3", 0.0).copy(bpm = null, invalidReason = InvalidReason.LOW_SIGNAL_QUALITY),
            syntheticResult("4"),
        )
        val incomplete = baselineProfileOf(measurements, requiredCount = 3)
        assertEquals(2, incomplete.validMeasurementCount)
        assertNull(incomplete.bpm)

        val complete = baselineProfileOf(measurements + baseline("5", 90.0), requiredCount = 3)
        assertEquals(64.0, complete.bpm)
        assertNull(complete.rmssdMs, "RMSSD yalnızca iki ölçümde var")
    }

    @Test
    fun comparisonDescribesDifferenceOnlyWhenBothValuesExist() {
        val profile = BaselineProfile(3, bpm = 60.0, rmssdMs = 40.0, sdnnMs = null)
        val comparison = syntheticResult("1").copy(bpm = 72.0, rmssdMs = 44.0, sdnnMs = 50.0).compareWith(profile)
        assertEquals(BaselineDifference(12.0, BaselineTrend.ABOVE), comparison.bpm)
        assertEquals(BaselineTrend.SIMILAR, comparison.rmssd?.trend)
        assertNull(comparison.sdnn)
        assertEquals(
            BaselineTrend.BELOW,
            syntheticResult("2").copy(rmssdMs = 20.0).compareWith(profile).rmssd?.trend,
        )
    }
}