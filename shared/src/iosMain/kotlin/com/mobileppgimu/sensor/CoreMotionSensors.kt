package com.mobileppgimu.sensor

import com.mobileppgimu.domain.model.AccelerometerSample
import com.mobileppgimu.domain.model.GyroscopeSample
import com.mobileppgimu.domain.model.MotionSample
import com.mobileppgimu.domain.model.Vector3
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSOperationQueue

/**
 * [MotionSensors] sözleşmesinin iOS (Core Motion) uygulaması.
 *
 * DOĞRULANMADI: Windows'ta yalnızca derlenebildi. Gerçek iPhone'da hiç çalıştırılmadı.
 */
@OptIn(ExperimentalForeignApi::class)
class CoreMotionSensors(private val targetHz: Int) : MotionSensors {
    private val manager = CMMotionManager()

    override val hasAccelerometer: Boolean = manager.accelerometerAvailable
    override val hasGyroscope: Boolean = manager.gyroAvailable

    override fun samples(): Flow<MotionSample> = callbackFlow {
        if (!hasAccelerometer && !hasGyroscope) {
            close()
            return@callbackFlow
        }
        val queue = NSOperationQueue()
        if (hasAccelerometer) {
            manager.accelerometerUpdateInterval = 1.0 / targetHz
            manager.startAccelerometerUpdatesToQueue(queue) { data, _ ->
                data?.acceleration?.useContents {
                    // iOS ivmeyi g cinsinden verir; ortak kod m/s² bekler.
                    val vector = Vector3(x * STANDARD_GRAVITY, y * STANDARD_GRAVITY, z * STANDARD_GRAVITY)
                    trySend(AccelerometerSample(secondsToNanos(data.timestamp), vector))
                }
            }
        }
        if (hasGyroscope) {
            manager.gyroUpdateInterval = 1.0 / targetHz
            manager.startGyroUpdatesToQueue(queue) { data, _ ->
                data?.rotationRate?.useContents {
                    trySend(GyroscopeSample(secondsToNanos(data.timestamp), Vector3(x, y, z)))
                }
            }
        }
        awaitClose {
            manager.stopAccelerometerUpdates()
            manager.stopGyroUpdates()
        }
    }

    private companion object {
        const val STANDARD_GRAVITY = 9.80665
    }
}