package com.mobileppgimu.signal.analysis

import com.mobileppgimu.domain.model.AccelerometerSample
import com.mobileppgimu.domain.model.AnalysisMethod
import com.mobileppgimu.domain.model.AnalysisResult
import com.mobileppgimu.domain.model.BeatInterval
import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.FusionReference
import com.mobileppgimu.domain.model.GyroscopeSample
import com.mobileppgimu.domain.model.InvalidReason
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.PpgChannel
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.domain.model.SignalQualityResult
import com.mobileppgimu.domain.model.Vector3
import com.mobileppgimu.domain.model.WindowAnalysis
import com.mobileppgimu.signal.filtering.BandPassFilter
import com.mobileppgimu.signal.filtering.cancelMotion
import com.mobileppgimu.signal.motion.MotionAnalyzer
import com.mobileppgimu.signal.motion.removeGravity
import com.mobileppgimu.signal.peakdetection.PeakDetector
import com.mobileppgimu.signal.peakdetection.pulsePolarity
import com.mobileppgimu.signal.preprocessing.UniformGrid
import com.mobileppgimu.signal.preprocessing.resample
import com.mobileppgimu.signal.preprocessing.splitAtGaps
import com.mobileppgimu.signal.preprocessing.uniformGrid
import com.mobileppgimu.signal.quality.SignalQualityCalculator
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Ham kayıttan nabız sonucuna giden zincir:
 *
 * 1. Parmağın olmadığı kareleri at, uzun boşluklarda böl, eşit aralıklı eksene taşı.
 * 2. Kırmızı ve yeşil kanaldan daha düzenli olanı seç, süz.
 * 3. Yaklaşık 10 saniyelik pencerelere ayır; her pencerede ritmi, hareketi ve kaliteyi ölç.
 * 4. Yönteme göre hareket etkisini azalt; kalite artmadıysa süzülmüş sinyale geri dön.
 * 5. Güvenilmeyen pencereleri çıkar, kalanlarda atımları ve aralıkları bul.
 * 6. Aralıklardan BPM hesapla ve spektrumla karşılaştır. Koşullar sağlanmazsa sonuç yerine neden döndür.
 */
class MeasurementAnalyzer(private val config: MeasurementConfig) {
    private val processing = config.processing
    private val rhythmEstimator = RhythmEstimator(config.bandPassLowHz, config.bandPassHighHz)
    private val peakDetector = PeakDetector()
    private val qualityCalculator = SignalQualityCalculator(processing.qualityWeights)
    private val motionAnalyzer = MotionAnalyzer(config.motionThresholds)

    /**
     * @param onProgress 0–1 arası ilerleme. İptal için bu fonksiyondan istisna fırlatılabilir.
     */
    fun analyze(
        recording: PpgRecording,
        method: AnalysisMethod = AnalysisMethod.PROPOSED,
        onProgress: (Double) -> Unit = {},
    ): AnalysisResult {
        onProgress(0.0)
        val usable = recording.samples.filterIndexed { i, _ -> recording.contacts[i].isTouching }
        val acceleration = removeGravity(recording.motion.filterIsInstance<AccelerometerSample>())
        val rotation = recording.motion.filterIsInstance<GyroscopeSample>()
        val motionLevel = motionAnalyzer.analyzeLinear(acceleration, rotation)?.level

        fun failure(reason: InvalidReason, rate: Double? = null) = AnalysisResult(
            method = method, bpm = null, meanPpiMs = null, signalQualityScore = null, validBeatCount = 0,
            rejectedBeatCount = 0, motionLevel = motionLevel, invalidReason = reason, coverage = 0.0,
            channel = null, samplingRateHz = rate,
        )

        if (usable.size < 2) return failure(InvalidReason.DATA_GAPS)
        val times = usable.map { it.timestampNanos }
        // Medyan aralık, tek tük kayıp karelerden etkilenmeden kameranın gerçek hızını verir.
        val rate = 1e9 / times.zipWithNext { a, b -> (b - a).toDouble() }.median()
        if (rate < processing.minSamplingRateHz || rate <= 2.2 * config.bandPassHighHz) {
            return failure(InvalidReason.LOW_SAMPLING_RATE, rate)
        }
        val filter = BandPassFilter(rate, config.bandPassLowHz, config.bandPassHighHz)
        val parts = splitAtGaps(times, processing.maxInterpolatedGapMillis * 1_000_000L)
            .map { usable.slice(it) }
            .filter { it.last().timestampNanos - it.first().timestampNanos >= processing.minSegmentSeconds * 1e9 }
        if (parts.isEmpty()) return failure(InvalidReason.DATA_GAPS, rate)

        val channel = selectChannel(parts, rate, filter)
        // Saatler eşlenemediyse hareket PPG ile aynı ana denk getirilemez; füzyon yapılmaz.
        val canFuse = recording.clocksAligned
        val segments = parts.map { samples ->
            Segment(
                samples = samples,
                grid = uniformGrid(samples.first().timestampNanos, samples.last().timestampNanos, rate),
                channel = channel,
                filter = filter,
                acceleration = if (canFuse) acceleration.map { it.timestampNanos to it.acceleration } else emptyList(),
                rotation = if (canFuse) rotation.map { it.timestampNanos to it.angularVelocity } else emptyList(),
            )
        }
        onProgress(0.3)

        val analyzed = segments.mapIndexed { i, segment ->
            analyzeSegment(segment, method, recording, acceleration, rotation)
                .also { onProgress(0.3 + 0.6 * (i + 1) / segments.size) }
        }
        return summarize(method, recording, analyzed, motionLevel, channel, rate).also { onProgress(1.0) }
    }

