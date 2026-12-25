package com.mobileppgimu.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mobileppgimu.data.database.PpgDatabase
import com.mobileppgimu.domain.model.AnalysisMethod
import com.mobileppgimu.domain.model.Experiment
import com.mobileppgimu.domain.model.ExperimentScenario
import com.mobileppgimu.domain.model.InvalidReason
import com.mobileppgimu.domain.model.MethodResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class SqlExperimentRepositoryTest {
    @Test
    fun experimentAndItsMethodsAreSavedAndDeletedTogether() = runBlocking {
        val database = PpgDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { PpgDatabase.Schema.create(it) })
        val repository = SqlExperimentRepository(database, Dispatchers.IO)
        val experiment = Experiment(
            id = "a", timestampMillis = 5, scenario = ExperimentScenario.ROTATION, deviceName = "test",
            algorithmVersion = "test", referenceBpm = 71.0, referenceDevice = "göğüs bandı", samplingRateHz = null,
            frameLoss = 0.02,
            results = listOf(
                MethodResult(AnalysisMethod.PPG_ONLY, 70.0, 80.0, 80.0, 60, 1, 1.0, null, 12.5),
                MethodResult(AnalysisMethod.PROPOSED, null, null, null, 0, 9, 0.2, InvalidReason.EXCESSIVE_MOTION, 20.0),
            ),
        )
        repository.save(experiment)
        assertEquals(listOf(experiment), repository.observeAll().first())

        repository.delete("a")
        assertEquals(emptyList(), repository.observeAll().first())
        assertEquals(0, database.experimentQueries.selectMethodResults().executeAsList().size)
    }
}