package com.mobileppgimu

import androidx.compose.ui.window.ComposeUIViewController
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.mobileppgimu.data.database.PpgDatabase
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.sensor.AvFoundationPpgCamera
import com.mobileppgimu.sensor.CoreMotionSensors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.UIKit.UIDevice
import platform.UIKit.UIViewController

/** iOS giriş noktası: Swift tarafı bu denetleyiciyi ekrana yerleştirir. */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController = ComposeUIViewController { App(container) }

private val container by lazy {
    val config = MeasurementConfig()
    AppContainer(
        camera = AvFoundationPpgCamera(),
        motionSensors = CoreMotionSensors(targetHz = config.targetImuHz),
        databaseDriver = NativeSqliteDriver(PpgDatabase.Schema, "ppg.db"),
        databaseDispatcher = Dispatchers.IO,
        config = config,
        deviceName = UIDevice.currentDevice.run { "$model ($systemName $systemVersion)" },
    )
}