package com.octosync.mindtracker

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.octosync.mindtracker.domain.Mood
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MainUiState(
    val loading: Boolean = true,
    val showOnboarding: Boolean = false,
)

class MainViewModel(private val app: MindTrackerApp) : ViewModel() {
    private val container = app.container

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    val locked: StateFlow<Boolean> = container.appLock.locked

    private val _pendingMood = MutableStateFlow<Mood?>(null)
    /** Mood tapped on the home screen widget, waiting for the Today screen. */
    val pendingMood: StateFlow<Mood?> = _pendingMood.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = container.settingsRepository.current()
            var onboarding = !settings.onboardingDone
            // Existing v1 users already know the app; skip the intro for them
            if (onboarding && (container.moodRepository.count() > 0 || hasLegacyEntries(app))) {
                container.settingsRepository.markOnboardingDone()
                onboarding = false
            }
            _state.value = MainUiState(loading = false, showOnboarding = onboarding)
        }
    }

    fun setPendingMood(mood: Mood) {
        _pendingMood.value = mood
    }

    fun consumePendingMood() {
        _pendingMood.value = null
    }

    fun unlock() = container.appLock.unlock()

    private fun hasLegacyEntries(context: Context): Boolean =
        context.getSharedPreferences("MoodPrefs", Context.MODE_PRIVATE).all.keys
            .any { it.matches(Regex("\\d{4}_\\d{2}_\\d{2}")) }

    companion object {
        val Factory = viewModelFactory {
            initializer { MainViewModel(this[APPLICATION_KEY] as MindTrackerApp) }
        }
    }
}
