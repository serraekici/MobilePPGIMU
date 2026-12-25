package com.mobileppgimu.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mobileppgimu.App
import com.mobileppgimu.AppContainer
import com.mobileppgimu.sensor.AndroidMotionSensors
import com.mobileppgimu.sensor.CameraXPpgCamera

/** Android'in açtığı tek ekran. Android kamerasını ve sensörlerini oluşturup ortak Compose arayüzüne ([App]) verir. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val camera = CameraXPpgCamera(this, targetFps = AppContainer.config.targetCameraFps)
        val motionSensors = AndroidMotionSensors(this, targetHz = AppContainer.config.targetImuHz)
        setContent { App(camera, motionSensors) }
    }
}
