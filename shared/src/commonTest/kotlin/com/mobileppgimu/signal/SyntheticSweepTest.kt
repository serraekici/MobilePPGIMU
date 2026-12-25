package com.mobileppgimu.signal

import com.mobileppgimu.SyntheticSignal
import com.mobileppgimu.domain.model.AnalysisMethod
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.signal.analysis.MeasurementAnalyzer
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Yöntemleri çok sayıda SENTETİK hareketli kayıtta çalıştırır ve özet tabloyu test çıktısına yazar.
 * Bu tablo algoritma davranışını izlemek içindir; insan ölçümü doğrulaması değildir.
 */
abstract class SyntheticSweep {
    protected fun sweep(name: String, heartRates: List<Double>, motionRates: List<Double>, firstSeed: Int) {
        val analyzer = MeasurementAnalyzer(MeasurementConfig())
        val errors = AnalysisMethod.entries.associateWith { mutableListOf<Double?>() }
        var seed = firstSeed
        for (heartHz in heartRates) {
            for (motionHz in motionRates) {
                for (amplitude in listOf(0.5, 0.9)) {
                    for (artifact in listOf(1.0, 3.0, 6.0)) {
                        val recording = SyntheticSignal(
                            heartHz = heartHz, motionHz = motionHz, variability = 0.04, noise = 0.3, jitter = 0.003,
                            acceleration = { amplitude }, rotation = { amplitude / 2 },
                            accelerationArtifact = artifact, rotationArtifact = artifact,
                            // Kayıtların yarısında doğrusal olmayan bozulma da vardır.
                            nonlinearArtifact = if (seed % 2 == 0) 0.0 else 2 * artifact,
                            seed = seed++,
                        ).recording()
                        for (method in AnalysisMethod.entries) {
                            val bpm = analyzer.analyze(recording, method).bpm
                            errors.getValue(method) += bpm?.let { abs(it - heartHz * 60) }
                        }
                    }
                }
            }
        }
        for ((method, all) in errors) {
            val valid = all.filterNotNull()
            println(
                "SENTETIK $name ${method.code}: MAE=${valid.average()} kapsama=${valid.size}/${all.size} " +
                    "hata>5BPM=${valid.count { it > 5 }}",
            )
        }
        val proposed = errors.getValue(AnalysisMethod.PROPOSED)
        val valid = proposed.filterNotNull()
        assertTrue(valid.size >= proposed.size / 2, "Kapsama çok düşük: ${valid.size}/${proposed.size}")
        assertTrue(valid.count { it > 5 } <= valid.size * 0.05, "Hatalı sonuçlar: ${valid.filter { it > 5 }}")
    }
}
/** Kurallar geliştirilirken bakılan koşullar. */
class TunedConditionsSweepTest : SyntheticSweep() {
    @Test
    fun proposedMethodPrefersNoResultOverWrongResult() =
        sweep("ayar", heartRates = listOf(1.0, 1.3, 1.7), motionRates = listOf(0.9, 1.4, 2.1, 2.6), firstSeed = 0)
}

/** Kurallar belirlendikten sonra eklenen, ayar için kullanılmamış koşullar. */
class UnseenConditionsSweepTest : SyntheticSweep() {
    @Test
    fun behaviourHoldsOnUnseenConditions() =
        sweep("yeni", heartRates = listOf(0.9, 1.15, 1.5, 2.2), motionRates = listOf(1.1, 1.65, 2.35), firstSeed = 1000)
}