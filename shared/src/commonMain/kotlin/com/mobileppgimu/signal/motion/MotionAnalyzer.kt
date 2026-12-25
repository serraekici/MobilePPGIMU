package com.mobileppgimu.signal.motion

import com.mobileppgimu.domain.model.AccelerometerSample
import com.mobileppgimu.domain.model.GyroscopeSample
import com.mobileppgimu.domain.model.MotionAnalysisResult
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.MotionSample
import com.mobileppgimu.domain.model.MotionThresholds
import com.mobileppgimu.domain.model.Vector3
import kotlin.math.sqrt

/**
 * Hareketsiz duran ivmeölçer 0 değil, yaklaşık 9,81 m/s² (yer çekimi) gösterir. Yer çekimi yavaş değiştiği
 * için alçak geçiren bir süzgeçle tahmin edilir ve ölçülen ivmeden çıkarılır:
 * ```
 * α = Δt / (τ + Δt)
 * yerÇekimi += α (ölçülen − yerÇekimi)
 * doğrusal = ölçülen − yerÇekimi
 * ```
 * Başlangıç değeri ilk yarım saniyenin ortalamasıdır; böylece süzgecin oturması beklenmez.
 */
fun removeGravity(
    samples: List<AccelerometerSample>,
    timeConstantSeconds: Double = 0.5,
): List<AccelerometerSample> {
    if (samples.isEmpty()) return emptyList()
    val start = samples.first().timestampNanos
    val initial = samples.takeWhile { it.timestampNanos - start <= 500_000_000L }.map { it.acceleration }
    var gx = initial.sumOf { it.x } / initial.size
    var gy = initial.sumOf { it.y } / initial.size
    var gz = initial.sumOf { it.z } / initial.size
    var previous = start

    return samples.map { sample ->
        val dt = (sample.timestampNanos - previous) / 1e9
        previous = sample.timestampNanos
        val alpha = dt / (timeConstantSeconds + dt)
        val (x, y, z) = sample.acceleration
        gx += alpha * (x - gx)
        gy += alpha * (y - gy)
        gz += alpha * (z - gz)
        AccelerometerSample(sample.timestampNanos, Vector3(x - gx, y - gy, z - gz))
    }
}

/** Hareketi düşük, orta veya yüksek olarak sınıflandırır. Eşikler deneysel tasarım tercihidir. */
class MotionAnalyzer(private val thresholds: MotionThresholds) {
    /** Zaman sırasındaki ham sensör örneklerini değerlendirir. Örnek yoksa `null` döner. */
    fun analyze(samples: List<MotionSample>): MotionAnalysisResult? = analyzeLinear(
        acceleration = removeGravity(samples.filterIsInstance<AccelerometerSample>()),
        rotation = samples.filterIsInstance<GyroscopeSample>(),
    )

    /** Yer çekimi önceden çıkarılmış ivmeyle çalışır. */
    fun analyzeLinear(
        acceleration: List<AccelerometerSample>,
        rotation: List<GyroscopeSample>,
    ): MotionAnalysisResult? {
        val accelerationRms = rms(acceleration.map { it.acceleration })
        val rotationRms = rms(rotation.map { it.angularVelocity })
        if (accelerationRms == null && rotationRms == null) return null

        fun atLeast(acceleration: Double, rotation: Double) =
            (accelerationRms ?: 0.0) >= acceleration || (rotationRms ?: 0.0) >= rotation

        return MotionAnalysisResult(
            level = when {
                atLeast(thresholds.highAcceleration, thresholds.highRotation) -> MotionLevel.HIGH
                atLeast(thresholds.moderateAcceleration, thresholds.moderateRotation) -> MotionLevel.MODERATE
                else -> MotionLevel.LOW
            },
            accelerationRms = accelerationRms,
            rotationRms = rotationRms,
            intensity = maxOf(
                (accelerationRms ?: 0.0) / thresholds.highAcceleration,
                (rotationRms ?: 0.0) / thresholds.highRotation,
            ),
        )
    }

    /** Vektör büyüklüklerinin karesel ortalamasının karekökü. */
    private fun rms(vectors: List<Vector3>): Double? =
        if (vectors.isEmpty()) null else sqrt(vectors.sumOf { it.x * it.x + it.y * it.y + it.z * it.z } / vectors.size)
}
