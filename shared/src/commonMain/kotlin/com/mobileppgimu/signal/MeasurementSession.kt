package com.mobileppgimu.signal

import com.mobileppgimu.domain.model.FingerContact
import com.mobileppgimu.domain.model.MeasurementConfig
import com.mobileppgimu.domain.model.MeasurementError
import com.mobileppgimu.domain.model.MeasurementState
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.domain.model.PpgRecording
import com.mobileppgimu.domain.model.PpgSample
import com.mobileppgimu.signal.analysis.NANOS_PER_SECOND
import com.mobileppgimu.signal.analysis.computeSamplingStats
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
    private var touchingFrames = 0
    private var saturatedFrames = 0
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
        touchingFrames = 0
        saturatedFrames = 0
        shouldLockExposure = false
        phaseStartNanos = now
        state = MeasurementState.WaitingForFinger
    }

    private fun record(frame: PpgFrame, now: Long) {
        recorded += frame.sample
        if (contact.isTouching) touchingFrames++
        if (contact == FingerContact.SATURATED) saturatedFrames++

        val elapsedSeconds = ((now - phaseStartNanos) / NANOS_PER_SECOND).toInt()
        state = if (elapsedSeconds >= config.durationSeconds) {
            MeasurementState.Recorded(
                PpgRecording(
                    samples = recorded.toList(),
                    stats = computeSamplingStats(recorded.map { it.timestampNanos }),
                    contactFraction = touchingFrames.toDouble() / recorded.size,
                    saturatedFrameFraction = saturatedFrames.toDouble() / recorded.size,
                ),
            )
        } else {
            MeasurementState.Measuring(elapsedSeconds, config.durationSeconds)
        }
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
