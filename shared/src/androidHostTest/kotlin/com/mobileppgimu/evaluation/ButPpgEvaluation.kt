package com.mobileppgimu.evaluation

import com.mobileppgimu.domain.model.AnalysisMethod
import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.signal.analysis.MeasurementAnalyzer
import com.mobileppgimu.signal.analysis.computeSamplingStats
import com.mobileppgimu.signal.quality.FingerDetector
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import org.junit.Assume.assumeTrue

/**
 * Uygulamanın analiz kodunu GERÇEK insan kayıtlarıyla değerlendirir: BUT PPG v2.0.0 (PhysioNet, CC BY 4.0).
 *
 * Veri repository'de bulunmaz. BUTPPG_DIR ortam değişkeni veri klasörünü göstermiyorsa test atlanır.
 *
 * Sonuçlara bakılmadan önce konan kurallar:
 * - Hiçbir eşik bu veriyle ayarlanmaz. "İyi" kararı uygulamadaki orta kalite sınırıdır: SQI ≥ 60.
 * - Ana sonuç yalnızca parmak kayıtlarıdır; uygulama kulaktan ölçmez.
 * - Kayıtlar 10 saniyeliktir. Uygulamanın "en az 30 saniye iyi sinyal" kuralı burada uygulanamaz.
 * - Veri setindeki ivme telefondan değil ayrı bir cihazdan geldiği için kullanılmaz; füzyon sınanmaz.
 *
 * İlk çalıştırmadan SONRA eklenenler: uygulamadaki "aralıklar ve spektrum uyuşmalı" kuralı (ilk sürümde unutulmuştu; kuralsız
 * sonuç da raporda durur) ve kişileri ayırarak eşik seçme denemesi.
 */
class ButPpgEvaluation {
    private class Row(
        val id: String,
        val isFinger: Boolean,
        val isStill: Boolean,
        val expertGood: Boolean,
        val referenceBpm: Double,
        val sqi: Double,
        val bpm: Double?,
        val spectralBpm: Double?,
        /** Parmak algılayıcının dokunma saydığı karelerin oranı; yalnızca kırmızı kanal varsa `null`. */
        val detectedContact: Double?,
    ) {
        /** Aynı kişinin kayıtları birbirine benzer; güven aralığı bu yüzden kişilerden örneklenir. */
        val subject = id.take(3)
        val predictedGood = sqi >= config.mediumQualityThreshold
        val error = bpm?.let { it - referenceBpm }

        /** Uygulamanın göstereceği nabız: kalite yeterli, aralıkların ve spektrumun verdiği nabız uyuşuyor. */
        val shown = predictedGood && bpm != null && spectralBpm != null &&
            abs(spectralBpm - bpm) <= config.processing.maxBpmDisagreement * bpm
    }

    @Test
    fun evaluate() {
        val path = System.getenv("BUTPPG_DIR")
        assumeTrue("BUTPPG_DIR tanımlı değil, değerlendirme atlandı", path != null)
        val folder = File(path!!)
        val labels = csv(File(folder, "quality-hr-ann.csv")).associateBy { it[0] }
        val rows = csv(File(folder, "subject-info.csv")).parallelStream().map { info ->
            val label = labels.getValue(info[0])
            evaluateRecord(folder, info[0], info[5] == "1", info[6] == "0", label[1] == "1", label[2].toDouble())
        }.toList()

        val finger = rows.filter { it.isFinger }
        val report = buildString {
            section("ANA SONUÇ: parmak", finger)
            section("Parmak, hareket kodu 0", finger.filter { it.isStill })
            section("Parmak, diğer hareket kodları", finger.filterNot { it.isStill })
            section("Ek bilgi: kulak", rows.filterNot { it.isFinger })
            appendLine("## Eşik seçme denemesi (parmak, her kişinin eşiği diğer 29 kişiden seçildi)")
            appendLine("F1 ${format(f1WithThresholdFromOthers(finger))}; uygulamadaki sabit eşikle ${format(f1(finger))}")
            appendLine()
            val colored = finger.filter { it.detectedContact != null }
            appendLine("## Parmak algılayıcı (renkli parmak kayıtları)")
            appendLine("kayıt ${colored.size}, karelerin yarısından fazlasında parmak algılanan " +
                "${colored.count { it.detectedContact!! > 0.5 }}")
        }
        val output = File("build/butppg").apply { mkdirs() }
        File(output, "ozet.txt").writeText(report)
        File(output, "kayitlar.csv").writeText(
            "id,finger,still,expert_good,reference_bpm,sqi,bpm,detected_contact\n" + rows.joinToString("\n") {
                listOf(it.id, it.isFinger, it.isStill, it.expertGood, it.referenceBpm, it.sqi, it.bpm ?: "",
                    it.detectedContact ?: "").joinToString(",")
            },
        )
        println(report)
    }

