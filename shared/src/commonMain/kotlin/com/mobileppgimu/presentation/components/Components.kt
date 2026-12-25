package com.mobileppgimu.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.action_back
import com.mobileppgimu.resources.action_dismiss
import com.mobileppgimu.resources.label_bpm
import com.mobileppgimu.resources.label_rmssd
import com.mobileppgimu.resources.label_sqi
import com.mobileppgimu.resources.value_bpm
import com.mobileppgimu.resources.value_ms
import com.mobileppgimu.resources.value_not_measured
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Bütün ekranların ortak iskeleti: başlık, isteğe bağlı geri butonu ve kaydırılabilir içerik. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) {
                        TextButton(onClick = onBack) { Text(stringResource(Res.string.action_back)) }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** Başlıklı bilgi kartı. */
@Composable
fun InfoCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

/** "Etiket ........ değer" satırı. */
@Composable
fun LabeledValue(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
    }
}

/** Değeri birimiyle biçimlendirir; değer yoksa 0 yerine "Ölçülemedi" yazar. */
@Composable
fun measuredValueText(value: Double?, format: StringResource): String =
    if (value == null) {
        stringResource(Res.string.value_not_measured)
    } else {
        stringResource(format, value.roundToInt())
    }

private val dateTimeFormat = LocalDateTime.Format {
    day()
    char('.')
    monthNumber()
    char('.')
    year()
    char(' ')
    hour()
    char(':')
    minute()
}

/** Telefonun saat diliminde "25.12.2026 14:05" biçimi. */
fun formatDateTime(timestampMillis: Long, zone: TimeZone = TimeZone.currentSystemDefault()): String =
    Instant.fromEpochMilliseconds(timestampMillis).toLocalDateTime(zone).format(dateTimeFormat)

/** Geri alınamayan işlemlerden önce onay ister. */
@Composable
fun ConfirmDialog(text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_dismiss)) } },
    )
}

/** Ana ekrandaki son ölçüm ve geçmiş listesi aynı özeti kullanır. */
@Composable
fun MeasurementSummary(result: MeasurementResult) {
    LabeledValue(stringResource(Res.string.label_bpm), measuredValueText(result.bpm, Res.string.value_bpm))
    LabeledValue(stringResource(Res.string.label_rmssd), measuredValueText(result.rmssdMs, Res.string.value_ms))
    LabeledValue(
        stringResource(Res.string.label_sqi),
        result.signalQualityScore?.roundToInt()?.toString()
            ?: stringResource(Res.string.value_not_measured),
    )
}
