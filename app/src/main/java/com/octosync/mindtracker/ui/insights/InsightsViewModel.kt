package com.octosync.mindtracker.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.octosync.mindtracker.MindTrackerApp
import com.octosync.mindtracker.data.MoodRepository
import com.octosync.mindtracker.domain.InsightPeriod
import com.octosync.mindtracker.domain.InsightsCalculator
import com.octosync.mindtracker.domain.InsightsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class InsightsUiState(
    val loading: Boolean = true,
    val period: InsightPeriod = InsightPeriod.WEEK,
    val summary: InsightsSummary? = null,
    val hasAnyEntries: Boolean = false,
)

class InsightsViewModel(repository: MoodRepository) : ViewModel() {
    private val period = MutableStateFlow(InsightPeriod.WEEK)

    val state: StateFlow<InsightsUiState> = combine(repository.entries, period) { entries, p ->
        InsightsUiState(
            loading = false,
            period = p,
            summary = InsightsCalculator.summarize(entries, p, LocalDate.now()),
            hasAnyEntries = entries.isNotEmpty(),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())

    fun setPeriod(value: InsightPeriod) {
        period.value = value
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                InsightsViewModel((this[APPLICATION_KEY] as MindTrackerApp).container.moodRepository)
            }
        }
    }
}
