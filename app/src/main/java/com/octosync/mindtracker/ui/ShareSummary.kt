package com.octosync.mindtracker.ui

import android.content.Context
import com.octosync.mindtracker.R
import com.octosync.mindtracker.domain.InsightPeriod
import com.octosync.mindtracker.domain.InsightsSummary
import com.octosync.mindtracker.domain.Mood

/** Builds the shareable text summary ("Share my week"). Contains no notes or tags — moods only. */
object ShareSummary {

    fun periodLabel(context: Context, period: InsightPeriod): String = context.getString(
        when (period) {
            InsightPeriod.WEEK -> R.string.period_week_long
            InsightPeriod.MONTH -> R.string.period_month_long
            InsightPeriod.YEAR -> R.string.period_year_long
            InsightPeriod.ALL -> R.string.period_all_long
        },
    )

    fun build(context: Context, summary: InsightsSummary, period: InsightPeriod): String = buildString {
        val locale = context.resources.configuration.locales[0]
        appendLine(context.getString(R.string.share_header, periodLabel(context, period)))
        appendLine()
        summary.distribution.filterValues { it > 0 }.forEach { (mood, count) ->
            appendLine("${mood.emoji} ${context.getString(mood.label)} × ${count.localized(locale)}")
        }
        summary.averageValence?.let { avg ->
            appendLine()
            appendLine(context.getString(R.string.share_average, Mood.nearest(avg).emoji, avg.oneDecimal(locale)))
        }
        if (summary.currentStreak > 0) {
            appendLine(
                "🔥 " + context.resources.getQuantityString(
                    R.plurals.streak_days, summary.currentStreak, summary.currentStreak.localized(locale),
                ),
            )
        }
        appendLine()
        append(context.getString(R.string.share_footer, Links.STORE))
    }
}
