package com.mobileppgimu.presentation.measurement

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.model.isActive
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.presentation.components.SignalChart
import com.mobileppgimu.presentation.platform.KeepScreenOn
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.action_home
import com.mobileppgimu.resources.contact_good
import com.mobileppgimu.resources.contact_none
import com.mobileppgimu.resources.contact_saturated
import com.mobileppgimu.resources.contact_too_dark
import com.mobileppgimu.resources.error_camera_failed
import com.mobileppgimu.resources.error_camera_in_use
import com.mobileppgimu.resources.error_no_camera
import com.mobileppgimu.resources.error_no_finger
import com.mobileppgimu.resources.error_no_frames
import com.mobileppgimu.resources.error_permission
import com.mobileppgimu.resources.error_torch_failed
import com.mobileppgimu.resources.live_cancel
import com.mobileppgimu.resources.live_cancelled
import com.mobileppgimu.resources.live_error_title
import com.mobileppgimu.resources.live_finger
import com.mobileppgimu.resources.live_hold_still
import com.mobileppgimu.resources.live_measuring
import com.mobileppgimu.resources.live_motion
import com.mobileppgimu.resources.live_preparing
import com.mobileppgimu.resources.live_quality
import com.mobileppgimu.resources.live_recorded
import com.mobileppgimu.resources.live_restart
import com.mobileppgimu.resources.live_signal
import com.mobileppgimu.resources.live_signal_description
import com.mobileppgimu.resources.live_signal_empty
import com.mobileppgimu.resources.live_stabilizing
import com.mobileppgimu.resources.live_status_title
import com.mobileppgimu.resources.live_title
import com.mobileppgimu.resources.live_waiting_finger
import com.mobileppgimu.resources.motion_level_high
import com.mobileppgimu.resources.motion_level_low
import com.mobileppgimu.resources.motion_level_moderate
import com.mobileppgimu.resources.recording_contact
import com.mobileppgimu.resources.recording_count
import com.mobileppgimu.resources.recording_duration
import com.mobileppgimu.resources.recording_fps
import com.mobileppgimu.resources.recording_gap
import com.mobileppgimu.resources.recording_next
import com.mobileppgimu.resources.recording_saturated
import com.mobileppgimu.resources.recording_title
import com.mobileppgimu.resources.value_fps
import com.mobileppgimu.resources.value_ms
import com.mobileppgimu.resources.value_no_data
import com.mobileppgimu.resources.value_not_available_yet
import com.mobileppgimu.resources.value_percent
import com.mobileppgimu.resources.value_seconds
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

@Composable
fun LiveMeasurementScreen(
    viewModel: MeasurementViewModel,
    durationSeconds: Int,
    onHome: () -> Unit,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val state = uiState.state

    // Ekran ilk açıldığında başlar. İptalden sonra kendiliğinden yeniden başlamaz.
    LaunchedEffect(viewModel) {
        if (viewModel.uiState.value.state == MeasurementState.Idle) viewModel.start()
    }
    // Uygulama arka plana geçtiğinde veya bu ekrandan çıkıldığında kamera ve flaş kapanır.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.cancel() }
    if (state.isActive) KeepScreenOn()

    AppScreen(title = stringResource(Res.string.live_title), onBack = onBack) {
        if (state.isActive) {
            val elapsed = (state as? MeasurementState.Measuring)?.elapsedSeconds ?: 0
            Text(
                stringResource(Res.string.value_seconds, durationSeconds - elapsed),
                style = MaterialTheme.typography.displayMedium,
            )
            LinearProgressIndicator(
                progress = { elapsed.toFloat() / durationSeconds },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(state.message(), style = MaterialTheme.typography.titleMedium)
        if (state.isActive && uiState.motionLevel == MotionLevel.HIGH) {
            Text(stringResource(Res.string.live_hold_still), color = MaterialTheme.colorScheme.error)
        }

        when (state) {
            is MeasurementState.Recorded -> RecordingCard(state.recording)
            is MeasurementState.Error -> InfoCard(stringResource(Res.string.live_error_title)) {
                Text(state.reason.message())
            }
            else -> Unit
        }

        if (state.isActive || state is MeasurementState.Recorded) {
            InfoCard(stringResource(Res.string.live_signal)) {
                if (uiState.recentSamples.size < 2) {
                    Text(stringResource(Res.string.live_signal_empty))
                } else {
                    SignalChart(uiState.recentSamples, stringResource(Res.string.live_signal_description))
                }
            }
        }

        if (state.isActive) {
            val notYet = stringResource(Res.string.value_not_available_yet)
            InfoCard(stringResource(Res.string.live_status_title)) {
                LabeledValue(stringResource(Res.string.live_finger), uiState.contact.label())
                LabeledValue(stringResource(Res.string.live_motion), uiState.motionLevel.label())
                LabeledValue(stringResource(Res.string.live_quality), notYet)
            }
            OutlinedButton(
                onClick = {
                    viewModel.cancel()
                    onHome()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.live_cancel)) }
        } else if (state != MeasurementState.Idle) {
            Button(onClick = viewModel::start, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.live_restart))
            }
            OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.action_home))
            }
        }
    }
}

