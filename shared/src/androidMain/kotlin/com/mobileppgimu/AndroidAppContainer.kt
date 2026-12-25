package com.mobileppgimu

import android.content.Context
import android.os.Build
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.mobileppgimu.data.database.PpgDatabase
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.sensor.AndroidMotionSensors
import com.mobileppgimu.sensor.CameraXPpgCamera
import com.mobileppgimu.sensor.MotionSensors
import com.mobileppgimu.sensor.PpgCamera
import kotlinx.coroutines.Dispatchers

/**
 * Bağımlılıkları Android uygulamalarıyla kurar. Varsayılanlar gerçek kamera, sensör ve veritabanıdır;
 * arayüz testleri bunların yerine sahtelerini verebilir.
 *
 * @param databaseName `null` ise kayıtlar yalnızca bellekte tutulur
 */
fun createAppContainer(
    context: Context,
    config: MeasurementConfig = MeasurementConfig(),
    camera: PpgCamera = CameraXPpgCamera(context, targetFps = config.targetCameraFps),
    motionSensors: MotionSensors = AndroidMotionSensors(context, targetHz = config.targetImuHz),
    databaseName: String? = "ppg.db",
) = AppContainer(
    camera = camera,
    motionSensors = motionSensors,
    databaseDriver = AndroidSqliteDriver(PpgDatabase.Schema, context.applicationContext, databaseName),
    databaseDispatcher = Dispatchers.IO,
    config = config,
    deviceName = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})",
)