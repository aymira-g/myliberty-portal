package com.myliberty.portal.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Date

/**
 * Single authoritative date & time helper locked to Gorontalo time (WITA / Asia/Makassar, UTC+8).
 * Prevents attendance or timecards from landing on the wrong calendar day when a phone or tablet
 * is set to another timezone (e.g., Jakarta WIB, Singapore, or UTC).
 */
object WitaClock {
    val WITA_ZONE: ZoneId = ZoneId.of("Asia/Makassar")

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val strictYmdFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    /** Strictly validates a real calendar date in YYYY-MM-DD (rejects 2026-02-31, 2026-13-01, etc.). */
    fun isValidYmd(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.length != 10) return false
        return runCatching { LocalDate.parse(clean, strictYmdFormatter) }.isSuccess
    }

    fun todayYmd(instant: Instant = Instant.now()): String {
        return instant.atZone(WITA_ZONE).toLocalDate().format(dateFormatter)
    }

    /** Returns 00:00:00 WITA for today's Gorontalo calendar date as a java.util.Date. */
    fun startOfTodayWitaDate(instant: Instant = Instant.now()): Date {
        val startOfDay = instant.atZone(WITA_ZONE).toLocalDate().atStartOfDay(WITA_ZONE).toInstant()
        return Date.from(startOfDay)
    }

    fun yesterdayYmd(instant: Instant = Instant.now()): String {
        return instant.atZone(WITA_ZONE).toLocalDate().minusDays(1).format(dateFormatter)
    }

    /**
     * Returns today's Timetable tab key in Gorontalo WITA ("Mon".."Sat").
     * On Sunday (no classes), smoothly defaults to "Mon" so upcoming Monday classes are shown.
     */
    fun todayTimetableDay(instant: Instant = Instant.now()): String {
        return when (instant.atZone(WITA_ZONE).dayOfWeek) {
            DayOfWeek.MONDAY -> "Mon"
            DayOfWeek.TUESDAY -> "Tue"
            DayOfWeek.WEDNESDAY -> "Wed"
            DayOfWeek.THURSDAY -> "Thu"
            DayOfWeek.FRIDAY -> "Fri"
            DayOfWeek.SATURDAY -> "Sat"
            DayOfWeek.SUNDAY -> "Mon"
        }
    }

    fun nowTimeLabelWita(instant: Instant = Instant.now()): String {
        return "${instant.atZone(WITA_ZONE).toLocalTime().format(timeFormatter)} WITA"
    }

    fun nowDateTimeLabelWita(instant: Instant = Instant.now()): String {
        return "${instant.atZone(WITA_ZONE).toLocalDateTime().format(dateTimeFormatter)} WITA"
    }

    fun formatTimeWita(date: Date): String {
        return nowTimeLabelWita(date.toInstant())
    }

    fun formatDateTimeWita(date: Date): String {
        return nowDateTimeLabelWita(date.toInstant())
    }
}
