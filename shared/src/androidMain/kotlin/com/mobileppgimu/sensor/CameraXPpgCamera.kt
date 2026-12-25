package com.mobileppgimu.sensor

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.os.SystemClock
import android.util.Range
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.presentation.platform.hasCameraPermission
import com.mobileppgimu.signal.preprocessing.YuvImage
import com.mobileppgimu.signal.preprocessing.YuvRoiAverager
import com.mobileppgimu.signal.synchronization.CameraClockAligner
import java.nio.ByteBuffer
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

/** [PpgCamera] sözleşmesinin CameraX uygulaması. */
@OptIn(ExperimentalCamera2Interop::class)
class CameraXPpgCamera(context: Context, private val targetFps: Int) : PpgCamera {
    private val appContext = context.applicationContext

    // Özellikler kamerayı açmadan ve izin gerekmeden okunabilir.
    private val rearCamera: CameraCharacteristics? = findRearCamera()

    // Yalnızca akış açıkken doludur; akış da setExposureLocked da ana iş parçacığında çalışır.
    private var openCamera: Camera? = null

    override val hasRearCamera: Boolean = rearCamera != null
    override val hasFlash: Boolean = rearCamera?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

    override fun frames(): Flow<PpgFrame> = callbackFlow {
        if (!hasRearCamera) throw PpgCameraException(MeasurementError.NO_CAMERA)
        if (!appContext.hasCameraPermission()) throw CameraPermissionException()

        val provider = ProcessCameraProvider.awaitInstance(appContext)
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val lifecycle = CameraLifecycle()
        val analysis = buildAnalysis()
        val extractor = FrameExtractor()

        analysis.setAnalyzer(analysisExecutor) { image ->
            // Kare kapatılmazsa CameraX yenisini göndermez; `use` hata olsa bile kapatır.
            val frame = image.use { runCatching { extractor.extract(it) } }
            frame.onSuccess { trySend(it) }.onFailure { close(it) }
        }

        try {
            val camera = try {
                provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, analysis)
            } catch (error: IllegalArgumentException) {
                throw PpgCameraException(MeasurementError.CAMERA_FAILED, error)
            }
            openCamera = camera
            camera.cameraInfo.cameraState.observe(lifecycle) { state ->
                state.error?.let { close(PpgCameraException(it.toMeasurementError(), it.cause)) }
            }
            lifecycle.start()
            if (hasFlash) {
                turnOnTorch(camera) { cause -> close(PpgCameraException(MeasurementError.TORCH_FAILED, cause)) }
            }
            awaitClose()
        } finally {
            // Tamamlanma, iptal ve hata yollarının hepsi buradan geçer.
            openCamera = null
            analysis.clearAnalyzer()
            provider.unbind(analysis) // Kamerayla birlikte flaşı da kapatır.
            lifecycle.stop()
            analysisExecutor.shutdown()
        }
    }.flowOn(Dispatchers.Main.immediate) // CameraX bağlama işlemi ana iş parçacığı ister.

    override fun setExposureLocked(locked: Boolean) {
        val camera = openCamera ?: return
        val options = CaptureRequestOptions.Builder().apply {
            if (rearCamera?.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE) == true) {
                setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, locked)
            }
            if (rearCamera?.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE) == true) {
                setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, locked)
            }
        }.build()
        Camera2CameraControl.from(camera.cameraControl).setCaptureRequestOptions(options)
    }

    private fun findRearCamera(): CameraCharacteristics? {
        val manager = appContext.getSystemService(CameraManager::class.java) ?: return null
        return try {
            manager.cameraIdList.asSequence()
                .map(manager::getCameraCharacteristics)
                .firstOrNull { it.get(CameraCharacteristics.LENS_FACING) == CameraMetadata.LENS_FACING_BACK }
        } catch (_: CameraAccessException) {
            null // Kamera servisi yanıt vermiyor; ekran "kamera yok" durumunu gösterir.
        }
    }

    private fun buildAnalysis(): ImageAnalysis {
        val builder = ImageAnalysis.Builder()
            // Ortalama renk için yüksek çözünürlük gerekmez; küçük görüntü işlem yükünü azaltır.
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(320, 240),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build(),
            )
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            // İşlem gecikirse eski kareler birikmez, en yenisi alınır. Kayıp, zaman damgalarında görünür.
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        chooseFpsRange()?.let { range ->
            Camera2Interop.Extender(builder)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, range)
        }
        return builder.build()
    }

    /**
     * Üst sınırı hedefe eşit olan aralıklardan alt sınırı en yüksek olanı seçer. (30, 30) varsa kamera
     * karanlıkta kare hızını düşüremez. Uygun aralık yoksa kameranın varsayılanı kalır.
     */
    private fun chooseFpsRange(): Range<Int>? =
        rearCamera?.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?.filter { it.upper == targetFps }
            ?.maxByOrNull { it.lower }

    private fun turnOnTorch(camera: Camera, onFailure: (Throwable) -> Unit) {
        val result = camera.cameraControl.enableTorch(true)
        result.addListener(
            {
                try {
                    result.get()
                } catch (error: ExecutionException) {
                    val cause = error.cause ?: error
                    // Flaş açılmadan ölçüm iptal edildiyse bu bir arıza değildir.
                    if (cause !is CameraControl.OperationCanceledException) onFailure(cause)
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    private fun CameraState.StateError.toMeasurementError(): MeasurementError = when (code) {
        CameraState.ERROR_CAMERA_IN_USE, CameraState.ERROR_MAX_CAMERAS_IN_USE -> MeasurementError.CAMERA_IN_USE
        else -> MeasurementError.CAMERA_FAILED
    }
}

/** CameraX kamerayı bir yaşam döngüsüne bağlar. Bu sınıf onu ekrana değil, kare akışına bağlı kılar. */
private class CameraLifecycle : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle = registry

    fun start() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        // Hiç başlamamış (INITIALIZED) bir döngü doğrudan DESTROYED yapılamaz.
        if (registry.currentState == Lifecycle.State.INITIALIZED) registry.currentState = Lifecycle.State.CREATED
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/** Android'in [ImageProxy] nesnesini platformdan bağımsız [PpgFrame] değerine çevirir. */
private class FrameExtractor {
    private val averager = YuvRoiAverager()
    private val clock = CameraClockAligner()

    // Saniyede 30 kez yeni dizi ayırmamak için tamponlar yeniden kullanılır.
    private var y = ByteArray(0)
    private var u = ByteArray(0)
    private var v = ByteArray(0)

    fun extract(image: ImageProxy): PpgFrame {
        val timestamp = clock.align(
            cameraTimestamp = image.imageInfo.timestamp,
            sensorClockNow = SystemClock.elapsedRealtimeNanos(),
            monotonicNow = System.nanoTime(),
        )
        val (yPlane, uPlane, vPlane) = image.planes
        y = yPlane.buffer.copyInto(y)
        u = uPlane.buffer.copyInto(u)
        v = vPlane.buffer.copyInto(v)

        val color = averager.average(
            YuvImage(
                width = image.width,
                height = image.height,
                y = y,
                u = u,
                v = v,
                yRowStride = yPlane.rowStride,
                yPixelStride = yPlane.pixelStride,
                uvRowStride = uPlane.rowStride,
                uvPixelStride = uPlane.pixelStride,
            ),
        )
        return PpgFrame(
            sample = PpgSample(timestamp, color.red, color.green, color.blue),
            saturatedFraction = color.saturatedFraction,
            clockAligned = clock.isAligned,
        )
    }

    private fun ByteBuffer.copyInto(target: ByteArray): ByteArray {
        rewind()
        val array = if (target.size >= remaining()) target else ByteArray(remaining())
        get(array, 0, remaining())
        return array
    }
}
