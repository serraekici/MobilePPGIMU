package com.mobileppgimu.presentation.experiment

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobileppgimu.domain.export.experimentsToCsv
import com.mobileppgimu.domain.export.recordingToCsv
import com.mobileppgimu.domain.model.AnalysisMethod
import com.mobileppgimu.domain.model.ExperimentScenario
import com.mobileppgimu.domain.model.MethodEvaluation
import com.mobileppgimu.domain.model.MethodResult
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.model.evaluateMethods
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.ConfirmDialog
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.presentation.components.formatDateTime
import com.mobileppgimu.presentation.platform.rememberTextFileSaver
import com.mobileppgimu.presentation.result.messageResource
import com.mobileppgimu.resources.*
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** Kayıtlı deneylerin özeti ve listesi. */
@Composable
fun ExperimentScreen(viewModel: ExperimentViewModel, onStart: () -> Unit, onBack: () -> Unit) {
    val loaded by viewModel.experiments.collectAsStateWithLifecycle()
    val experiments = loaded.orEmpty()
    var deleting by remember { mutableStateOf<String?>(null) }
    val saveFile = rememberTextFileSaver()

    AppScreen(title = stringResource(Res.string.experiment_title), onBack = onBack) {
        InfoCard(stringResource(Res.string.experiment_what_title)) {
            Text(stringResource(Res.string.experiment_what))
            AnalysisMethod.entries.forEach { Text("${it.code}: ${it.description()}") }
        }
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.experiment_start))
        }
        if (experiments.isEmpty()) return@AppScreen

        InfoCard(stringResource(Res.string.experiment_summary_title, experiments.size)) {
            evaluateMethods(experiments).forEach { EvaluationRows(it) }
            Text(stringResource(Res.string.experiment_summary_note), style = MaterialTheme.typography.bodySmall)
        }
        experiments.forEach { experiment ->
            InfoCard(formatDateTime(experiment.timestampMillis)) {
                LabeledValue(stringResource(Res.string.experiment_scenario), experiment.scenario.label())
                LabeledValue(stringResource(Res.string.experiment_reference), bpmText(experiment.referenceBpm))
                experiment.results.forEach { LabeledValue(it.method.code, bpmText(it.bpm)) }
                TextButton(onClick = { deleting = experiment.id }) {
                    Text(stringResource(Res.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        OutlinedButton(
            onClick = { saveFile("mobileppgimu-deneyler.csv", experimentsToCsv(experiments)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.history_export)) }
    }

    deleting?.let { id ->
        ConfirmDialog(
            text = stringResource(Res.string.experiment_delete_confirm),
            confirmLabel = stringResource(Res.string.action_delete),
            onConfirm = { viewModel.delete(id) },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun EvaluationRows(evaluation: MethodEvaluation) {
    Column {
        Text(evaluation.method.code, fontWeight = FontWeight.SemiBold)
        LabeledValue(
            stringResource(Res.string.experiment_valid),
            stringResource(Res.string.baseline_count_value, evaluation.valid, evaluation.total),
        )
        val mae = evaluation.mae
        val rmse = evaluation.rmse
        val mape = evaluation.mapePercent
        LabeledValue(
            stringResource(Res.string.experiment_errors, evaluation.compared),
            if (mae == null || rmse == null || mape == null) stringResource(Res.string.value_insufficient)
            else "${oneDecimal(mae)} / ${oneDecimal(rmse)} / ${oneDecimal(mape)}",
        )
        LabeledValue(
            stringResource(Res.string.experiment_time),
            stringResource(Res.string.value_ms, evaluation.meanAnalysisMillis.roundToInt()),
        )
        LabeledValue(
            stringResource(Res.string.experiment_quality_change),
            evaluation.meanQualityChange?.let(::oneDecimal) ?: stringResource(Res.string.value_insufficient),
        )
    }
}

/** Biten bir kayıtta yöntemleri karşılaştırır ve deneyi kaydetme formunu gösterir. */
@Composable
fun ExperimentDraftContent(viewModel: ExperimentViewModel, recording: PpgRecording) {
    LaunchedEffect(recording) { viewModel.compare(recording) }
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val results = draft?.takeIf { it.recording === recording }?.results
    if (results == null) {
        Text(stringResource(Res.string.experiment_running))
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        return
    }

    var scenario by remember(recording) { mutableStateOf(ExperimentScenario.STEADY) }
    var referenceText by remember(recording) { mutableStateOf("") }
    var referenceDevice by remember(recording) { mutableStateOf("") }
    val reference = parseReferenceBpm(referenceText)
    val isSaved = draft?.isSaved == true
    val saveFile = rememberTextFileSaver()

    results.forEach { MethodCard(it) }

    InfoCard(stringResource(Res.string.experiment_scenario)) {
        ExperimentScenario.entries.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = option == scenario, role = Role.RadioButton) { scenario = option },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == scenario, onClick = null)
                Text("  " + option.label())
            }
        }
    }
    InfoCard(stringResource(Res.string.experiment_reference)) {
        Text(stringResource(Res.string.experiment_reference_help))
        OutlinedTextField(
            value = referenceText,
            onValueChange = { referenceText = it },
            label = { Text(stringResource(Res.string.experiment_reference_bpm)) },
            isError = reference.isFailure,
            supportingText = if (reference.isFailure) {
                { Text(stringResource(Res.string.experiment_reference_invalid)) }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = referenceDevice,
            onValueChange = { referenceDevice = it },
            label = { Text(stringResource(Res.string.experiment_reference_device)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Button(
        onClick = { viewModel.save(scenario, reference.getOrNull(), referenceDevice) },
        enabled = !isSaved && reference.isSuccess,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(if (isSaved) Res.string.result_saved else Res.string.experiment_save)) }
    OutlinedButton(
        onClick = { saveFile("mobileppgimu-ham-kayit.csv", recordingToCsv(recording)) },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(Res.string.experiment_export_raw)) }
}

@Composable
private fun MethodCard(result: MethodResult) {
    InfoCard("${result.method.code}: ${result.method.description()}") {
        LabeledValue(stringResource(Res.string.label_bpm), bpmText(result.bpm))
        result.invalidReason?.let {
            Text(stringResource(it.messageResource()), style = MaterialTheme.typography.bodySmall)
        }
        LabeledValue(
            stringResource(Res.string.label_sqi),
            result.signalQualityScore?.let(::oneDecimal) ?: stringResource(Res.string.value_not_measured),
        )
        LabeledValue(
            stringResource(Res.string.result_coverage),
            stringResource(Res.string.value_percent, (result.coverage * 100).roundToInt()),
        )
        LabeledValue(
            stringResource(Res.string.experiment_time),
            stringResource(Res.string.value_ms, result.analysisMillis.roundToInt()),
        )
    }
}

@Composable
private fun bpmText(bpm: Double?): String =
    bpm?.let { oneDecimal(it) + " BPM" } ?: stringResource(Res.string.value_not_measured)

/** Karşılaştırmada küçük farklar önemli olduğu için bir ondalık basamak gösterilir. */
private fun oneDecimal(value: Double): String {
    val tenths = (value * 10).roundToInt()
    val sign = if (tenths < 0) "-" else ""
    return "$sign${kotlin.math.abs(tenths) / 10},${kotlin.math.abs(tenths) % 10}"
}

@Composable
private fun AnalysisMethod.description(): String = stringResource(
    when (this) {
        AnalysisMethod.PPG_ONLY -> Res.string.method_a
        AnalysisMethod.ACCELEROMETER -> Res.string.method_b
        AnalysisMethod.GYROSCOPE -> Res.string.method_c
        AnalysisMethod.ADAPTIVE_FUSION -> Res.string.method_d
        AnalysisMethod.PROPOSED -> Res.string.method_e
    },
)

@Composable
private fun ExperimentScenario.label(): String = stringResource(
    when (this) {
        ExperimentScenario.STEADY -> Res.string.scenario_steady
        ExperimentScenario.LIGHT_MOTION -> Res.string.scenario_light_motion
        ExperimentScenario.ROTATION -> Res.string.scenario_rotation
        ExperimentScenario.CONTACT_CHANGE -> Res.string.scenario_contact
        ExperimentScenario.DATA_LOSS -> Res.string.scenario_loss
        ExperimentScenario.LOW_QUALITY -> Res.string.scenario_quality
    },
)