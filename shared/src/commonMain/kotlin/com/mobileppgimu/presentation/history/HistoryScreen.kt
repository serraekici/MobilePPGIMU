package com.mobileppgimu.presentation.history

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.MeasurementSummary
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.history_empty
import com.mobileppgimu.resources.history_empty_title
import com.mobileppgimu.resources.history_item_title
import com.mobileppgimu.resources.history_title
import org.jetbrains.compose.resources.stringResource

/** Tarih, detay ve silme işlemleri Faz 7'de veritabanıyla birlikte eklenecek. */
@Composable
fun HistoryScreen(viewModel: MeasurementListViewModel, onBack: () -> Unit) {
    val measurements by viewModel.measurements.collectAsStateWithLifecycle()

    AppScreen(title = stringResource(Res.string.history_title), onBack = onBack) {
        if (measurements.isEmpty()) {
            InfoCard(stringResource(Res.string.history_empty_title)) {
                Text(stringResource(Res.string.history_empty))
            }
        }
        measurements.forEach { result ->
            InfoCard(stringResource(Res.string.history_item_title)) { MeasurementSummary(result) }
        }
    }
}
