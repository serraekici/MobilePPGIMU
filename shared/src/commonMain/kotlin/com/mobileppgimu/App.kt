package com.mobileppgimu

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mobileppgimu.domain.model.BaselineProfile
import com.mobileppgimu.presentation.about.AboutScreen
import com.mobileppgimu.presentation.baseline.BaselineScreen
import com.mobileppgimu.presentation.history.HistoryScreen
import com.mobileppgimu.presentation.history.MeasurementListViewModel
import com.mobileppgimu.presentation.home.HomeScreen
import com.mobileppgimu.presentation.measurement.LiveMeasurementScreen
import com.mobileppgimu.presentation.measurement.MeasurementViewModel
import com.mobileppgimu.presentation.measurement.PreparationScreen
import com.mobileppgimu.presentation.theme.AppTheme
import com.mobileppgimu.sensor.MotionSensors
import com.mobileppgimu.sensor.PpgCamera
import kotlinx.serialization.Serializable

// Ekran adresleri. Metin yerine tip kullanıldığı için yanlış yazılan bir adres derlenmez.
@Serializable
private object HomeRoute

@Serializable
private object PreparationRoute

@Serializable
private object LiveMeasurementRoute

@Serializable
private object HistoryRoute

@Serializable
private object BaselineRoute

@Serializable
private object AboutRoute

/**
 * Android ve iOS'un ortak giriş noktası: tema ve ekranlar arası geçiş haritası.
 * [camera] ve [motionSensors] platforma özel olduğu için dışarıdan verilir.
 */
@Composable
fun App(camera: PpgCamera, motionSensors: MotionSensors) {
    AppTheme {
        val navController = rememberNavController()
        val config = AppContainer.config
        val goBack: () -> Unit = { navController.navigateUp() }

        NavHost(navController = navController, startDestination = HomeRoute) {
            composable<HomeRoute> {
                val viewModel = viewModel { MeasurementListViewModel(AppContainer.measurementRepository) }
                HomeScreen(
                    viewModel = viewModel,
                    onStartMeasurement = { navController.open(PreparationRoute) },
                    onOpenHistory = { navController.open(HistoryRoute) },
                    onOpenBaseline = { navController.open(BaselineRoute) },
                    onOpenAbout = { navController.open(AboutRoute) },
                )
            }
            composable<PreparationRoute> {
                PreparationScreen(
                    durationSeconds = config.durationSeconds,
                    hasCamera = camera.hasRearCamera,
                    hasFlash = camera.hasFlash,
                    hasAccelerometer = motionSensors.hasAccelerometer,
                    hasGyroscope = motionSensors.hasGyroscope,
                    onBegin = { navController.open(LiveMeasurementRoute) },
                    onBack = goBack,
                )
            }
            composable<LiveMeasurementRoute> {
                LiveMeasurementScreen(
                    viewModel = viewModel { MeasurementViewModel(camera, motionSensors, config) },
                    durationSeconds = config.durationSeconds,
                    onHome = { navController.popBackStack(HomeRoute, inclusive = false) },
                    onBack = goBack,
                )
            }
            composable<HistoryRoute> {
                val viewModel = viewModel { MeasurementListViewModel(AppContainer.measurementRepository) }
                HistoryScreen(viewModel = viewModel, onBack = goBack)
            }
            composable<BaselineRoute> {
                BaselineScreen(
                    profile = BaselineProfile.Empty,
                    requiredCount = config.requiredBaselineMeasurements,
                    onBack = goBack,
                )
            }
            composable<AboutRoute> {
                AboutScreen(onBack = goBack)
            }
        }
    }
}

/** Butona art arda basılırsa aynı ekranın üst üste açılmasını engeller. */
private fun NavHostController.open(route: Any) {
    navigate(route) { launchSingleTop = true }
}
