package com.mobileppgimu.presentation.measurement

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.live_cancel
import com.mobileppgimu.resources.live_finger
import com.mobileppgimu.resources.live_motion
import com.mobileppgimu.resources.live_not_ready
import com.mobileppgimu.resources.live_not_ready_title
import com.mobileppgimu.resources.live_quality
import com.mobileppgimu.resources.live_signal
import com.mobileppgimu.resources.live_signal_empty
import com.mobileppgimu.resources.live_status_title
import com.mobileppgimu.resources.live_title
import com.mobileppgimu.resources.value_no_data
import com.mobileppgimu.resources.value_seconds
import org.jetbrains.compose.resources.stringResource

/**
 * Canlı ölçüm ekranının Faz 1 iskeleti.
 *
 * Kamera henüz bağlı olmadığı için geri sayım bilerek ilerlemez ve sahte bir sinyal çizilmez;
 * ekran bunu kullanıcıya açıkça söyler.
 */
@Composable
fun LiveMeasurementScreen(durationSeconds: Int, onCancel: () -> Unit, onBack: () -> Unit) {
    val noData = stringResource(Res.string.value_no_data)

    AppScreen(title = stringResource(Res.string.live_title), onBack = onBack) {
        Text(
            stringResource(Res.string.value_seconds, durationSeconds),
            style = MaterialTheme.typography.displayMedium,
        )
        LinearProgressIndicator(progress = { 0f }, modifier = Modifier.fillMaxWidth())

        InfoCard(stringResource(Res.string.live_not_ready_title)) {
            Text(stringResource(Res.string.live_not_ready))
        }
        InfoCard(stringResource(Res.string.live_signal)) {
            Text(stringResource(Res.string.live_signal_empty))
        }
        InfoCard(stringResource(Res.string.live_status_title)) {
            LabeledValue(stringResource(Res.string.live_finger), noData)
            LabeledValue(stringResource(Res.string.live_motion), noData)
            LabeledValue(stringResource(Res.string.live_quality), noData)
        }
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.live_cancel))
        }
    }
}
