package com.myliberty.portal.export

import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentAttendanceRecord
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class ReportPeriod(val label: String, val fileTag: String) {
    TODAY("Today", "today"),
    THIS_WEEK("This Week (Mon–Sun)", "this_week"),
    THIS_MONTH("This Month", "this_month"),
    ALL_RECORDS("All Loaded Records", "all")
}

data class StaffPayrollRow(
    val staffUid: String,
    val staffName: String,
    val roleLabel: String,
    val branch: Branch,
    val daysWorked: Int,
    val completedShifts: Int,
    val totalMinutes: Long,
    val missingClockOuts: Int
)

data class BranchSummaryRow(
    val branch: Branch,
    val studentCheckIns: Int,
    val presentCount: Int,
    val lateCount: Int,
    val absentCount: Int,
    val excusedCount: Int,
    val attendanceRatePercent: Int,
    val staffTotalMinutes: Long,
    val staffMissingClockOuts: Int
)

data class PeriodAttendanceSummary(
    val period: ReportPeriod,
    val dateRangeLabel: String,
    val filteredStudentRecords: List<StudentAttendanceRecord>,
    val filteredStaffLogs: List<StaffTimeLog>,
    val totalStaffMinutes: Long,
    val totalMissingClockOuts: Int,
    val studentPresentCount: Int,
    val studentLateCount: Int,
    val studentAbsentCount: Int,
    val studentExcusedCount: Int,
    val studentAttendanceRatePercent: Int,
    val staffPayrollRows: List<StaffPayrollRow>,
    val branchSummaries: List<BranchSummaryRow>
)

/**
 * Pure on-device calculator for Weekly & Monthly Staff Payroll Hours and
 * Student Attendance Rates across all 6 equal Gorontalo branches ($0 Spark Plan).
 */
object PayrollSummaryCalculator {

    private val ymdFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val hhmmRegex = Regex("""(\d{1,2}):(\d{2})""")

    fun dateRangeFor(period: ReportPeriod, todayYmd: String = WitaClock.todayYmd()): Pair<String?, String?> {
        val today = runCatching { LocalDate.parse(todayYmd, ymdFormatter) }.getOrNull() ?: return null to null
        return when (period) {
            ReportPeriod.TODAY -> todayYmd to todayYmd
            ReportPeriod.THIS_WEEK -> {
                val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val end = start.plusDays(6)
                start.format(ymdFormatter) to end.format(ymdFormatter)
            }
            ReportPeriod.THIS_MONTH -> {
                val start = today.withDayOfMonth(1)
                val end = today.withDayOfMonth(today.lengthOfMonth())
                start.format(ymdFormatter) to end.format(ymdFormatter)
            }
            ReportPeriod.ALL_RECORDS -> null to null
        }
    }

    /**
     * Parses worked minutes between `clockInTime` and `clockOutTime` (e.g., "07:55 WITA" -> "17:00 WITA").
     * Returns 0 if either timestamp is missing, invalid, or Clock-Out is before Clock-In.
     */
    fun parseWorkedMinutes(clockInTime: String, clockOutTime: String?): Long {
        if (clockOutTime.isNullOrBlank()) return 0L
        val inTime = parseLocalTime(clockInTime) ?: return 0L
        val outTime = parseLocalTime(clockOutTime) ?: return 0L
        val mins = Duration.between(inTime, outTime).toMinutes()
        return if (mins > 0L) mins else 0L
    }

    private fun parseLocalTime(raw: String): LocalTime? {
        val match = hhmmRegex.find(raw) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }

    fun formatHours(totalMinutes: Long): String {
        if (totalMinutes <= 0L) return "0 hrs"
        val hours = totalMinutes / 60.0
        val rounded = String.format(Locale.US, "%.2f", hours).trimEnd('0').trimEnd('.')
        return "$rounded hrs"
    }

