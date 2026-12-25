package com.mobileppgimu.presentation.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.writeToURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.popoverPresentationController
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

// Bu dosya Windows'ta yalnızca derlenebildi; gerçek iPhone'da doğrulanmadı.

private fun currentStatus(): CameraPermissionStatus =
    when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
        AVAuthorizationStatusAuthorized -> CameraPermissionStatus.GRANTED
        AVAuthorizationStatusNotDetermined -> CameraPermissionStatus.NOT_GRANTED
        // iOS izin penceresini yalnızca bir kez gösterir; ret sonrasında tek yol ayarlardır.
        else -> CameraPermissionStatus.BLOCKED
    }

@Composable
actual fun rememberCameraPermission(): CameraPermission {
    var status by remember { mutableStateOf(currentStatus()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { status = currentStatus() }
    return CameraPermission(
        status = status,
        request = {
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { _ ->
                dispatch_async(dispatch_get_main_queue()) { status = currentStatus() }
            }
        },
        openSettings = {
            NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let {
                UIApplication.sharedApplication.openURL(it, emptyMap<Any?, Any>(), null)
            }
        },
    )
}

/** Dosyayı geçici klasöre yazar ve iOS paylaşım ekranını açar; kullanıcı "Dosyalara Kaydet" seçebilir. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
@Composable
actual fun rememberTextFileSaver(): (fileName: String, content: String) -> Unit {
    val controller = LocalUIViewController.current
    return { fileName, content ->
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + fileName)
        val written = NSString.create(string = content).writeToURL(url, true, NSUTF8StringEncoding, null)
        if (written) {
            val share = UIActivityViewController(listOf(url), null)
            // iPad'de paylaşım penceresinin nereden açılacağı belirtilmezse uygulama kapanır.
            share.popoverPresentationController?.sourceView = controller.view
            controller.presentViewController(share, animated = true, completion = null)
        }
    }
}

@Composable
actual fun KeepScreenOn() {
    DisposableEffect(Unit) {
        UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }
}