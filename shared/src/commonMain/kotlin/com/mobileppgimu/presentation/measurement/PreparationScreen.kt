package com.mobileppgimu.presentation.measurement

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.presentation.components.LabeledValue
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.preparation_begin
import com.mobileppgimu.resources.preparation_duration
import com.mobileppgimu.resources.preparation_finger
import com.mobileppgimu.resources.preparation_finger_title
import com.mobileppgimu.resources.preparation_permission
import com.mobileppgimu.resources.preparation_permission_pending
import com.mobileppgimu.resources.preparation_status_title
import com.mobileppgimu.resources.preparation_still
import com.mobileppgimu.resources.preparation_still_title
import com.mobileppgimu.resources.preparation_title
import com.mobileppgimu.resources.value_seconds
import org.jetbrains.compose.resources.stringResource

@Composable
fun PreparationScreen(durationSeconds: Int, onBegin: () -> Unit, onBack: () -> Unit) {
    AppScreen(title = stringResource(Res.string.preparation_title), onBack = onBack) {
        InfoCard(stringResource(Res.string.preparation_finger_title)) {
            Text(stringResource(Res.string.preparation_finger))
        }
        InfoCard(stringResource(Res.string.preparation_still_title)) {
            Text(stringResource(Res.string.preparation_still))
        }
        InfoCard(stringResource(Res.string.preparation_status_title)) {
            LabeledValue(
                stringResource(Res.string.preparation_duration),
                stringResource(Res.string.value_seconds, durationSeconds),
            )
            LabeledValue(
                stringResource(Res.string.preparation_permission),
                stringResource(Res.string.preparation_permission_pending),
            )
        }
        Button(onClick = onBegin, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.preparation_begin))
        }
    }
}
