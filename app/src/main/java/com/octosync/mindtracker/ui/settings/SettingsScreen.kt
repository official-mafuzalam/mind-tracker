package com.octosync.mindtracker.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octosync.mindtracker.BuildConfig
import com.octosync.mindtracker.R
import com.octosync.mindtracker.ads.AdsManager
import com.octosync.mindtracker.data.AppSettings
import com.octosync.mindtracker.data.ThemeMode
import com.octosync.mindtracker.domain.InsightPeriod
import com.octosync.mindtracker.ui.Links
import com.octosync.mindtracker.ui.LocalSnackbarHostState
import com.octosync.mindtracker.ui.ShareSummary
import com.octosync.mindtracker.ui.components.SectionCard
import com.octosync.mindtracker.ui.findActivity
import com.octosync.mindtracker.ui.formatTimeOfDay
import com.octosync.mindtracker.ui.lock.Biometrics
import com.octosync.mindtracker.ui.openStoreListing
import com.octosync.mindtracker.ui.openUrl
import com.octosync.mindtracker.ui.emailSupport
import com.octosync.mindtracker.remote.Feature
import com.octosync.mindtracker.remote.rememberRemoteConfig
import com.octosync.mindtracker.ui.preview.PreviewData
import com.octosync.mindtracker.ui.preview.PreviewSurface
import com.octosync.mindtracker.ui.preview.ScreenPreviews
import com.octosync.mindtracker.ui.shareText
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class SettingsDialog { NAME, THEME, LANGUAGE, DELETE }

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val privacyOptionsRequired by AdsManager.privacyOptionsRequired.collectAsStateWithLifecycle()
    val remote = rememberRemoteConfig()
    val context = LocalContext.current
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is SettingsEvent.Exported -> if (event.success) R.string.export_success else R.string.export_failed
                SettingsEvent.DataDeleted -> R.string.data_deleted
            }
            snackbar.showSnackbar(context.getString(message))
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.exportCsv(uri, context.contentResolver)
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val s = settings ?: return@rememberLauncherForActivityResult
        viewModel.setReminder(granted, s.reminderHour, s.reminderMinute)
        if (!granted) scope.launch { snackbar.showSnackbar(context.getString(R.string.notifications_denied)) }
    }

    val s = settings ?: return
    val actions = SettingsActions(
        onBack = onBack,
        onEditName = { dialog = SettingsDialog.NAME },
        onToggleReminders = {
            val enable = !s.remindersEnabled
            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.setReminder(enable, s.reminderHour, s.reminderMinute)
            }
        },
        onPickReminderTime = {
            TimePickerDialog(context, { _, h, m ->
                viewModel.setReminder(true, h, m)
                scope.launch {
                    snackbar.showSnackbar(context.getString(R.string.reminder_set, formatTimeOfDay(context, h, m)))
                }
            }, s.reminderHour, s.reminderMinute, DateFormat.is24HourFormat(context)).show()
        },
        onToggleAppLock = toggle@{
            val activity = context.findActivity() as? FragmentActivity ?: return@toggle
            if (!Biometrics.isAvailable(context)) {
                if (s.appLockEnabled) {
                    viewModel.setAppLock(false)
                } else {
                    scope.launch { snackbar.showSnackbar(context.getString(R.string.app_lock_unavailable)) }
                }
                return@toggle
            }
            // Confirm identity both to turn the lock on (proves it works) and off
            Biometrics.authenticate(
                activity,
                title = context.getString(R.string.lock_prompt_title),
                subtitle = context.getString(R.string.lock_prompt_subtitle),
                onSuccess = { viewModel.setAppLock(!s.appLockEnabled) },
                onError = { },
            )
        },
        onPrivacyChoices = { context.findActivity()?.let { AdsManager.showPrivacyOptions(it) } },
        onPrivacyPolicy = { context.openUrl(remote.links.privacyPolicy) },
        onTheme = { dialog = SettingsDialog.THEME },
        onLanguage = { dialog = SettingsDialog.LANGUAGE },
        onExportCsv = { exportLauncher.launch("mind_tracker_${LocalDate.now()}.csv") },
        onShareSummary = {
            scope.launch {
                context.shareText(ShareSummary.build(context, viewModel.allTimeSummary(), InsightPeriod.ALL))
            }
        },
        onDeleteAll = { dialog = SettingsDialog.DELETE },
        onCrisisHelp = { context.openUrl(Links.CRISIS_HELP) },
        onRate = { context.openStoreListing() },
        onAbout = { context.openUrl(remote.links.website) },
        onContactSupport = { remote.links.supportEmail?.let { context.emailSupport(it) } },
    )

    SettingsContent(
        settings = s,
        privacyOptionsRequired = privacyOptionsRequired,
        showAppLock = remote.isFeatureEnabled(Feature.APP_LOCK) || s.appLockEnabled,
        showShareSummary = remote.isFeatureEnabled(Feature.INSIGHTS_SHARE),
        showContactSupport = remote.links.supportEmail != null,
        languageLabel = currentLanguageLabel(),
        actions = actions,
    )

    SettingsDialogs(dialog = dialog, settings = s, viewModel = viewModel, onDismiss = { dialog = null })
}

