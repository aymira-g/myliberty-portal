package com.myliberty.portal.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date

/**
 * Single authoritative date & time helper locked to Gorontalo time (WITA / Asia/Makassar, UTC+8).
 * Prevents attendance or timecards from landing on the wrong calendar day when a phone or tablet
 * is set to another timezone (e.g., Jakarta WIB, Singapore, or UTC).
 */
object WitaClock {
    val WITA_ZONE: ZoneId = ZoneId.of("Asia/Makassar")

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun todayYmd(instant: Instant = Instant.now()): String {
        return instant.atZone(WITA_ZONE).toLocalDate().format(dateFormatter)
    }

    fun yesterdayYmd(instant: Instant = Instant.now()): String {
        return instant.atZone(WITA_ZONE).toLocalDate().minusDays(1).format(dateFormatter)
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
