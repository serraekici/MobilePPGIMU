package com.mobileppgimu.presentation.baseline

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobileppgimu.domain.model.BaselineProfile
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.ConfirmDialog
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.presentation.history.MeasurementListViewModel
import com.mobileppgimu.resources.*
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun BaselineScreen(
    viewModel: MeasurementListViewModel,
    requiredCount: Int,
    onStart: () -> Unit,
    onBack: () -> Unit,
) {
    val profile by viewModel.baseline.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }

    AppScreen(title = stringResource(Res.string.baseline_title), onBack = onBack) {
        InfoCard(stringResource(Res.string.baseline_values_title)) { ProfileValues(profile, requiredCount) }
        InfoCard(stringResource(Res.string.baseline_how_title)) {
            Text(stringResource(Res.string.baseline_how, requiredCount))
        }
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.baseline_start))
        }
        if (profile.validMeasurementCount > 0) {
            TextButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.baseline_reset), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            text = stringResource(Res.string.baseline_reset_confirm),
            confirmLabel = stringResource(Res.string.baseline_reset),
            onConfirm = viewModel::resetBaseline,
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun ProfileValues(profile: BaselineProfile, requiredCount: Int) {
    @Composable
    fun text(value: Double?, format: StringResource) =
        value?.let { stringResource(format, it.roundToInt()) } ?: stringResource(Res.string.value_insufficient)

    LabeledValue(stringResource(Res.string.label_bpm), text(profile.bpm, Res.string.value_bpm))
    LabeledValue(stringResource(Res.string.label_rmssd), text(profile.rmssdMs, Res.string.value_ms))
    LabeledValue(stringResource(Res.string.label_sdnn), text(profile.sdnnMs, Res.string.value_ms))
    LabeledValue(
        stringResource(Res.string.baseline_count),
        stringResource(Res.string.baseline_count_value, profile.validMeasurementCount, requiredCount),
    )
}