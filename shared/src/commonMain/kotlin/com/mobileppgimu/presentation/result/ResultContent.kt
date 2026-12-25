package com.mobileppgimu.presentation.result

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.mobileppgimu.domain.model.BaselineDifference
import com.mobileppgimu.domain.model.BaselineProfile
import com.mobileppgimu.domain.model.BaselineTrend
import com.mobileppgimu.domain.model.InvalidReason
import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.QualityLevel
import com.mobileppgimu.domain.model.compareWith
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.presentation.components.LineChart
import com.mobileppgimu.presentation.components.formatDateTime
import com.mobileppgimu.presentation.components.measuredValueText
import com.mobileppgimu.presentation.components.valuesToChartPoints
import com.mobileppgimu.resources.*
import kotlin.math.abs
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** Bir ölçümün bütün ayrıntıları. Yeni biten ölçüm ve geçmişteki kayıt aynı görünümü kullanır. */
@Composable
fun ResultContent(result: MeasurementResult, quality: QualityLevel?, baseline: BaselineProfile) {
    val reason = result.invalidReason
    if (reason == null) {
        Text(
            measuredValueText(result.bpm, Res.string.value_bpm),
            style = MaterialTheme.typography.displayMedium,
        )
    } else {
        InfoCard(stringResource(Res.string.result_invalid_title)) {
            Text(stringResource(reason.messageResource()))
        }
    }

    InfoCard(stringResource(Res.string.result_values_title)) {
        LabeledValue(stringResource(Res.string.result_date), formatDateTime(result.timestampMillis))
        if (result.kind == MeasurementKind.BASELINE) {
            LabeledValue(stringResource(Res.string.result_kind), stringResource(Res.string.result_kind_baseline))
        }
        LabeledValue(
            stringResource(Res.string.result_mean_ppi),
            measuredValueText(result.meanPpiMs, Res.string.value_ms),
        )
        LabeledValue(stringResource(Res.string.label_rmssd), measuredValueText(result.rmssdMs, Res.string.value_ms))
        LabeledValue(stringResource(Res.string.label_sdnn), measuredValueText(result.sdnnMs, Res.string.value_ms))
        if (result.isValid && result.rmssdMs == null) {
            Text(stringResource(Res.string.result_prv_missing), style = MaterialTheme.typography.bodySmall)
        }
    }

    InfoCard(stringResource(Res.string.result_quality_title)) {
        LabeledValue(stringResource(Res.string.label_sqi), sqiText(result.signalQualityScore))
        LabeledValue(stringResource(Res.string.result_quality_level), quality.label())
        LabeledValue(stringResource(Res.string.result_valid_beats), result.validBeatCount.toString())
        LabeledValue(stringResource(Res.string.result_rejected_beats), result.rejectedBeatCount.toString())
        LabeledValue(stringResource(Res.string.live_motion), result.motionLevel.label())
        LabeledValue(
            stringResource(Res.string.result_coverage),
            stringResource(Res.string.value_percent, (result.coverage * 100).roundToInt()),
        )
        Text(stringResource(Res.string.result_sqi_note), style = MaterialTheme.typography.bodySmall)
    }

    if (result.waveform.size > 1) {
        InfoCard(stringResource(Res.string.result_waveform_title)) {
            LineChart(
                points = remember(result.waveform) { valuesToChartPoints(result.waveform, minRange = 2.0) },
                description = stringResource(Res.string.result_waveform_title),
            )
        }
    }

    if (result.isValid) BaselineCard(result, baseline)
}

@Composable
private fun BaselineCard(result: MeasurementResult, baseline: BaselineProfile) {
    val comparison = result.compareWith(baseline)
    InfoCard(stringResource(Res.string.result_baseline_title)) {
        if (comparison.bpm == null && comparison.rmssd == null && comparison.sdnn == null) {
            Text(stringResource(Res.string.result_baseline_missing))
        } else {
            LabeledValue(stringResource(Res.string.label_bpm), comparison.bpm.text())
            LabeledValue(stringResource(Res.string.label_rmssd), comparison.rmssd.text())
            LabeledValue(stringResource(Res.string.label_sdnn), comparison.sdnn.text())
            Text(stringResource(Res.string.result_baseline_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BaselineDifference?.text(): String = when (this?.trend) {
    null -> stringResource(Res.string.value_insufficient)
    BaselineTrend.SIMILAR -> stringResource(Res.string.baseline_similar)
    BaselineTrend.ABOVE -> stringResource(Res.string.baseline_above, abs(difference).roundToInt())
    BaselineTrend.BELOW -> stringResource(Res.string.baseline_below, abs(difference).roundToInt())
}

@Composable
fun sqiText(score: Double?): String =
    score?.roundToInt()?.toString() ?: stringResource(Res.string.value_not_measured)

@Composable
fun QualityLevel?.label(): String = stringResource(
    when (this) {
        null -> Res.string.value_no_data
        QualityLevel.LOW -> Res.string.level_low
        QualityLevel.MEDIUM -> Res.string.level_moderate
        QualityLevel.HIGH -> Res.string.level_high
    },
)

@Composable
fun MotionLevel?.label(): String = stringResource(
    when (this) {
        null -> Res.string.value_no_data
        MotionLevel.LOW -> Res.string.level_low
        MotionLevel.MODERATE -> Res.string.level_moderate
        MotionLevel.HIGH -> Res.string.level_high
    },
)

fun InvalidReason.messageResource() = when (this) {
    InvalidReason.LOW_SIGNAL_QUALITY -> Res.string.invalid_low_quality
    InvalidReason.EXCESSIVE_MOTION -> Res.string.invalid_motion
    InvalidReason.INSUFFICIENT_BEATS -> Res.string.invalid_beats
    InvalidReason.DATA_GAPS -> Res.string.invalid_gaps
    InvalidReason.OUT_OF_PHYSIOLOGICAL_RANGE -> Res.string.invalid_range
    InvalidReason.LOW_SAMPLING_RATE -> Res.string.invalid_sampling
}