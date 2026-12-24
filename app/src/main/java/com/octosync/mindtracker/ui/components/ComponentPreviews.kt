package com.octosync.mindtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import com.octosync.mindtracker.ui.theme.MindTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.octosync.mindtracker.domain.InsightPeriod
import com.octosync.mindtracker.domain.InsightsCalculator
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.ui.preview.PreviewData
import com.octosync.mindtracker.ui.preview.PreviewSurface
import com.octosync.mindtracker.ui.preview.ThemePreviews
import java.time.YearMonth

// Component gallery. Interactive Mode in Android Studio lets you tap the picker and chips.

@ThemePreviews
@Composable
private fun MoodPickerPreview() {
    PreviewSurface {
        var selected by remember { mutableStateOf<Mood?>(Mood.GOOD) }
        SectionCard(Modifier.padding(16.dp)) {
            CardTitle("How are you feeling?", "Pick the mood that fits best")
            Spacer(Modifier.height(16.dp))
            MoodPicker(selected = selected, onSelect = { selected = it })
        }
    }
}

@ThemePreviews
@Composable
private fun CheckInFormPreview() {
    PreviewSurface {
        var draft by remember {
            mutableStateOf(CheckInDraft(mood = Mood.TIRED, intensity = 6, tags = setOf("Work", "Sleep"), note = "Long day."))
        }
        CheckInForm(
            draft = draft,
            title = "How are you feeling?",
            saving = false,
            onMood = { draft = draft.copy(mood = it) },
            onIntensity = { draft = draft.copy(intensity = it) },
            onToggleTag = { tag -> draft = draft.copy(tags = if (tag in draft.tags) draft.tags - tag else draft.tags + tag) },
            onNote = { draft = draft.copy(note = it) },
            onSave = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@ThemePreviews
@Composable
private fun MoodMixPreview() {
    val summary = PreviewData.summary(InsightPeriod.MONTH)
    PreviewSurface {
        SectionCard(Modifier.padding(16.dp)) {
            MoodDonut(summary.distribution, centerValue = summary.checkIns.toString(), centerLabel = "Check-ins")
            Spacer(Modifier.height(16.dp))
            MoodLegend(summary.distribution)
        }
    }
}

@ThemePreviews
@Composable
private fun TrendChartPreview() {
    PreviewSurface {
        SectionCard(Modifier.padding(16.dp)) {
            CardTitle("Mood trend", "How your mood moved over time")
            Spacer(Modifier.height(16.dp))
            MoodTrendChart(PreviewData.summary(InsightPeriod.MONTH).trend)
        }
    }
}

@ThemePreviews
@Composable
private fun WeekStripPreview() {
    PreviewSurface {
        SectionCard(Modifier.padding(16.dp)) {
            WeekStrip(days = PreviewData.week, today = PreviewData.today)
        }
    }
}

@ThemePreviews
@Composable
private fun MonthCalendarPreview() {
    val moods = InsightsCalculator.latestPerDay(PreviewData.entries)
        .mapNotNull { (date, e) -> Mood.fromKey(e.mood)?.let { date to it } }
        .toMap()
    PreviewSurface {
        SectionCard(Modifier.padding(16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
            MonthCalendar(
                month = YearMonth.from(PreviewData.today),
                moods = moods,
                today = PreviewData.today,
                onPreviousMonth = {},
                onNextMonth = {},
                onDayClick = {},
            )
        }
    }
}

@ThemePreviews
@Composable
private fun SmallComponentsPreview() {
    PreviewSurface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("23", "Check-ins", rememberVectorPainter(Icons.Rounded.EditNote), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                StatTile("3.6/5", "Average mood", painterResource(Mood.OKAY.icon), MindTheme.moods.of(Mood.OKAY), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("🔥 12-day streak")
                Pill("💼 Work")
                Row { Mood.entries.forEach { MoodBadge(it, size = 36.dp) } }
            }
            EmptyState(
                icon = androidx.compose.material.icons.Icons.Rounded.Spa,
                title = "Your insights start here",
                body = "Log your mood for a few days and Mind Tracker will reveal your patterns.",
                action = { Button(onClick = {}) { Text("Check in now") } },
            )
        }
    }
}
