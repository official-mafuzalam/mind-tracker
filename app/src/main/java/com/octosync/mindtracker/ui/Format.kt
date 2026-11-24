package com.octosync.mindtracker.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Locale of the current configuration (honours the per-app language). */
@Composable
@ReadOnlyComposable
fun appLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()

/** Formatter from a CLDR skeleton, e.g. "EEEEdMMMM" -> "Tuesday, 24 November" / "Dienstag, 24. November". */
fun skeletonFormatter(locale: Locale, skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

/** Time of day in the user's 12/24h preference. */
fun formatTimeOfDay(context: Context, hour: Int, minute: Int): String {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return DateFormat.getTimeFormat(context).format(calendar.time)
}

fun formatTime(context: Context, millis: Long): String = DateFormat.getTimeFormat(context).format(Date(millis))

fun Int.localized(locale: Locale): String = NumberFormat.getIntegerInstance(locale).format(this)

fun Float.oneDecimal(locale: Locale): String = String.format(locale, "%.1f", this)
