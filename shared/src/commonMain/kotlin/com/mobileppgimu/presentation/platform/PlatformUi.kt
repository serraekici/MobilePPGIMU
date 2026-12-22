package com.mobileppgimu.presentation.platform

import androidx.compose.runtime.Composable

enum class CameraPermissionStatus {
    GRANTED,
    NOT_GRANTED,

    /** Sistem artık izin penceresini göstermiyor; izin yalnızca ayarlardan açılabilir. */
    BLOCKED,
}

class CameraPermission(
    val status: CameraPermissionStatus,
    val request: () -> Unit,
    val openSettings: () -> Unit,
)

// expect: "bu fonksiyon var, gövdesini her platform kendisi yazar" demektir.
// Karşılıkları androidMain ve iosMain içindeki `actual` fonksiyonlardır.

@Composable
expect fun rememberCameraPermission(): CameraPermission

/** Ekranda olduğu sürece telefonun uykuya geçmesini engeller; ekran kapanırsa ölçüm yarıda kalır. */
@Composable
expect fun KeepScreenOn()
