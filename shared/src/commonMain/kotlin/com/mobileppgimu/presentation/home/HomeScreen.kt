package com.mobileppgimu.presentation.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.presentation.components.MeasurementSummary
import com.mobileppgimu.presentation.components.formatDateTime
import com.mobileppgimu.presentation.history.MeasurementListViewModel
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.app_name
import com.mobileppgimu.resources.disclaimer
import com.mobileppgimu.resources.experiment_title
import com.mobileppgimu.resources.home_about
import com.mobileppgimu.resources.home_baseline
import com.mobileppgimu.resources.home_description
import com.mobileppgimu.resources.home_headline
import com.mobileppgimu.resources.home_history
import com.mobileppgimu.resources.home_last_measurement
import com.mobileppgimu.resources.home_no_measurement
import com.mobileppgimu.resources.home_start
import com.mobileppgimu.resources.result_date
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomeScreen(
    viewModel: MeasurementListViewModel,
    onStartMeasurement: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBaseline: () -> Unit,
    onOpenExperiments: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()
    val latest = measurements?.firstOrNull()

    AppScreen(title = stringResource(Res.string.app_name)) {
        Text(stringResource(Res.string.home_headline), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(Res.string.home_description), style = MaterialTheme.typography.bodyLarge)

        Button(onClick = onStartMeasurement, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.home_start))
        }
        OutlinedButton(onClick = onOpenHistory, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.home_history))
        }
        OutlinedButton(onClick = onOpenBaseline, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.home_baseline))
        }

        InfoCard(stringResource(Res.string.home_last_measurement)) {
            if (latest == null) {
                Text(stringResource(Res.string.home_no_measurement))
            } else {
                LabeledValue(stringResource(Res.string.result_date), formatDateTime(latest.timestampMillis))
                MeasurementSummary(latest)
            }
        }

        TextButton(onClick = onOpenExperiments, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.experiment_title))
        }
        TextButton(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.home_about))
        }
        Text(
            stringResource(Res.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
