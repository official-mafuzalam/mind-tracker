package com.octosync.mindtracker

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.ProcessLifecycleOwner
import com.octosync.mindtracker.data.AppDatabase
import com.octosync.mindtracker.data.MoodRepository
import com.octosync.mindtracker.data.SettingsRepository
import com.octosync.mindtracker.data.ThemeMode
import com.octosync.mindtracker.notifications.ReminderScheduler
import com.octosync.mindtracker.ads.AdsManager
import com.octosync.mindtracker.remote.RemoteConfigRepository
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** Simple manual dependency container (the app is small; no DI framework needed). */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database: AppDatabase = AppDatabase.get(context)
    val moodRepository = MoodRepository(context.applicationContext, database.moodDao())
    val settingsRepository = SettingsRepository(context)
    val appLock = AppLockManager()
    val remoteConfig = RemoteConfigRepository(context)
}

class MindTrackerApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Apply the saved theme before the first activity inflates, so the splash, system
        // dialogs and status bar icons match. DataStore is a tiny local file, so this is fast.
        val initial = runBlocking { container.settingsRepository.current() }
        applyThemeMode(initial.themeMode)
        container.appLock.onLockSettingChanged(initial.appLockEnabled) // never flash the journal

        ProcessLifecycleOwner.get().lifecycle.addObserver(container.appLock)

        // Server config: refresh whenever the app comes to the foreground (the cache TTL keeps this cheap)
        AdsManager.attach(this, container.remoteConfig.config)
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                container.appScope.launch { container.remoteConfig.refresh() }
            }
        })

        container.appScope.launch(Dispatchers.IO) {
            AppDatabase.migrateLegacyPreferencesIfNeeded(this@MindTrackerApp)
        }
        container.appScope.launch {
            container.settingsRepository.settings
                .map { it.appLockEnabled }
                .distinctUntilChanged()
                .collect { container.appLock.onLockSettingChanged(it) }
        }
        container.appScope.launch {
            container.settingsRepository.settings
                .map { Triple(it.remindersEnabled, it.reminderHour, it.reminderMinute) }
                .distinctUntilChanged()
                .collect { (enabled, hour, minute) ->
                    ReminderScheduler.schedule(this@MindTrackerApp, enabled, hour, minute)
                }
        }
    }

    companion object {
        fun applyThemeMode(mode: ThemeMode) {
            AppCompatDelegate.setDefaultNightMode(
                when (mode) {
                    ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                },
            )
        }
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as MindTrackerApp).container
