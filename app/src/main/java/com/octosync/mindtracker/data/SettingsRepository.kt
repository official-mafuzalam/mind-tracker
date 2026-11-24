package com.octosync.mindtracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.migrations.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val onboardingDone: Boolean = false,
    val userName: String = "",
    val remindersEnabled: Boolean = true,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val appLockEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reviewPrompted: Boolean = false,
)

private object Keys {
    val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    val USER_NAME = stringPreferencesKey("user_name")
    val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
    val REMINDER_HOUR = intPreferencesKey("reminder_hour")
    val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
    val THEME = stringPreferencesKey("theme_mode")
    val REVIEW_PROMPTED = booleanPreferencesKey("review_prompted")
}

// v1 settings lived in SharedPreferences "MoodPrefs"
private const val LEGACY_PREFS = "MoodPrefs"
private const val LEGACY_HOUR = "notification_hour"
private const val LEGACY_MINUTE = "notification_minute"
private const val LEGACY_LOCK = "app_lock_enabled"

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    produceMigrations = { context ->
        listOf(
            SharedPreferencesMigration(
                context = context,
                sharedPreferencesName = LEGACY_PREFS,
                keysToMigrate = setOf(LEGACY_HOUR, LEGACY_MINUTE, LEGACY_LOCK),
            ) { legacy, current ->
                val old = legacy.getAll()
                current.toMutablePreferences().apply {
                    (old[LEGACY_HOUR] as? Int)?.let { this[Keys.REMINDER_HOUR] = it }
                    (old[LEGACY_MINUTE] as? Int)?.let { this[Keys.REMINDER_MINUTE] = it }
                    (old[LEGACY_LOCK] as? Boolean)?.let { this[Keys.APP_LOCK] = it }
                }.toPreferences()
            },
        )
    },
)

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsDataStore

    val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
            userName = p[Keys.USER_NAME].orEmpty(),
            remindersEnabled = p[Keys.REMINDERS_ENABLED] ?: true,
            reminderHour = p[Keys.REMINDER_HOUR] ?: 20,
            reminderMinute = p[Keys.REMINDER_MINUTE] ?: 0,
            appLockEnabled = p[Keys.APP_LOCK] ?: false,
            themeMode = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            reviewPrompted = p[Keys.REVIEW_PROMPTED] ?: false,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun completeOnboarding(name: String, hour: Int, minute: Int) = store.edit {
        it[Keys.USER_NAME] = name.trim()
        it[Keys.REMINDER_HOUR] = hour
        it[Keys.REMINDER_MINUTE] = minute
        it[Keys.ONBOARDING_DONE] = true
    }

    suspend fun markOnboardingDone() = store.edit { it[Keys.ONBOARDING_DONE] = true }

    suspend fun setUserName(name: String) = store.edit { it[Keys.USER_NAME] = name.trim() }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) = store.edit {
        it[Keys.REMINDERS_ENABLED] = enabled
        it[Keys.REMINDER_HOUR] = hour
        it[Keys.REMINDER_MINUTE] = minute
    }

    suspend fun setAppLock(enabled: Boolean) = store.edit { it[Keys.APP_LOCK] = enabled }

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[Keys.THEME] = mode.name }

    suspend fun markReviewPrompted() = store.edit { it[Keys.REVIEW_PROMPTED] = true }
}
