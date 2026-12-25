package com.mobileppgimu

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.toRoute
import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.presentation.about.AboutScreen
import com.mobileppgimu.presentation.baseline.BaselineScreen
import com.mobileppgimu.presentation.experiment.ExperimentScreen
import com.mobileppgimu.presentation.experiment.ExperimentViewModel
import com.mobileppgimu.presentation.history.HistoryScreen
import com.mobileppgimu.presentation.history.MeasurementDetailScreen
import com.mobileppgimu.presentation.history.MeasurementListViewModel
import com.mobileppgimu.presentation.home.HomeScreen
import com.mobileppgimu.presentation.measurement.LiveMeasurementScreen
import com.mobileppgimu.presentation.measurement.MeasurementViewModel
import com.mobileppgimu.presentation.measurement.PreparationScreen
import com.mobileppgimu.presentation.theme.AppTheme
import kotlinx.serialization.Serializable

/** Ölçümün hangi ekrandan başlatıldığı. */
private enum class MeasurementMode { NORMAL, BASELINE, EXPERIMENT }

// Ekran adresleri. Metin yerine tip kullanıldığı için yanlış yazılan bir adres derlenmez.
@Serializable
private object HomeRoute

@Serializable
private data class PreparationRoute(val mode: MeasurementMode)

@Serializable
private data class LiveMeasurementRoute(val mode: MeasurementMode)

@Serializable
private object HistoryRoute

@Serializable
private data class MeasurementDetailRoute(val id: String)

@Serializable
private object BaselineRoute

@Serializable
private object ExperimentRoute

@Serializable
private object AboutRoute

/**
 * Android ve iOS'un ortak giriş noktası: tema ve ekranlar arası geçiş haritası.
 * Kamera, sensör ve veritabanı platforma özel olduğu için [container] dışarıdan verilir.
 */
@Composable
fun App(container: AppContainer) {
    AppTheme {
        val navController = rememberNavController()
        val config = container.config
        val camera = container.camera
        val motionSensors = container.motionSensors
        val experimentViewModel = viewModel {
            ExperimentViewModel(container.experimentRepository, config, container.deviceName)
        }
        // Geçmiş, sonuç ve referans ekranları aynı kayıt listesini paylaşır.
        val listViewModel = viewModel {
            MeasurementListViewModel(container.measurementRepository, config.requiredBaselineMeasurements)
        }
        val goBack: () -> Unit = { navController.navigateUp() }

        NavHost(navController = navController, startDestination = HomeRoute) {
            composable<HomeRoute> {
                HomeScreen(
                    viewModel = listViewModel,
                    onStartMeasurement = { navController.open(PreparationRoute(MeasurementMode.NORMAL)) },
                    onOpenHistory = { navController.open(HistoryRoute) },
                    onOpenBaseline = { navController.open(BaselineRoute) },
                    onOpenExperiments = { navController.open(ExperimentRoute) },
                    onOpenAbout = { navController.open(AboutRoute) },
                )
            }
            composable<PreparationRoute> { entry ->
                val mode = entry.toRoute<PreparationRoute>().mode
                PreparationScreen(
                    durationSeconds = config.durationSeconds,
                    hasCamera = camera.hasRearCamera,
                    hasFlash = camera.hasFlash,
                    hasAccelerometer = motionSensors.hasAccelerometer,
                    hasGyroscope = motionSensors.hasGyroscope,
                    onBegin = { navController.open(LiveMeasurementRoute(mode)) },
                    onBack = goBack,
                )
            }
            composable<LiveMeasurementRoute> { entry ->
                val mode = entry.toRoute<LiveMeasurementRoute>().mode
                val kind = if (mode == MeasurementMode.BASELINE) MeasurementKind.BASELINE else MeasurementKind.NORMAL
                val baseline by listViewModel.baseline.collectAsStateWithLifecycle()
                LiveMeasurementScreen(
                    viewModel = viewModel {
                        MeasurementViewModel(camera, motionSensors, container.measurementRepository, config, kind)
                    },
                    config = config,
                    baseline = baseline,
                    experiment = experimentViewModel.takeIf { mode == MeasurementMode.EXPERIMENT },
                    onHome = { navController.popBackStack(HomeRoute, inclusive = false) },
                    onBack = goBack,
                )
            }
            composable<HistoryRoute> {
                HistoryScreen(
                    viewModel = listViewModel,
                    onOpen = { navController.open(MeasurementDetailRoute(it)) },
                    onBack = goBack,
                )
            }
            composable<MeasurementDetailRoute> { entry ->
                MeasurementDetailScreen(listViewModel, entry.toRoute<MeasurementDetailRoute>().id, config, goBack)
            }
            composable<BaselineRoute> {
                BaselineScreen(
                    viewModel = listViewModel,
                    requiredCount = config.requiredBaselineMeasurements,
                    onStart = { navController.open(PreparationRoute(MeasurementMode.BASELINE)) },
                    onBack = goBack,
                )
            }
            composable<ExperimentRoute> {
                ExperimentScreen(
                    viewModel = experimentViewModel,
                    onStart = { navController.open(PreparationRoute(MeasurementMode.EXPERIMENT)) },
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
