package com.mobileppgimu.domain.model

/**
 * Ölçümün içinde bulunabileceği bütün durumlar.
 *
 * `sealed interface` sayesinde `when` ifadesinde bir durum unutulursa kod derlenmez.
 * Durumlar arası geçiş kuralları [com.mobileppgimu.signal.MeasurementSession] içindedir.
 */
sealed interface MeasurementState {
    data object Idle : MeasurementState
    data object PermissionRequired : MeasurementState
    data object Preparing : MeasurementState
    data object WaitingForFinger : MeasurementState
    data object Stabilizing : MeasurementState
    data class Measuring(val elapsedSeconds: Int, val totalSeconds: Int) : MeasurementState

    /** Ham kayıt tamamlandı. Kamera kapanınca bunu [Analyzing] izler. */
    data class Recorded(val recording: PpgRecording) : MeasurementState
    data class Analyzing(val progress: Float) : MeasurementState
    data class Completed(val result: MeasurementResult) : MeasurementState

    /** Analiz bitti ama güvenilir bir sonuç üretilemedi. [result] yalnızca nedeni ve kaliteyi taşır. */
    data class PoorQuality(val result: MeasurementResult) : MeasurementState
    data object Cancelled : MeasurementState
    data class Error(val reason: MeasurementError) : MeasurementState
}

/** Ölçümün sürdürülememe nedeni. Kullanıcıya gösterilecek metin UI katmanında seçilir. */
enum class MeasurementError {
    NO_CAMERA,
    CAMERA_IN_USE,
    CAMERA_FAILED,
    TORCH_FAILED,
    NO_FRAMES,
    NO_FINGER,
}

/** Kamera, flaş ve sensörlerin açık olabileceği durumlar. Bu sırada ikinci ölçüm başlatılamaz. */
val MeasurementState.isActive: Boolean
    get() = when (this) {
        MeasurementState.Preparing,
        MeasurementState.WaitingForFinger,
        MeasurementState.Stabilizing,
        is MeasurementState.Measuring,
        is MeasurementState.Analyzing,
        -> true

        MeasurementState.Idle,
        MeasurementState.PermissionRequired,
        is MeasurementState.Recorded,
        is MeasurementState.Completed,
        is MeasurementState.PoorQuality,
        MeasurementState.Cancelled,
        is MeasurementState.Error,
        -> false
    }
