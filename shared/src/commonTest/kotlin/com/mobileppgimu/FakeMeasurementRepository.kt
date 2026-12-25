package com.mobileppgimu

import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.repository.MeasurementRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Ekran testleri için veritabanı yerine geçen bellek içi kayıtlar. */
class FakeMeasurementRepository : MeasurementRepository {
    val results = MutableStateFlow<List<MeasurementResult>>(emptyList())

    override fun observeAll() = results

    override suspend fun save(result: MeasurementResult) = results.update { current ->
        (current.filterNot { it.id == result.id } + result).sortedByDescending { it.timestampMillis }
    }

    override suspend fun delete(id: String) = results.update { current -> current.filterNot { it.id == id } }

    override suspend fun deleteAll() {
        results.value = emptyList()
    }

    override suspend fun clearBaseline() = results.update { current ->
        current.map { it.copy(kind = MeasurementKind.NORMAL) }
    }
}