    /** Kesintisiz bir parçanın ortak eksene taşınmış PPG'si ve hareket referansları. */
    private inner class Segment(
        val samples: List<PpgSample>,
        val grid: UniformGrid,
        channel: PpgChannel,
        private val filter: BandPassFilter,
        acceleration: List<Pair<Long, Vector3>>,
        rotation: List<Pair<Long, Vector3>>,
    ) {
        /** Nabız yukarı bakacak biçimde çevrilmiş, süzülmüş sinyal. */
        val pulse: DoubleArray = filtered(samples, channel, grid, filter).let { intensity ->
            val sign = pulsePolarity(intensity)
            DoubleArray(intensity.size) { sign * intensity[it] }
        }
        val accelerationAxes = axes(acceleration)
        val rotationAxes = axes(rotation)

        private fun axes(vectors: List<Pair<Long, Vector3>>): List<DoubleArray> {
            // Kayıttan önce başlayıp sonra biten sensör verisi beklenir; parçayı kapsamıyorsa kullanılmaz.
            val end = grid.timeNanosAt(grid.size - 1.0)
            if (vectors.size < 2 ||
                vectors.first().first > grid.startNanos + MOTION_EDGE_NANOS ||
                vectors.last().first < end - MOTION_EDGE_NANOS
            ) return emptyList()
            val times = vectors.map { it.first }
            val axes = listOf<(Vector3) -> Double>({ it.x }, { it.y }, { it.z }).map { axis ->
                filter.apply(resample(times, DoubleArray(vectors.size) { axis(vectors[it].second) }, grid))
            }
            // Eksenler ayrı ayrı değil birlikte ölçeklenir; hareketsiz eksenin gürültüsü büyütülmez.
            val scale = sqrt(axes.sumOf { axis -> axis.sumOf { it * it } } / (axes.size * grid.size))
            if (scale < 1e-9) return emptyList()
            return axes.map { axis -> DoubleArray(axis.size) { axis[it] / scale } }
        }

        fun fused(reference: FusionReference): DoubleArray? {
            val axes = when (reference) {
                FusionReference.NONE -> return pulse
                FusionReference.ACCELEROMETER -> accelerationAxes
                FusionReference.GYROSCOPE -> rotationAxes
                FusionReference.BOTH ->
                    if (accelerationAxes.isEmpty() || rotationAxes.isEmpty()) emptyList()
                    else accelerationAxes + rotationAxes
            }
            return if (axes.isEmpty()) null else cancelMotion(pulse, axes, processing.nlms)
        }
    }

    private class AnalyzedSegment(
        val grid: UniformGrid,
        val signal: DoubleArray,
        val windows: List<WindowAnalysis>,
        val ranges: List<IntRange>,
    )

