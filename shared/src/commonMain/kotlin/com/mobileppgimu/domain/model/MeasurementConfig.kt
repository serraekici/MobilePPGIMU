package com.mobileppgimu.domain.model

/**
 * Bütün ölçüm parametrelerinin merkezi yeri.
 *
 * Buradaki değerler başlangıç için seçilmiş DENEYSEL tasarım tercihleridir;
 * klinik olarak doğrulanmış eşikler değildir.
 */
data class MeasurementConfig(
    val durationSeconds: Int = 60,
    val targetCameraFps: Int = 30,
    val targetImuHz: Int = 50,
    val analysisWindowSeconds: Int = 10,
    /** Bant geçiren filtrenin alt sınırı. 0,7 Hz × 60 = 42 BPM. */
    val bandPassLowHz: Double = 0.7,
    /** Bant geçiren filtrenin üst sınırı. 4 Hz × 60 = 240 BPM. */
    val bandPassHighHz: Double = 4.0,
    val mediumQualityThreshold: Double = 60.0,
    val highQualityThreshold: Double = 80.0,
    val requiredBaselineMeasurements: Int = 3,
) {
    init {
        require(durationSeconds > 0) { "Ölçüm süresi pozitif olmalı" }
        require(targetImuHz > 0) { "IMU örnekleme hedefi pozitif olmalı" }
        require(analysisWindowSeconds in 1..durationSeconds) {
            "Analiz penceresi ölçüm süresinden uzun olamaz"
        }
        require(bandPassLowHz > 0 && bandPassLowHz < bandPassHighHz) {
            "Filtre alt sınırı 0 ile üst sınır arasında olmalı"
        }
        // Nyquist kuralı: bir frekansı ölçebilmek için onun iki katından hızlı örneklemek gerekir.
        require(targetCameraFps > 2 * bandPassHighHz) {
            "Kamera hızı filtre üst sınırının iki katından büyük olmalı"
        }
        require(
            mediumQualityThreshold > 0 &&
                mediumQualityThreshold < highQualityThreshold &&
                highQualityThreshold <= 100,
        ) { "Kalite eşikleri 0–100 aralığında ve artan sırada olmalı" }
        require(requiredBaselineMeasurements > 0) { "En az bir referans ölçümü gerekir" }
    }

    /** 0–100 arası SQI skorunu kalite sınıfına çevirir. */
    fun qualityLevelOf(score: Double): QualityLevel {
        require(score in 0.0..100.0) { "SQI skoru 0–100 aralığında olmalı: $score" }
        return when {
            score >= highQualityThreshold -> QualityLevel.HIGH
            score >= mediumQualityThreshold -> QualityLevel.MEDIUM
            else -> QualityLevel.LOW
        }
    }
}

enum class QualityLevel { LOW, MEDIUM, HIGH }

enum class MotionLevel { LOW, MODERATE, HIGH }
