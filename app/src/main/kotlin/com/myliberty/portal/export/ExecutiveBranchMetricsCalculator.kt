package com.myliberty.portal.export

import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.ExcuseRequest
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentApplication
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.StudentProgressReport
import com.myliberty.portal.model.TuitionPayment
import com.myliberty.portal.model.TuitionStatus
import com.myliberty.portal.model.UserRole

data class BranchHealthSnapshot(
    val branch: Branch,
    val activeStudents: Int,
    val activeStaff: Int,
    val attendanceRatePercent: Int?,
    val pendingIntakeCount: Int,
    val missingClockOutsCount: Int,
    val pendingExcusesCount: Int,
    val atRiskStudentsCount: Int,
    val tuitionCollectedIdr: Long,
    val tuitionPendingCount: Int
) {
    val totalBottlenecks: Int
        get() = pendingIntakeCount + missingClockOutsCount + pendingExcusesCount + atRiskStudentsCount + tuitionPendingCount

    val hasActivity: Boolean
        get() = activeStudents > 0 || activeStaff > 0 || attendanceRatePercent != null || tuitionCollectedIdr > 0L || totalBottlenecks > 0
}

data class ProvinceBottleneckSummary(
    val totalMissingClockOuts: Int,
    val totalPendingIntake: Int,
    val totalAtRiskStudents: Int,
    val totalPendingExcuses: Int,
    val totalTuitionPending: Int,
    val totalTuitionCollectedIdr: Long,
    val totalActiveStudents: Int,
    val branchSnapshots: List<BranchHealthSnapshot>
) {
    val totalAlerts: Int
        get() = totalMissingClockOuts + totalPendingIntake + totalAtRiskStudents + totalPendingExcuses + totalTuitionPending
}

/**
 * Pure on-device Executive Multi-Branch Metrics Calculator ($0 Spark Plan).
 * Strictly intended for Owner, Director, and Vice Director (canViewAllBranches) —
 * Operational Leader is explicitly excluded.
 * Evaluates all 6 equal Gorontalo branches without main/satellite hierarchy.
 */
object ExecutiveBranchMetricsCalculator {

    fun calculate(
        users: List<PortalUser>,
        studentAttendance: List<StudentAttendanceRecord>,
        staffTimeLogs: List<StaffTimeLog>,
        studentApplications: List<StudentApplication>,
        excuseRequests: List<ExcuseRequest>,
        tuitionPayments: List<TuitionPayment>,
        progressReports: List<StudentProgressReport>,
        todayYmd: String
    ): ProvinceBottleneckSummary {
        val allAtRisk = StudentProgressAnalyzer.evaluateAtRiskStudents(
            users = users,
            attendanceRecords = studentAttendance,
            progressReports = progressReports,
            todayYmd = todayYmd
        )

        val snapshots = Branch.entries.map { branch ->
            val branchStudents = users.filter {
                it.badgeActive && UserRole.STUDENT in it.allRoles && branch in it.allBranches
            }
            val branchStaff = users.filter {
                it.badgeActive && it.isEmployee && branch in it.allBranches
            }
            val branchAttendance = studentAttendance.filter { it.branch == branch }
            val attendanceRate = if (branchAttendance.isEmpty()) {
                null
            } else {
                val presentOrLate = branchAttendance.count {
                    it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE
                }
                (presentOrLate * 100) / branchAttendance.size
            }
            val pendingIntake = studentApplications.count {
                it.branch == branch && it.status == ApplicationStatus.PENDING
            }
            val missingClockOuts = staffTimeLogs.count {
                it.branch == branch && it.isMissingClockOut
            }
            val pendingExcuses = excuseRequests.count {
                it.branch == branch && it.status == ExcuseStatus.PENDING
            }
            val atRiskCount = allAtRisk.count { it.student.primaryBranch == branch }
            val branchPayments = tuitionPayments.filter { it.branch == branch }
            val collectedIdr = branchPayments.sumOf { it.amountPaidIdr }
            val tuitionPending = branchPayments.count { it.status != TuitionStatus.PAID }

            BranchHealthSnapshot(
                branch = branch,
                activeStudents = branchStudents.size,
                activeStaff = branchStaff.size,
                attendanceRatePercent = attendanceRate,
                pendingIntakeCount = pendingIntake,
                missingClockOutsCount = missingClockOuts,
                pendingExcusesCount = pendingExcuses,
                atRiskStudentsCount = atRiskCount,
                tuitionCollectedIdr = collectedIdr,
                tuitionPendingCount = tuitionPending
            )
        }

        return ProvinceBottleneckSummary(
            totalMissingClockOuts = snapshots.sumOf { it.missingClockOutsCount },
            totalPendingIntake = snapshots.sumOf { it.pendingIntakeCount },
            totalAtRiskStudents = snapshots.sumOf { it.atRiskStudentsCount },
            totalPendingExcuses = snapshots.sumOf { it.pendingExcusesCount },
            totalTuitionPending = snapshots.sumOf { it.tuitionPendingCount },
            totalTuitionCollectedIdr = snapshots.sumOf { it.tuitionCollectedIdr },
            totalActiveStudents = snapshots.sumOf { it.activeStudents },
            branchSnapshots = snapshots
        )
    }
}
