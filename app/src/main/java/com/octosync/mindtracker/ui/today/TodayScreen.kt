package com.octosync.mindtracker.ui.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octosync.mindtracker.R
import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.domain.Tags
import com.octosync.mindtracker.ui.InAppReview
import com.octosync.mindtracker.ui.LocalSnackbarHostState
import com.octosync.mindtracker.ui.appLocale
import com.octosync.mindtracker.ui.components.CheckInDraft
import com.octosync.mindtracker.ui.components.CheckInForm
import com.octosync.mindtracker.ui.components.MoodBadge
import com.octosync.mindtracker.ui.components.Pill
import com.octosync.mindtracker.ui.components.ScreenHeader
import com.octosync.mindtracker.ui.components.SectionCard
import com.octosync.mindtracker.ui.components.WeekStrip
import com.octosync.mindtracker.ui.components.influenceLabel
import com.octosync.mindtracker.ui.findActivity
import com.octosync.mindtracker.ui.localized
import com.octosync.mindtracker.ui.preview.PreviewData
import com.octosync.mindtracker.ui.preview.PreviewSurface
import com.octosync.mindtracker.ui.preview.ScreenPreviews
import com.octosync.mindtracker.ui.preview.ThemePreviews
import com.octosync.mindtracker.ui.skeletonFormatter
import com.octosync.mindtracker.ui.theme.MindTheme
import java.time.LocalTime

@Composable
fun TodayScreen(
    contentPadding: PaddingValues,
    pendingMood: Mood?,
    onPendingMoodConsumed: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHostState.current
    val context = LocalContext.current

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    LaunchedEffect(pendingMood) {
        if (pendingMood != null) {
            viewModel.preselect(pendingMood)
            onPendingMoodConsumed()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is TodayEvent.Saved -> snackbar.showSnackbar(context.getString(savedMessage(event.mood)))
                TodayEvent.RequestReview -> context.findActivity()?.let { InAppReview.launch(it) }
            }
        }
    }

    TodayContent(
        state = state,
        contentPadding = contentPadding,
        onSelectMood = viewModel::selectMood,
        onIntensity = viewModel::setIntensity,
        onToggleTag = viewModel::toggleTag,
        onNote = viewModel::setNote,
        onSave = viewModel::save,
        onStartEdit = viewModel::startEdit,
        onCancelEdit = viewModel::cancelEdit,
        onOpenInsights = onOpenInsights,
        onOpenSettings = onOpenSettings,
    )
}

/** Stateless Today screen: everything comes in as state + callbacks, so it renders in previews. */
@Composable
fun TodayContent(
    state: TodayUiState,
    contentPadding: PaddingValues,
    onSelectMood: (Mood) -> Unit,
    onIntensity: (Int) -> Unit,
    onToggleTag: (String) -> Unit,
    onNote: (String) -> Unit,
    onSave: () -> Unit,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    // Soft glow at the top, tinted by today's mood (or the brand colour before a check-in)
    val glow = state.todayEntry?.let { Mood.fromKey(it.mood) }?.let { MindTheme.moods.of(it) }
        ?: state.draft.mood?.let { MindTheme.moods.of(it) }
        ?: MaterialTheme.colorScheme.primary
    val glowColor by androidx.compose.animation.animateColorAsState(glow.copy(alpha = 0.16f), label = "glow")
    Column(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(glowColor, androidx.compose.ui.graphics.Color.Transparent),
                        endY = size.height * 0.45f,
                    ),
                )
            }
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .imePadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        val locale = appLocale()
        val dateText = remember(state.today, locale) { state.today.format(skeletonFormatter(locale, "EEEEdMMMM")) }
        ScreenHeader(
            title = greeting(state.userName),
            subtitle = dateText,
        ) {
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title))
            }
        }

        com.octosync.mindtracker.ui.update.AnnouncementCards(
            com.octosync.mindtracker.remote.rememberRemoteConfig().announcements,
        )

        StreakPill(state.streak)

        SectionCard {
            WeekStrip(days = state.week, today = state.today)
        }

        AnimatedContent(
            targetState = state.showForm,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
            label = "todayContent",
        ) { showForm ->
            if (showForm) {
                CheckInForm(
                    draft = state.draft,
                    title = stringResource(if (state.isEditing) R.string.checkin_edit_title else R.string.checkin_title),
                    saving = state.saving,
                    onMood = onSelectMood,
                    onIntensity = onIntensity,
                    onToggleTag = onToggleTag,
                    onNote = onNote,
                    onSave = onSave,
                    onCancel = if (state.isEditing) onCancelEdit else null,
                )
            } else {
                state.todayEntry?.let { entry ->
                    SavedCheckInCard(entry = entry, onEdit = onStartEdit, onOpenInsights = onOpenInsights)
                }
            }
        }

        AffirmationCard()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun greeting(name: String): String {
    val hour = LocalTime.now().hour
    val (withName, plain) = when (hour) {
        in 5..11 -> R.string.greeting_morning_name to R.string.greeting_morning
        in 12..16 -> R.string.greeting_afternoon_name to R.string.greeting_afternoon
        in 17..21 -> R.string.greeting_evening_name to R.string.greeting_evening
        else -> R.string.greeting_night_name to R.string.greeting_night
    }
    return if (name.isNotBlank()) stringResource(withName, name) else stringResource(plain)
}

