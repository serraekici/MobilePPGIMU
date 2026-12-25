package com.mobileppgimu.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobileppgimu.domain.model.BaselineProfile
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.model.baselineProfileOf
import com.mobileppgimu.domain.repository.MeasurementRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Kayıtlı ölçümleri ve onlardan hesaplanan kişisel referansı ekranlara taşır.
 *
 * MVVM'de ViewModel, ekranın göstereceği durumu tutar; ekran yalnızca bu durumu çizer.
 * Ekran görünmez olduktan 5 saniye sonra veri dinleme durur (WhileSubscribed).
 */
class MeasurementListViewModel(
    private val repository: MeasurementRepository,
    requiredBaselineCount: Int,
) : ViewModel() {
    /** Veritabanı okunana kadar `null`; böylece ekran "kayıt yok" yazısını yanlışlıkla göstermez. */
    val measurements: StateFlow<List<MeasurementResult>?> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000), null)

    val baseline: StateFlow<BaselineProfile> = repository.observeAll()
        .map { baselineProfileOf(it, requiredBaselineCount) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000), BaselineProfile.Empty)

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun deleteAll() {
        viewModelScope.launch { repository.deleteAll() }
    }

    fun resetBaseline() {
        viewModelScope.launch { repository.clearBaseline() }
    }
}