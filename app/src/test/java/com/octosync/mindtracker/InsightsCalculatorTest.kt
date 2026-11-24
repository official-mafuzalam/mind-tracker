package com.octosync.mindtracker

import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.domain.DateKeys
import com.octosync.mindtracker.domain.InsightPeriod
import com.octosync.mindtracker.domain.InsightsCalculator
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.domain.Tags
import com.octosync.mindtracker.ui.settings.SettingsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class InsightsCalculatorTest {

    private val today = LocalDate.of(2026, 11, 24)

    private fun entry(daysAgo: Long, mood: Mood, tags: String = "", timestamp: Long? = null): MoodEntity {
        val date = today.minusDays(daysAgo)
        return MoodEntity(
            timestamp = timestamp ?: DateKeys.noonMillis(date),
            dateKey = DateKeys.of(date),
            mood = mood.key,
            intensity = 5,
            tags = tags,
            note = "",
        )
    }

    @Test
    fun streakCountsFromYesterdayWhenTodayNotLogged() {
        val days = setOf(today.minusDays(1), today.minusDays(2), today.minusDays(3))
        assertEquals(3, InsightsCalculator.currentStreak(days, today))
    }

    @Test
    fun streakIncludesToday() {
        val days = setOf(today, today.minusDays(1))
        assertEquals(2, InsightsCalculator.currentStreak(days, today))
    }

    @Test
    fun streakBreaksOnGap() {
        val days = setOf(today, today.minusDays(2))
        assertEquals(1, InsightsCalculator.currentStreak(days, today))
        assertEquals(0, InsightsCalculator.currentStreak(setOf(today.minusDays(2)), today))
    }

    @Test
    fun bestStreakFindsLongestRun() {
        val days = setOf(
            today.minusDays(10), today.minusDays(9), today.minusDays(8), today.minusDays(7),
            today.minusDays(3), today.minusDays(2),
        )
        assertEquals(4, InsightsCalculator.bestStreak(days))
        assertEquals(0, InsightsCalculator.bestStreak(emptySet()))
    }

    @Test
    fun duplicateEntriesForADayCountOnce_latestWins() {
        // v1 inserted a new row on every edit
        val older = entry(0, Mood.LOW, timestamp = 1_000L)
        val newer = entry(0, Mood.GOOD, timestamp = 2_000L)
        val summary = InsightsCalculator.summarize(listOf(older, newer), InsightPeriod.WEEK, today)
        assertEquals(1, summary.checkIns)
        assertEquals(1, summary.distribution[Mood.GOOD])
        assertEquals(0, summary.distribution[Mood.LOW])
    }

    @Test
    fun periodFiltersEntries() {
        val entries = listOf(entry(0, Mood.GOOD), entry(6, Mood.GOOD), entry(7, Mood.LOW), entry(40, Mood.LOW))
        assertEquals(2, InsightsCalculator.summarize(entries, InsightPeriod.WEEK, today).checkIns)
        assertEquals(3, InsightsCalculator.summarize(entries, InsightPeriod.MONTH, today).checkIns)
        assertEquals(4, InsightsCalculator.summarize(entries, InsightPeriod.ALL, today).checkIns)
    }

    @Test
    fun averageValence() {
        val entries = listOf(entry(0, Mood.GOOD), entry(1, Mood.ANXIOUS)) // 5 and 1
        assertEquals(3f, InsightsCalculator.summarize(entries, InsightPeriod.WEEK, today).averageValence!!, 0.001f)
        assertNull(InsightsCalculator.summarize(emptyList(), InsightPeriod.WEEK, today).averageValence)
    }

    @Test
    fun boosterAndDrainNeedEnoughSamples() {
        val entries = listOf(
            entry(0, Mood.GOOD, "Exercise"),
            entry(1, Mood.GOOD, "Exercise"),
            entry(2, Mood.GOOD, "💼 Exercise"), // v1 tag format with emoji prefix
            entry(3, Mood.LOW, "Work"),
            entry(4, Mood.ANXIOUS, "Work"),
            entry(5, Mood.LOW, "Work"),
            entry(6, Mood.OKAY, "Sleep"), // only one sample: ignored
        )
        val summary = InsightsCalculator.summarize(entries, InsightPeriod.WEEK, today)
        assertNotNull(summary.booster)
        assertEquals("Exercise", summary.booster!!.tag)
        assertEquals(3, summary.booster!!.count)
        assertTrue(summary.booster!!.delta > 0)
        assertEquals("Work", summary.drain!!.tag)
        assertTrue(summary.drain!!.delta < 0)
    }

    @Test
    fun noBoosterWithoutData() {
        val summary = InsightsCalculator.summarize(listOf(entry(0, Mood.GOOD, "Work")), InsightPeriod.WEEK, today)
        assertNull(summary.booster)
        assertNull(summary.drain)
    }

    @Test
    fun longPeriodsAggregateTrendWeekly() {
        val entries = (0L until 120L).map { entry(it, if (it % 2 == 0L) Mood.GOOD else Mood.LOW) }
        val trend = InsightsCalculator.summarize(entries, InsightPeriod.YEAR, today).trend
        assertTrue("expected weekly points, got ${trend.size}", trend.size in 17..19)
        val monthTrend = InsightsCalculator.summarize(entries, InsightPeriod.MONTH, today).trend
        assertEquals(30, monthTrend.size)
    }

    @Test
    fun dateKeysAreAsciiInEveryLocale() {
        val previous = Locale.getDefault()
        try {
            for (tag in listOf("ar", "bn", "fa", "hi", "en")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("2026_11_24", DateKeys.of(today))
                assertEquals(today, DateKeys.parse("2026_11_24"))
            }
        } finally {
            Locale.setDefault(previous)
        }
        assertNull(DateKeys.parse("not-a-date"))
    }

    @Test
    fun moodKeysStayBackwardCompatible() {
        assertEquals(Mood.GOOD, Mood.fromKey("Happy"))
        assertEquals(Mood.OKAY, Mood.fromKey("Neutral"))
        assertEquals(Mood.LOW, Mood.fromKey("Sad"))
        assertEquals(Mood.ANXIOUS, Mood.fromKey("Angry"))
        assertEquals(Mood.TIRED, Mood.fromKey("Tired"))
        assertNull(Mood.fromKey("Unknown"))
    }

    @Test
    fun tagsParseLegacyFormat() {
        assertEquals(listOf("Work", "Sleep"), Tags.parse("💼 Work, 💤 Sleep"))
        assertEquals(listOf("Work"), Tags.parse("Work, , Work"))
        assertEquals(emptyList<String>(), Tags.parse(""))
    }

    @Test
    fun csvEscapesQuotesAndCommas() {
        val e = MoodEntity(
            timestamp = DateKeys.noonMillis(today),
            dateKey = "2026_11_24",
            mood = "Happy",
            intensity = 7,
            tags = "Work, Sleep",
            note = "He said \"hi\", then left",
        )
        val csv = SettingsViewModel.buildCsv(listOf(e))
        val line = csv.lines()[1]
        assertTrue(line, line.startsWith("\"2026-11-24\","))
        assertTrue(line, line.contains(",\"Happy\",7,\"Work, Sleep\","))
        assertTrue(line, line.endsWith("\"He said \"\"hi\"\", then left\""))
    }
}
