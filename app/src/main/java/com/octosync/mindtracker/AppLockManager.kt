package com.octosync.mindtracker

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Decides when the journal must be hidden behind the lock screen:
 * on cold start, and when the whole app returns after more than [RELOCK_AFTER_MS] in the background.
 * Short trips (file picker, share sheet, biometric dialog) do not re-lock — a v1 bug.
 * Registered on ProcessLifecycleOwner so it sees the app as a whole, not single activities.
 */
class AppLockManager : DefaultLifecycleObserver {

    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    @Volatile
    var lockEnabled: Boolean = false
        private set
    private var initialised = false
    private var backgroundedAt = 0L

    /** Called whenever the setting is loaded or changed. */
    fun onLockSettingChanged(enabled: Boolean) {
        lockEnabled = enabled
        if (!initialised) {
            initialised = true
            _locked.value = enabled // cold start
        } else if (!enabled) {
            _locked.value = false
        }
    }

    fun unlock() {
        _locked.value = false
    }

    override fun onStop(owner: LifecycleOwner) {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart(owner: LifecycleOwner) {
        if (lockEnabled && backgroundedAt != 0L &&
            SystemClock.elapsedRealtime() - backgroundedAt > RELOCK_AFTER_MS
        ) {
            _locked.value = true
        }
    }

    companion object {
        const val RELOCK_AFTER_MS = 30_000L
    }
}
