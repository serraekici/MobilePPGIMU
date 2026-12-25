package com.mobileppgimu.domain.model

import com.mobileppgimu.SyntheticSignal
import com.mobileppgimu.domain.export.experimentsToCsv
import com.mobileppgimu.domain.export.recordingToCsv
import com.mobileppgimu.presentation.experiment.parseReferenceBpm
import com.mobileppgimu.signal.analysis.MeasurementAnalyzer
import com.mobileppgimu.signal.analysis.compareMethods
import com.mobileppgimu.signal.analysis.frameLossOf
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Deney değerleri SENTETİKTİR. */
class ExperimentTest {
    private fun experiment(id: String, reference: Double?, bpm: Double?) = Experiment(
        id = id, timestampMillis = 0, scenario = ExperimentScenario.STEADY, deviceName = "test",
        algorithmVersion = "test", referenceBpm = reference, referenceDevice = "", samplingRateHz = 30.0,
        frameLoss = 0.0,
        results = listOf(
            MethodResult(AnalysisMethod.PROPOSED, bpm, 80.0, 70.0, 60, 0, 1.0, null, 10.0),
        ),
    )

    @Test
    fun errorsUseOnlyComparableRecordingsButCoverageUsesAll() {
        val evaluation = evaluateMethods(
            listOf(
                experiment("1", reference = 60.0, bpm = 63.0),
                experiment("2", reference = 100.0, bpm = 96.0),
                experiment("3", reference = 80.0, bpm = null),
                experiment("4", reference = null, bpm = 70.0),
            ),
        ).single()
        assertEquals(0.75, evaluation.validFraction)
        assertEquals(2, evaluation.compared)
        assertEquals(3.5, evaluation.mae!!, 1e-9)
        assertEquals(sqrt(12.5), evaluation.rmse!!, 1e-9)
        assertEquals(4.5, evaluation.mapePercent!!, 1e-9)
        assertEquals(10.0, evaluation.meanQualityChange!!, 1e-9)
    }

    @Test
    fun withoutReferenceThereIsNoError() {
        assertNull(evaluateMethods(listOf(experiment("1", null, 60.0))).single().mae)
        assertTrue(evaluateMethods(emptyList()).isEmpty())
    }

    @Test
    fun allMethodsRunOnOneRecordingAndExport() {
        val recording = SyntheticSignal(1.2, isLost = { it in 10.0..10.1 }).recording()
        val results = MeasurementAnalyzer(MeasurementConfig()).compareMethods(recording)
        assertEquals(AnalysisMethod.entries, results.map { it.method })
        assertTrue(results.all { it.bpm != null && it.analysisMillis > 0 })
        assertTrue(frameLossOf(recording) in 0.001..0.01)

        val csv = experimentsToCsv(listOf(experiment("1", 60.0, 61.0).copy(results = results)))
        assertEquals(1 + 5 + 1, csv.split("\n").size)
        val raw = recordingToCsv(recording).trim().lines()
        assertEquals(1 + recording.samples.size + recording.motion.size, raw.size)
    }

    @Test
    fun referenceInputIsValidated() {
        assertNull(parseReferenceBpm(" ").getOrThrow())
        assertEquals(72.5, parseReferenceBpm("72,5").getOrThrow())
        assertTrue(parseReferenceBpm("7").isFailure && parseReferenceBpm("abc").isFailure)
    }
}