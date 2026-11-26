package com.octosync.mindtracker

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.activity.compose.setContent
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.remote.Feature
import com.octosync.mindtracker.ui.lock.LockScreen
import com.octosync.mindtracker.ui.navigation.MindTrackerNavHost
import com.octosync.mindtracker.ui.theme.MindTrackerTheme
import com.octosync.mindtracker.widget.MoodGlanceWidget
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Single activity. AppCompatActivity (a FragmentActivity) is required by BiometricPrompt and per-app languages. */
class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { viewModel.state.value.loading }
        if (savedInstanceState == null) handleWidgetIntent(intent)

        // Hide the journal from the recents screen and screenshots while App Lock is on
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                appContainer.settingsRepository.settings
                    .map { it.appLockEnabled }
                    .distinctUntilChanged()
                    .collect { secure ->
                        if (secure) {
                            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
            }
        }

        setContent {
            MindTrackerTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val locked by viewModel.locked.collectAsStateWithLifecycle()
                val pendingMood by viewModel.pendingMood.collectAsStateWithLifecycle()
                if (!state.loading) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        MindTrackerNavHost(
                            showOnboarding = state.showOnboarding,
                            pendingMood = pendingMood,
                            onPendingMoodConsumed = viewModel::consumePendingMood,
                            // Keep TalkBack from reading the journal behind the lock screen
                            modifier = if (locked) Modifier.clearAndSetSemantics { } else Modifier,
                        )
                        AnimatedVisibility(visible = locked, enter = fadeIn(), exit = fadeOut()) {
                            LockScreen(onUnlocked = viewModel::unlock)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val mood = Mood.fromKey(intent?.getStringExtra(MoodGlanceWidget.EXTRA_MOOD)) ?: return
        // Server can switch quick check-in off; the widget then just opens the app
        if (appContainer.remoteConfig.current.isFeatureEnabled(Feature.WIDGET_QUICK_CHECKIN)) {
            viewModel.setPendingMood(mood)
        }
        intent?.removeExtra(MoodGlanceWidget.EXTRA_MOOD)
    }
}
