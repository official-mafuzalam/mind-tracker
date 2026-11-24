package com.octosync.mindtracker.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Storage date keys ("yyyy_MM_dd"). Always formatted with [Locale.US] so devices using
 * Arabic, Persian or Bengali digits produce the same ASCII keys (v1 used the default locale).
 */
object DateKeys {
    private val FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy_MM_dd", Locale.US)

    fun of(date: LocalDate): String = date.format(FORMAT)

    fun today(zone: ZoneId = ZoneId.systemDefault()): String = of(LocalDate.now(zone))

    fun parse(key: String): LocalDate? = try {
        LocalDate.parse(key, FORMAT)
    } catch (e: DateTimeParseException) {
        null
    }

    /** Midday on [date], used as the timestamp for back-filled entries. */
    fun noonMillis(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
}
