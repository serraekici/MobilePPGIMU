package com.mobileppgimu.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import com.mobileppgimu.domain.model.AccelerometerSample
import com.mobileppgimu.domain.model.GyroscopeSample
import com.mobileppgimu.domain.model.MotionSample
import com.mobileppgimu.domain.model.Vector3
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** [MotionSensors] sözleşmesinin Android SensorManager uygulaması. */
class AndroidMotionSensors(context: Context, private val targetHz: Int) : MotionSensors {
    private val manager = context.applicationContext.getSystemService(SensorManager::class.java)
    private val accelerometer = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope = manager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    override val hasAccelerometer = accelerometer != null
    override val hasGyroscope = gyroscope != null

    override fun samples(): Flow<MotionSample> = callbackFlow {
        val sensors = listOfNotNull(accelerometer, gyroscope)
        if (manager == null || sensors.isEmpty()) {
            close()
            return@callbackFlow
        }
        // Sensör olayları arayüzü yavaşlatmasın diye ayrı bir iş parçacığında alınır.
        val thread = HandlerThread("motion-sensors").apply { start() }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                val vector = Vector3(x.toDouble(), y.toDouble(), z.toDouble())
                trySend(
                    if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        AccelerometerSample(event.timestamp, vector)
                    } else {
                        GyroscopeSample(event.timestamp, vector)
                    },
                )
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        // İstenen aralık yalnızca bir ipucudur; gerçek hız zaman damgalarından hesaplanır.
        val periodMicros = 1_000_000 / targetHz
        sensors.forEach { manager.registerListener(listener, it, periodMicros, Handler(thread.looper)) }

        awaitClose {
            manager.unregisterListener(listener)
            thread.quitSafely()
        }
    }
}
