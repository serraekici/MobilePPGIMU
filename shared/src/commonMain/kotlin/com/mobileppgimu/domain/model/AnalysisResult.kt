package com.mobileppgimu.domain.model

/** Deneysel karşılaştırmadaki beş yöntem. Uygulama ölçümlerde her zaman [PROPOSED] kullanır. */
enum class AnalysisMethod(val code: String) {
    /** Yalnızca PPG ve standart süzgeç. */
    PPG_ONLY("A"),
    ACCELEROMETER("B"),
    GYROSCOPE("C"),

    /** Harekete göre referans seçen füzyon; hiçbir pencere reddedilmez. */
    ADAPTIVE_FUSION("D"),

    /** Uyarlanır füzyon ve düşük kaliteli pencerelerin reddi. */
    PROPOSED("E"),
}

/** Hareket etkisini azaltırken hangi sensörün kullanıldığı. */
enum class FusionReference { NONE, ACCELEROMETER, GYROSCOPE, BOTH }

/** Kameranın nabız için kullanılan renk kanalı. */
enum class PpgChannel { RED, GREEN }

/** Ardışık iki atım arasındaki süre (PPI). */
data class BeatInterval(
    val startNanos: Long,
    val endNanos: Long,
    val isValid: Boolean,
) {
    val millis: Double
        get() = (endNanos - startNanos) / 1e6
}

/** Sinyal kalite indeksi ve onu oluşturan 0–1 arası bileşenler. DENEYSELDİR. */
data class SignalQualityResult(
    /** 0–100. */
    val score: Double,
    val periodicity: Double,
    val beatConsistency: Double,
    val optical: Double,
    /** Hareket sensörü verisi yoksa `null`; o zaman ağırlığı diğer bileşenlere dağıtılır. */
    val motion: Double?,
    val completeness: Double,
)

/** Yaklaşık 10 saniyelik bir pencerenin değerlendirmesi. */
data class WindowAnalysis(
    val startNanos: Long,
    val endNanos: Long,
    val quality: SignalQualityResult,
    val qualityBeforeFusion: SignalQualityResult,
    val motionLevel: MotionLevel?,
    val reference: FusionReference,
    val isAccepted: Boolean,
    /** Spektrumdan bulunan nabız. Atım aralıklarından bağımsız bir çapraz kontroldür. */
    val spectralBpm: Double?,
) {
    val durationSeconds: Double
        get() = (endNanos - startNanos) / 1e9
}

/** Bir kaydın tek yöntemle analizinin sonucu. Hesaplanamayan değerler `null` olur. */
data class AnalysisResult(
    val method: AnalysisMethod,
    val bpm: Double?,
    val meanPpiMs: Double?,
    val signalQualityScore: Double?,
    val validBeatCount: Int,
    val rejectedBeatCount: Int,
    val motionLevel: MotionLevel?,
    val invalidReason: InvalidReason?,
    /** Kabul edilen pencerelerin kayıt süresine oranı (0–1). */
    val coverage: Double,
    val channel: PpgChannel?,
    val samplingRateHz: Double?,
    val intervals: List<BeatInterval> = emptyList(),
    val windows: List<WindowAnalysis> = emptyList(),
    /** En kaliteli pencerenin işlenmiş nabız dalgası, −1…1 arasında. Yalnızca grafik içindir. */
    val waveform: List<Double> = emptyList(),
) {
    val isValid: Boolean
        get() = invalidReason == null
}