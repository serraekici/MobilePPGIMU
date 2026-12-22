package com.mobileppgimu.data.repository

import com.mobileppgimu.syntheticResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class InMemoryMeasurementRepositoryTest {
    private val repository = InMemoryMeasurementRepository()

    private suspend fun ids() = repository.observeAll().first().map { it.id }

    @Test
    fun listsNewestFirstRegardlessOfSaveOrder() = runTest {
        repository.save(syntheticResult("new", timestampMillis = 200))
        repository.save(syntheticResult("old", timestampMillis = 100))
        assertEquals(listOf("new", "old"), ids())
    }

    @Test
    fun savingSameIdUpdatesInsteadOfDuplicating() = runTest {
        repository.save(syntheticResult("a"))
        repository.save(syntheticResult("a").copy(bpm = 72.0))
        assertEquals(listOf(72.0), repository.observeAll().first().map { it.bpm })
    }

    @Test
    fun deleteRemovesOnlyTheGivenRecord() = runTest {
        repository.save(syntheticResult("a", timestampMillis = 1))
        repository.save(syntheticResult("b", timestampMillis = 2))
        repository.delete("a")
        assertEquals(listOf("b"), ids())
        repository.deleteAll()
        assertEquals(emptyList(), ids())
    }
}
