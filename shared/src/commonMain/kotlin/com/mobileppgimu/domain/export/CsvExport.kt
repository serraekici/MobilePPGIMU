package com.mobileppgimu.domain.export

import com.mobileppgimu.domain.model.MeasurementResult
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