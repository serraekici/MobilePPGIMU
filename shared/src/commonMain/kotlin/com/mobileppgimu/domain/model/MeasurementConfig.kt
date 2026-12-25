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
    /** Parmak yerleştikten sonra kameranın ışığa alışması için beklenen süre. */
    val stabilizationSeconds: Int = 3,
    /** Parmak bu süre boyunca algılanmazsa flaş boşuna yanmasın diye ölçüm durur. */
    val fingerWaitTimeoutSeconds: Int = 30,
    /** Ölçüm sırasında bundan uzun temas kaybında kayıt silinir ve baştan başlanır. */
    val fingerLossToleranceMillis: Int = 1_000,
    /** İlk kare için tanınan süre. Kameranın ilk açılışı bazı cihazlarda birkaç saniye sürer. */
    val cameraStartTimeoutSeconds: Int = 15,
    /** İlk kareden sonra bu süre boyunca kare gelmezse hata verilir. */
    val frameTimeoutSeconds: Int = 5,
    val fingerThresholds: FingerThresholds = FingerThresholds(),
    val motionThresholds: MotionThresholds = MotionThresholds(),
    val processing: ProcessingConfig = ProcessingConfig(),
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
        require(
            listOf(
                stabilizationSeconds,
                fingerWaitTimeoutSeconds,
                cameraStartTimeoutSeconds,
                frameTimeoutSeconds,
            ).all { it > 0 },
        ) { "Bekleme süreleri pozitif olmalı" }
        require(fingerLossToleranceMillis >= 0) { "Temas kaybı toleransı negatif olamaz" }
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

/** Parmak algılama eşikleri. DENEYSEL: fiziksel cihazlarda ayarlanması gerekir. */
data class FingerThresholds(
    /** Kırmızı kanal bundan düşükse görüntü değerlendirilemeyecek kadar karanlıktır (0–255). */
    val minRed: Double = 40.0,
    /** Kırmızının toplam ışıktaki payı. Beyaz yüzeyde yaklaşık 0,33 olur, parmakta belirgin yükselir. */
    val minRedShare: Double = 0.5,
    /** Piksellerin bu oranından fazlası doymuşsa nabız dalgasının tepesi kesilebilir. */
    val maxSaturatedFraction: Double = 0.5,
)

/**
 * Hareket sınıflandırma eşikleri. DENEYSEL.
 * İvme (m/s²) ve açısal hız (rad/s) farklı birimlerdedir; bu yüzden toplanmaz, her biri kendi eşiğine bölünür.
 */
data class MotionThresholds(
    val moderateAcceleration: Double = 0.25,
    val highAcceleration: Double = 1.2,
    val moderateRotation: Double = 0.15,
    val highRotation: Double = 1.0,
)

/** Kayıt sonrası sinyal işlemenin parametreleri. DENEYSEL tasarım tercihleridir. */
data class ProcessingConfig(
    /** Bundan uzun boşluk doldurulmaz; sinyal orada ikiye bölünür. */
    val maxInterpolatedGapMillis: Int = 250,
    /** Bundan kısa kesintisiz parça analiz edilmez. */
    val minSegmentSeconds: Double = 5.0,
    /** BPM için gereken en düşük gerçek kare hızı. */
    val minSamplingRateHz: Double = 10.0,
    /** Fizyolojik kabul edilen en kısa ve en uzun atım aralığı (yaklaşık 40–240 BPM). */
    val minIntervalMillis: Double = 250.0,
    val maxIntervalMillis: Double = 1_500.0,
    /** Bir aralık, komşularının medyanından bu orandan fazla saparsa hatalı atım sayılır. */
    val maxIntervalDeviation: Double = 0.25,
    /** Sonuç üretmek için gereken kabul edilmiş sinyal süresi ve geçerli aralık sayısı. */
    val minAcceptedSeconds: Double = 30.0,
    val minValidIntervals: Int = 15,
    /** Atım aralıkları ile spektrumun verdiği nabız bu orandan fazla ayrışırsa sonuç reddedilir. */
    val maxBpmDisagreement: Double = 0.1,
    /** Tek bir pencerenin nabzı genel sonuçtan en fazla bu oranda sapabilir. */
    val maxWindowBpmDeviation: Double = 0.25,
    /** PRV, BPM'den daha hassastır; bu yüzden daha çok veri, daha iyi kalite ve daha hızlı kamera ister. */
    val minPrvIntervals: Int = 30,
    val minPrvQuality: Double = 70.0,
    val minPrvSamplingRateHz: Double = 25.0,
    val qualityWeights: QualityWeights = QualityWeights(),    val nlms: NlmsConfig = NlmsConfig(),
)

/** SQI bileşenlerinin ağırlıkları. DENEYSEL tasarım tercihidir. */
data class QualityWeights(
    val periodicity: Double = 0.30,
    val beatConsistency: Double = 0.25,
    val optical: Double = 0.15,
    val motion: Double = 0.15,
    val completeness: Double = 0.15,
)

/** Uyarlanır hareket süzgecinin parametreleri. DENEYSEL tasarım tercihidir. */
data class NlmsConfig(
    /** Öğrenme adımı. Büyük değer hızlı öğrenir ama nabzın kendisini de silmeye başlar. */
    val stepSize: Double = 0.03,
    /** Her örnek için kaç önceki ve sonraki hareket örneğine bakılır. */
    val tapRadius: Int = 2,
    /** Kayıt üzerinden kaç kez geçilir; ilk geçişler yalnızca öğrenmek içindir. */
    val passes: Int = 3,
)

enum class QualityLevel { LOW, MEDIUM, HIGH }

enum class MotionLevel { LOW, MODERATE, HIGH }
