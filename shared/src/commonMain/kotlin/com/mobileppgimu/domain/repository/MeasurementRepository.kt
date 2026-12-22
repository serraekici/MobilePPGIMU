package com.mobileppgimu.domain.repository

import com.mobileppgimu.domain.model.MeasurementResult
import kotlinx.coroutines.flow.Flow

/**
 * Ölçüm kayıtlarına erişim sözleşmesi. Ekranlar yalnızca bu arayüzü bilir; verinin bellekte mi
 * veritabanında mı durduğunu bilmez. Faz 7'de veritabanına geçerken ekranlar değişmeyecek.
 */
interface MeasurementRepository {
    /** En yeni ölçüm en başta olacak şekilde kayıtlar. Her değişiklikte yeni liste yayımlar. */
    fun observeAll(): Flow<List<MeasurementResult>>

    /** Aynı [MeasurementResult.id] varsa kaydı günceller. */
    suspend fun save(result: MeasurementResult)

    suspend fun delete(id: String)

    suspend fun deleteAll()
}