    private fun evaluateRecord(
        folder: File, id: String, isFinger: Boolean, isStill: Boolean, expertGood: Boolean, referenceBpm: Double,
    ): Row {
        val channels = readPpg(File(folder, id), id)
        val samples = channels[0].indices.map { i ->
            PpgSample(
                timestampNanos = i * 1_000_000_000L / RATE_HZ,
                red = channels[0][i],
                green = channels.getOrNull(1)?.get(i) ?: 0.0,
                blue = channels.getOrNull(2)?.get(i) ?: 0.0,
            )
        }
        val recording = PpgRecording(
            samples = samples,
            contacts = samples.map { FingerContact.GOOD }, // Parmağın yerleştirildiği veri setinden biliniyor.
            stats = computeSamplingStats(samples.map { it.timestampNanos }),
        )
        // D yöntemi hareket verisi yokken E ile aynı sinyali üretir ama kötü kaliteyi reddetmez.
        val result = MeasurementAnalyzer(config).analyze(recording, AnalysisMethod.ADAPTIVE_FUSION)
        val contact = if (channels.size < 3) null else {
            val detector = FingerDetector(config.fingerThresholds)
            samples.count { detector.classify(PpgFrame(it, saturatedFraction = 0.0)).isTouching } /
                samples.size.toDouble()
        }
        return Row(id, isFinger, isStill, expertGood, referenceBpm, result.signalQualityScore ?: 0.0, result.bpm,
            result.windows.firstOrNull()?.spectralBpm, contact)
    }

    /** WFDB biçimi 16: iki baytlık tam sayılar. Fiziksel değer = (ham − taban) / kazanç. */
    private fun readPpg(folder: File, id: String): List<DoubleArray> {
        val header = File(folder, "${id}_PPG.hea").readLines()
        val signalCount = header.first().split(' ')[1].toInt()
        val scales = header.drop(1).take(signalCount).map { line ->
            val (gain, base) = Regex("""16 (-?[\d.]+)\((-?\d+)\)""").find(line)!!.destructured
            gain.toDouble() to base.toDouble()
        }
        val bytes = File(folder, "${id}_PPG.dat").readBytes()
        val raw = IntArray(bytes.size / 2) { (bytes[2 * it].toInt() and 0xFF) or (bytes[2 * it + 1].toInt() shl 8) }
        fun physical(index: Int, scale: Pair<Double, Double>) = (raw[index] - scale.second) / scale.first
        // İlk 48 kayıtta her örnek ayrı bir "sinyal" olarak yazılmış ve kırmızı kanal eksi işaretli saklanmıştır.
        return if (signalCount == SAMPLES) {
            listOf(DoubleArray(SAMPLES) { -physical(it, scales[it]) })
        } else {
            List(signalCount) { c -> DoubleArray(SAMPLES) { physical(it * signalCount + c, scales[c]) } }
        }
    }

