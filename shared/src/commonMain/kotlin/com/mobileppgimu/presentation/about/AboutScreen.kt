package com.mobileppgimu.presentation.about

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.mobileppgimu.presentation.components.AppScreen
import com.mobileppgimu.presentation.components.InfoCard
import com.mobileppgimu.resources.Res
import com.mobileppgimu.resources.about_how
import com.mobileppgimu.resources.about_how_title
import com.mobileppgimu.resources.about_imu
import com.mobileppgimu.resources.about_imu_title
import com.mobileppgimu.resources.about_limits
import com.mobileppgimu.resources.about_limits_title
import com.mobileppgimu.resources.about_ppg
import com.mobileppgimu.resources.about_ppg_title
import com.mobileppgimu.resources.about_privacy
import com.mobileppgimu.resources.about_privacy_title
import com.mobileppgimu.resources.about_prv
import com.mobileppgimu.resources.about_prv_title
import com.mobileppgimu.resources.about_sources
import com.mobileppgimu.resources.about_sources_title
import com.mobileppgimu.resources.about_sqi
import com.mobileppgimu.resources.about_sqi_title
import com.mobileppgimu.resources.about_title
import org.jetbrains.compose.resources.stringResource

private val sections = listOf(
    Res.string.about_ppg_title to Res.string.about_ppg,
    Res.string.about_imu_title to Res.string.about_imu,
    Res.string.about_prv_title to Res.string.about_prv,
    Res.string.about_sqi_title to Res.string.about_sqi,
    Res.string.about_how_title to Res.string.about_how,
    Res.string.about_limits_title to Res.string.about_limits,
    Res.string.about_privacy_title to Res.string.about_privacy,
    Res.string.about_sources_title to Res.string.about_sources,
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    AppScreen(title = stringResource(Res.string.about_title), onBack = onBack) {
        sections.forEach { (title, body) ->
            InfoCard(stringResource(title)) { Text(stringResource(body)) }
        }
    }
}
