package com.mobileppgimu.data.repository

import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.repository.MeasurementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** GEÇİCİ: kayıtlar bellekte tutulur ve uygulama kapanınca silinir. Faz 7'de veritabanı gelecek. */
class InMemoryMeasurementRepository : MeasurementRepository {
    private val results = MutableStateFlow<List<MeasurementResult>>(emptyList())

    override fun observeAll(): Flow<List<MeasurementResult>> = results.asStateFlow()

    override suspend fun save(result: MeasurementResult) {
        results.update { current ->
            (current.filterNot { it.id == result.id } + result)
                .sortedByDescending { it.timestampMillis }
        }
    }

    override suspend fun delete(id: String) {
        results.update { current -> current.filterNot { it.id == id } }
    }

    override suspend fun deleteAll() {
        results.value = emptyList()
    }
}
