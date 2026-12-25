package com.mobileppgimu.presentation.platform

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.export_done
import com.mobileppgimu.resources.export_failed
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

internal fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@Composable
actual fun rememberCameraPermission(): CameraPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var status by remember {
        mutableStateOf(
            if (context.hasCameraPermission()) CameraPermissionStatus.GRANTED else CameraPermissionStatus.NOT_GRANTED,
        )
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        status = when {
            granted -> CameraPermissionStatus.GRANTED
            // Ret sonrasında açıklama göstermeye izin yoksa sistem pencereyi bir daha açmayacaktır.
            activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA,
            ) -> CameraPermissionStatus.BLOCKED
            else -> CameraPermissionStatus.NOT_GRANTED
        }
    }

    // Kullanıcı ayarlardan döndüğünde izin değişmiş olabilir.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (context.hasCameraPermission()) {
            status = CameraPermissionStatus.GRANTED
        } else if (status == CameraPermissionStatus.GRANTED) {
            status = CameraPermissionStatus.NOT_GRANTED
        }
    }

    return CameraPermission(
        status = status,
        request = { launcher.launch(Manifest.permission.CAMERA) },
        openSettings = {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    )
}

/** Sistemin "Farklı kaydet" ekranını açar. Dosyayı kullanıcı seçtiği için depolama izni gerekmez. */
@Composable
actual fun rememberTextFileSaver(): (fileName: String, content: String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val content = pending
        pending = ""
        if (uri == null) return@rememberLauncherForActivityResult // Kullanıcı vazgeçti.
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(content.encodeToByteArray()) } != null
                } catch (_: IOException) {
                    false
                }
            }
            val message = getString(if (saved) Res.string.export_done else Res.string.export_failed)
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    return { fileName, content ->
        pending = content
        launcher.launch(fileName)
    }
}

@Composable
actual fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
