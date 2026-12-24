package com.octosync.mindtracker.ui.journal

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octosync.mindtracker.R
import com.octosync.mindtracker.ads.AdBanner
import com.octosync.mindtracker.remote.AdPlacement
import com.octosync.mindtracker.remote.Feature
import com.octosync.mindtracker.remote.rememberRemoteConfig
import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.domain.DateKeys
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.domain.Tags
import com.octosync.mindtracker.ui.LocalSnackbarHostState
import com.octosync.mindtracker.ui.appLocale
import com.octosync.mindtracker.ui.components.CheckInForm
import com.octosync.mindtracker.ui.components.EmptyState
import com.octosync.mindtracker.ui.components.MonthCalendar
import com.octosync.mindtracker.ui.components.MoodIcon
import com.octosync.mindtracker.ui.components.MoodBadge
import com.octosync.mindtracker.ui.components.Pill
import com.octosync.mindtracker.ui.components.ScreenHeader
import com.octosync.mindtracker.ui.components.SectionCard
import com.octosync.mindtracker.ui.components.influenceLabel
import com.octosync.mindtracker.ui.formatTime
import com.octosync.mindtracker.ui.localized
import com.octosync.mindtracker.ui.preview.PreviewData
import com.octosync.mindtracker.ui.preview.PreviewSurface
import com.octosync.mindtracker.ui.preview.ScreenPreviews
import com.octosync.mindtracker.ui.preview.ThemePreviews
import com.octosync.mindtracker.domain.InsightsCalculator
import java.time.LocalDate
import java.time.YearMonth
import com.octosync.mindtracker.ui.skeletonFormatter
import com.octosync.mindtracker.ui.theme.MindTheme

@Composable
fun JournalScreen(
    contentPadding: PaddingValues,
    viewModel: JournalViewModel = viewModel(factory = JournalViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHostState.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is JournalEvent.Deleted -> {
                    val result = snackbar.showSnackbar(
                        message = context.getString(R.string.entry_deleted),
                        actionLabel = context.getString(R.string.undo),
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(event.entry)
                }
                JournalEvent.Saved -> snackbar.showSnackbar(context.getString(R.string.entry_saved))
            }
        }
    }

    JournalContent(
        state = state,
        contentPadding = contentPadding,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onDayClick = viewModel::onDayClick,
        onFilter = viewModel::setFilter,
        onEntryClick = viewModel::select,
        showCalendar = rememberRemoteConfig().isFeatureEnabled(Feature.JOURNAL_CALENDAR),
    )

    selected?.let { entry ->
        EntryDetailSheet(
            entry = entry,
            onDismiss = { viewModel.select(null) },
            onEdit = { viewModel.edit(entry) },
            onDelete = { viewModel.delete(entry) },
        )
    }
    editor?.let { ed ->
        EditorSheet(editor = ed, viewModel = viewModel)
    }
}

/** Stateless Journal screen: header, calendar, filters and entries (previewable). */
@Composable
fun JournalContent(
    state: JournalUiState,
    contentPadding: PaddingValues,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    onFilter: (Mood?) -> Unit,
    onEntryClick: (MoodEntity) -> Unit,
    showCalendar: Boolean = true,
) {
    val locale = appLocale()
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 8.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.journal_title),
                subtitle = pluralStringResource(R.plurals.entries_count, state.totalEntries, state.totalEntries.localized(locale)),
            )
        }
        if (showCalendar) item {
            SectionCard(contentPadding = PaddingValues(12.dp)) {
                MonthCalendar(
                    month = state.month,
                    moods = state.moodsByDate,
                    today = state.today,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onDayClick = onDayClick,
                )
                Text(
                    stringResource(R.string.calendar_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.filter == null,
                        onClick = { onFilter(null) },
                        label = { Text(stringResource(R.string.filter_all)) },
                    )
                }
                items(Mood.entries) { mood ->
                    FilterChip(
                        selected = state.filter == mood,
                        onClick = { onFilter(if (state.filter == mood) null else mood) },
                        label = { Text(stringResource(mood.label)) },
                        leadingIcon = { MoodIcon(mood, size = FilterChipDefaults.IconSize) },
                    )
                }
            }
        }
        if (!state.loading && state.entries.isEmpty()) {
            item {
                EmptyState(
                    icon = androidx.compose.material.icons.Icons.AutoMirrored.Rounded.MenuBook,
                    title = stringResource(R.string.journal_empty_title),
                    body = stringResource(R.string.journal_empty_body),
                )
            }
        }
        items(state.entries, key = { it.id }) { entry ->
            EntryCard(entry, onClick = { onEntryClick(entry) })
        }
        item { AdBanner(placement = AdPlacement.JOURNAL_BANNER) }
    }
}

