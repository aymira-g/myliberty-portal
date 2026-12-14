package com.myliberty.portal.export

import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.ui.PortalUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class StorageHealthSummary(
    val totalDocuments: Int,
    val estimatedKb: Int,
    val sparkFreeQuotaPercentLabel: String,
    val archiveEligibleAttendanceCount: Int,
    val archiveEligibleTimecardCount: Int,
    val auditLogCount: Int,
    val breakdownLabel: String,
    val unlinkedParentCount: Int = 0,
    val inactiveRosterSeatsCount: Int = 0,
    val unlinkedInstructorBatchCount: Int = 0
) {
    val totalHygieneFlags: Int
        get() = unlinkedParentCount + inactiveRosterSeatsCount + unlinkedInstructorBatchCount

    val hygieneSummaryLabel: String
        get() = if (totalHygieneFlags == 0) {
            "Data Hygiene: All loaded parents, class rosters & instructors are cleanly linked."
        } else {
            val parts = buildList {
                if (unlinkedParentCount > 0) add("$unlinkedParentCount unlinked parent(s)")
                if (inactiveRosterSeatsCount > 0) add("$inactiveRosterSeatsCount inactive student(s) on rosters")
                if (unlinkedInstructorBatchCount > 0) add("$unlinkedInstructorBatchCount batch(es) missing instructor ID")
            }
            "Data Hygiene: ${parts.joinToString(" · ")}"
        }
}

/**
 * Pure on-device Spark $0 Storage Health & Year-End Log Retention calculator.
 * Estimates Firestore storage usage against the 1 GiB (1,048,576 KB) Free Spark Plan limit
 * and identifies daily attendance/timecard logs older than 365 days ready for CSV backup
 * (per docs/BLUEPRINT.md §4.3 — Audit Logs are append-only and never archived/deleted).
 */
object StorageHealthCalculator {

    private const val AVG_DOC_KB = 2 // Conservative 2 KB/doc estimate including indexes
    private const val SPARK_FREE_QUOTA_KB = 1_048_576.0
    private val ymdFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun evaluate(
        state: PortalUiState,
        todayYmd: String = WitaClock.todayYmd()
    ): StorageHealthSummary {
        val totalDocs = state.demoUsers.size +
            state.timetable.size +
            state.studentAttendance.size +
            state.staffTimeLogs.size +
            state.auditLogs.size +
            state.excuseRequests.size +
            state.announcements.size +
            state.studentApplications.size +
            state.tuitionPayments.size +
            state.progressReports.size +
            state.staffTasks.size +
            state.staffLeaveRequests.size +
            state.dailyCashCloses.size +
            state.teachingMaterials.size +
            state.branchEvents.size +
            state.approvalRequests.size

        val estKb = totalDocs * AVG_DOC_KB
        val pct = (estKb / SPARK_FREE_QUOTA_KB) * 100.0
        val pctLabel = if (pct < 0.1) "< 0.1% of 1 GB Free Spark" else String.format(java.util.Locale.US, "%.1f%% of 1 GB Free Spark", pct)

        val cutoffYmd = runCatching {
            LocalDate.parse(todayYmd, ymdFormatter).minusDays(365).format(ymdFormatter)
        }.getOrNull()

        val archivableAttendance = if (cutoffYmd == null) 0 else {
            state.studentAttendance.count { it.date < cutoffYmd }
        }
        val archivableTimecards = if (cutoffYmd == null) 0 else {
            state.staffTimeLogs.count { it.date < cutoffYmd }
        }

        val unlinkedParents = state.demoUsers.count { u ->
            u.badgeActive && u.isParent && u.linkedStudentIds.isEmpty()
        }
        val activeBatches = state.timetable.filter { it.status.isActiveBatch }
        val inactiveRosterSeats = activeBatches.sumOf { batch ->
            (batch.enrolledCount - batch.activeEnrolledCount(state.demoUsers)).coerceAtLeast(0)
        }
        val unlinkedInstructorBatches = activeBatches.count { it.instructorUid.isNullOrBlank() }

        val breakdown = "Users ${state.demoUsers.size} · Classes ${state.timetable.size} · " +
            "Attendance ${state.studentAttendance.size} · Timecards ${state.staffTimeLogs.size} · " +
            "Tuition ${state.tuitionPayments.size} · Approvals ${state.approvalRequests.size} · Audit ${state.auditLogs.size}"

        return StorageHealthSummary(
            totalDocuments = totalDocs,
            estimatedKb = estKb,
            sparkFreeQuotaPercentLabel = pctLabel,
            archiveEligibleAttendanceCount = archivableAttendance,
            archiveEligibleTimecardCount = archivableTimecards,
            auditLogCount = state.auditLogs.size,
            breakdownLabel = breakdown,
            unlinkedParentCount = unlinkedParents,
            inactiveRosterSeatsCount = inactiveRosterSeats,
            unlinkedInstructorBatchCount = unlinkedInstructorBatches
        )
    }

    fun filterArchiveEligibleAttendance(
        records: List<StudentAttendanceRecord>,
        todayYmd: String = WitaClock.todayYmd()
    ): List<StudentAttendanceRecord> {
        val cutoffYmd = runCatching {
            LocalDate.parse(todayYmd, ymdFormatter).minusDays(365).format(ymdFormatter)
        }.getOrNull() ?: return emptyList()
        return records.filter { it.date < cutoffYmd }
    }

    fun filterArchiveEligibleTimecards(
        logs: List<StaffTimeLog>,
        todayYmd: String = WitaClock.todayYmd()
    ): List<StaffTimeLog> {
        val cutoffYmd = runCatching {
            LocalDate.parse(todayYmd, ymdFormatter).minusDays(365).format(ymdFormatter)
        }.getOrNull() ?: return emptyList()
        return logs.filter { it.date < cutoffYmd }
    }
}
