package com.octosync.mindtracker.ui.preview

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.octosync.mindtracker.data.AppSettings
import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.domain.DateKeys
import com.octosync.mindtracker.domain.InsightPeriod
import com.octosync.mindtracker.domain.InsightsCalculator
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.ui.components.WeekDayUi
import com.octosync.mindtracker.ui.theme.MindTrackerTheme
import java.time.LocalDate

/** Light + dark side by side. Use on any composable preview. */
@Preview(name = "Light", showBackground = true, backgroundColor = 0xFFF7F6F2)
@Preview(
    name = "Dark",
    showBackground = true,
    backgroundColor = 0xFF0B0E14,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
annotation class ThemePreviews

/** Full phone screens in light, dark, Arabic (RTL), Bengali and large font. */
@Preview(name = "Phone · Light", device = "spec:width=411dp,height=891dp", showBackground = true, backgroundColor = 0xFFF7F6F2)
@Preview(
    name = "Phone · Dark",
    device = "spec:width=411dp,height=891dp",
    showBackground = true,
    backgroundColor = 0xFF0B0E14,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Preview(name = "Arabic · RTL", device = "spec:width=411dp,height=891dp", locale = "ar", showBackground = true, backgroundColor = 0xFFF7F6F2)
@Preview(name = "Bengali", device = "spec:width=411dp,height=891dp", locale = "bn", showBackground = true, backgroundColor = 0xFFF7F6F2)
@Preview(name = "Font 150%", device = "spec:width=411dp,height=891dp", fontScale = 1.5f, showBackground = true, backgroundColor = 0xFFF7F6F2)
annotation class ScreenPreviews

@Composable
fun PreviewSurface(content: @Composable () -> Unit) {
    MindTrackerTheme {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}

/** Realistic sample data. Insights are computed by the real InsightsCalculator. */
object PreviewData {
    val today: LocalDate = LocalDate.of(2026, 11, 24)

    private val pattern = listOf(
        Mood.GOOD to "Exercise, Sleep",
        Mood.OKAY to "Work",
        Mood.GOOD to "Family, Exercise",
        Mood.TIRED to "Work, Study",
        Mood.LOW to "Work",
        Mood.GOOD to "Exercise, Social",
        Mood.ANXIOUS to "Work",
        Mood.OKAY to "Relaxation",
        Mood.GOOD to "Social, Hobbies",
        Mood.TIRED to "Sleep",
    )

    val entries: List<MoodEntity> = (0 until 45).map { daysAgo ->
        val date = today.minusDays(daysAgo.toLong())
        val (mood, tags) = pattern[daysAgo % pattern.size]
        MoodEntity(
            id = (daysAgo + 1).toLong(),
            timestamp = DateKeys.noonMillis(date),
            dateKey = DateKeys.of(date),
            mood = mood.key,
            intensity = 3 + daysAgo % 7,
            tags = tags,
            note = if (daysAgo % 3 == 0) "Long walk in the evening, felt lighter afterwards." else "",
        )
    }

    val todayEntry: MoodEntity = entries.first()

    val week: List<WeekDayUi> = (6 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        WeekDayUi(date, Mood.fromKey(entries.firstOrNull { it.dateKey == DateKeys.of(date) }?.mood))
    }

    fun summary(period: InsightPeriod = InsightPeriod.MONTH) =
        InsightsCalculator.summarize(entries, period, today)

    val settings = AppSettings(onboardingDone = true, userName = "Alex", appLockEnabled = true)
}
