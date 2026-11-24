package com.octosync.mindtracker.domain

import com.octosync.mindtracker.data.MoodEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class InsightPeriod(val days: Long?) {
    WEEK(7), MONTH(30), YEAR(365), ALL(null)
}

data class TrendPoint(val date: LocalDate, val valence: Float)

data class TagImpact(
    val tag: String,
    /** Average valence on days with this tag minus the period average (−4..+4). */
    val delta: Float,
    val count: Int,
)

data class InsightsSummary(
    val checkIns: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val averageValence: Float?,
    val distribution: Map<Mood, Int>,
    val trend: List<TrendPoint>,
    val booster: TagImpact?,
    val drain: TagImpact?,
) {
    val isEmpty: Boolean get() = checkIns == 0
}

/** Pure, unit-tested analytics. No Android dependencies. */
object InsightsCalculator {

    /** Minimum number of check-ins with a tag before we claim it affects mood. */
    const val MIN_TAG_SAMPLES = 3
    private const val MIN_EFFECT = 0.25f

    /** Latest entry per day (v1 could store several per day after edits). */
    fun latestPerDay(entries: List<MoodEntity>): Map<LocalDate, MoodEntity> {
        val result = HashMap<LocalDate, MoodEntity>()
        for (entry in entries) {
            val date = DateKeys.parse(entry.dateKey) ?: continue
            val existing = result[date]
            if (existing == null || entry.timestamp > existing.timestamp) result[date] = entry
        }
        return result
    }

    /**
     * Consecutive logged days ending today. If today is not logged yet the streak still counts
     * up to yesterday, so a user is not shown "0" every morning.
     */
    fun currentStreak(days: Set<LocalDate>, today: LocalDate): Int {
        var day = if (today in days) today else today.minusDays(1)
        var streak = 0
        while (day in days) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    fun bestStreak(days: Set<LocalDate>): Int {
        if (days.isEmpty()) return 0
        val sorted = days.sorted()
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            run = if (ChronoUnit.DAYS.between(sorted[i - 1], sorted[i]) == 1L) run + 1 else 1
            if (run > best) best = run
        }
        return best
    }

    fun summarize(entries: List<MoodEntity>, period: InsightPeriod, today: LocalDate): InsightsSummary {
        val byDay = latestPerDay(entries)
        val allDays = byDay.keys

        val start: LocalDate? = period.days?.let { today.minusDays(it - 1) }
        val inPeriod = byDay.filterKeys { (start == null || !it.isBefore(start)) && !it.isAfter(today) }
        val periodEntries = inPeriod.values.mapNotNull { e -> Mood.fromKey(e.mood)?.let { e to it } }

        val distribution = Mood.entries.associateWith { mood -> periodEntries.count { it.second == mood } }
        val average = if (periodEntries.isEmpty()) null
        else periodEntries.map { it.second.valence }.average().toFloat()

        val trend = buildTrend(inPeriod, period, start, today)
        val (booster, drain) = tagImpacts(periodEntries, average)

        return InsightsSummary(
            checkIns = periodEntries.size,
            currentStreak = currentStreak(allDays, today),
            bestStreak = bestStreak(allDays),
            averageValence = average,
            distribution = distribution,
            trend = trend,
            booster = booster,
            drain = drain,
        )
    }

    private fun buildTrend(
        inPeriod: Map<LocalDate, MoodEntity>,
        period: InsightPeriod,
        start: LocalDate?,
        today: LocalDate,
    ): List<TrendPoint> {
        val valued = inPeriod.mapNotNull { (date, e) -> Mood.fromKey(e.mood)?.let { date to it.valence } }
        if (valued.isEmpty()) return emptyList()
        val first = start ?: valued.minOf { it.first }
        val spanDays = ChronoUnit.DAYS.between(first, today) + 1
        // Daily points for up to ~2 months, weekly averages beyond that
        return if (period == InsightPeriod.WEEK || period == InsightPeriod.MONTH || spanDays <= 62) {
            valued.sortedBy { it.first }.map { TrendPoint(it.first, it.second.toFloat()) }
        } else {
            valued.groupBy { it.first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
                .toSortedMap()
                .map { (week, list) -> TrendPoint(week, list.map { it.second }.average().toFloat()) }
        }
    }

    private fun tagImpacts(
        periodEntries: List<Pair<MoodEntity, Mood>>,
        average: Float?,
    ): Pair<TagImpact?, TagImpact?> {
        if (average == null) return null to null
        val valencesByTag = HashMap<String, MutableList<Int>>()
        for ((entry, mood) in periodEntries) {
            for (tag in Tags.parse(entry.tags)) {
                valencesByTag.getOrPut(tag) { mutableListOf() }.add(mood.valence)
            }
        }
        val impacts = valencesByTag
            .filterValues { it.size >= MIN_TAG_SAMPLES }
            .map { (tag, values) -> TagImpact(tag, values.average().toFloat() - average, values.size) }
        val booster = impacts.filter { it.delta >= MIN_EFFECT }.maxByOrNull { it.delta }
        val drain = impacts.filter { it.delta <= -MIN_EFFECT }.minByOrNull { it.delta }
        return booster to drain
    }
}
