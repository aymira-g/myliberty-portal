package com.myliberty.portal.export

import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.TimetableEntry
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class PunctualityStatus(val label: String) {
    ON_TIME("On Time"),
    LATE("Late"),
    UNKNOWN("—")
}

data class StaffPunctualityResult(
    val status: PunctualityStatus,
    val minutesLate: Int,
    val expectedCutoffLabel: String,
    val badgeLabel: String
)

data class PunctualitySummary(
    val totalEvaluated: Int,
    val onTimeCount: Int,
    val lateCount: Int,
    val onTimeRatePercent: Int
)

/**
 * Pure on-device Staff Punctuality calculator ($0 Spark Plan, zero extra Firestore reads).
 *
 * Official MyLiberty Policy (adopted from SPA `punctuality.js`):
 * - Instructors with a scheduled class on that day must clock in at least 15 minutes
 *   BEFORE their earliest class start time (`EARLY_CUTOFF_MINUTES = 15`).
 * - General branch staff (or instructors without a matched class that day) are checked
 *   against the default 08:00 WITA branch shift opening cutoff.
 */
object StaffPunctualityCalculator {

    const val INSTRUCTOR_EARLY_CUTOFF_MINUTES = 15L
    private val DEFAULT_SHIFT_CUTOFF: LocalTime = LocalTime.of(8, 0)
    private val ymdFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val hhmmFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val hhmmRegex = Regex("""(\d{1,2}):(\d{2})""")

    fun evaluateTimeLog(
        log: StaffTimeLog,
        timetables: List<TimetableEntry>
    ): StaffPunctualityResult {
        val clockIn = parseLocalTime(log.clockInTime)
            ?: return StaffPunctualityResult(
                status = PunctualityStatus.UNKNOWN,
                minutesLate = 0,
                expectedCutoffLabel = "08:00 WITA",
                badgeLabel = "—"
            )

        val dayLabel = weekdayAbbrev(log.date)
        val isInstructorLog = log.roleLabel.contains("Instructor", ignoreCase = true)

        val cutoffTime = if (isInstructorLog && dayLabel != null) {
            val earliestClassStart = timetables
                .filter { tt ->
                    tt.branch == log.branch &&
                        tt.status.isActiveBatch &&
                        tt.dayOfWeek.equals(dayLabel, ignoreCase = true) &&
                        tt.instructorName.equals(log.staffName, ignoreCase = true)
                }
                .mapNotNull { parseLocalTime(it.startTime) }
                .minOrNull()
            earliestClassStart?.minusMinutes(INSTRUCTOR_EARLY_CUTOFF_MINUTES) ?: DEFAULT_SHIFT_CUTOFF
        } else {
            DEFAULT_SHIFT_CUTOFF
        }

        val cutoffLabel = "${cutoffTime.format(hhmmFormatter)} WITA"
        val diffMinutes = Duration.between(cutoffTime, clockIn).toMinutes().toInt()
        return if (diffMinutes <= 0) {
            StaffPunctualityResult(
                status = PunctualityStatus.ON_TIME,
                minutesLate = 0,
                expectedCutoffLabel = cutoffLabel,
                badgeLabel = "On Time"
            )
        } else {
            StaffPunctualityResult(
                status = PunctualityStatus.LATE,
                minutesLate = diffMinutes,
                expectedCutoffLabel = cutoffLabel,
                badgeLabel = "Late +${diffMinutes}m"
            )
        }
    }

    fun summarize(
        logs: List<StaffTimeLog>,
        timetables: List<TimetableEntry>
    ): PunctualitySummary {
        val evaluated = logs
            .map { evaluateTimeLog(it, timetables) }
            .filter { it.status != PunctualityStatus.UNKNOWN }
        val onTime = evaluated.count { it.status == PunctualityStatus.ON_TIME }
        val late = evaluated.count { it.status == PunctualityStatus.LATE }
        val rate = if (evaluated.isEmpty()) 100 else (onTime * 100) / evaluated.size
        return PunctualitySummary(
            totalEvaluated = evaluated.size,
            onTimeCount = onTime,
            lateCount = late,
            onTimeRatePercent = rate
        )
    }

    private fun parseLocalTime(raw: String): LocalTime? {
        val match = hhmmRegex.find(raw) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }

    private fun weekdayAbbrev(ymd: String): String? {
        val date = runCatching { LocalDate.parse(ymd, ymdFormatter) }.getOrNull() ?: return null
        return when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "Mon"
            DayOfWeek.TUESDAY -> "Tue"
            DayOfWeek.WEDNESDAY -> "Wed"
            DayOfWeek.THURSDAY -> "Thu"
            DayOfWeek.FRIDAY -> "Fri"
            DayOfWeek.SATURDAY -> "Sat"
            DayOfWeek.SUNDAY -> "Sun"
        }
    }
}
