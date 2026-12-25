package com.mobileppgimu.presentation.history

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobileppgimu.domain.export.measurementsToCsv
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.ConfirmDialog
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LineChart
import com.mobileppgimu.presentation.components.MeasurementSummary
import com.mobileppgimu.presentation.components.formatDateTime
import com.mobileppgimu.presentation.components.valuesToChartPoints
import com.mobileppgimu.presentation.platform.rememberTextFileSaver
import com.mobileppgimu.presentation.result.ResultContent
import com.mobileppgimu.resources.*
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

@Composable
fun HistoryScreen(viewModel: MeasurementListViewModel, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val loaded by viewModel.measurements.collectAsStateWithLifecycle()
    val measurements = loaded ?: return AppScreen(stringResource(Res.string.history_title), onBack) {}
    var confirmDelete by remember { mutableStateOf(false) }
    val saveFile = rememberTextFileSaver()

    AppScreen(title = stringResource(Res.string.history_title), onBack = onBack) {
        if (measurements.isEmpty()) {
            InfoCard(stringResource(Res.string.history_empty_title)) {
                Text(stringResource(Res.string.history_empty))
            }
            return@AppScreen
        }

        TrendCard(stringResource(Res.string.history_trend_bpm), measurements, minRange = 10.0) { it.bpm }
        TrendCard(stringResource(Res.string.history_trend_rmssd), measurements, minRange = 10.0) { it.rmssdMs }

        measurements.forEach { result ->
            InfoCard(formatDateTime(result.timestampMillis)) {
                MeasurementSummary(result)
                if (!result.isValid) {
                    Text(stringResource(Res.string.history_invalid), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = { onOpen(result.id) }) { Text(stringResource(Res.string.history_detail)) }
            }
        }

        OutlinedButton(
            onClick = { saveFile("mobileppgimu-olcumler.csv", measurementsToCsv(measurements)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.history_export)) }
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.history_delete_all), color = MaterialTheme.colorScheme.error)
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            text = stringResource(Res.string.history_delete_all_confirm),
            confirmLabel = stringResource(Res.string.action_delete),
            onConfirm = viewModel::deleteAll,
            onDismiss = { confirmDelete = false },
        )
    }
}

/** Eskiden yeniye geçerli değerler. Tek değer bir eğilim göstermediği için en az iki ölçüm gerekir. */
@Composable
private fun TrendCard(
    title: String,
    measurements: List<MeasurementResult>,
    minRange: Double,
    value: (MeasurementResult) -> Double?,
) {
    val values = remember(measurements) { measurements.sortedBy { it.timestampMillis }.mapNotNull(value) }
    if (values.size < 2) return
    InfoCard(title) {
        LineChart(remember(values) { valuesToChartPoints(values, minRange) }, title, showDots = true)
        Text(
            stringResource(Res.string.history_trend_range, values.min().roundToInt(), values.max().roundToInt()),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Geçmişteki tek bir kaydın ayrıntısı. */
@Composable
fun MeasurementDetailScreen(
    viewModel: MeasurementListViewModel,
    id: String,
    config: MeasurementConfig,
    onBack: () -> Unit,
) {
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val baseline by viewModel.baseline.collectAsStateWithLifecycle()
    val result = measurements?.firstOrNull { it.id == id }
    var confirmDelete by remember { mutableStateOf(false) }

    AppScreen(title = stringResource(Res.string.result_title), onBack = onBack) {
        if (result == null) return@AppScreen
        ResultContent(result, result.signalQualityScore?.let(config::qualityLevelOf), baseline)
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.history_delete), color = MaterialTheme.colorScheme.error)
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            text = stringResource(Res.string.history_delete_confirm),
            confirmLabel = stringResource(Res.string.action_delete),
            onConfirm = {
                viewModel.delete(id)
                onBack()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}