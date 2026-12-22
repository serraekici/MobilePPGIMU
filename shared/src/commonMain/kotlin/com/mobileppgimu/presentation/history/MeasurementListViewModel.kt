package com.mobileppgimu.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobileppgimu.domain.model.MeasurementResult
import com.mobileppgimu.domain.repository.MeasurementRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Kayıtlı ölçümleri ekrana taşır. Ana ekran (yalnızca en yeni kayıt) ve geçmiş ekranı kullanır.
 *
 * MVVM'de ViewModel, ekranın göstereceği durumu tutar; ekran yalnızca bu durumu çizer.
 * Ekran görünmez olduktan 5 saniye sonra veri dinleme durur (WhileSubscribed).
 */
class MeasurementListViewModel(repository: MeasurementRepository) : ViewModel() {
    val measurements: StateFlow<List<MeasurementResult>> = repository.observeAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = emptyList(),
        )
}
