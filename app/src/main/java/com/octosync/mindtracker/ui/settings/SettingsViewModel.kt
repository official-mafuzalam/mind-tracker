package com.octosync.mindtracker.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.octosync.mindtracker.MindTrackerApp
import com.octosync.mindtracker.data.AppSettings
import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.data.MoodRepository
import com.octosync.mindtracker.data.SettingsRepository
import com.octosync.mindtracker.data.ThemeMode
import com.octosync.mindtracker.domain.InsightPeriod
import com.octosync.mindtracker.domain.InsightsCalculator
import com.octosync.mindtracker.domain.InsightsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

sealed interface SettingsEvent {
    data class Exported(val success: Boolean) : SettingsEvent
    data object DataDeleted : SettingsEvent
}

class SettingsViewModel(
    private val repository: MoodRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<AppSettings?> = settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setName(name: String) = viewModelScope.launch { settings.setUserName(name.take(40)) }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) =
        viewModelScope.launch { settings.setReminder(enabled, hour, minute) }

    fun setAppLock(enabled: Boolean) = viewModelScope.launch { settings.setAppLock(enabled) }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch {
        settings.setThemeMode(mode)
        MindTrackerApp.applyThemeMode(mode)
    }

    suspend fun allTimeSummary(): InsightsSummary =
        InsightsCalculator.summarize(repository.getAll(), InsightPeriod.ALL, LocalDate.now())

    fun exportCsv(uri: Uri, resolver: ContentResolver) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val csv = buildCsv(repository.getAll())
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())) // UTF-8 BOM so Excel shows non-Latin notes
                    out.write(csv.toByteArray(Charsets.UTF_8))
                } ?: error("No output stream")
            }.isSuccess
        }
        _events.send(SettingsEvent.Exported(ok))
    }

    fun deleteAll() = viewModelScope.launch {
        repository.deleteAll()
        _events.send(SettingsEvent.DataDeleted)
    }

    companion object {
        fun buildCsv(entries: List<MoodEntity>): String {
            val time = SimpleDateFormat("HH:mm", Locale.US)
            fun cell(value: String) = "\"" + value.replace("\"", "\"\"") + "\""
            return buildString {
                append("Date,Time,Mood,Intensity,Tags,Note\n")
                entries.forEach { e ->
                    append(cell(e.dateKey.replace('_', '-'))).append(',')
                    append(cell(time.format(Date(e.timestamp)))).append(',')
                    append(cell(e.mood)).append(',')
                    append(e.intensity).append(',')
                    append(cell(e.tags)).append(',')
                    append(cell(e.note)).append('\n')
                }
            }
        }

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MindTrackerApp).container
                SettingsViewModel(container.moodRepository, container.settingsRepository)
            }
        }
    }
}