/** Every user action on the Settings screen. Lets [SettingsContent] stay stateless and previewable. */
class SettingsActions(
    val onBack: () -> Unit = {},
    val onEditName: () -> Unit = {},
    val onToggleReminders: () -> Unit = {},
    val onPickReminderTime: () -> Unit = {},
    val onToggleAppLock: () -> Unit = {},
    val onPrivacyChoices: () -> Unit = {},
    val onPrivacyPolicy: () -> Unit = {},
    val onTheme: () -> Unit = {},
    val onLanguage: () -> Unit = {},
    val onExportCsv: () -> Unit = {},
    val onShareSummary: () -> Unit = {},
    val onDeleteAll: () -> Unit = {},
    val onCrisisHelp: () -> Unit = {},
    val onRate: () -> Unit = {},
    val onAbout: () -> Unit = {},
    val onContactSupport: () -> Unit = {},
)

@Composable
fun SettingsContent(
    settings: AppSettings,
    privacyOptionsRequired: Boolean,
    languageLabel: String,
    actions: SettingsActions,
    showAppLock: Boolean = true,
    showShareSummary: Boolean = true,
    showContactSupport: Boolean = false,
) {
    val s = settings
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = actions.onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        }

        SettingsGroup(stringResource(R.string.settings_group_you)) {
            SettingRow(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.settings_name),
                subtitle = s.userName.ifBlank { stringResource(R.string.settings_name_empty) },
                onClick = actions.onEditName,
            )
        }

        SettingsGroup(stringResource(R.string.settings_group_reminders)) {
            SettingRow(
                icon = Icons.Rounded.Notifications,
                title = stringResource(R.string.settings_daily_reminder),
                subtitle = stringResource(R.string.settings_daily_reminder_hint),
                trailing = { Switch(checked = s.remindersEnabled, onCheckedChange = null) },
                onClick = actions.onToggleReminders,
                role = Role.Switch,
            )
            if (s.remindersEnabled) {
                SettingRow(
                    icon = Icons.Rounded.Alarm,
                    title = stringResource(R.string.settings_reminder_time),
                    subtitle = formatTimeOfDay(context, s.reminderHour, s.reminderMinute),
                    onClick = actions.onPickReminderTime,
                )
            }
        }

        SettingsGroup(stringResource(R.string.settings_group_privacy)) {
            // Hidden by the server only while off: never strand someone who already uses the lock
            if (showAppLock) {
                SettingRow(
                    icon = Icons.Rounded.Fingerprint,
                    title = stringResource(R.string.settings_app_lock),
                    subtitle = stringResource(R.string.settings_app_lock_hint),
                    trailing = { Switch(checked = s.appLockEnabled, onCheckedChange = null) },
                    role = Role.Switch,
                    onClick = actions.onToggleAppLock,
                )
            }
            if (privacyOptionsRequired) {
                SettingRow(
                    icon = Icons.Rounded.PrivacyTip,
                    title = stringResource(R.string.settings_privacy_choices),
                    subtitle = stringResource(R.string.settings_privacy_choices_hint),
                    onClick = actions.onPrivacyChoices,
                )
            }
            SettingRow(
                icon = Icons.Rounded.Policy,
                title = stringResource(R.string.settings_privacy_policy),
                subtitle = null,
                onClick = actions.onPrivacyPolicy,
            )
            val extraLinks = rememberRemoteConfig()
            val linkContext = LocalContext.current
            extraLinks.links.terms?.let { url ->
                SettingRow(
                    icon = Icons.Rounded.Policy,
                    title = stringResource(R.string.settings_terms),
                    subtitle = null,
                    onClick = { linkContext.openUrl(url) },
                )
            }
            extraLinks.links.dataDeletion?.let { url ->
                SettingRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = stringResource(R.string.settings_data_deletion),
                    subtitle = null,
                    onClick = { linkContext.openUrl(url) },
                )
            }
        }

        SettingsGroup(stringResource(R.string.settings_group_appearance)) {
            SettingRow(
                icon = Icons.Rounded.DarkMode,
                title = stringResource(R.string.settings_theme),
                subtitle = stringResource(themeLabel(s.themeMode)),
                onClick = actions.onTheme,
            )
            SettingRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.settings_language),
                subtitle = languageLabel,
                onClick = actions.onLanguage,
            )
        }

        SettingsGroup(stringResource(R.string.settings_group_data)) {
            SettingRow(
                icon = Icons.Rounded.Download,
                title = stringResource(R.string.settings_export_csv),
                subtitle = stringResource(R.string.settings_export_csv_hint),
                onClick = actions.onExportCsv,
            )
            if (showShareSummary) {
                SettingRow(
                    icon = Icons.Rounded.IosShare,
                    title = stringResource(R.string.settings_share_summary),
                    subtitle = stringResource(R.string.settings_share_summary_hint),
                    onClick = actions.onShareSummary,
                )
            }
            SettingRow(
                icon = Icons.Rounded.DeleteForever,
                title = stringResource(R.string.settings_delete_all),
                subtitle = stringResource(R.string.settings_delete_all_hint),
                tint = MaterialTheme.colorScheme.error,
                onClick = actions.onDeleteAll,
            )
        }

        SettingsGroup(stringResource(R.string.settings_group_support)) {
            SettingRow(
                icon = Icons.Rounded.Favorite,
                title = stringResource(R.string.settings_crisis),
                subtitle = stringResource(R.string.settings_crisis_hint),
                tint = MaterialTheme.colorScheme.tertiary,
                onClick = actions.onCrisisHelp,
            )
            SettingRow(
                icon = Icons.Rounded.Star,
                title = stringResource(R.string.settings_rate),
                subtitle = stringResource(R.string.settings_rate_hint),
                onClick = actions.onRate,
            )
            if (showContactSupport) {
                SettingRow(
                    icon = Icons.Rounded.Email,
                    title = stringResource(R.string.settings_contact_support),
                    subtitle = stringResource(R.string.settings_contact_support_hint),
                    onClick = actions.onContactSupport,
                )
            }
            val updateInfo = rememberRemoteConfig().update
            val storeContext = LocalContext.current
            if (updateInfo.isNewer) {
                SettingRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = stringResource(R.string.update_available_title),
                    subtitle = updateInfo.latestVersionName?.let { stringResource(R.string.update_version, it) },
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { storeContext.openStoreListing() },
                )
            }
            SettingRow(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.settings_about),
                subtitle = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                onClick = actions.onAbout,
            )
        }

        Text(
            stringResource(R.string.medical_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsDialogs(
    dialog: SettingsDialog?,
    settings: AppSettings,
    viewModel: SettingsViewModel,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        SettingsDialog.NAME -> NameDialog(settings, onDismiss = onDismiss, onSave = { viewModel.setName(it); onDismiss() })
        SettingsDialog.THEME -> ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries.map { it to stringResource(themeLabel(it)) },
            selected = settings.themeMode,
            onDismiss = onDismiss,
            onSelect = { viewModel.setTheme(it); onDismiss() },
        )
        SettingsDialog.LANGUAGE -> {
            val systemLabel = stringResource(R.string.language_system)
            ChoiceDialog(
                title = stringResource(R.string.settings_language),
                options = listOf("" to systemLabel) + SupportedLanguages,
                selected = currentLanguageTag(),
                onDismiss = onDismiss,
                onSelect = { tag ->
                    onDismiss()
                    AppCompatDelegate.setApplicationLocales(
                        if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
                    )
                },
            )
        }
        SettingsDialog.DELETE -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.delete_all_title)) },
            text = { Text(stringResource(R.string.delete_all_body)) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteAll(); onDismiss() }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        )
        null -> Unit
    }
}