@Composable
private fun entryDate(entry: MoodEntity): String {
    val locale = appLocale()
    val date = DateKeys.parse(entry.dateKey) ?: return entry.dateKey
    return remember(date, locale) { date.format(skeletonFormatter(locale, "EEEdMMM")) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryCard(entry: MoodEntity, onClick: () -> Unit) {
    val mood = Mood.fromKey(entry.mood)
    val context = LocalContext.current
    val locale = appLocale()
    SectionCard(modifier = Modifier.clickable(onClick = onClick), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (mood != null) MoodBadge(mood, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(mood?.let { stringResource(it.label) } ?: entry.mood, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${entryDate(entry)} · ${formatTime(context, entry.timestamp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Pill(stringResource(R.string.intensity_value, entry.intensity.localized(locale)))
        }
        val tags = Tags.parse(entry.tags)
        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { Pill(influenceLabel(it)) }
            }
        }
        if (entry.note.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(entry.note, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EntryDetailSheet(entry: MoodEntity, onDismiss: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val mood = Mood.fromKey(entry.mood)
    val context = LocalContext.current
    val locale = appLocale()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (mood != null) MoodBadge(mood, size = 64.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(mood?.let { stringResource(it.label) } ?: entry.mood, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${entryDate(entry)} · ${formatTime(context, entry.timestamp)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Pill(
                stringResource(R.string.intensity_value, entry.intensity.localized(locale)),
                color = (mood?.let { MindTheme.moods.of(it) } ?: MaterialTheme.colorScheme.secondary).copy(alpha = 0.2f),
            )
            val tags = Tags.parse(entry.tags)
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { Pill(influenceLabel(it)) }
                }
            }
            if (entry.note.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text(entry.note, style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.edit))
                }
                OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorSheet(editor: JournalEditor, viewModel: JournalViewModel) {
    val locale = appLocale()
    val dateText = remember(editor.date, locale) { editor.date.format(skeletonFormatter(locale, "EEEEdMMMM")) }
    ModalBottomSheet(
        onDismissRequest = viewModel::closeEditor,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            CheckInForm(
                draft = editor.draft,
                title = stringResource(R.string.checkin_for_date, dateText),
                saving = editor.saving,
                onMood = { m -> viewModel.updateDraft { it.copy(mood = m) } },
                onIntensity = { v -> viewModel.updateDraft { it.copy(intensity = v) } },
                onToggleTag = { key ->
                    viewModel.updateDraft { d ->
                        val existing = d.tags.firstOrNull { it.equals(key, ignoreCase = true) }
                        d.copy(tags = if (existing != null) d.tags - existing else d.tags + key)
                    }
                },
                onNote = { text -> viewModel.updateDraft { it.copy(note = text.take(com.octosync.mindtracker.ui.components.CheckInDraft.NOTE_LIMIT)) } },
                onSave = viewModel::saveEditor,
                onCancel = viewModel::closeEditor,
            )
        }
    }
}

// ------------------------------------------------------------------------------------------
// Previews
// ------------------------------------------------------------------------------------------

private fun previewJournalState(filter: Mood? = null): JournalUiState {
    val month = YearMonth.from(PreviewData.today)
    val inMonth = PreviewData.entries.filter { e ->
        DateKeys.parse(e.dateKey)?.let { YearMonth.from(it) == month } == true
    }
    return JournalUiState(
        loading = false,
        month = month,
        today = PreviewData.today,
        moodsByDate = InsightsCalculator.latestPerDay(inMonth)
            .mapNotNull { (date, e) -> Mood.fromKey(e.mood)?.let { date to it } }
            .toMap(),
        entries = inMonth.filter { filter == null || it.mood == filter.key },
        filter = filter,
        totalEntries = PreviewData.entries.size,
    )
}

@ScreenPreviews
@Composable
private fun JournalPreview() {
    PreviewSurface {
        JournalContent(
            state = previewJournalState(),
            contentPadding = PaddingValues(0.dp),
            onPreviousMonth = {}, onNextMonth = {}, onDayClick = {}, onFilter = {}, onEntryClick = {},
        )
    }
}

@ThemePreviews
@Composable
private fun JournalFilteredEmptyPreview() {
    PreviewSurface {
        JournalContent(
            state = previewJournalState().copy(entries = emptyList(), filter = Mood.ANXIOUS),
            contentPadding = PaddingValues(0.dp),
            onPreviousMonth = {}, onNextMonth = {}, onDayClick = {}, onFilter = {}, onEntryClick = {},
        )
    }
}

@ThemePreviews
@Composable
private fun EntryCardPreview() {
    PreviewSurface {
        Column(Modifier.padding(16.dp)) { EntryCard(PreviewData.todayEntry, onClick = {}) }
    }
}
