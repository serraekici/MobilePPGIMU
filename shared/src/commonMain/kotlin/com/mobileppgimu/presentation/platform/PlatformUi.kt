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

/** Kullanıcının seçtiği yere metin dosyası kaydeder. İlk değer dosya adı, ikincisi içeriktir. */
@Composable
expect fun rememberTextFileSaver(): (fileName: String, content: String) -> Unit

/** Ekranda olduğu sürece telefonun uykuya geçmesini engeller; ekran kapanırsa ölçüm yarıda kalır. */
@Composable
expect fun KeepScreenOn()
