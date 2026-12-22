package com.mobileppgimu

import androidx.compose.ui.window.ComposeUIViewController
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.sensor.PpgCamera
import com.mobileppgimu.sensor.PpgCameraException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import platform.UIKit.UIViewController

/** iOS giriş noktası: Swift tarafı bu denetleyiciyi ekrana yerleştirir. */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController = ComposeUIViewController { App(UnavailablePpgCamera) }

/** GEÇİCİ: AVFoundation kamerası Faz 8'de yazılacak. O zamana kadar uygulama "kamera yok" der. */
private object UnavailablePpgCamera : PpgCamera {
    override val hasRearCamera = false
    override val hasFlash = false
    override fun frames(): Flow<PpgFrame> = flow { throw PpgCameraException(MeasurementError.NO_CAMERA) }
    override fun setExposureLocked(locked: Boolean) = Unit
}
