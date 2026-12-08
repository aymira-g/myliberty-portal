package com.myliberty.portal.export

import com.myliberty.portal.model.AtRiskStudentAlert
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.StudentProgressReport
import com.myliberty.portal.model.UserRole
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * On-device Academic Progress & "At-Risk" Student Analyzer ($0 Spark Plan).
 * Combines attendance consistency (14-day absence / < 75% rate) with recent skill scores (< 65%)
 * so Instructor Leaders and Operational Leaders can follow up early.
 */
object StudentProgressAnalyzer {

    const val AT_RISK_SCORE_THRESHOLD = 65
    const val PROMOTION_SCORE_THRESHOLD = 70
    const val AT_RISK_ATTENDANCE_RATE_PERCENT = 75
    const val AT_RISK_NO_CHECKIN_DAYS = 14L

    fun calculateOverallScore(speaking: Int, listening: Int, reading: Int, writing: Int): Int {
        return ((speaking + listening + reading + writing) / 4.0 + 0.5).toInt().coerceIn(0, 100)
    }

    /** Counts unique students whose latest progress report is marked Promotion Ready (avoids double-counting old terms). */
    fun countPromotionReadyStudents(reports: List<StudentProgressReport>): Int {
        return reports
            .groupBy { it.studentUid }
            .values
            .count { studentReports ->
                val latest = if (studentReports.any { it.createdAtMillis > 0L }) {
                    studentReports.maxByOrNull { it.createdAtMillis }
                } else {
                    studentReports.firstOrNull()
                }
                latest?.promotionReady == true
            }
    }

    fun evaluateAtRiskStudents(
        users: List<PortalUser>,
        attendanceRecords: List<StudentAttendanceRecord>,
        progressReports: List<StudentProgressReport>,
        todayYmd: String
    ): List<AtRiskStudentAlert> {
        val todayDate = runCatching { LocalDate.parse(todayYmd) }.getOrNull()
        val activeStudents = users.filter { it.badgeActive && UserRole.STUDENT in it.allRoles }

        return activeStudents.mapNotNull { student ->
            val reasons = mutableListOf<String>()

            // 1. Academic score risk (newest report by timestamp < 65%; matches both live and claimed usr_* UIDs)
            val studentReports = progressReports.filter { student.matchesUid(it.studentUid) }
            val latestReport = if (studentReports.any { it.createdAtMillis > 0L }) {
                studentReports.maxByOrNull { it.createdAtMillis }
            } else {
                studentReports.firstOrNull()
            }
            val latestScore = latestReport?.overallScore
            val hasAcademicRisk = if (latestReport != null && latestReport.overallScore < AT_RISK_SCORE_THRESHOLD) {
                reasons.add("Low academic score (${latestReport.overallScore}% in ${latestReport.termLabel})")
                true
            } else {
                false
            }

            // 2. Attendance risk (< 75% rate with >= 2 records, OR 2+ unexcused absences, OR 14+ days since last check-in).
            // Policy: brand-new students with 0 attendance records yet are intentionally NOT flagged as At-Risk before their first class.
            val studentAttendance = attendanceRecords.filter { student.matchesUid(it.studentUid) }
            var attendanceRate: Int? = null
            var hasAttendanceRisk = false
            if (studentAttendance.isNotEmpty()) {
                val presentOrLate = studentAttendance.count {
                    it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE
                }
                val rate = (presentOrLate * 100) / studentAttendance.size
                attendanceRate = rate
                val unexcusedAbsences = studentAttendance.count { it.status == AttendanceStatus.ABSENT }

                if (studentAttendance.size >= 2 && rate < AT_RISK_ATTENDANCE_RATE_PERCENT) {
                    reasons.add("Low attendance rate ($rate%)")
                    hasAttendanceRisk = true
                } else if (unexcusedAbsences >= 2) {
                    reasons.add("$unexcusedAbsences unexcused absences recorded")
                    hasAttendanceRisk = true
                }

                if (todayDate != null) {
                    val lastPresentDate = studentAttendance
                        .filter { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE }
                        .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
                        .maxOrNull()
                    if (lastPresentDate != null) {
                        val daysSince = ChronoUnit.DAYS.between(lastPresentDate, todayDate)
                        if (daysSince >= AT_RISK_NO_CHECKIN_DAYS) {
                            reasons.add("No check-in in $daysSince days")
                            hasAttendanceRisk = true
                        }
                    }
                }
            }

            if (reasons.isEmpty()) {
                null
            } else {
                AtRiskStudentAlert(
                    student = student,
                    reasons = reasons,
                    latestScore = latestScore,
                    attendanceRatePercent = attendanceRate,
                    isHighPriority = hasAcademicRisk && hasAttendanceRisk
                )
            }
        }.sortedWith(
            compareByDescending<AtRiskStudentAlert> { it.isHighPriority }
                .thenBy { it.latestScore ?: 101 }
                .thenBy { it.attendanceRatePercent ?: 101 }
        )
    }

    fun buildParentShareMessage(report: StudentProgressReport): String {
        val lines = buildList {
            add("*MY LIBERTY INTERNATIONAL ENGLISH SCHOOL*")
            add("*Student Academic Progress Report*")
            add("---------------------------------------")
            add("*Student:* ${report.studentName}")
            add("*Branch:* ${report.branch.displayName}")
            add("*Division:* ${report.division.displayName}")
            if (report.academicLevel != null) {
                add("*Level:* ${report.academicLevel.displayName}")
            }
            add("*Period / Term:* ${report.termLabel}")
            add("")
            add("*Skill Scores (0-100):*")
            add("• Speaking: ${report.speakingScore}")
            add("• Listening: ${report.listeningScore}")
            add("• Reading: ${report.readingScore}")
            add("• Writing: ${report.writingScore}")
            add("*Overall Average:* ${report.overallScore}%")
            if (report.promotionReady) {
                add("*Status:* Ready for Next Level Promotion!")
            } else if (report.overallScore < AT_RISK_SCORE_THRESHOLD) {
                add("*Status:* Needs Extra Practice & Support")
            } else {
                add("*Status:* Making Steady Progress")
            }
            if (report.teacherNote.isNotBlank()) {
                add("")
                add("*Instructor Note:* ${report.teacherNote}")
            }
            add("---------------------------------------")
            add("Evaluated by ${report.instructorName} · ${report.createdAtLabel}")
        }
        return lines.joinToString("\n")
    }
}
