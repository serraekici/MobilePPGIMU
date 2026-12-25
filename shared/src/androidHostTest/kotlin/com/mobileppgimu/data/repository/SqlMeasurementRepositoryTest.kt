package com.mobileppgimu.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mobileppgimu.data.database.PpgDatabase
import com.mobileppgimu.domain.model.InvalidReason
import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.syntheticResult
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Gerçek SQLite üzerinde çalışır; kayıtlar SENTETİKTİR. */
class SqlMeasurementRepositoryTest {
    private fun repository(driver: JdbcSqliteDriver) = SqlMeasurementRepository(PpgDatabase(driver), Dispatchers.IO)

    private fun inMemory() =
        repository(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { PpgDatabase.Schema.create(it) })

    @Test
    fun everyFieldSurvivesRoundTripIncludingMissingValues() = runBlocking {
        val repository = inMemory()
        val full = syntheticResult("a", 2).copy(
            rmssdMs = 41.5, sdnnMs = 52.25, kind = MeasurementKind.BASELINE, coverage = 0.8,
            samplingRateHz = 29.97, waveform = listOf(-1.0, 0.25, 1.0),
        )
        val invalid = syntheticResult("b", 1).copy(
            bpm = null, meanPpiMs = null, signalQualityScore = null, motionLevel = null,
            invalidReason = InvalidReason.EXCESSIVE_MOTION,
        )
        repository.save(invalid)
        repository.save(full)
        assertEquals(listOf(full, invalid), repository.observeAll().first())
    }

    @Test
    fun savingSameIdReplacesAndDeletingRemoves() = runBlocking {
        val repository = inMemory()
        repository.save(syntheticResult("a", 1))
        repository.save(syntheticResult("a", 1).copy(bpm = 70.0))
        repository.save(syntheticResult("b", 2))
        assertEquals(listOf("b", "a"), repository.observeAll().first().map { it.id })
        assertEquals(70.0, repository.observeAll().first().last().bpm)

        repository.delete("b")
        assertEquals(listOf("a"), repository.observeAll().first().map { it.id })
        repository.deleteAll()
        assertEquals(emptyList(), repository.observeAll().first())
    }

    @Test
    fun resettingBaselineKeepsMeasurements() = runBlocking {
        val repository = inMemory()
        repository.save(syntheticResult("a").copy(kind = MeasurementKind.BASELINE))
        repository.clearBaseline()
        assertEquals(listOf(MeasurementKind.NORMAL), repository.observeAll().first().map { it.kind })
    }

    @Test
    fun recordsAreStillThereAfterReopeningTheFile() = runBlocking {
        val file = File.createTempFile("ppg", ".db")
        try {
            val url = "jdbc:sqlite:${file.absolutePath}"
            JdbcSqliteDriver(url).use { driver ->
                PpgDatabase.Schema.create(driver)
                repository(driver).save(syntheticResult("a"))
            }
            JdbcSqliteDriver(url).use { driver ->
                assertEquals(listOf(syntheticResult("a")), repository(driver).observeAll().first())
            }
        } finally {
            file.delete()
        }
    }
}