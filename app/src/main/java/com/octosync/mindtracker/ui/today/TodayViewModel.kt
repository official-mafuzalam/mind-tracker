package com.octosync.mindtracker.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.octosync.mindtracker.MindTrackerApp
import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.data.MoodRepository
import com.octosync.mindtracker.data.SettingsRepository
import com.octosync.mindtracker.domain.DateKeys
import com.octosync.mindtracker.domain.InsightsCalculator
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.remote.RemoteConfigRepository
import com.octosync.mindtracker.remote.installAgeDays
import com.octosync.mindtracker.ui.components.CheckInDraft
import com.octosync.mindtracker.ui.components.WeekDayUi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayUiState(
    val loading: Boolean = true,
    val userName: String = "",
    val today: LocalDate = LocalDate.now(),
    val todayEntry: MoodEntity? = null,
    val isEditing: Boolean = false,
    val draft: CheckInDraft = CheckInDraft(),
    val saving: Boolean = false,
    val streak: Int = 0,
    val week: List<WeekDayUi> = emptyList(),
) {
    val showForm: Boolean get() = todayEntry == null || isEditing
}

sealed interface TodayEvent {
    data class Saved(val mood: Mood) : TodayEvent
    data object RequestReview : TodayEvent
}

class TodayViewModel(
    private val repository: MoodRepository,
    private val settings: SettingsRepository,
    private val remoteConfig: RemoteConfigRepository,
    private val installAgeDays: () -> Long,
) : ViewModel() {

    private val day = MutableStateFlow(LocalDate.now())
    private val draft = MutableStateFlow(CheckInDraft())
    private val editing = MutableStateFlow(false)
    private val saving = MutableStateFlow(false)

    private val _events = Channel<TodayEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val state: StateFlow<TodayUiState> = combine(
        repository.entries,
        settings.settings,
        day,
        draft,
        combine(editing, saving) { e, s -> e to s },
    ) { entries, appSettings, today, currentDraft, (isEditing, isSaving) ->
        val byDay = InsightsCalculator.latestPerDay(entries)
        TodayUiState(
            loading = false,
            userName = appSettings.userName,
            today = today,
            todayEntry = byDay[today],
            isEditing = isEditing,
            draft = currentDraft,
            saving = isSaving,
            streak = InsightsCalculator.currentStreak(byDay.keys, today),
            week = (6 downTo 0).map { offset ->
                val date = today.minusDays(offset.toLong())
                WeekDayUi(date, Mood.fromKey(byDay[date]?.mood))
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    /** Called on resume so the screen rolls over at midnight. */
    fun refreshDay() {
        day.value = LocalDate.now()
    }

    fun selectMood(mood: Mood) = draft.update { it.copy(mood = mood) }

    fun setIntensity(value: Int) = draft.update { it.copy(intensity = value.coerceIn(1, 10)) }

    fun toggleTag(key: String) = draft.update { d ->
        val existing = d.tags.firstOrNull { it.equals(key, ignoreCase = true) }
        d.copy(tags = if (existing != null) d.tags - existing else d.tags + key)
    }

    fun setNote(text: String) = draft.update { it.copy(note = text.take(CheckInDraft.NOTE_LIMIT)) }

    fun startEdit() {
        val entry = state.value.todayEntry ?: return
        draft.value = CheckInDraft.from(entry)
        editing.value = true
    }

    fun cancelEdit() {
        editing.value = false
        draft.value = CheckInDraft()
    }

    /** Mood tapped on the home screen widget. */
    fun preselect(mood: Mood) {
        viewModelScope.launch {
            val existing = repository.latestForDate(DateKeys.today())
            if (existing != null) {
                draft.value = CheckInDraft.from(existing).copy(mood = mood)
                editing.value = true
            } else {
                draft.update { it.copy(mood = mood) }
            }
        }
    }

    fun save() {
        val current = draft.value
        val mood = current.mood ?: return
        if (saving.value) return
        saving.value = true
        viewModelScope.launch {
            try {
                val date = day.value
                // One check-in per day: always update today's entry if it exists (no duplicates)
                val existing = repository.latestForDate(DateKeys.of(date))
                repository.save(existing, date, mood, current.intensity, current.tags, current.note.trim())
                editing.value = false
                draft.value = CheckInDraft()
                _events.send(TodayEvent.Saved(mood))
                maybeAskForReview(mood)
            } finally {
                saving.value = false
            }
        }
    }

    /**
     * Ask for a Play review only on a good day, after real usage, once. The server can switch the
     * prompt off or change the thresholds (`custom.review_prompt`); otherwise a 7-day streak or
     * 10 days of check-ins qualifies.
     */
    private suspend fun maybeAskForReview(mood: Mood) {
        if (!mood.isPositive) return
        val appSettings = settings.current()
        if (appSettings.reviewPrompted) return
        val rules = remoteConfig.current.reviewPrompt
        if (rules != null && (!rules.enabled || installAgeDays() < rules.minDaysSinceInstall)) return
        val days = InsightsCalculator.latestPerDay(repository.getAll()).keys
        val qualifies = if (rules != null) {
            days.size >= rules.minCheckins
        } else {
            InsightsCalculator.currentStreak(days, LocalDate.now()) >= 7 || days.size >= 10
        }
        if (qualifies) {
            settings.markReviewPrompted()
            _events.send(TodayEvent.RequestReview)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MindTrackerApp
                val container = app.container
                TodayViewModel(
                    container.moodRepository,
                    container.settingsRepository,
                    container.remoteConfig,
                    installAgeDays = { app.installAgeDays() },
                )
            }
        }
    }
}
