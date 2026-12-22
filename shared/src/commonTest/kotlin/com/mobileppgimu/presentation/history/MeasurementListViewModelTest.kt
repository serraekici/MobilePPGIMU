package com.mobileppgimu.presentation.history

import com.mobileppgimu.data.repository.InMemoryMeasurementRepository
import com.mobileppgimu.syntheticResult
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MeasurementListViewModelTest {
    // viewModelScope ana iş parçacığını (Dispatchers.Main) kullanır; testte bunun yerine sahtesi konur.
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun startsEmptyAndFollowsRepository() = runTest {
        val repository = InMemoryMeasurementRepository()
        val viewModel = MeasurementListViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.measurements.collect {} }

        assertEquals(emptyList(), viewModel.measurements.value)
        repository.save(syntheticResult("a"))
        assertEquals(listOf("a"), viewModel.measurements.value.map { it.id })
    }
}