private fun themeLabel(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

/** "" when following the system language. "in" and "id" both mean Indonesian. */
private fun currentLanguageTag(): String {
    val locales = AppCompatDelegate.getApplicationLocales()
    if (locales.isEmpty) return ""
    val locale = locales[0] ?: return ""
    val language = if (locale.language == "in") "id" else locale.language
    return SupportedLanguages.firstOrNull { (tag, _) -> tag.substringBefore('-') == language }?.first ?: ""
}

@Composable
private fun currentLanguageLabel(): String {
    val tag = currentLanguageTag()
    return SupportedLanguages.firstOrNull { it.first == tag }?.second ?: stringResource(R.string.language_system)
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
        )
        SectionCard(contentPadding = PaddingValues(vertical = 6.dp)) { content() }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    role: Role = Role.Button,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = role, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
private fun NameDialog(settings: AppSettings, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(settings.userName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_name)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                singleLine = true,
                label = { Text(stringResource(R.string.onboarding_name_label)) },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(name) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                options.forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onSelect(value) })
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == selected, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

// ------------------------------------------------------------------------------------------
// Previews
// ------------------------------------------------------------------------------------------

@ScreenPreviews
@Composable
private fun SettingsPreview() {
    PreviewSurface {
        SettingsContent(
            settings = PreviewData.settings,
            privacyOptionsRequired = true,
            languageLabel = "English",
            actions = SettingsActions(),
        )
    }
}
