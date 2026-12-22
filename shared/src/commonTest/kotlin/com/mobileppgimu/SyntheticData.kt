package com.mobileppgimu

import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.model.MotionLevel
import com.mobileppgimu.domain.model.PpgFrame
import com.mobileppgimu.domain.model.PpgSample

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

/** SENTETİK kare: flaşla aydınlanmış parmak gibi kırmızı ağırlıklı sabit renk. */
fun syntheticFinger(timestampNanos: Long) =
    PpgFrame(PpgSample(timestampNanos, red = 200.0, green = 30.0, blue = 20.0), saturatedFraction = 0.0)

/** SENTETİK kare: parmak yokken görülen beyaz yüzey. */
fun syntheticTable(timestampNanos: Long) =
    PpgFrame(PpgSample(timestampNanos, red = 180.0, green = 180.0, blue = 180.0), saturatedFraction = 0.0)
