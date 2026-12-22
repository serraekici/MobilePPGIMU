package com.mobileppgimu

import com.mobileppgimu.data.repository.InMemoryMeasurementRepository
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.repository.MeasurementRepository

/**
 * Uygulamanın bağımlılıklarını tek yerde kurar (elle dependency injection).
 * Proje bu boyuttayken Koin gibi bir kütüphaneye gerek yok.
 *
 * `object` olduğu için süreç boyunca tektir: ekran döndüğünde kayıtlar kaybolmaz.
 */
object AppContainer {
    val config: MeasurementConfig = MeasurementConfig()
    val measurementRepository: MeasurementRepository = InMemoryMeasurementRepository()
}
