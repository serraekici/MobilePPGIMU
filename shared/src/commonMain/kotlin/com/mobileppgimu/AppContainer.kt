package com.mobileppgimu

import app.cash.sqldelight.db.SqlDriver
import com.mobileppgimu.data.database.PpgDatabase
import com.mobileppgimu.data.repository.SqlExperimentRepository
import com.mobileppgimu.data.repository.SqlMeasurementRepository
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.repository.ExperimentRepository
import com.mobileppgimu.domain.repository.MeasurementRepository
import com.mobileppgimu.sensor.MotionSensors
import com.mobileppgimu.sensor.PpgCamera
import kotlinx.coroutines.CoroutineDispatcher

/**
 * Uygulamanın bağımlılıklarını tek yerde kurar (elle dependency injection).
 * Proje bu boyuttayken Koin gibi bir kütüphaneye gerek yok.
 *
 * Kamera, sensör ve veritabanı sürücüsü platforma özeldir; Android ve iOS kendi nesnelerini verir.
 * Süreç boyunca tek örnek kullanılmalıdır, çünkü veritabanı bağlantısını tutar.
 */
class AppContainer(
    val camera: PpgCamera,
    val motionSensors: MotionSensors,
    databaseDriver: SqlDriver,
    databaseDispatcher: CoroutineDispatcher,
    val config: MeasurementConfig,
    /** Deney kayıtlarında hangi telefonun kullanıldığını belirtir. */
    val deviceName: String,
) {
    private val database = PpgDatabase(databaseDriver)
    val measurementRepository: MeasurementRepository = SqlMeasurementRepository(database, databaseDispatcher)
    val experimentRepository: ExperimentRepository = SqlExperimentRepository(database, databaseDispatcher)
}