package com.octosync.mindtracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.octosync.mindtracker.R
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.ui.appLocale
import com.octosync.mindtracker.ui.localized
import com.octosync.mindtracker.ui.skeletonFormatter
import com.octosync.mindtracker.ui.theme.MindTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.WeekFields

data class WeekDayUi(val date: LocalDate, val mood: Mood?)

/** Last seven days, today on the end. */
@Composable
fun WeekStrip(days: List<WeekDayUi>, today: LocalDate, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val full = remember(locale) { skeletonFormatter(locale, "EEEEdMMMM") }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { day ->
            val isToday = day.date == today
            val moodLabel = day.mood?.let { stringResource(it.label) } ?: stringResource(R.string.not_logged)
            val description = "${day.date.format(full)}: $moodLabel"
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) { contentDescription = description },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                val moodColor = day.mood?.let { MindTheme.moods.of(it) }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(moodColor?.copy(alpha = 0.25f) ?: Color.Transparent)
                        .border(
                            width = if (isToday) 2.dp else 1.dp,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (day.mood != null) Text(day.mood.emoji, fontSize = 18.sp)
                }
            }
        }
    }
}

/** Month grid coloured by mood. Respects the locale's first day of week and RTL. */
@Composable
fun MonthCalendar(
    month: YearMonth,
    moods: Map<LocalDate, Mood>,
    today: LocalDate,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = appLocale()
    val title = remember(month, locale) { month.atDay(1).format(skeletonFormatter(locale, "MMMMyyyy")) }
    val full = remember(locale) { skeletonFormatter(locale, "EEEEdMMMM") }
    val firstDayOfWeek = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val canGoNext = month.isBefore(YearMonth.from(today))

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPreviousMonth) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous_month))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = onNextMonth, enabled = canGoNext) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.next_month))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                val dow = firstDayOfWeek.plus(i.toLong())
                Text(
                    dow.getDisplayName(TextStyle.NARROW, locale),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val offset = (month.atDay(1).dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val cells = offset + month.lengthOfMonth()
        val rows = (cells + 6) / 7
        for (row in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val dayNumber = row * 7 + col - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (dayNumber in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayNumber)
                            val mood = moods[date]
                            val isFuture = date.isAfter(today)
                            val moodColor = mood?.let { MindTheme.moods.of(it) }
                            val moodLabel = mood?.let { stringResource(it.label) } ?: stringResource(R.string.not_logged)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(moodColor ?: MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isFuture) 0f else 1f))
                                    .then(
                                        if (date == today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier,
                                    )
                                    .then(if (!isFuture) Modifier.clickable { onDayClick(date) } else Modifier)
                                    .semantics { contentDescription = "${date.format(full)}: $moodLabel" }
                                    .alpha(if (isFuture) 0.35f else 1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    dayNumber.localized(locale),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = moodColor?.let { contentColorOn(it) } ?: MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
