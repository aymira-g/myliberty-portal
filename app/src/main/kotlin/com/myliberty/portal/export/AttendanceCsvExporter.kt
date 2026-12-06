package com.myliberty.portal.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentAttendanceRecord
import java.io.File

/**
 * Generates clean, Excel/Google-Sheets-safe CSV files completely on-device ($0 cost)
 * and opens Android's Share sheet so staff can send reports to Excel, Sheets, WhatsApp, or Email.
 */
object AttendanceCsvExporter {

    /**
     * Escapes CSV fields and guards against spreadsheet formula injection (=, +, -, @).
     */
    fun escapeCsvCell(raw: String?): String {
        val value = raw.orEmpty()
        val safe = if (value.isNotEmpty() && value.first() in charArrayOf('=', '+', '-', '@')) {
            "'$value"
        } else {
            value
        }
        val escaped = safe.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun buildStudentAttendanceCsv(records: List<StudentAttendanceRecord>): String {
        val header = listOf("Date", "Time (WITA)", "Branch", "Student Name", "Class", "Status", "Scope", "Recorded By", "Kiosk Device")
            .joinToString(",") { escapeCsvCell(it) }
        val rows = records.map { r ->
            listOf(
                r.date,
                r.timeLabel,
                r.branch.displayName,
                r.studentName,
                r.className,
                r.status.label,
                r.scope.label,
                r.recordedBy,
                r.kioskDeviceId.orEmpty()
            ).joinToString(",") { escapeCsvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun buildStaffTimecardsCsv(logs: List<StaffTimeLog>): String {
        val header = listOf("Date", "Branch", "Staff Name", "Role", "Clock In", "Clock Out", "Missing Clock-Out", "Kiosk Device", "Note")
            .joinToString(",") { escapeCsvCell(it) }
        val rows = logs.map { l ->
            listOf(
                l.date,
                l.branch.displayName,
                l.staffName,
                l.roleLabel,
                l.clockInTime,
                l.clockOutTime ?: "",
                if (l.isMissingClockOut) "YES" else "NO",
                l.kioskDeviceId.orEmpty(),
                l.note.orEmpty()
            ).joinToString(",") { escapeCsvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun buildPayrollSummaryCsv(summary: PeriodAttendanceSummary): String {
        val lines = mutableListOf<String>()
        lines.add(
            listOf("Report Period", summary.period.label, "Date Range (WITA)", summary.dateRangeLabel)
                .joinToString(",") { escapeCsvCell(it) }
        )
        lines.add("")
        lines.add(
            listOf("Staff Name", "Role", "Branch", "Days Worked", "Completed Shifts", "Total Hours", "Missing Clock-Outs")
                .joinToString(",") { escapeCsvCell(it) }
        )
        summary.staffPayrollRows.forEach { row ->
            lines.add(
                listOf(
                    row.staffName,
                    row.roleLabel,
                    row.branch.displayName,
                    row.daysWorked.toString(),
                    row.completedShifts.toString(),
                    PayrollSummaryCalculator.formatHours(row.totalMinutes),
                    row.missingClockOuts.toString()
                ).joinToString(",") { escapeCsvCell(it) }
            )
        }
        lines.add("")
        lines.add(
            listOf("Branch", "Student Check-Ins", "Present", "Late", "Absent", "Excused", "Attendance Rate (%)", "Staff Hours", "Missing Clock-Outs")
                .joinToString(",") { escapeCsvCell(it) }
        )
        summary.branchSummaries.forEach { b ->
            lines.add(
                listOf(
                    b.branch.displayName,
                    b.studentCheckIns.toString(),
                    b.presentCount.toString(),
                    b.lateCount.toString(),
                    b.absentCount.toString(),
                    b.excusedCount.toString(),
                    "${b.attendanceRatePercent}%",
                    PayrollSummaryCalculator.formatHours(b.staffTotalMinutes),
                    b.staffMissingClockOuts.toString()
                ).joinToString(",") { escapeCsvCell(it) }
            )
        }
        return lines.joinToString("\n")
    }

    fun shareCsvFile(
        context: Context,
        filePrefix: String,
        csvContent: String,
        title: String
    ): Result<File> = runCatching {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "${filePrefix}_${WitaClock.todayYmd()}.csv"
        val outFile = File(exportsDir, fileName)
        outFile.writeText(csvContent, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$title (${WitaClock.todayYmd()})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        outFile
    }
}