@Composable
private fun RecordingCard(recording: PpgRecording) {
    val stats = recording.stats
    val noData = stringResource(Res.string.value_no_data)
    InfoCard(stringResource(Res.string.recording_title)) {
        LabeledValue(stringResource(Res.string.recording_count), stats.sampleCount.toString())
        LabeledValue(
            stringResource(Res.string.recording_duration),
            stringResource(Res.string.value_seconds, stats.durationSeconds.roundToInt()),
        )
        LabeledValue(
            stringResource(Res.string.recording_fps),
            stats.samplesPerSecond?.let { stringResource(Res.string.value_fps, it.roundToInt()) } ?: noData,
        )
        LabeledValue(
            stringResource(Res.string.recording_gap),
            stats.longestGapMillis?.let { stringResource(Res.string.value_ms, it.roundToInt()) } ?: noData,
        )
        LabeledValue(stringResource(Res.string.recording_contact), percent(recording.contactFraction))
        LabeledValue(stringResource(Res.string.recording_saturated), percent(recording.saturatedFrameFraction))
        Text(stringResource(Res.string.recording_next), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun percent(fraction: Double): String =
    stringResource(Res.string.value_percent, (fraction * 100).roundToInt())

@Composable
private fun MeasurementState.message(): String = when (this) {
    MeasurementState.Idle, MeasurementState.Preparing -> stringResource(Res.string.live_preparing)
    MeasurementState.WaitingForFinger -> stringResource(Res.string.live_waiting_finger)
    MeasurementState.Stabilizing -> stringResource(Res.string.live_stabilizing)
    is MeasurementState.Measuring -> stringResource(Res.string.live_measuring)
    is MeasurementState.Recorded -> stringResource(Res.string.live_recorded)
    MeasurementState.Cancelled, is MeasurementState.Error -> stringResource(Res.string.live_cancelled)
    MeasurementState.PermissionRequired -> stringResource(Res.string.error_permission)
    // Analiz durumları Faz 4'ten önce oluşmaz.
    MeasurementState.Analyzing, is MeasurementState.Completed, is MeasurementState.PoorQuality -> ""
}

@Composable
private fun FingerContact?.label(): String = stringResource(
    when (this) {
        null -> Res.string.value_no_data
        FingerContact.TOO_DARK -> Res.string.contact_too_dark
        FingerContact.NONE -> Res.string.contact_none
        FingerContact.SATURATED -> Res.string.contact_saturated
        FingerContact.GOOD -> Res.string.contact_good
    },
)

@Composable
fun MotionLevel?.label(): String = stringResource(
    when (this) {
        null -> Res.string.value_no_data
        MotionLevel.LOW -> Res.string.motion_level_low
        MotionLevel.MODERATE -> Res.string.motion_level_moderate
        MotionLevel.HIGH -> Res.string.motion_level_high
    },
)

@Composable
private fun MeasurementError.message(): String = stringResource(
    when (this) {
        MeasurementError.NO_CAMERA -> Res.string.error_no_camera
        MeasurementError.CAMERA_IN_USE -> Res.string.error_camera_in_use
        MeasurementError.CAMERA_FAILED -> Res.string.error_camera_failed
        MeasurementError.TORCH_FAILED -> Res.string.error_torch_failed
        MeasurementError.NO_FRAMES -> Res.string.error_no_frames
        MeasurementError.NO_FINGER -> Res.string.error_no_finger
    },
)
