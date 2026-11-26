package com.octosync.mindtracker.remote

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.octosync.mindtracker.appContainer
import java.util.concurrent.TimeUnit

/** The live remote config for UI. Previews get the built-in defaults. */
@Composable
fun rememberRemoteConfig(): RemoteConfig {
    if (LocalInspectionMode.current) return RemoteConfig()
    val config by LocalContext.current.appContainer.remoteConfig.config.collectAsStateWithLifecycle()
    return config
}

/** Whole days since the app was first installed on this device. */
fun Context.installAgeDays(): Long {
    val installedAt = runCatching { packageManager.getPackageInfo(packageName, 0).firstInstallTime }
        .getOrDefault(System.currentTimeMillis())
    return TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - installedAt).coerceAtLeast(0)
}

/** Feature flag keys the server can switch off. Keep in sync with the admin's `features` section. */
object Feature {
    const val INSIGHTS_SHARE = "insights_share"
    const val JOURNAL_CALENDAR = "journal_calendar"
    const val APP_LOCK = "app_lock"
    const val WIDGET_QUICK_CHECKIN = "widget_quick_checkin"
}
