package com.mobileppgimu.signal

import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.domain.model.MotionAnalysisResult
import com.mobileppgimu.domain.model.MotionSample
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.signal.analysis.NANOS_PER_SECOND
import com.mobileppgimu.signal.analysis.computeSamplingStats
import com.mobileppgimu.signal.motion.MotionAnalyzer
import com.mobileppgimu.signal.quality.FingerDetector

/**
 * Tek bir ölçümün durum makinesi. Her kamera karesinde bir adım ilerler:
 *
 * ```
 * Preparing → WaitingForFinger → Stabilizing → Measuring → Recorded
 *                   ▲   │             │            │
 *                   │   └─► Error     │            │
 *                   └─────────────────┴────────────┘  parmak kalkarsa
 * ```
 *
 * Süreler saatten değil karelerin zaman damgalarından ölçülür. Bu sayede 60 saniye gerçekten 60 saniyelik
 * sinyal demektir ve testler beklemeden çalışır. Sınıf tek iş parçacığından kullanılmalıdır.
 */
class MeasurementSession(private val config: MeasurementConfig) {
    private val fingerDetector = FingerDetector(config.fingerThresholds)
    private val recorded = mutableListOf<PpgSample>()
    private val contacts = mutableListOf<FingerContact>()
    private val motionAnalyzer = MotionAnalyzer(config.motionThresholds)
    private val motionSamples = ArrayDeque<MotionSample>()
    private var clocksAligned = true
    private var phaseStartNanos = 0L
    private var lastTouchNanos = 0L
    private var lastFrameNanos: Long? = null

    var state: MeasurementState = MeasurementState.Preparing
        private set

    var contact: FingerContact = FingerContact.NONE
        private set

    /** Şu ana kadar kaydedilen örnekler. Kayıt başlamadıysa boştur. */
    val samples: List<PpgSample>
        get() = recorded

    /**
     * Pozlama ne zaman kilitlenmeli? Kararlılık süresinin ilk yarısı kameranın ışığa uyum sağlamasına
     * ayrılır; kilitlemenin yaratabileceği sıçrama da kayıt başlamadan, ikinci yarıda kalır.
     */
    var shouldLockExposure: Boolean = false
        private set

    /**
     * Hareket sensöründen gelen örneği saklar. Sensörler kameradan bağımsız hızda çalışır; eşleme burada
     * değil, ölçüm bittikten sonra zaman damgalarıyla yapılır.
     */
    fun onMotion(sample: MotionSample) {
        motionSamples.addLast(sample)
        // Kayıt dışında yalnızca canlı göstergeye yetecek kadar veri tutulur.
        if (state !is MeasurementState.Measuring) {
            val oldest = sample.timestampNanos - LIVE_MOTION_SECONDS * NANOS_PER_SECOND
            while (motionSamples.first().timestampNanos < oldest) motionSamples.removeFirst()
        }
    }

    /** Son saniyelerin hareket seviyesi. Hareket sensörü yoksa `null`. */
    fun liveMotion(): MotionAnalysisResult? {
        val newest = motionSamples.lastOrNull()?.timestampNanos ?: return null
        val recent = motionSamples.takeLastWhile {
            newest - it.timestampNanos <= LIVE_MOTION_SECONDS * NANOS_PER_SECOND
        }
        return motionAnalyzer.analyze(recent)
    }

    /** Canlı kalite göstergesi için kaydın son [seconds] saniyesi. O kadar kayıt birikmediyse `null`. */
    fun recentRecording(seconds: Int): PpgRecording? {
        val end = recorded.lastOrNull()?.timestampNanos ?: return null
        val start = end - seconds * NANOS_PER_SECOND
        if (recorded.first().timestampNanos > start) return null
        return recordingOf(recorded.count { it.timestampNanos >= start }, start, end)
    }

    fun onFrame(frame: PpgFrame): MeasurementState {
        val now = frame.sample.timestampNanos
        // Tekrarlanan veya geriye giden zaman damgası hız hesabını bozar, kare atlanır.
        if (lastFrameNanos?.let { now <= it } == true) return state
        lastFrameNanos = now

        contact = fingerDetector.classify(frame)
        if (contact.isTouching) lastTouchNanos = now
        if (state == MeasurementState.Preparing) waitForFinger(now)

        when (state) {
            MeasurementState.WaitingForFinger -> when {
                contact.isTouching -> {
                    phaseStartNanos = now
                    state = MeasurementState.Stabilizing
                }
                now - phaseStartNanos >= config.fingerWaitTimeoutSeconds * NANOS_PER_SECOND ->
                    state = MeasurementState.Error(MeasurementError.NO_FINGER)
            }

            MeasurementState.Stabilizing -> {
                val elapsed = now - phaseStartNanos
                val required = config.stabilizationSeconds * NANOS_PER_SECOND
                when {
                    !contact.isTouching -> waitForFinger(now)
                    elapsed >= required -> {
                        phaseStartNanos = now
                        record(frame, now)
                    }
                    else -> shouldLockExposure = elapsed >= required / 2
                }
            }

            is MeasurementState.Measuring ->
                if (now - lastTouchNanos > config.fingerLossToleranceMillis * NANOS_PER_MILLI) {
                    waitForFinger(now)
                } else {
                    record(frame, now)
                }

            else -> Unit
        }
        return state
    }

    private fun waitForFinger(now: Long) {
        recorded.clear()
        contacts.clear()
        clocksAligned = true
        shouldLockExposure = false
        phaseStartNanos = now
        state = MeasurementState.WaitingForFinger
    }

    private fun record(frame: PpgFrame, now: Long) {
        recorded += frame.sample
        contacts += contact
        clocksAligned = clocksAligned && frame.clockAligned

        val elapsedSeconds = ((now - phaseStartNanos) / NANOS_PER_SECOND).toInt()
        state = if (elapsedSeconds >= config.durationSeconds) {
            MeasurementState.Recorded(recordingOf(recorded.size, phaseStartNanos, now))
        } else {
            MeasurementState.Measuring(elapsedSeconds, config.durationSeconds)
        }
    }

    private fun recordingOf(sampleCount: Int, startNanos: Long, endNanos: Long): PpgRecording {
        val samples = recorded.takeLast(sampleCount)
        return PpgRecording(
            samples = samples,
            stats = computeSamplingStats(samples.map { it.timestampNanos }),
            contacts = contacts.takeLast(sampleCount),
            motion = motionSamples.filter { it.timestampNanos in startNanos..endNanos },
            clocksAligned = clocksAligned,
        )
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
        const val LIVE_MOTION_SECONDS = 2
    }
}