    private fun filtered(samples: List<PpgSample>, channel: PpgChannel, grid: UniformGrid, filter: BandPassFilter) =
        filter.apply(
            resample(
                samples.map { it.timestampNanos },
                DoubleArray(samples.size) { if (channel == PpgChannel.RED) samples[it].red else samples[it].green },
                grid,
            ),
        )

    /** Flaş altında kırmızı kanal doyabilir, yeşil kanal ise çok karanlık kalabilir; hangisi düzenliyse o seçilir. */
    private fun selectChannel(parts: List<List<PpgSample>>, rate: Double, filter: BandPassFilter): PpgChannel =
        PpgChannel.entries.maxBy { channel ->
            parts.sumOf { samples ->
                val grid = uniformGrid(samples.first().timestampNanos, samples.last().timestampNanos, rate)
                val rhythm = rhythmEstimator.estimate(filtered(samples, channel, grid, filter), rate)
                (rhythm?.periodicity ?: -1.0) * grid.durationSeconds
            }
        }

    /** Bir pencerenin tek aday sinyalle ölçülen hâli. */
    private class Candidate(
        val reference: FusionReference,
        val signal: DoubleArray,
        val quality: SignalQualityResult,
        val rhythm: Rhythm?,
    )

    private fun analyzeSegment(
        segment: Segment,
        method: AnalysisMethod,
        recording: PpgRecording,
        acceleration: List<AccelerometerSample>,
        rotation: List<GyroscopeSample>,
    ): AnalyzedSegment {
        val grid = segment.grid
        val count = (grid.durationSeconds / config.analysisWindowSeconds).roundToInt().coerceAtLeast(1)
        val ranges = List(count) { grid.size * it / count until grid.size * (it + 1) / count }
        // Füzyon parçanın tamamında bir kez hesaplanır; hangi sonucun kullanılacağı pencere pencere seçilir.
        val signals = FusionReference.entries.associateWith { reference ->
            lazy(LazyThreadSafetyMode.NONE) { segment.fused(reference) }
        }
        val output = DoubleArray(grid.size)

        val windows = ranges.map { range ->
            val start = grid.timeNanosAt(range.first.toDouble())
            val end = grid.timeNanosAt(range.last + 1.0)
            val motion = motionAnalyzer.analyzeLinear(
                acceleration.filter { it.timestampNanos in start until end },
                rotation.filter { it.timestampNanos in start until end },
            )
            val contacts = recording.samples.indices
                .filter { recording.samples[it].timestampNanos in start until end }
                .map { recording.contacts[it] }
            val goodContact = contacts.count { it == FingerContact.GOOD }.toDouble() / contacts.size.coerceAtLeast(1)
            val completeness = (contacts.count { it.isTouching }.toDouble() / range.count()).coerceAtMost(1.0)

            fun evaluate(reference: FusionReference): Candidate? {
                val signal = signals.getValue(reference).value?.copyOfRange(range.first, range.last + 1) ?: return null
                val rhythm = rhythmEstimator.estimate(signal, grid.rateHz)
                val overlap = if (rhythm == null || motion == null || motion.level == MotionLevel.LOW) {
                    0.0
                } else {
                    (segment.accelerationAxes + segment.rotationAxes)
                        .map { it.copyOfRange(range.first, range.last + 1) }
                        .filter { axis -> sqrt(axis.sumOf { it * it } / axis.size) > 0.3 }
                        .maxOfOrNull { axis ->
                            // Bir yönde sallanma, parmak basıncını her turda iki kez değiştirebilir. Bu yüzden
                            // hareketin iki katı hızındaki ritme de güvenilmez.
                            maxOf(
                                rhythmEstimator.relativePower(axis, rhythm.frequencyHz, grid.rateHz),
                                rhythmEstimator.relativePower(axis, rhythm.frequencyHz / 2, grid.rateHz),
                            )
                        } ?: 0.0
                }
                val quality = qualityCalculator.calculate(
                    periodicity = rhythm?.periodicity ?: 0.0,
                    motionOverlap = overlap,
                    validIntervalFraction = validIntervalFraction(signal, rhythm, grid.rateHz),
                    goodContactFraction = goodContact,
                    motionIntensity = motion?.intensity,
                    completeness = completeness,
                )
                return Candidate(reference, signal, quality, rhythm)
            }

            val unfused = evaluate(FusionReference.NONE)!!
            val chosen = when (method) {
                AnalysisMethod.PPG_ONLY -> unfused
                // B ve C, tek sensörün etkisini olduğu gibi göstermek için geri dönüş uygulamaz.
                AnalysisMethod.ACCELEROMETER -> evaluate(FusionReference.ACCELEROMETER) ?: unfused
                AnalysisMethod.GYROSCOPE -> evaluate(FusionReference.GYROSCOPE) ?: unfused
                AnalysisMethod.ADAPTIVE_FUSION, AnalysisMethod.PROPOSED ->
                    if (motion == null || motion.level == MotionLevel.LOW) {
                        unfused
                    } else {
                        val best = FusionReference.entries.mapNotNull(::evaluate).maxBy { it.quality.score }
                        // Belirgin iyileşme yoksa sinyale dokunulmaz.
                        if (best.quality.score > unfused.quality.score + MIN_FUSION_GAIN) best else unfused
                    }
            }
            chosen.signal.copyInto(output, range.first)

            WindowAnalysis(
                startNanos = start,
                endNanos = end,
                quality = chosen.quality,
                qualityBeforeFusion = unfused.quality,
                motionLevel = motion?.level,
                reference = chosen.reference,
                isAccepted = method != AnalysisMethod.PROPOSED ||
                    (motion?.level != MotionLevel.HIGH && chosen.quality.score >= config.mediumQualityThreshold),
                spectralBpm = chosen.rhythm?.bpm,
            )
        }
        return AnalyzedSegment(grid, output, windows, ranges)
    }

