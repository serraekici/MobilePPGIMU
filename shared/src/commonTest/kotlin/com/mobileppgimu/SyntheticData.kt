package com.mobileppgimu

import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.model.MotionLevel

/** SENTETİK test verisi. Gerçek bir insan ölçümü değildir; yalnızca testlerde kullanılır. */
fun syntheticResult(id: String, timestampMillis: Long = 0L) = MeasurementResult(
    id = id,
    timestampMillis = timestampMillis,
    durationSeconds = 60,
    bpm = 60.0,
    meanPpiMs = 1000.0,
    rmssdMs = null,
    sdnnMs = null,
    signalQualityScore = 90.0,
    validBeatCount = 60,
    rejectedBeatCount = 0,
    motionLevel = MotionLevel.LOW,
    invalidReason = null,
    algorithmVersion = "test",
)