@Composable
private fun StreakPill(streak: Int) {
    val locale = appLocale()
    val text = if (streak > 0) {
        pluralStringResource(R.plurals.streak_days, streak, streak.localized(locale))
    } else {
        stringResource(R.string.streak_start)
    }
    val icon = if (streak > 0) Icons.Rounded.LocalFireDepartment else Icons.Rounded.Spa
    androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedCheckInCard(entry: MoodEntity, onEdit: () -> Unit, onOpenInsights: () -> Unit) {
    val mood = Mood.fromKey(entry.mood) ?: Mood.OKAY
    val color = MindTheme.moods.of(mood)
    val locale = appLocale()
    val inPreview = LocalInspectionMode.current
    val pop = remember(entry.id, entry.mood) { Animatable(if (inPreview) 1f else 0.6f) }
    LaunchedEffect(entry.id, entry.mood) {
        pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 300f))
    }
    SectionCard(color = color.copy(alpha = 0.12f), borderColor = color.copy(alpha = 0.35f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoodBadge(
                mood = mood,
                size = 72.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.today_logged_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(mood.label), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.intensity_value, entry.intensity.localized(locale)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val tags = Tags.parse(entry.tags)
        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { Pill(influenceLabel(it)) }
            }
        }
        if (entry.note.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text("“${entry.note}”", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onEdit, border = BorderStroke(1.dp, color.copy(alpha = 0.6f))) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.edit))
            }
            FilledTonalButton(onClick = onOpenInsights) {
                Icon(Icons.Rounded.Insights, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.see_insights))
            }
        }
    }
}

@Composable
private fun AffirmationCard() {
    val affirmations = stringArrayResource(R.array.affirmations)
    val index = rememberSaveable { affirmations.indices.random() }
    SectionCard(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), borderColor = MaterialTheme.colorScheme.secondaryContainer) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            affirmations[index.coerceIn(affirmations.indices)],
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

private fun savedMessage(mood: Mood): Int = when (mood) {
    Mood.GOOD -> R.string.saved_good
    Mood.OKAY -> R.string.saved_okay
    Mood.TIRED -> R.string.saved_tired
    Mood.LOW -> R.string.saved_low
    Mood.ANXIOUS -> R.string.saved_anxious
}

// ------------------------------------------------------------------------------------------
// Previews
// ------------------------------------------------------------------------------------------

private fun previewState(
    todayEntry: MoodEntity? = null,
    draft: CheckInDraft = CheckInDraft(),
) = TodayUiState(
    loading = false,
    userName = PreviewData.settings.userName,
    today = PreviewData.today,
    todayEntry = todayEntry,
    draft = draft,
    streak = 12,
    week = PreviewData.week,
)

@Composable
private fun TodayPreview(state: TodayUiState) {
    PreviewSurface {
        TodayContent(
            state = state,
            contentPadding = PaddingValues(0.dp),
            onSelectMood = {}, onIntensity = {}, onToggleTag = {}, onNote = {}, onSave = {},
            onStartEdit = {}, onCancelEdit = {}, onOpenInsights = {}, onOpenSettings = {},
        )
    }
}

@ScreenPreviews
@Composable
private fun TodayEmptyPreview() = TodayPreview(previewState())

@ThemePreviews
@Composable
private fun TodayFillingPreview() = TodayPreview(
    previewState(
        draft = CheckInDraft(
            mood = Mood.GOOD,
            intensity = 7,
            tags = setOf("Exercise", "Social"),
            note = "Great run with friends this morning.",
        ),
    ),
)

@ScreenPreviews
@Composable
private fun TodaySavedPreview() = TodayPreview(
    previewState(todayEntry = PreviewData.todayEntry),
)
