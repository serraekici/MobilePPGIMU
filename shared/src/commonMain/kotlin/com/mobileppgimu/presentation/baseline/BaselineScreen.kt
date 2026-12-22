package com.mobileppgimu.presentation.baseline

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.mobileppgimu.domain.model.BaselineProfile
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.presentation.components.measuredValueText
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.baseline_count
import com.mobileppgimu.resources.baseline_count_value
import com.mobileppgimu.resources.baseline_how
import com.mobileppgimu.resources.baseline_how_title
import com.mobileppgimu.resources.baseline_title
import com.mobileppgimu.resources.baseline_values_title
import com.mobileppgimu.resources.label_bpm
import com.mobileppgimu.resources.label_rmssd
import com.mobileppgimu.resources.label_sdnn
import com.mobileppgimu.resources.value_bpm
import com.mobileppgimu.resources.value_ms
import org.jetbrains.compose.resources.stringResource

/** Referans ölçümü başlatma ve sıfırlama Faz 6'da eklenecek. */
@Composable
fun BaselineScreen(profile: BaselineProfile, requiredCount: Int, onBack: () -> Unit) {
    AppScreen(title = stringResource(Res.string.baseline_title), onBack = onBack) {
        InfoCard(stringResource(Res.string.baseline_values_title)) {
            LabeledValue(
                stringResource(Res.string.label_bpm),
                measuredValueText(profile.bpm, Res.string.value_bpm),
            )
            LabeledValue(
                stringResource(Res.string.label_rmssd),
                measuredValueText(profile.rmssdMs, Res.string.value_ms),
            )
            LabeledValue(
                stringResource(Res.string.label_sdnn),
                measuredValueText(profile.sdnnMs, Res.string.value_ms),
            )
            LabeledValue(
                stringResource(Res.string.baseline_count),
                stringResource(Res.string.baseline_count_value, profile.validMeasurementCount, requiredCount),
            )
        }
        InfoCard(stringResource(Res.string.baseline_how_title)) {
            Text(stringResource(Res.string.baseline_how, requiredCount))
        }
    }
}
