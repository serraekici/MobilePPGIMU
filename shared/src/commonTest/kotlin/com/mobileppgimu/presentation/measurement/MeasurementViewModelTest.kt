package com.mobileppgimu.presentation.measurement

import com.mobileppgimu.FakeMeasurementRepository
import com.mobileppgimu.SyntheticSignal
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementKind
import com.mobileppgimu.domain.model.QualityLevel
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.domain.model.AccelerometerSample
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.MotionSample
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.domain.model.Vector3
import com.mobileppgimu.sensor.CameraPermissionException
import com.mobileppgimu.sensor.MotionSensors
import com.mobileppgimu.sensor.PpgCamera
import com.mobileppgimu.sensor.PpgCameraException
import com.mobileppgimu.syntheticFinger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MeasurementViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Gerçek kamera yerine geçen sahte kamera; kaç kez açıldığını ve hâlâ açık olup olmadığını izler. */
    private class FakeCamera(private val source: Flow<PpgFrame>) : PpgCamera {
        var openCount = 0
        var isOpen = false
        var lockRequested = false

        override val hasRearCamera = true
        override val hasFlash = true
        override fun frames() = source
            .onStart { openCount++; isOpen = true }
            .onCompletion { isOpen = false }

        override fun setExposureLocked(locked: Boolean) {
            lockRequested = locked
        }
    }

    /** Hareketsiz duran telefon gibi yalnızca yer çekimi üreten sahte sensör. */
    private class FakeMotion : MotionSensors {
        var isOpen = false
        override val hasAccelerometer = true
        override val hasGyroscope = false
        override fun samples(): Flow<MotionSample> = flow {
            var index = 0L
            while (true) {
                emit(AccelerometerSample(index++ * 100_000_000L, Vector3(0.0, 0.0, 9.81)))
                delay(100)
            }
        }.onStart { isOpen = true }.onCompletion { isOpen = false }
    }

    private val motion = FakeMotion()

    private val steadyFinger = flow {
        var frame = 0L
        while (true) {
            emit(syntheticFinger(frame++ * 100_000_000L))
            delay(100)
        }
    }

    /** SENTETİK kaydı kamera gibi kare kare oynatır. İlk 5 saniye kararlılık süresi içindir. */
    private fun playback(source: SyntheticSignal): Flow<PpgFrame> = flow {
        for (sample in source.recording().samples) {
            emit(PpgFrame(sample, saturatedFraction = 0.0))
            delay(33)
        }
        awaitCancellation()
    }

    private val repository = FakeMeasurementRepository()

    private fun viewModel(camera: PpgCamera, kind: MeasurementKind = MeasurementKind.NORMAL) =
        MeasurementViewModel(camera, motion, repository, MeasurementConfig(), kind, analysisDispatcher = dispatcher)

    @Test
    fun pulseIsAnalyzedAndSavedOnlyOnRequest() = runTest(dispatcher) {
        val camera = FakeCamera(playback(SyntheticSignal(heartHz = 1.2, seconds = 70)))
        val viewModel = viewModel(camera, MeasurementKind.BASELINE)
        viewModel.start()
        advanceTimeBy(30_000)
        assertEquals(QualityLevel.HIGH, viewModel.uiState.value.quality)
        advanceTimeBy(45_000)

        val result = assertIs<MeasurementState.Completed>(viewModel.uiState.value.state).result
        assertEquals(72.0, result.bpm!!, 1.0)
        assertEquals(MeasurementKind.BASELINE, result.kind)
        assertFalse(camera.isOpen)
        assertTrue(repository.results.value.isEmpty())

        viewModel.save()
        viewModel.save()
        runCurrent()
        assertEquals(listOf(result), repository.results.value)
        assertTrue(viewModel.uiState.value.isSaved)
    }

    @Test
    fun completesAndClosesCamera() = runTest(dispatcher) {
        val camera = FakeCamera(steadyFinger)
        val viewModel = viewModel(camera)
        viewModel.start()
        advanceTimeBy(10_000)
        assertIs<MeasurementState.Measuring>(viewModel.uiState.value.state)
        assertTrue(camera.isOpen && camera.lockRequested && motion.isOpen)
        assertEquals(MotionLevel.LOW, viewModel.uiState.value.motionLevel)

        advanceTimeBy(60_000)
        runCurrent()
        // Sahte parmak sabit renktir, nabız içermez; bu yüzden değer gösterilmemelidir.
        val result = assertIs<MeasurementState.PoorQuality>(viewModel.uiState.value.state).result
        assertEquals(null, result.bpm)
        assertFalse(camera.isOpen || motion.isOpen)
        assertTrue(viewModel.uiState.value.recentSamples.isNotEmpty())
    }

    @Test
    fun cancelClosesCameraAndDropsSamples() = runTest(dispatcher) {
        val camera = FakeCamera(steadyFinger)
        val viewModel = viewModel(camera)
        viewModel.start()
        advanceTimeBy(10_000)
        viewModel.cancel()
        runCurrent()
        assertEquals(MeasurementUiState(state = MeasurementState.Cancelled), viewModel.uiState.value)
        assertFalse(camera.isOpen)
    }

    @Test
    fun secondStartIsIgnoredWhileRunningButAllowedAfterCancel() = runTest(dispatcher) {
        val camera = FakeCamera(steadyFinger)
        val viewModel = viewModel(camera)
        viewModel.start()
        viewModel.start()
        advanceTimeBy(1_000)
        assertEquals(1, camera.openCount)

        viewModel.cancel()
        viewModel.start()
        advanceTimeBy(1_000)
        assertEquals(2, camera.openCount)
        assertEquals(MeasurementState.Stabilizing, viewModel.uiState.value.state)
        viewModel.cancel()
    }

    @Test
    fun failuresBecomeExplicitStates() = runTest(dispatcher) {
        suspend fun stateFor(source: Flow<PpgFrame>): MeasurementState {
            val viewModel = viewModel(FakeCamera(source))
            viewModel.start()
            advanceTimeBy(16_000)
            return viewModel.uiState.value.state
        }
        assertEquals(
            MeasurementState.Error(MeasurementError.CAMERA_IN_USE),
            stateFor(flow { throw PpgCameraException(MeasurementError.CAMERA_IN_USE) }),
        )
        assertEquals(MeasurementState.PermissionRequired, stateFor(flow { throw CameraPermissionException() }))
        assertEquals(
            MeasurementState.Error(MeasurementError.NO_FRAMES),
            stateFor(flow { awaitCancellation() }),
        )
    }

    @Test
    fun slowCameraStartIsToleratedButStalledCameraIsNot() = runTest(dispatcher) {
        val camera = FakeCamera(flow {
            delay(10_000)
            emit(syntheticFinger(0))
            awaitCancellation()
        })
        val viewModel = viewModel(camera)
        viewModel.start()
        advanceTimeBy(11_000)
        assertEquals(MeasurementState.Stabilizing, viewModel.uiState.value.state)
        advanceTimeBy(5_000)
        assertEquals(MeasurementState.Error(MeasurementError.NO_FRAMES), viewModel.uiState.value.state)
        assertFalse(camera.isOpen)
    }
}
