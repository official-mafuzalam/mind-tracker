package com.octosync.mindtracker.ui.update

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.octosync.mindtracker.R
import com.octosync.mindtracker.ui.findActivity
import com.octosync.mindtracker.remote.Announcement
import com.octosync.mindtracker.remote.UpdateInfo
import com.octosync.mindtracker.remote.UpdateType
import com.octosync.mindtracker.ui.components.SectionCard
import com.octosync.mindtracker.ui.openStoreListing
import com.octosync.mindtracker.ui.openUrl
import java.util.concurrent.TimeUnit

private const val PREFS = "update_prompt"
private const val KEY_LAST_SHOWN = "last_shown_"
private const val KEY_DISMISSED = "dismissed_announcements"

/**
 * Applies the server's update decision.
 * - force: a blocking dialog that can only be left through the store.
 * - recommended: a dismissible dialog, shown again only after `remind_after_hours`.
 * - optional: never interrupts; Settings can still show it.
 */
@Composable
fun UpdateGate(update: UpdateInfo) {
    if (!update.isNewer) return
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val versionKey = KEY_LAST_SHOWN + update.latestVersionCode
    var hidden by remember(update.latestVersionCode) {
        val last = prefs.getLong(versionKey, 0L)
        val waitMs = TimeUnit.HOURS.toMillis(update.remindAfterHours.toLong())
        mutableStateOf(update.type != UpdateType.FORCE && System.currentTimeMillis() - last < waitMs)
    }
    if (update.type == UpdateType.OPTIONAL || hidden) return

    val force = update.type == UpdateType.FORCE
    val dismiss = {
        prefs.edit { putLong(versionKey, System.currentTimeMillis()) }
        hidden = true
    }
    AlertDialog(
        onDismissRequest = { if (!force) dismiss() },
        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
        title = {
            Text(
                stringResource(
                    if (force) R.string.update_required_title else R.string.update_available_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                update.latestVersionName?.let { Text(stringResource(R.string.update_version, it)) }
                update.releaseNotes?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (force) Text(stringResource(R.string.update_required_body))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                startPlayUpdate(context, force)
                if (!force) dismiss()
            }) { Text(stringResource(R.string.update_now)) }
        },
        dismissButton = if (force) null else {
            { TextButton(onClick = dismiss) { Text(stringResource(R.string.update_later)) } }
        },
    )
}

/**
 * Starts Google Play's in-app update (immediate when forced, flexible otherwise).
 * Falls back to the store listing when Play can't offer it (sideload, not yet rolled out, errors).
 */
private fun startPlayUpdate(context: Context, force: Boolean) {
    val activity = context.findActivity()
    if (activity == null) {
        context.openStoreListing()
        return
    }
    val manager = AppUpdateManagerFactory.create(context)
    val type = if (force) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
    manager.appUpdateInfo
        .addOnSuccessListener { info ->
            if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(type)) {
                runCatching { manager.startUpdateFlow(info, activity, AppUpdateOptions.newBuilder(type).build()) }
                    .onFailure { context.openStoreListing() }
            } else {
                context.openStoreListing()
            }
        }
        .addOnFailureListener { context.openStoreListing() }
}

/** Server announcements as dismissible cards. Dismissed IDs persist. */
@Composable
fun AnnouncementCards(announcements: List<Announcement>, modifier: Modifier = Modifier) {
    if (announcements.isEmpty()) return
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var dismissed by remember { mutableStateOf(prefs.getStringSet(KEY_DISMISSED, emptySet()).orEmpty()) }
    val visible = announcements.filter { it.id !in dismissed }
    if (visible.isEmpty()) return

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        visible.forEach { item ->
            SectionCard(color = MaterialTheme.colorScheme.secondaryContainer) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        item.title?.let {
                            Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Text(item.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Row {
                            item.url?.let { url ->
                                TextButton(onClick = { context.openUrl(url) }) { Text(stringResource(R.string.announcement_open)) }
                            }
                            TextButton(onClick = {
                                dismissed = dismissed + item.id
                                prefs.edit { putStringSet(KEY_DISMISSED, dismissed) }
                            }) { Text(stringResource(R.string.announcement_dismiss)) }
                        }
                    }
                }
            }
        }
    }
}