    private fun StringBuilder.section(title: String, rows: List<Row>) {
        appendLine("## $title")
        appendLine("kişi ${rows.map { it.subject }.distinct().size}, kayıt ${rows.size}, " +
            "uzmana göre iyi ${rows.count { it.expertGood }}")
        val tp = rows.count { it.predictedGood && it.expertGood }
        val fp = rows.count { it.predictedGood && !it.expertGood }
        val fn = rows.count { !it.predictedGood && it.expertGood }
        appendLine("TP $tp, FP $fp, FN $fn, TN ${rows.size - tp - fp - fn}")
        metric("F1", rows, ::f1)
        metric("Kesinlik", rows) { r -> ratio(r.count { it.predictedGood && it.expertGood }, r.count { it.predictedGood }) }
        metric("Duyarlılık", rows) { r -> ratio(r.count { it.predictedGood && it.expertGood }, r.count { it.expertGood }) }
        metric("Özgüllük", rows) { r -> ratio(r.count { !it.predictedGood && !it.expertGood }, r.count { !it.expertGood }) }
        metric("Eğri altı alan (AUC)", rows, ::auc)
        appendLine("Karşılaştırma: hepsine 'iyi' diyen yöntemin F1 değeri ${format(2.0 * rows.count { it.expertGood } /
            (rows.size + rows.count { it.expertGood }))}")
        metric("Kapsama (nabız gösterilen kayıt)", rows) { r -> ratio(r.count { it.shown }, r.size) }
        errors("Gösterilen nabız", rows.filter { it.shown })
        errors("Uzmanın iyi dediği ve gösterilen", rows.filter { it.shown && it.expertGood })
        errors("Yalnızca SQI kuralıyla (uyuşma aranmadan)", rows.filter { it.predictedGood && it.bpm != null })
        errors("Kalite elemesi olmadan", rows.filter { it.bpm != null })
        appendLine()
    }

    private fun StringBuilder.errors(title: String, rows: List<Row>) {
        if (rows.isEmpty()) return
        appendLine("$title (n=${rows.size}):")
        metric("  MAE (BPM)", rows) { r -> r.map { abs(it.error!!) }.average() }
        metric("  RMSE (BPM)", rows) { r -> sqrt(r.map { it.error!! * it.error }.average()) }
        metric("  Ortanca mutlak hata", rows) { r -> r.map { abs(it.error!!) }.sorted()[r.size / 2] }
        metric("  5 BPM içinde", rows) { r -> ratio(r.count { abs(it.error!!) <= 5 }, r.size) }
    }

    /** Değeri ve %95 aralığını yazar. Aralık, kişileri yerine koyarak 1000 kez yeniden seçmekle bulunur. */
    private fun StringBuilder.metric(name: String, rows: List<Row>, compute: (List<Row>) -> Double) {
        val bySubject = rows.groupBy { it.subject }.values.toList()
        val random = Random(1)
        val values = List(1_000) { compute(List(bySubject.size) { bySubject.random(random) }.flatten()) }
            .filterNot { it.isNaN() }.sorted()
        appendLine("$name: ${format(compute(rows))} [${format(values[values.size / 40])}–${format(values[values.size - 1 - values.size / 40])}]")
    }

    private fun f1(rows: List<Row>): Double {
        val tp = rows.count { it.predictedGood && it.expertGood }
        return ratio(2 * tp, rows.count { it.predictedGood } + rows.count { it.expertGood })
    }

    private fun f1WithThresholdFromOthers(rows: List<Row>): Double {
        fun f1At(threshold: Int, some: List<Row>): Double {
            val tp = some.count { it.sqi >= threshold && it.expertGood }
            return ratio(2 * tp, some.count { it.sqi >= threshold } + some.count { it.expertGood })
        }
        var tp = 0
        var predicted = 0
        for ((subject, own) in rows.groupBy { it.subject }) {
            val others = rows.filter { it.subject != subject }
            val threshold = (5..95 step 5).maxBy { f1At(it, others) }
            tp += own.count { it.sqi >= threshold && it.expertGood }
            predicted += own.count { it.sqi >= threshold }
        }
        return ratio(2 * tp, predicted + rows.count { it.expertGood })
    }

    /** Rastgele bir iyi kaydın SQI değerinin rastgele bir kötü kayıttan yüksek olma olasılığı. */
    private fun auc(rows: List<Row>): Double {
        val positives = rows.count { it.expertGood }.toLong()
        val negatives = rows.size - positives
        if (positives == 0L || negatives == 0L) return Double.NaN
        var below = 0L
        var wins = 0.0
        for ((_, tied) in rows.groupBy { it.sqi }.toSortedMap()) {
            val good = tied.count { it.expertGood }
            val bad = tied.size - good
            wins += good * (below + bad / 2.0)
            below += bad
        }
        return wins / (positives.toDouble() * negatives)
    }

    private fun ratio(part: Int, whole: Int) = if (whole == 0) Double.NaN else part.toDouble() / whole
    private fun format(value: Double) = String.format(Locale.US, "%.3f", value)
    private fun csv(file: File) = file.readLines().drop(1).filter { it.isNotBlank() }.map { it.split(',') }

    private companion object {
        const val RATE_HZ = 30
        const val SAMPLES = 300
        val config = MeasurementConfig()
    }
}