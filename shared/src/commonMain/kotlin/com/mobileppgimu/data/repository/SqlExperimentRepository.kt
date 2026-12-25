package com.mobileppgimu.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.mobileppgimu.data.database.PpgDatabase
import com.mobileppgimu.domain.model.AnalysisMethod
import com.mobileppgimu.domain.model.Experiment
import com.mobileppgimu.domain.model.ExperimentScenario
import com.mobileppgimu.domain.model.InvalidReason
import com.mobileppgimu.domain.model.MethodResult
import com.mobileppgimu.domain.repository.ExperimentRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import com.mobileppgimu.data.database.Experiment as ExperimentRow
import com.mobileppgimu.data.database.MethodResult as MethodResultRow

/** Deneyleri iki tabloda saklar: deneyin kendisi ve her yöntem için bir satır. */
class SqlExperimentRepository(
    private val database: PpgDatabase,
    private val dispatcher: CoroutineDispatcher,
) : ExperimentRepository {
    private val queries = database.experimentQueries

    override fun observeAll(): Flow<List<Experiment>> = combine(
        queries.selectExperiments().asFlow().mapToList(dispatcher),
        queries.selectMethodResults().asFlow().mapToList(dispatcher),
    ) { experiments, results ->
        val byExperiment = results.groupBy { it.experimentId }
        experiments.map { row -> row.toDomain(byExperiment[row.id].orEmpty()) }
    }

    override suspend fun save(experiment: Experiment) = withContext(dispatcher) {
        // Ya bütün satırlar yazılır ya hiçbiri; yarım kalmış deney oluşmaz.
        database.transaction {
            queries.saveExperiment(
                ExperimentRow(
                    id = experiment.id,
                    timestampMillis = experiment.timestampMillis,
                    scenario = experiment.scenario.name,
                    deviceName = experiment.deviceName,
                    algorithmVersion = experiment.algorithmVersion,
                    referenceBpm = experiment.referenceBpm,
                    referenceDevice = experiment.referenceDevice,
                    samplingRateHz = experiment.samplingRateHz,
                    frameLoss = experiment.frameLoss,
                ),
            )
            experiment.results.forEach { result ->
                queries.saveMethodResult(
                    MethodResultRow(
                        experimentId = experiment.id,
                        method = result.method.name,
                        bpm = result.bpm,
                        signalQualityScore = result.signalQualityScore,
                        qualityBeforeFusion = result.qualityBeforeFusion,
                        validBeatCount = result.validBeatCount.toLong(),
                        rejectedBeatCount = result.rejectedBeatCount.toLong(),
                        coverage = result.coverage,
                        invalidReason = result.invalidReason?.name,
                        analysisMillis = result.analysisMillis,
                    ),
                )
            }
        }
    }

    override suspend fun delete(id: String) = withContext(dispatcher) {
        database.transaction {
            queries.deleteMethodResults(id)
            queries.deleteExperiment(id)
        }
    }
}

private fun ExperimentRow.toDomain(rows: List<MethodResultRow>) = Experiment(
    id = id,
    timestampMillis = timestampMillis,
    scenario = ExperimentScenario.valueOf(scenario),
    deviceName = deviceName,
    algorithmVersion = algorithmVersion,
    referenceBpm = referenceBpm,
    referenceDevice = referenceDevice,
    samplingRateHz = samplingRateHz,
    frameLoss = frameLoss,
    results = rows.map { row ->
        MethodResult(
            method = AnalysisMethod.valueOf(row.method),
            bpm = row.bpm,
            signalQualityScore = row.signalQualityScore,
            qualityBeforeFusion = row.qualityBeforeFusion,
            validBeatCount = row.validBeatCount.toInt(),
            rejectedBeatCount = row.rejectedBeatCount.toInt(),
            coverage = row.coverage,
            invalidReason = row.invalidReason?.let(InvalidReason::valueOf),
            analysisMillis = row.analysisMillis,
        )
    }.sortedBy { it.method },
)