package com.octosync.mindtracker.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.octosync.mindtracker.MindTrackerApp
import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.data.MoodRepository
import com.octosync.mindtracker.domain.DateKeys
import com.octosync.mindtracker.domain.InsightsCalculator
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.ui.components.CheckInDraft
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class JournalUiState(
    val loading: Boolean = true,
    val month: YearMonth = YearMonth.now(),
    val today: LocalDate = LocalDate.now(),
    val moodsByDate: Map<LocalDate, Mood> = emptyMap(),
    val entries: List<MoodEntity> = emptyList(),
    val filter: Mood? = null,
    val totalEntries: Int = 0,
)

/** Editor bottom sheet: edit an entry, or back-fill a missed day. */
data class JournalEditor(
    val date: LocalDate,
    val existing: MoodEntity?,
    val draft: CheckInDraft,
    val saving: Boolean = false,
)

sealed interface JournalEvent {
    data class Deleted(val entry: MoodEntity) : JournalEvent
    data object Saved : JournalEvent
}

class JournalViewModel(private val repository: MoodRepository) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val filter = MutableStateFlow<Mood?>(null)

    private val _selected = MutableStateFlow<MoodEntity?>(null)
    val selected: StateFlow<MoodEntity?> = _selected.asStateFlow()

    private val _editor = MutableStateFlow<JournalEditor?>(null)
    val editor: StateFlow<JournalEditor?> = _editor.asStateFlow()

    private val _events = Channel<JournalEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val state: StateFlow<JournalUiState> = combine(repository.entries, month, filter) { entries, m, f ->
        val byDay = InsightsCalculator.latestPerDay(entries)
        JournalUiState(
            loading = false,
            month = m,
            today = LocalDate.now(),
            moodsByDate = byDay
                .filterKeys { YearMonth.from(it) == m }
                .mapNotNull { (date, e) -> Mood.fromKey(e.mood)?.let { date to it } }
                .toMap(),
            entries = entries.filter { e ->
                val date = DateKeys.parse(e.dateKey)
                date != null && YearMonth.from(date) == m && (f == null || e.mood.equals(f.key, ignoreCase = true))
            },
            filter = f,
            totalEntries = entries.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JournalUiState())

    fun previousMonth() = month.update { it.minusMonths(1) }

    fun nextMonth() = month.update { if (it.isBefore(YearMonth.now())) it.plusMonths(1) else it }

    fun setFilter(mood: Mood?) {
        filter.value = mood
    }

    fun onDayClick(date: LocalDate) {
        viewModelScope.launch {
            val existing = repository.latestForDate(DateKeys.of(date))
            if (existing != null) _selected.value = existing else openEditor(date, null)
        }
    }

    fun select(entry: MoodEntity?) {
        _selected.value = entry
    }

    fun edit(entry: MoodEntity) {
        _selected.value = null
        val date = DateKeys.parse(entry.dateKey) ?: return
        openEditor(date, entry)
    }

    private fun openEditor(date: LocalDate, existing: MoodEntity?) {
        _editor.value = JournalEditor(date, existing, existing?.let { CheckInDraft.from(it) } ?: CheckInDraft())
    }

    fun closeEditor() {
        _editor.value = null
    }

    fun updateDraft(transform: (CheckInDraft) -> CheckInDraft) =
        _editor.update { it?.copy(draft = transform(it.draft)) }

    fun saveEditor() {
        val ed = _editor.value ?: return
        val mood = ed.draft.mood ?: return
        if (ed.saving) return
        _editor.value = ed.copy(saving = true)
        viewModelScope.launch {
            repository.save(ed.existing, ed.date, mood, ed.draft.intensity, ed.draft.tags, ed.draft.note.trim())
            _editor.value = null
            _events.send(JournalEvent.Saved)
        }
    }

    fun delete(entry: MoodEntity) {
        _selected.value = null
        viewModelScope.launch {
            repository.delete(entry)
            _events.send(JournalEvent.Deleted(entry))
        }
    }

    fun undoDelete(entry: MoodEntity) {
        viewModelScope.launch { repository.restore(entry) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                JournalViewModel((this[APPLICATION_KEY] as MindTrackerApp).container.moodRepository)
            }
        }
    }
}
