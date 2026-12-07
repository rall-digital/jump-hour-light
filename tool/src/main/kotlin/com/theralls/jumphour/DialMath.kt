package com.theralls.jumphour

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.floor

/**
 * Pure time-to-dial mapping ported from jump hour. Zero Android UI dependencies so JVM unit
 * tests exercise it directly.
 */
object DialMath {
    /**
     * The hour string rendered in the dial.
     *
     * 12-hour: "1".."12" (midnight and noon are both "12").
     * 24-hour: "00".."23", zero-padded so the numeral never changes width mid-day.
     */
    fun hourText(hour: Int, use24Hour: Boolean): String {
        val normalized = ((hour % 24) + 24) % 24
        if (use24Hour) {
            return normalized.toString().padStart(2, '0')
        }
        val twelve = normalized % 12
        return (if (twelve == 0) 12 else twelve).toString()
    }

    /** Two-digit zero-padded minute text ("00".."59"). */
    fun minuteText(minute: Int): String {
        val normalized = ((minute % 60) + 60) % 60
        return normalized.toString().padStart(2, '0')
    }

    /** Where the minute hand points as a fraction of a full turn: 0 at 12 o'clock. */
    fun minuteFraction(minute: Int): Float {
        val normalized = ((minute % 60) + 60) % 60
        return normalized / 60f
    }

    /** Clockwise radians from 12 o'clock. Snapped to whole minutes. */
    fun angle(minuteFraction: Float): Float = minuteFraction * (2.0 * PI).toFloat()

    /**
     * Milliseconds until the next whole-minute boundary strictly after [epochMillis].
     *
     * Anchored to epoch minutes rather than the previous tick so a late wake never accumulates
     * drift. Always returns a value in `1..60_000`.
     */
    fun millisToNextMinute(epochMillis: Long): Long {
        val currentMinute = floor(epochMillis / 60_000.0).toLong()
        val nextBoundary = (currentMinute + 1L) * 60_000L
        return (nextBoundary - epochMillis).coerceIn(1L, 60_000L)
    }

    /** Unpadded day-of-month string ("1".."31") for the calendar date face. */
    fun dayNumberText(dayOfMonth: Int): String = dayOfMonth.toString()

    /** Lowercase full weekday name ("monday".."sunday") matching the minutes-in-words style. */
    fun weekdayWord(dayOfWeek: DayOfWeek, locale: Locale = Locale.getDefault()): String =
        dayOfWeek.getDisplayName(TextStyle.FULL, locale).lowercase(locale)

    /** Lowercase full month name ("january".."december") matching the minutes-in-words style. */
    fun monthWord(month: Month, locale: Locale = Locale.getDefault()): String =
        month.getDisplayName(TextStyle.FULL, locale).lowercase(locale)

    /** Best-effort 24-hour clock default from the active [locale] without needing a Context. */
    fun localeUses24Hour(locale: Locale = Locale.getDefault()): Boolean {
        val formatter = DateFormat.getTimeInstance(DateFormat.SHORT, locale) as? SimpleDateFormat
            ?: return false
        val pattern = formatter.toPattern()
        return pattern.contains('H') || pattern.contains('k')
    }
}
