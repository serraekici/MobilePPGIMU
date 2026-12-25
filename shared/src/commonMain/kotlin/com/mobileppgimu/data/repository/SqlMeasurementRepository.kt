package com.mobileppgimu.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.mobileppgimu.data.database.Measurement
import com.mobileppgimu.data.database.PpgDatabase
import com.mobileppgimu.domain.model.InvalidReason
import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.repository.MeasurementRepository
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Ölçümleri cihazdaki SQLite veritabanında saklar. */
class SqlMeasurementRepository(
    database: PpgDatabase,
    private val dispatcher: CoroutineDispatcher,
) : MeasurementRepository {
    private val queries = database.measurementQueries

    override fun observeAll(): Flow<List<MeasurementResult>> =
        queries.selectAll().asFlow().mapToList(dispatcher).map { rows -> rows.map { it.toDomain() } }

    override suspend fun save(result: MeasurementResult) {
        withContext(dispatcher) { queries.save(result.toRow()) }
    }

    override suspend fun delete(id: String) {
        withContext(dispatcher) { queries.delete(id) }
    }

    override suspend fun deleteAll() {
        withContext(dispatcher) { queries.deleteAll() }
    }

    override suspend fun clearBaseline() {
        withContext(dispatcher) { queries.clearBaseline() }
    }
}

private fun MeasurementResult.toRow() = Measurement(
    id = id,
    timestampMillis = timestampMillis,
    durationSeconds = durationSeconds.toLong(),
    bpm = bpm,
    meanPpiMs = meanPpiMs,
    rmssdMs = rmssdMs,
    sdnnMs = sdnnMs,
    signalQualityScore = signalQualityScore,
    validBeatCount = validBeatCount.toLong(),
    rejectedBeatCount = rejectedBeatCount.toLong(),
    motionLevel = motionLevel?.name,
    invalidReason = invalidReason?.name,
    algorithmVersion = algorithmVersion,
    kind = kind.name,
    coverage = coverage,
    samplingRateHz = samplingRateHz,
    // Grafik için binde bir hassasiyet yeterlidir.
    waveform = waveform.joinToString(",") { (it * WAVEFORM_SCALE).roundToInt().toString() },
)

private fun Measurement.toDomain() = MeasurementResult(
    id = id,
    timestampMillis = timestampMillis,
    durationSeconds = durationSeconds.toInt(),
    bpm = bpm,
    meanPpiMs = meanPpiMs,
    rmssdMs = rmssdMs,
    sdnnMs = sdnnMs,
    signalQualityScore = signalQualityScore,
    validBeatCount = validBeatCount.toInt(),
    rejectedBeatCount = rejectedBeatCount.toInt(),
    motionLevel = motionLevel?.let(MotionLevel::valueOf),
    invalidReason = invalidReason?.let(InvalidReason::valueOf),
    algorithmVersion = algorithmVersion,
    kind = MeasurementKind.valueOf(kind),
    coverage = coverage,
    samplingRateHz = samplingRateHz,
    waveform = if (waveform.isEmpty()) emptyList() else waveform.split(",").map { it.toInt() / WAVEFORM_SCALE },
)

private const val WAVEFORM_SCALE = 1000.0