    fun summarize(
        period: ReportPeriod,
        branchFilter: Branch?,
        studentRecords: List<StudentAttendanceRecord>,
        staffLogs: List<StaffTimeLog>,
        todayYmd: String = WitaClock.todayYmd()
    ): PeriodAttendanceSummary {
        val (startYmd, endYmd) = dateRangeFor(period, todayYmd)
        val rangeLabel = if (startYmd != null && endYmd != null) {
            if (startYmd == endYmd) startYmd else "$startYmd to $endYmd"
        } else {
            "All dates"
        }

        fun inRange(date: String): Boolean {
            if (startYmd == null || endYmd == null) return true
            return date >= startYmd && date <= endYmd
        }

        val filteredStudents = studentRecords.filter { r ->
            inRange(r.date) && (branchFilter == null || r.branch == branchFilter)
        }
        val filteredStaff = staffLogs.filter { l ->
            inRange(l.date) && (branchFilter == null || l.branch == branchFilter)
        }

        val presentCount = filteredStudents.count { it.status == AttendanceStatus.PRESENT }
        val lateCount = filteredStudents.count { it.status == AttendanceStatus.LATE }
        val absentCount = filteredStudents.count { it.status == AttendanceStatus.ABSENT }
        val excusedCount = filteredStudents.count { it.status == AttendanceStatus.EXCUSED }
        val totalStudents = filteredStudents.size
        val ratePercent = if (totalStudents == 0) {
            0
        } else {
            (((presentCount + lateCount) * 100.0) / totalStudents).toInt()
        }

        val staffPayrollRows = filteredStaff
            .groupBy { it.staffUid }
            .values
            .map { logs ->
                val sample = logs.first()
                val workedMins = logs.sumOf { parseWorkedMinutes(it.clockInTime, it.clockOutTime) }
                val completed = logs.count { parseWorkedMinutes(it.clockInTime, it.clockOutTime) > 0L }
                val missing = logs.count { it.isMissingClockOut }
                StaffPayrollRow(
                    staffUid = sample.staffUid,
                    staffName = sample.staffName,
                    roleLabel = sample.roleLabel,
                    branch = sample.branch,
                    daysWorked = logs.map { it.date }.distinct().size,
                    completedShifts = completed,
                    totalMinutes = workedMins,
                    missingClockOuts = missing
                )
            }
            .sortedByDescending { it.totalMinutes }

        val totalStaffMinutes = staffPayrollRows.sumOf { it.totalMinutes }
        val totalMissingClockOuts = filteredStaff.count { it.isMissingClockOut }

        val activeBranches = (filteredStudents.map { it.branch } + filteredStaff.map { it.branch }).distinct()
        val branchSummaries = activeBranches.map { branch ->
            val bStudents = filteredStudents.filter { it.branch == branch }
            val bStaff = filteredStaff.filter { it.branch == branch }
            val bPresent = bStudents.count { it.status == AttendanceStatus.PRESENT }
            val bLate = bStudents.count { it.status == AttendanceStatus.LATE }
            val bAbsent = bStudents.count { it.status == AttendanceStatus.ABSENT }
            val bExcused = bStudents.count { it.status == AttendanceStatus.EXCUSED }
            val bRate = if (bStudents.isEmpty()) 0 else (((bPresent + bLate) * 100.0) / bStudents.size).toInt()
            BranchSummaryRow(
                branch = branch,
                studentCheckIns = bStudents.size,
                presentCount = bPresent,
                lateCount = bLate,
                absentCount = bAbsent,
                excusedCount = bExcused,
                attendanceRatePercent = bRate,
                staffTotalMinutes = bStaff.sumOf { parseWorkedMinutes(it.clockInTime, it.clockOutTime) },
                staffMissingClockOuts = bStaff.count { it.isMissingClockOut }
            )
        }

        return PeriodAttendanceSummary(
            period = period,
            dateRangeLabel = rangeLabel,
            filteredStudentRecords = filteredStudents,
            filteredStaffLogs = filteredStaff,
            totalStaffMinutes = totalStaffMinutes,
            totalMissingClockOuts = totalMissingClockOuts,
            studentPresentCount = presentCount,
            studentLateCount = lateCount,
            studentAbsentCount = absentCount,
            studentExcusedCount = excusedCount,
            studentAttendanceRatePercent = ratePercent,
            staffPayrollRows = staffPayrollRows,
            branchSummaries = branchSummaries
        )
    }
}
