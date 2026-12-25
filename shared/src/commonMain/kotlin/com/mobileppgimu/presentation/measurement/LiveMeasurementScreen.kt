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
import com.mobileppgimu.domain.model.BaselineProfile
import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.isActive
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.presentation.components.SignalChart
import com.mobileppgimu.presentation.experiment.ExperimentDraftContent
import com.mobileppgimu.presentation.experiment.ExperimentViewModel
import com.mobileppgimu.presentation.platform.KeepScreenOn
import com.mobileppgimu.presentation.result.ResultContent
import com.mobileppgimu.presentation.result.label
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
import com.mobileppgimu.resources.live_analyzing
import com.mobileppgimu.resources.live_cancel
import com.mobileppgimu.resources.live_cancelled
import com.mobileppgimu.resources.live_error_title
import com.mobileppgimu.resources.live_finger
import com.mobileppgimu.resources.live_hold_still
import com.mobileppgimu.resources.live_measuring
import com.mobileppgimu.resources.live_motion
import com.mobileppgimu.resources.live_preparing
import com.mobileppgimu.resources.live_quality
import com.mobileppgimu.resources.live_restart
import com.mobileppgimu.resources.live_signal
import com.mobileppgimu.resources.live_signal_description
import com.mobileppgimu.resources.live_signal_empty
import com.mobileppgimu.resources.live_stabilizing
import com.mobileppgimu.resources.live_status_title
import com.mobileppgimu.resources.live_title
import com.mobileppgimu.resources.live_waiting_finger
import com.mobileppgimu.resources.result_save
import com.mobileppgimu.resources.result_saved
import com.mobileppgimu.resources.result_title
import com.mobileppgimu.resources.value_no_data
import com.mobileppgimu.resources.value_seconds
import org.jetbrains.compose.resources.stringResource

@Composable
fun LiveMeasurementScreen(
    viewModel: MeasurementViewModel,
    config: MeasurementConfig,
    baseline: BaselineProfile,
    /** Doluysa sonuç yerine yöntem karşılaştırması gösterilir. */
    experiment: ExperimentViewModel?,
    onHome: () -> Unit,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val state = uiState.state
    val result = uiState.result
    val durationSeconds = config.durationSeconds

    // Ekran ilk açıldığında başlar. İptalden sonra kendiliğinden yeniden başlamaz.
    LaunchedEffect(viewModel) {
        if (viewModel.uiState.value.state == MeasurementState.Idle) viewModel.start()
    }
    // Uygulama arka plana geçtiğinde veya bu ekrandan çıkıldığında kamera ve flaş kapanır.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.cancel() }
    if (state.isActive) KeepScreenOn()

    AppScreen(
        title = stringResource(if (result == null) Res.string.live_title else Res.string.result_title),
        onBack = onBack,
    ) {
        if (state is MeasurementState.Analyzing) {
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
        } else if (state.isActive) {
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
        state.message()?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        if (state.isActive && state !is MeasurementState.Analyzing && uiState.motionLevel == MotionLevel.HIGH) {
            Text(stringResource(Res.string.live_hold_still), color = MaterialTheme.colorScheme.error)
        }

        if (state is MeasurementState.Error) {
            InfoCard(stringResource(Res.string.live_error_title)) { Text(state.reason.message()) }
        }
        val recording = uiState.recording
        if (result != null && recording != null && experiment != null) {
            ExperimentDraftContent(experiment, recording)
        } else if (result != null) {
            ResultContent(result, result.signalQualityScore?.let(config::qualityLevelOf), baseline)
        }

        if (state.isActive) {
            InfoCard(stringResource(Res.string.live_signal)) {
                if (uiState.recentSamples.size < 2) {
                    Text(stringResource(Res.string.live_signal_empty))
                } else {
                    SignalChart(uiState.recentSamples, stringResource(Res.string.live_signal_description))
                }
            }
        }

        if (state.isActive) {
            InfoCard(stringResource(Res.string.live_status_title)) {
                LabeledValue(stringResource(Res.string.live_finger), uiState.contact.label())
                LabeledValue(stringResource(Res.string.live_motion), uiState.motionLevel.label())
                LabeledValue(stringResource(Res.string.live_quality), uiState.quality.label())
            }
            OutlinedButton(
                onClick = {
                    viewModel.cancel()
                    onHome()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.live_cancel)) }
        } else if (state != MeasurementState.Idle) {
            if (result != null && experiment == null) {
                Button(onClick = viewModel::save, enabled = !uiState.isSaved, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (uiState.isSaved) Res.string.result_saved else Res.string.result_save))
                }
            }
            OutlinedButton(onClick = viewModel::start, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.live_restart))
            }
            OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.action_home))
            }
        }
    }
}

@Composable
private fun MeasurementState.message(): String? = when (this) {
    MeasurementState.Idle, MeasurementState.Preparing -> stringResource(Res.string.live_preparing)
    MeasurementState.WaitingForFinger -> stringResource(Res.string.live_waiting_finger)
    MeasurementState.Stabilizing -> stringResource(Res.string.live_stabilizing)
    is MeasurementState.Measuring -> stringResource(Res.string.live_measuring)
    is MeasurementState.Recorded, is MeasurementState.Analyzing -> stringResource(Res.string.live_analyzing)
    MeasurementState.Cancelled, is MeasurementState.Error -> stringResource(Res.string.live_cancelled)
    MeasurementState.PermissionRequired -> stringResource(Res.string.error_permission)
    is MeasurementState.Completed, is MeasurementState.PoorQuality -> null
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
