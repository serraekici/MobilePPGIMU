package com.mobileppgimu.domain.export

import com.mobileppgimu.domain.model.AccelerometerSample
import com.mobileppgimu.domain.model.Experiment
import com.mobileppgimu.domain.model.GyroscopeSample
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.model.PpgRecording
import kotlin.time.Instant

/**
 * CSV: virgülle ayrılmış, ondalık ayracı nokta olan UTF-8 metin. Ölçülemeyen değer boş hücredir; 0 yazılsaydı
 * tabloda gerçek ölçüm sanılırdı. Zamanlar UTC'dir.
 */
fun csv(header: List<String>, rows: List<List<Any?>>): String =
    (listOf(header) + rows).joinToString("\n", postfix = "\n") { row -> row.joinToString(",", transform = ::cell) }

private fun cell(value: Any?): String {
    val text = value?.toString().orEmpty()
    // Metin formül gibi başlarsa tablo programı onu çalıştırabilir; baştaki kesme işareti bunu önler.
    val safe = if (value is String && text.firstOrNull() in setOf('=', '+', '-', '@')) "'$text" else text
    return if (safe.any { it in ",\"\n\r" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
}

fun isoTime(timestampMillis: Long): String = Instant.fromEpochMilliseconds(timestampMillis).toString()

fun measurementsToCsv(measurements: List<MeasurementResult>): String = csv(
    header = listOf(
        "zaman_utc", "tur", "sure_sn", "bpm", "ortalama_ppi_ms", "rmssd_ms", "sdnn_ms", "sqi", "gecerli_atim",
        "reddedilen_atim", "hareket", "kapsama", "kare_hizi_hz", "gecersizlik_nedeni", "algoritma_surumu",
    ),
    rows = measurements.map {
        listOf(
            isoTime(it.timestampMillis), it.kind, it.durationSeconds, it.bpm, it.meanPpiMs, it.rmssdMs, it.sdnnMs,
            it.signalQualityScore, it.validBeatCount, it.rejectedBeatCount, it.motionLevel, it.coverage,
            it.samplingRateHz, it.invalidReason, it.algorithmVersion,
        )
    },
)
/** Her satır bir deneydeki bir yöntemdir. */
fun experimentsToCsv(experiments: List<Experiment>): String = csv(
    header = listOf(
        "deney", "zaman_utc", "senaryo", "cihaz", "algoritma_surumu", "referans_bpm", "referans_cihaz", "kare_hizi_hz",
        "kare_kaybi", "yontem", "bpm", "sqi", "fuzyon_oncesi_sqi", "gecerli_atim", "reddedilen_atim", "kapsama",
        "gecersizlik_nedeni", "analiz_ms",
    ),
    rows = experiments.flatMap { experiment ->
        experiment.results.map {
            listOf(
                experiment.id, isoTime(experiment.timestampMillis), experiment.scenario, experiment.deviceName,
                experiment.algorithmVersion, experiment.referenceBpm, experiment.referenceDevice,
                experiment.samplingRateHz, experiment.frameLoss, it.method.code, it.bpm, it.signalQualityScore,
                it.qualityBeforeFusion, it.validBeatCount, it.rejectedBeatCount, it.coverage, it.invalidReason,
                it.analysisMillis,
            )
        }
    },
)

/**
 * Ham kayıt: `kanal` sütunu PPG'de RGB ortalamasını, IVME'de m/s², JIROSKOP'ta rad/s değerlerini ayırır.
 * Görüntü içermez. Zamanlar kaydın ilk karesine göredir.
 */
fun recordingToCsv(recording: PpgRecording): String {
    val start = recording.samples.first().timestampNanos
    val ppg = recording.samples.mapIndexed { i, it ->
        listOf(it.timestampNanos - start, "PPG", it.red, it.green, it.blue, recording.contacts[i])
    }
    val motion = recording.motion.map { sample ->
        val (channel, vector) = when (sample) {
            is AccelerometerSample -> "IVME" to sample.acceleration
            is GyroscopeSample -> "JIROSKOP" to sample.angularVelocity
        }
        listOf(sample.timestampNanos - start, channel, vector.x, vector.y, vector.z, null)
    }
    return csv(listOf("zaman_ns", "kanal", "x_kirmizi", "y_yesil", "z_mavi", "temas"), ppg + motion)
}