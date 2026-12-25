package com.mobileppgimu

import androidx.compose.ui.window.ComposeUIViewController
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.mobileppgimu.data.database.PpgDatabase
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MotionSample
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.sensor.MotionSensors
import com.mobileppgimu.sensor.PpgCamera
import com.mobileppgimu.sensor.PpgCameraException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import platform.UIKit.UIViewController

/** iOS giriş noktası: Swift tarafı bu denetleyiciyi ekrana yerleştirir. */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController = ComposeUIViewController { App(container) }

private val container by lazy {
    AppContainer(
        camera = UnavailablePpgCamera,
        motionSensors = UnavailableMotionSensors,
        databaseDriver = NativeSqliteDriver(PpgDatabase.Schema, "ppg.db"),
        databaseDispatcher = Dispatchers.IO,
        config = MeasurementConfig(),
    )
}

/** GEÇİCİ: Core Motion Faz 8'de yazılacak. */
private object UnavailableMotionSensors : MotionSensors {
    override val hasAccelerometer = false
    override val hasGyroscope = false
    override fun samples(): Flow<MotionSample> = emptyFlow()
}

/** GEÇİCİ: AVFoundation kamerası Faz 8'de yazılacak. O zamana kadar uygulama "kamera yok" der. */
private object UnavailablePpgCamera : PpgCamera {
    override val hasRearCamera = false
    override val hasFlash = false
    override fun frames(): Flow<PpgFrame> = flow { throw PpgCameraException(MeasurementError.NO_CAMERA) }
    override fun setExposureLocked(locked: Boolean) = Unit
}