    private fun validIntervalFraction(signal: DoubleArray, rhythm: Rhythm?, rate: Double): Double {
        if (rhythm == null) return 0.0
        val peaks = peakDetector.detect(signal, rate) { rate / rhythm.frequencyHz }
        val intervals = beatIntervals(peaks.map { (it / rate * 1e9).toLong() }, processing)
        return if (intervals.isEmpty()) 0.0 else intervals.count { it.isValid }.toDouble() / intervals.size
    }

    private fun summarize(
        method: AnalysisMethod,
        recording: PpgRecording,
        segments: List<AnalyzedSegment>,
        motionLevel: MotionLevel?,
        channel: PpgChannel,
        rate: Double,
    ): AnalysisResult {
        val windows = segments.flatMap { it.windows }
        val accepted = windows.filter { it.isAccepted }
        val acceptedSeconds = accepted.sumOf { it.durationSeconds }

        var validBeats = 0
        var rejectedBeats = 0
        val intervals = segments.flatMap { segment ->
            val typicalBpm = segment.windows.mapNotNull { it.spectralBpm }.ifEmpty { listOf(60.0) }.median()
            fun windowAt(index: Int) = segment.ranges.indexOfFirst { index in it }.coerceAtLeast(0)
            val peaks = peakDetector.detect(segment.signal, rate) { index ->
                rate * 60 / (segment.windows[windowAt(index)].spectralBpm ?: typicalBpm)
            }
            // Reddedilen pencere bir veri boşluğu gibidir; iki yanındaki atımlar birbirine bağlanmaz.
            val runs = mutableListOf<MutableList<Long>>()
            var previousAccepted = false
            for (peak in peaks) {
                val isAccepted = segment.windows[windowAt(peak.toInt())].isAccepted
                if (isAccepted) {
                    if (!previousAccepted) runs += mutableListOf<Long>()
                    runs.last() += segment.grid.timeNanosAt(peak)
                } else {
                    rejectedBeats++
                }
                previousAccepted = isAccepted
            }
            runs.flatMap { beats ->
                val found = beatIntervals(beats, processing)
                val valid = beats.indices.count { i ->
                    found.getOrNull(i - 1)?.isValid == true || found.getOrNull(i)?.isValid == true
                }
                validBeats += valid
                rejectedBeats += beats.size - valid
                found
            }
        }

        val validIntervals = intervals.filter { it.isValid }
        val meanPpi = validIntervals.takeIf { it.isNotEmpty() }?.map { it.millis }?.average()
        val reason = invalidReason(method, recording, windows, intervals, acceptedSeconds, meanPpi)
        // Geçerli sonuçta sonucu üreten pencerelerin, geçersiz sonuçta bütün kaydın kalitesi bildirilir.
        val scored = if (reason == null) accepted else windows
        return AnalysisResult(
            method = method,
            bpm = if (reason == null) meanPpi?.let { 60_000 / it } else null,
            meanPpiMs = if (reason == null) meanPpi else null,
            signalQualityScore = scored.averageScore { it.quality.score },
            validBeatCount = validBeats,
            rejectedBeatCount = rejectedBeats,
            motionLevel = motionLevel,
            invalidReason = reason,
            coverage = (acceptedSeconds / recording.stats.durationSeconds).coerceAtMost(1.0),
            channel = channel,
            samplingRateHz = rate,
            intervals = intervals,
            windows = windows,
            waveform = bestWaveform(segments),
        )
    }

