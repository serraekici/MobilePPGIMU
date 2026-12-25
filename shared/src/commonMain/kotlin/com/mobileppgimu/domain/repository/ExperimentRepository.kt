package com.mobileppgimu.domain.repository

import com.mobileppgimu.domain.model.Experiment
import kotlinx.coroutines.flow.Flow

/** Yöntem karşılaştırma deneylerine erişim sözleşmesi. */
interface ExperimentRepository {
    /** En yeni deney en başta. */
    fun observeAll(): Flow<List<Experiment>>

    suspend fun save(experiment: Experiment)

    suspend fun delete(id: String)
}