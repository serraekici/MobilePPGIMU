package com.mobileppgimu.presentation.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication

/** GEÇİCİ: AVFoundation izin akışı Faz 8'de yazılacak. */
@Composable
actual fun rememberCameraPermission(): CameraPermission =
    CameraPermission(status = CameraPermissionStatus.NOT_GRANTED, request = {}, openSettings = {})

@Composable
actual fun KeepScreenOn() {
    DisposableEffect(Unit) {
        UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }
}
