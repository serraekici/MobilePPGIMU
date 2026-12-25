package com.mobileppgimu.presentation.measurement

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.presentation.platform.CameraPermissionStatus
import com.mobileppgimu.presentation.platform.rememberCameraPermission
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.error_no_camera
import com.mobileppgimu.resources.flash_absent
import com.mobileppgimu.resources.flash_absent_info
import com.mobileppgimu.resources.flash_absent_title
import com.mobileppgimu.resources.flash_present
import com.mobileppgimu.resources.motion_absent_info
import com.mobileppgimu.resources.motion_absent_title
import com.mobileppgimu.resources.motion_accelerometer_only
import com.mobileppgimu.resources.motion_both
import com.mobileppgimu.resources.motion_gyroscope_only
import com.mobileppgimu.resources.motion_no_gyroscope_info
import com.mobileppgimu.resources.motion_none
import com.mobileppgimu.resources.permission_blocked
import com.mobileppgimu.resources.permission_blocked_info
import com.mobileppgimu.resources.permission_blocked_title
import com.mobileppgimu.resources.permission_granted
import com.mobileppgimu.resources.permission_not_granted
import com.mobileppgimu.resources.preparation_allow_camera
import com.mobileppgimu.resources.preparation_begin
import com.mobileppgimu.resources.preparation_duration
import com.mobileppgimu.resources.preparation_finger
import com.mobileppgimu.resources.preparation_finger_no_flash
import com.mobileppgimu.resources.preparation_finger_title
import com.mobileppgimu.resources.preparation_flash
import com.mobileppgimu.resources.preparation_motion
import com.mobileppgimu.resources.preparation_open_settings
import com.mobileppgimu.resources.preparation_permission
import com.mobileppgimu.resources.preparation_status_title
import com.mobileppgimu.resources.preparation_still
import com.mobileppgimu.resources.preparation_still_title
import com.mobileppgimu.resources.preparation_title
import com.mobileppgimu.resources.title_no_camera
import com.mobileppgimu.resources.value_seconds
import org.jetbrains.compose.resources.stringResource

@Composable
fun PreparationScreen(
    durationSeconds: Int,
    hasCamera: Boolean,
    hasFlash: Boolean,
    hasAccelerometer: Boolean,
    hasGyroscope: Boolean,
    onBegin: () -> Unit,
    onBack: () -> Unit,
) {
    val permission = rememberCameraPermission()

    AppScreen(title = stringResource(Res.string.preparation_title), onBack = onBack) {
        if (!hasCamera) {
            InfoCard(stringResource(Res.string.title_no_camera)) {
                Text(stringResource(Res.string.error_no_camera))
            }
            return@AppScreen
        }

        InfoCard(stringResource(Res.string.preparation_finger_title)) {
            Text(
                stringResource(
                    if (hasFlash) Res.string.preparation_finger else Res.string.preparation_finger_no_flash,
                ),
            )
        }
        if (!hasFlash) {
            InfoCard(stringResource(Res.string.flash_absent_title)) {
                Text(stringResource(Res.string.flash_absent_info))
            }
        }
        if (!hasAccelerometer || !hasGyroscope) {
            InfoCard(stringResource(Res.string.motion_absent_title)) {
                Text(
                    stringResource(
                        if (hasAccelerometer) Res.string.motion_no_gyroscope_info else Res.string.motion_absent_info,
                    ),
                )
            }
        }
        InfoCard(stringResource(Res.string.preparation_still_title)) {
            Text(stringResource(Res.string.preparation_still))
        }
        InfoCard(stringResource(Res.string.preparation_status_title)) {
            LabeledValue(
                stringResource(Res.string.preparation_duration),
                stringResource(Res.string.value_seconds, durationSeconds),
            )
            LabeledValue(
                stringResource(Res.string.preparation_flash),
                stringResource(if (hasFlash) Res.string.flash_present else Res.string.flash_absent),
            )
            LabeledValue(
                stringResource(Res.string.preparation_motion),
                stringResource(
                    when {
                        hasAccelerometer && hasGyroscope -> Res.string.motion_both
                        hasAccelerometer -> Res.string.motion_accelerometer_only
                        hasGyroscope -> Res.string.motion_gyroscope_only
                        else -> Res.string.motion_none
                    },
                ),
            )
            LabeledValue(
                stringResource(Res.string.preparation_permission),
                stringResource(
                    when (permission.status) {
                        CameraPermissionStatus.GRANTED -> Res.string.permission_granted
                        CameraPermissionStatus.NOT_GRANTED -> Res.string.permission_not_granted
                        CameraPermissionStatus.BLOCKED -> Res.string.permission_blocked
                    },
                ),
            )
        }

        when (permission.status) {
            CameraPermissionStatus.GRANTED -> WideButton(stringResource(Res.string.preparation_begin), onBegin)
            CameraPermissionStatus.NOT_GRANTED ->
                WideButton(stringResource(Res.string.preparation_allow_camera), permission.request)
            CameraPermissionStatus.BLOCKED -> {
                InfoCard(stringResource(Res.string.permission_blocked_title)) {
                    Text(stringResource(Res.string.permission_blocked_info))
                }
                WideButton(stringResource(Res.string.preparation_open_settings), permission.openSettings)
            }
        }
    }
}

@Composable
private fun WideButton(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(text) }
}