    private fun invalidReason(
        method: AnalysisMethod,
        recording: PpgRecording,
        windows: List<WindowAnalysis>,
        intervals: List<BeatInterval>,
        acceptedSeconds: Double,
        meanPpi: Double?,
    ): InvalidReason? {
        val validCount = intervals.count { it.isValid }
        // A–D karşılaştırma yöntemleridir: hesaplayabildikleri her sonucu bildirirler.
        if (method != AnalysisMethod.PROPOSED) {
            return if (meanPpi == null) InvalidReason.INSUFFICIENT_BEATS else null
        }
        if (acceptedSeconds < processing.minAcceptedSeconds) {
            val rejected = windows.filterNot { it.isAccepted }
            val rejectedSeconds = rejected.sumOf { it.durationSeconds }
            val movingSeconds = rejected
                .filter { it.motionLevel == MotionLevel.MODERATE || it.motionLevel == MotionLevel.HIGH }
                .sumOf { it.durationSeconds }
            val missingSeconds = recording.stats.durationSeconds - windows.sumOf { it.durationSeconds }
            return when {
                missingSeconds > rejectedSeconds -> InvalidReason.DATA_GAPS
                movingSeconds > rejectedSeconds / 2 -> InvalidReason.EXCESSIVE_MOTION
                else -> InvalidReason.LOW_SIGNAL_QUALITY
            }
        }
        if (validCount < processing.minValidIntervals || meanPpi == null) {
            val outOfRange = intervals.count {
                it.millis !in processing.minIntervalMillis..processing.maxIntervalMillis
            }
            return if (outOfRange > intervals.size / 2) {
                InvalidReason.OUT_OF_PHYSIOLOGICAL_RANGE
            } else {
                InvalidReason.INSUFFICIENT_BEATS
            }
        }
        val spectral = windows.filter { it.isAccepted }.mapNotNull { it.spectralBpm }
        val bpm = 60_000 / meanPpi
        // İki yöntem ortalamada uyuşmalı; ayrıca hiçbir pencere, nabzın 10 saniyede yapamayacağı kadar sapmamalı.
        val agrees = spectral.isNotEmpty() &&
            abs(spectral.average() - bpm) <= processing.maxBpmDisagreement * bpm &&
            spectral.all { abs(it - bpm) <= processing.maxWindowBpmDeviation * bpm }
        return if (agrees) null else InvalidReason.LOW_SIGNAL_QUALITY
    }

    private fun bestWaveform(segments: List<AnalyzedSegment>): List<Double> {
        val (segment, index) = segments
            .flatMap { segment -> segment.windows.indices.map { segment to it } }
            .maxBy { (segment, i) -> segment.windows[i].quality.score }
        val values = segment.signal.slice(segment.ranges[index])
        val largest = values.maxOf { abs(it) }
        return if (largest == 0.0) emptyList() else values.map { it / largest }
    }

    private companion object {
        const val MOTION_EDGE_NANOS = 200_000_000L

        /** Füzyonun kabul edilmesi için gereken en küçük SQI artışı. */
        const val MIN_FUSION_GAIN = 2.0
    }
}
/**
 * Pencerelerin süreyle ağırlıklı ortalama puanı. Ondalık yuvarlama, hepsi 100 olan pencerelerin ortalamasını
 * 100,00000000000001 yapabilir; bu yüzden sonuç 0–100 aralığına sınırlanır.
 */
internal fun List<WindowAnalysis>.averageScore(score: (WindowAnalysis) -> Double): Double =
    (sumOf { score(it) * it.durationSeconds } / sumOf { it.durationSeconds }).coerceIn(0.0, 100.0)