package com.mobileppgimu.sensor

import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.signal.preprocessing.YuvImage
import com.mobileppgimu.signal.preprocessing.YuvRoiAverager
import com.mobileppgimu.signal.synchronization.CameraClockAligner
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.plus
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.AVFoundation.AVCaptureExposureModeContinuousAutoExposure
import platform.AVFoundation.AVCaptureExposureModeLocked
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPreset352x288
import platform.AVFoundation.AVCaptureTorchModeOff
import platform.AVFoundation.AVCaptureTorchModeOn
import platform.AVFoundation.AVCaptureVideoDataOutput
import platform.AVFoundation.AVCaptureVideoDataOutputSampleBufferDelegateProtocol
import platform.AVFoundation.AVCaptureWhiteBalanceModeContinuousAutoWhiteBalance
import platform.AVFoundation.AVCaptureWhiteBalanceModeLocked
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.defaultDeviceWithDeviceType
import platform.AVFoundation.exposureMode
import platform.AVFoundation.hasTorch
import platform.AVFoundation.isExposureModeSupported
import platform.AVFoundation.isWhiteBalanceModeSupported
import platform.AVFoundation.setExposureMode
import platform.AVFoundation.setTorchMode
import platform.AVFoundation.setWhiteBalanceMode
import platform.CoreMedia.CMSampleBufferGetImageBuffer
import platform.CoreMedia.CMSampleBufferGetPresentationTimeStamp
import platform.CoreMedia.CMSampleBufferRef
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreVideo.CVPixelBufferGetBaseAddressOfPlane
import platform.CoreVideo.CVPixelBufferGetBytesPerRowOfPlane
import platform.CoreVideo.CVPixelBufferGetHeight
import platform.CoreVideo.CVPixelBufferGetHeightOfPlane
import platform.CoreVideo.CVPixelBufferGetWidth
import platform.CoreVideo.CVPixelBufferLockBaseAddress
import platform.CoreVideo.CVPixelBufferUnlockBaseAddress
import platform.CoreVideo.kCVPixelBufferLock_ReadOnly
import platform.CoreVideo.kCVPixelBufferPixelFormatTypeKey
import platform.CoreVideo.kCVPixelFormatType_420YpCbCr8BiPlanarFullRange
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSProcessInfo
import platform.darwin.NSObject
import platform.darwin.dispatch_queue_create

/**
 * [PpgCamera] sözleşmesinin iOS (AVFoundation) uygulaması.
 *
 * DOĞRULANMADI: Windows'ta yalnızca derlenebildi. Gerçek iPhone'da hiç çalıştırılmadı.
 */
@OptIn(ExperimentalForeignApi::class)
class AvFoundationPpgCamera : PpgCamera {
    private val device: AVCaptureDevice? = AVCaptureDevice.defaultDeviceWithDeviceType(
        AVCaptureDeviceTypeBuiltInWideAngleCamera,
        AVMediaTypeVideo,
        AVCaptureDevicePositionBack,
    )

    override val hasRearCamera: Boolean = device != null
    override val hasFlash: Boolean = device?.hasTorch == true

    override fun frames(): Flow<PpgFrame> = callbackFlow {
        val device = device ?: throw PpgCameraException(MeasurementError.NO_CAMERA)
        if (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo) != AVAuthorizationStatusAuthorized) {
            throw CameraPermissionException()
        }
        val input = AVCaptureDeviceInput.deviceInputWithDevice(device, null)
            ?: throw PpgCameraException(MeasurementError.CAMERA_FAILED)
        val output = AVCaptureVideoDataOutput().apply {
            videoSettings = mapOf(
                CFBridgingRelease(CFBridgingRetain(kCVPixelBufferPixelFormatTypeKey)) to
                    kCVPixelFormatType_420YpCbCr8BiPlanarFullRange,
            )
            alwaysDiscardsLateVideoFrames = true
        }
        val session = AVCaptureSession()
        val delegate = FrameDelegate(channel)

        session.beginConfiguration()
        // Ortalama renk için yüksek çözünürlük gerekmez.
        if (session.canSetSessionPreset(AVCaptureSessionPreset352x288)) {
            session.sessionPreset = AVCaptureSessionPreset352x288
        }
        if (!session.canAddInput(input) || !session.canAddOutput(output)) {
            throw PpgCameraException(MeasurementError.CAMERA_FAILED)
        }
        session.addInput(input)
        session.addOutput(output)
        session.commitConfiguration()
        output.setSampleBufferDelegate(delegate, dispatch_queue_create("ppg-frames", null))

