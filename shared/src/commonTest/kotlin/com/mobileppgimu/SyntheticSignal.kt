package com.mobileppgimu

import com.mobileppgimu.domain.model.AccelerometerSample
import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.GyroscopeSample
import com.mobileppgimu.domain.model.MotionSample
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.domain.model.Vector3
import com.mobileppgimu.signal.analysis.computeSamplingStats
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * SENTETİK PPG ve hareket üreteci. Gerçek insan verisi DEĞİLDİR. Doğru cevabı ([beats]) bilinen sinyal üreterek
 * algoritmaları sınar; gerçek parmakta aynı başarının görüleceğini kanıtlamaz.
 */
class SyntheticSignal(
    val heartHz: Double = 1.2,
    val seconds: Int = 60,
    val fps: Double = 30.0,
    /** Kare zamanlarındaki rastgele oynama (saniye). */
    val jitter: Double = 0.0,
    val noise: Double = 0.1,
    /** Solunumla nabzın hızlanıp yavaşlaması: aralıkların göreli değişimi. */
    val variability: Double = 0.0,
    val motionHz: Double = 1.75,
    /** Belirli bir andaki ivme genliği (m/s²). */
    val acceleration: (Double) -> Double = { 0.0 },
    /** Belirli bir andaki açısal hız genliği (rad/s). */
    val rotation: (Double) -> Double = { 0.0 },
    /** Birim ivme ve birim açısal hızın PPG'ye eklediği bozulma. Nabız genliği yaklaşık 2'dir. */
    val accelerationArtifact: Double = 0.0,
    val rotationArtifact: Double = 0.0,
    /** Bozulmanın hareketin karesiyle ilişkili payı. Doğrusal bir süzgeç bu kısmı silemez. */
    val nonlinearArtifact: Double = 0.0,
    val pulseAmplitude: Double = 2.0,
    val withGyroscope: Boolean = true,
    /** Kaydedilmemiş (kayıp) kareler. */
    val isLost: (Double) -> Boolean = { false },
    seed: Int = 7,
) {
    private val random = Random(seed)

    /** Atımların saniye cinsinden gerçek zamanları. */
    val beats: List<Double> = buildList {
        var time = -2.0
        while (time < seconds + 2) {
            add(time)
            time += (1 + variability * sin(2 * PI * 0.25 * time)) / heartHz
        }
    }

    private fun pulse(time: Double): Double = beats.sumOf { beat ->
        val t = time - beat
        if (t < -0.5 || t > 1.5) 0.0 else bump(t, 0.15, 0.07) + 0.35 * bump(t, 0.40, 0.10)
    }

    private fun bump(t: Double, center: Double, width: Double) = exp(-((t - center) / width).let { it * it })

    private fun gaussian(): Double = List(12) { random.nextDouble() }.sum() - 6

    private fun accelerationAt(t: Double) = acceleration(t) * sin(2 * PI * motionHz * t)
    private fun rotationAt(t: Double) = rotation(t) * sin(2 * PI * motionHz * t + 1.0)

    fun recording(contact: (Double) -> FingerContact = { FingerContact.GOOD }): PpgRecording {
        val times = List((seconds * fps).toInt() + 1) { it / fps + (random.nextDouble() - 0.5) * 2 * jitter }
            .filterNot(isLost)
        val samples = times.map { t ->
            // Işık nabızla azalır; yavaş sürüklenme (DC) ve hareket bozulması eklenir.
            val change = -pulseAmplitude * pulse(t) + 5 * sin(2 * PI * 0.05 * t) +
                accelerationArtifact * accelerationAt(t - 0.03) + rotationArtifact * rotationAt(t - 0.03) +
                nonlinearArtifact * accelerationAt(t - 0.03).let { it * it }
            PpgSample(
                timestampNanos = nanos(t),
                red = 200 + change + noise * gaussian(),
                green = 30 + 0.5 * change + noise * gaussian(),
                blue = 20 + noise * gaussian(),
            )
        }
        val motion = List(seconds * 50 + 1) { it / 50.0 }.flatMap { t ->
            listOfNotNull<MotionSample>(
                AccelerometerSample(
                    nanos(t),
                    Vector3(accelerationAt(t) + 0.02 * gaussian(), 0.3 * accelerationAt(t), 9.81 + 0.02 * gaussian()),
                ),
                if (!withGyroscope) null
                else GyroscopeSample(nanos(t), Vector3(0.005 * gaussian(), rotationAt(t), 0.005 * gaussian())),
            )
        }
        return PpgRecording(
            samples = samples,
            contacts = times.map(contact),
            stats = computeSamplingStats(samples.map { it.timestampNanos }),
            motion = motion,
        )
    }

    private fun nanos(seconds: Double) = START + (seconds * 1e9).toLong()

    private companion object {
        const val START = 5_000_000_000L
    }
}