        try {
            session.startRunning()
            if (hasFlash) {
                val changed = device.configure { setTorchMode(AVCaptureTorchModeOn) }
                if (!changed) throw PpgCameraException(MeasurementError.TORCH_FAILED)
            }
            awaitClose()
        } finally {
            // Tamamlanma, iptal ve hata yollarının hepsi buradan geçer.
            if (hasFlash) device.configure { setTorchMode(AVCaptureTorchModeOff) }
            setExposureLocked(false)
            output.setSampleBufferDelegate(null, null)
            session.stopRunning()
        }
    }.flowOn(Dispatchers.IO) // startRunning ana iş parçacığını bekletir.

    override fun setExposureLocked(locked: Boolean) {
        val exposure =
            if (locked) AVCaptureExposureModeLocked else AVCaptureExposureModeContinuousAutoExposure
        val whiteBalance =
            if (locked) AVCaptureWhiteBalanceModeLocked else AVCaptureWhiteBalanceModeContinuousAutoWhiteBalance
        device?.configure {
            if (isExposureModeSupported(exposure)) setExposureMode(exposure)
            if (isWhiteBalanceModeSupported(whiteBalance)) setWhiteBalanceMode(whiteBalance)
        }
    }

    /** iOS'ta kamera ayarı ancak aygıt kilitliyken değiştirilebilir. */
    private fun AVCaptureDevice.configure(change: AVCaptureDevice.() -> Unit): Boolean {
        if (!lockForConfiguration(null)) return false
        change()
        unlockForConfiguration()
        return true
    }
}

@OptIn(ExperimentalForeignApi::class)
private class FrameDelegate(private val frames: SendChannel<PpgFrame>) :
    NSObject(), AVCaptureVideoDataOutputSampleBufferDelegateProtocol {
    private val averager = YuvRoiAverager()
    private val clock = CameraClockAligner()

    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputSampleBuffer: CMSampleBufferRef?,
        fromConnection: AVCaptureConnection,
    ) {
        val buffer = CMSampleBufferGetImageBuffer(didOutputSampleBuffer) ?: return
        // Kamera ve Core Motion aynı saati kullanır: açılıştan beri geçen, uykuda duran süre. Yine de doğrulanır.
        val now = secondsToNanos(NSProcessInfo.processInfo.systemUptime)
        val timestamp = clock.align(
            cameraTimestamp = secondsToNanos(CMTimeGetSeconds(CMSampleBufferGetPresentationTimeStamp(didOutputSampleBuffer))),
            sensorClockNow = now,
            monotonicNow = now,
        )

        CVPixelBufferLockBaseAddress(buffer, kCVPixelBufferLock_ReadOnly)
        try {
            val yAddress = CVPixelBufferGetBaseAddressOfPlane(buffer, 0u)?.reinterpret<ByteVar>() ?: return
            val uvAddress = CVPixelBufferGetBaseAddressOfPlane(buffer, 1u)?.reinterpret<ByteVar>() ?: return
            val yStride = CVPixelBufferGetBytesPerRowOfPlane(buffer, 0u).toInt()
            val uvStride = CVPixelBufferGetBytesPerRowOfPlane(buffer, 1u).toInt()
            val uvBytes = uvStride * CVPixelBufferGetHeightOfPlane(buffer, 1u).toInt()
            val color = averager.average(
                YuvImage(
                    width = CVPixelBufferGetWidth(buffer).toInt(),
                    height = CVPixelBufferGetHeight(buffer).toInt(),
                    y = yAddress.readBytes(yStride * CVPixelBufferGetHeightOfPlane(buffer, 0u).toInt()),
                    // U ve V tek düzlemde UVUV… biçiminde iç içedir; V bir bayt sonra başlar.
                    u = uvAddress.readBytes(uvBytes),
                    v = (uvAddress + 1)!!.readBytes(uvBytes - 1),
                    yRowStride = yStride,
                    yPixelStride = 1,
                    uvRowStride = uvStride,
                    uvPixelStride = 2,
                ),
            )
            frames.trySend(
                PpgFrame(
                    sample = PpgSample(timestamp, color.red, color.green, color.blue),
                    saturatedFraction = color.saturatedFraction,
                    clockAligned = clock.isAligned,
                ),
            )
        } finally {
            CVPixelBufferUnlockBaseAddress(buffer, kCVPixelBufferLock_ReadOnly)
        }
    }
}

internal fun secondsToNanos(seconds: Double): Long = (seconds * 1e9).toLong()