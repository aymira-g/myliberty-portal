package com.myliberty.portal.data

import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.PayrollSummaryCalculator
import com.myliberty.portal.export.StudentProgressAnalyzer
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.ApprovalRequest
import com.myliberty.portal.model.ApprovalRequestStatus
import com.myliberty.portal.model.ApprovalRequestType
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.AuditLogEntry
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.BranchEvent
import com.myliberty.portal.model.BranchEventAudience
import com.myliberty.portal.model.BranchEventType
import com.myliberty.portal.model.CashCloseStatus
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.ClassBatchStatus
import com.myliberty.portal.model.DailyCashClose
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.ExcuseRequest
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.KioskPunchMode
import com.myliberty.portal.model.KioskScanConfirmation
import com.myliberty.portal.model.KioskScanOutcome
import com.myliberty.portal.model.MaterialAudience
import com.myliberty.portal.model.MaterialType
import com.myliberty.portal.model.PaymentMethod
import com.myliberty.portal.model.PaymentPlan
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.RoleAssignment
import com.myliberty.portal.model.StaffLeaveDayPortion
import com.myliberty.portal.model.StaffLeaveRequest
import com.myliberty.portal.model.StaffLeaveStatus
import com.myliberty.portal.model.StaffLeaveType
import com.myliberty.portal.model.StaffTask
import com.myliberty.portal.model.StaffTaskAssigneeType
import com.myliberty.portal.model.StaffTaskPriority
import com.myliberty.portal.model.StaffTaskType
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentApplication
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.StudentProgressReport
import com.myliberty.portal.model.TeachingMaterial
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.TuitionPayment
import com.myliberty.portal.model.TuitionStatus
import com.myliberty.portal.model.UserRole
import java.util.UUID

/**
 * Pilot repository for MyLiberty Portal (Kota Gorontalo V1).
 * Designed with the exact same data shapes as Cloud Firestore so connecting
 * a free Firebase Spark project later is a clean drop-in swap.
 */
class PortalRepository {

    private val lastScanMillisByToken = mutableMapOf<String, Long>()

    private val today: String get() = WitaClock.todayYmd()
    private val yesterday: String get() = WitaClock.yesterdayYmd()

    val demoUsers: MutableList<PortalUser> = PilotSeedData.users()
    val timetableEntries: MutableList<TimetableEntry> = PilotSeedData.timetables()
    val studentAttendance: MutableList<StudentAttendanceRecord> = PilotSeedData.studentAttendance(today)
    val staffTimeLogs: MutableList<StaffTimeLog> = PilotSeedData.staffTimeLogs(today, yesterday)
    val auditLogs: MutableList<AuditLogEntry> = PilotSeedData.auditLogs(today)
    val excuseRequests: MutableList<ExcuseRequest> = PilotSeedData.excuseRequests(today)
    val announcements: MutableList<BranchAnnouncement> = PilotSeedData.announcements(today)
    val studentApplications: MutableList<StudentApplication> = PilotSeedData.studentApplications(today)
    val tuitionPayments: MutableList<TuitionPayment> = PilotSeedData.tuitionPayments(today)
    val progressReports: MutableList<StudentProgressReport> = PilotSeedData.progressReports(today)
    val staffTasks: MutableList<StaffTask> = PilotSeedData.staffTasks(today)
    val staffLeaveRequests: MutableList<StaffLeaveRequest> = PilotSeedData.staffLeaveRequests(today)
    val dailyCashCloses: MutableList<DailyCashClose> = PilotSeedData.dailyCashCloses(yesterday)
    val teachingMaterials: MutableList<TeachingMaterial> = PilotSeedData.teachingMaterials(today)
    val branchEvents: MutableList<BranchEvent> = PilotSeedData.branchEvents(today)
    val approvalRequests: MutableList<ApprovalRequest> = mutableListOf()

    fun findUserByEmail(email: String): PortalUser? {
        return demoUsers.firstOrNull { it.email.equals(email.trim(), ignoreCase = true) }
    }

    /**
     * Clears pilot demo records immediately when a live Firebase user signs in so fake sample
     * records never appear on production accounts (preserving only device-cached timetables/notices
     * until the live cloud snapshot arrives).
     */
    fun clearForLiveSession(
        user: PortalUser,
        cachedTimetables: List<TimetableEntry> = emptyList(),
        cachedAnnouncements: List<BranchAnnouncement> = emptyList(),
        cachedBranchEvents: List<BranchEvent> = emptyList(),
        cachedStaffTasks: List<StaffTask> = emptyList()
    ) {
        lastScanMillisByToken.clear()
        demoUsers.clear()
        demoUsers.add(user)
        timetableEntries.clear()
        timetableEntries.addAll(cachedTimetables)
        studentAttendance.clear()
        staffTimeLogs.clear()
        auditLogs.clear()
        excuseRequests.clear()
        announcements.clear()
        announcements.addAll(cachedAnnouncements)
        studentApplications.clear()
        tuitionPayments.clear()
        progressReports.clear()
        staffTasks.clear()
        if (user.isEmployee) {
            staffTasks.addAll(cachedStaffTasks.filter { it.isVisibleTo(user) })
        }
        staffLeaveRequests.clear()
        dailyCashCloses.clear()
        teachingMaterials.clear()
        branchEvents.clear()
        branchEvents.addAll(cachedBranchEvents.filter { it.isVisibleTo(user) })
        approvalRequests.clear()
    }

    /**
     * Wipes the previous signed-in user's in-memory records on sign-out (shared tablet privacy)
     * and restores clean PilotSeedData for Debug Quick Pilot Preview accounts.
     */
    fun resetToPilotSeedData() {
        lastScanMillisByToken.clear()
        demoUsers.clear()
        demoUsers.addAll(PilotSeedData.users())
        timetableEntries.clear()
        timetableEntries.addAll(PilotSeedData.timetables())
        studentAttendance.clear()
        studentAttendance.addAll(PilotSeedData.studentAttendance(today))
        staffTimeLogs.clear()
        staffTimeLogs.addAll(PilotSeedData.staffTimeLogs(today, yesterday))
        auditLogs.clear()
        auditLogs.addAll(PilotSeedData.auditLogs(today))
        excuseRequests.clear()
        excuseRequests.addAll(PilotSeedData.excuseRequests(today))
        announcements.clear()
        announcements.addAll(PilotSeedData.announcements(today))
        studentApplications.clear()
        studentApplications.addAll(PilotSeedData.studentApplications(today))
        tuitionPayments.clear()
        tuitionPayments.addAll(PilotSeedData.tuitionPayments(today))
        progressReports.clear()
        progressReports.addAll(PilotSeedData.progressReports(today))
        staffTasks.clear()
        staffTasks.addAll(PilotSeedData.staffTasks(today))
        staffLeaveRequests.clear()
        staffLeaveRequests.addAll(PilotSeedData.staffLeaveRequests(today))
        dailyCashCloses.clear()
        dailyCashCloses.addAll(PilotSeedData.dailyCashCloses(yesterday))
        teachingMaterials.clear()
        teachingMaterials.addAll(PilotSeedData.teachingMaterials(today))
        branchEvents.clear()
        branchEvents.addAll(PilotSeedData.branchEvents(today))
        approvalRequests.clear()
    }

    /**
     * Replaces local in-memory lists unconditionally with live Cloud Firestore data when signed
     * into Firebase, so empty cloud sections never leave fake pilot seed data behind.
     */
    fun applyCloudSnapshot(snapshot: CloudSnapshot) {
        if (snapshot.users.isNotEmpty()) {
            demoUsers.clear()
            demoUsers.addAll(snapshot.users)
        }
        timetableEntries.clear()
        timetableEntries.addAll(snapshot.timetables)
        studentAttendance.clear()
        studentAttendance.addAll(snapshot.studentAttendance)
        staffTimeLogs.clear()
        staffTimeLogs.addAll(snapshot.staffTimeLogs)
        auditLogs.clear()
        auditLogs.addAll(snapshot.auditLogs)
        excuseRequests.clear()
        excuseRequests.addAll(snapshot.excuseRequests)
        announcements.clear()
        announcements.addAll(snapshot.announcements)
        studentApplications.clear()
        studentApplications.addAll(snapshot.studentApplications)
        tuitionPayments.clear()
        tuitionPayments.addAll(snapshot.tuitionPayments)
        progressReports.clear()
        progressReports.addAll(snapshot.progressReports)
        staffTasks.clear()
        staffTasks.addAll(snapshot.staffTasks)
        staffLeaveRequests.clear()
        staffLeaveRequests.addAll(snapshot.staffLeaveRequests)
        dailyCashCloses.clear()
        dailyCashCloses.addAll(snapshot.dailyCashCloses)
        teachingMaterials.clear()
        teachingMaterials.addAll(snapshot.teachingMaterials)
        branchEvents.clear()
        branchEvents.addAll(snapshot.branchEvents)
        approvalRequests.clear()
        approvalRequests.addAll(snapshot.approvalRequests)
    }

    fun clearLastScanLock(badgeToken: String) {
        lastScanMillisByToken.remove(badgeToken.trim().uppercase())
    }

    fun scanBadgeAtKiosk(
        badgeToken: String,
        kioskBranch: Branch,
        punchMode: KioskPunchMode,
        scope: CheckInScope,
        nowMillis: Long = System.currentTimeMillis(),
        selectedClassBatchId: String? = null
    ): KioskScanOutcome {
        val cleanToken = badgeToken.trim().uppercase()
        val nowTimeLabel = WitaClock.nowTimeLabelWita()

        if (cleanToken.isBlank() || !cleanToken.startsWith("MLB-")) {
            return KioskScanOutcome(
                confirmation = KioskScanConfirmation(
                    success = false,
                    title = "Not a MyLiberty Badge QR",
                    subtitle = "Please scan an official MyLiberty ID badge starting with MLB-.",
                    personName = "Invalid QR Code",
                    personInitials = "!",
                    roleOrDivision = "Non-Badge QR",
                    timestampLabel = nowTimeLabel
                )
            )
        }

        val user = demoUsers.firstOrNull { it.badgeToken.equals(cleanToken, ignoreCase = true) }
            ?: return KioskScanOutcome(
                confirmation = KioskScanConfirmation(
                    success = false,
                    title = "Badge Not Recognized",
                    subtitle = "No active MyLiberty profile matches '$cleanToken'.",
                    personName = "Unknown Badge",
                    personInitials = "?",
                    roleOrDivision = "Ask Front Office",
                    timestampLabel = nowTimeLabel
                )
            )

        if (!user.badgeActive) {
            return KioskScanOutcome(
                confirmation = KioskScanConfirmation(
                    success = false,
                    title = "Revoked Badge",
                    subtitle = "This badge was disabled. Please use the newly reissued badge.",
                    personName = user.displayName,
                    personInitials = user.initials,
                    roleOrDivision = "Badge Disabled",
                    timestampLabel = nowTimeLabel
                )
            )
        }

        if (!user.canViewAllBranches && kioskBranch !in user.allBranches) {
            return KioskScanOutcome(
                confirmation = KioskScanConfirmation(
                    success = false,
                    title = "Wrong Branch Badge",
                    subtitle = "Registered at ${user.primaryBranch.displayName}, not ${kioskBranch.displayName}.",
                    personName = user.displayName,
                    personInitials = user.initials,
                    roleOrDivision = user.rolesSummary,
                    timestampLabel = nowTimeLabel
                )
            )
        }

        // Parent-only badges verify identity at reception without logging Student Attendance
        if (!user.isEmployee && UserRole.STUDENT !in user.allRoles) {
            return KioskScanOutcome(
                confirmation = KioskScanConfirmation(
                    success = true,
                    title = "Parent / Guardian ID Verified",
                    subtitle = "${kioskBranch.displayName} Reception · Visitor verified (not logged as student attendance)",
                    personName = user.displayName,
                    personInitials = user.initials,
                    roleOrDivision = user.rolesSummary,
                    timestampLabel = nowTimeLabel,
                    isDuplicateIgnored = true
                )
            )
        }

        // 2-minute accidental double-scan protection
        val lastScan = lastScanMillisByToken[cleanToken]
        if (lastScan != null && (nowMillis - lastScan) < 120_000L) {
            return KioskScanOutcome(
                confirmation = KioskScanConfirmation(
                    success = true,
                    title = "Already Recorded",
                    subtitle = "Duplicate scan within 2 minutes was safely ignored.",
                    personName = user.displayName,
                    personInitials = user.initials,
                    roleOrDivision = user.assignments.first().role.displayName,
                    timestampLabel = nowTimeLabel,
                    isDuplicateIgnored = true
                )
            )
        }
        lastScanMillisByToken[cleanToken] = nowMillis

        val kioskDeviceId = "kiosk_${kioskBranch.id}_fo"

        if (user.isEmployee) {
            // Deterministic daily doc ID prevents duplicate open shifts for the same employee on the same day
            val dailyLogId = "${user.uid}_$today"
            val existingToday = staffTimeLogs.indexOfFirst { it.id == dailyLogId }
            val isUpdate: Boolean
            val savedLog: StaffTimeLog
            if (punchMode == KioskPunchMode.CLOCK_IN) {
                if (existingToday >= 0) {
                    val cur = staffTimeLogs[existingToday]
                    val resolvedClockIn = if (cur.clockInTime.equals("Missing", ignoreCase = true)) {
                        nowTimeLabel
                    } else {
                        cur.clockInTime
                    }
                    savedLog = cur.copy(clockInTime = resolvedClockIn, kioskDeviceId = kioskDeviceId)
                    staffTimeLogs[existingToday] = savedLog
                    isUpdate = true
                } else {
                    savedLog = StaffTimeLog(
                        id = dailyLogId,
                        staffUid = user.uid,
                        staffName = user.displayName,
                        roleLabel = user.assignments.joinToString(" · ") { it.role.displayName },
                        branch = kioskBranch,
                        date = today,
                        clockInTime = nowTimeLabel,
                        clockOutTime = null,
                        kioskDeviceId = kioskDeviceId
                    )
                    staffTimeLogs.add(0, savedLog)
                    isUpdate = false
                }
            } else {
                if (existingToday >= 0) {
                    val cur = staffTimeLogs[existingToday]
                    savedLog = cur.copy(clockOutTime = nowTimeLabel, kioskDeviceId = kioskDeviceId)
                    staffTimeLogs[existingToday] = savedLog
                    isUpdate = true
                } else {
                    savedLog = StaffTimeLog(
                        id = dailyLogId,
                        staffUid = user.uid,
                        staffName = user.displayName,
                        roleLabel = user.assignments.joinToString(" · ") { it.role.displayName },
                        branch = kioskBranch,
                        date = today,
                        clockInTime = "Missing",
                        clockOutTime = nowTimeLabel,
                        kioskDeviceId = kioskDeviceId,
                        note = "Clocked out without prior Clock-In"
                    )
                    staffTimeLogs.add(0, savedLog)
                    isUpdate = false
                }
            }

            return KioskScanOutcome(
                confirmation = KioskScanConfirmation(
                    success = true,
                    title = "Employee ${punchMode.label} Recorded",
                    subtitle = "${kioskBranch.displayName} Kiosk · Visual check for Front Office",
                    personName = user.displayName,
                    personInitials = user.initials,
                    roleOrDivision = user.assignments.joinToString(" · ") { it.role.displayName },
                    timestampLabel = nowTimeLabel
                ),
                scannedStaffTimeLog = savedLog,
                isStaffUpdate = isUpdate,
                staffPunchMode = punchMode
            )
        } else {
            val divisionLabel = buildString {
                append(user.studentDivision?.displayName ?: "Student")
                user.ageGroup?.let { append(" · ${it.displayName}") }
                user.academicLevel?.let { append(" · ${it.displayName}") }
            }

            if (scope == CheckInScope.CLASSROOM) {
                val selectedBatch = selectedClassBatchId?.let { id ->
                    timetableEntries.firstOrNull { it.id == id && it.branch == kioskBranch && it.status.isActiveBatch }
                }
                if (selectedBatch != null) {
                    if (!selectedBatch.includesStudent(user)) {
                        lastScanMillisByToken.remove(cleanToken)
                        return KioskScanOutcome(
                            confirmation = KioskScanConfirmation(
                                success = false,
                                title = "Not Enrolled in Selected Class",
                                subtitle = "${user.displayName} is not listed in ${selectedBatch.className}.",
                                personName = user.displayName,
                                personInitials = user.initials,
                                roleOrDivision = divisionLabel,
                                timestampLabel = nowTimeLabel
                            )
                        )
                    }
                    val clsDocId = "cls_${selectedBatch.id}_${user.uid}_$today"
                    val existingCls = studentAttendance.firstOrNull { it.id == clsDocId }
                    if (existingCls != null) {
                        return KioskScanOutcome(
                            confirmation = KioskScanConfirmation(
                                success = true,
                                title = "Already Marked in Class Today",
                                subtitle = "${selectedBatch.className} · Marked ${existingCls.status.label} at ${existingCls.timeLabel}",
                                personName = user.displayName,
                                personInitials = user.initials,
                                roleOrDivision = divisionLabel,
                                timestampLabel = nowTimeLabel,
                                isDuplicateIgnored = true
                            )
                        )
                    }
                    val savedRecord = StudentAttendanceRecord(
                        id = clsDocId,
                        studentUid = user.uid,
                        studentName = user.displayName,
                        branch = kioskBranch,
                        className = selectedBatch.className,
                        date = today,
                        timeLabel = nowTimeLabel,
                        status = AttendanceStatus.PRESENT,
                        scope = CheckInScope.CLASSROOM,
                        recordedBy = "${kioskBranch.displayName} Kiosk (${selectedBatch.className})",
                        kioskDeviceId = kioskDeviceId
                    )
                    studentAttendance.add(0, savedRecord)
                    return KioskScanOutcome(
                        confirmation = KioskScanConfirmation(
                            success = true,
                            title = "Classroom Check-In Recorded",
                            subtitle = "${selectedBatch.className} · Marked Present",
                            personName = user.displayName,
                            personInitials = user.initials,
                            roleOrDivision = divisionLabel,
                            timestampLabel = nowTimeLabel
                        ),
                        scannedStudentRecord = savedRecord
                    )
                }
            }

            // Deterministic daily Front Office Arrival ID prevents duplicate check-ins even after 2 min or app restart
            val arrivalDocId = "arr_${user.uid}_${kioskBranch.id}_$today"
            val existingArrival = studentAttendance.firstOrNull { it.id == arrivalDocId }
            if (existingArrival != null) {
                return KioskScanOutcome(
                    confirmation = KioskScanConfirmation(
                        success = true,
                        title = "Already Checked In Today",
                        subtitle = "Checked in at ${existingArrival.timeLabel} · Duplicate arrival prevented.",
                        personName = user.displayName,
                        personInitials = user.initials,
                        roleOrDivision = divisionLabel,
                        timestampLabel = nowTimeLabel,
                        isDuplicateIgnored = true
                    )
                )
            }

            val savedRecord = StudentAttendanceRecord(
                id = arrivalDocId,
                studentUid = user.uid,
                studentName = user.displayName,
                branch = kioskBranch,
                className = user.studentDivision?.displayName ?: "Scheduled Class",
                date = today,
                timeLabel = nowTimeLabel,
                status = AttendanceStatus.PRESENT,
                scope = scope,
                recordedBy = "${kioskBranch.displayName} Kiosk (${scope.label})",
                kioskDeviceId = kioskDeviceId
            )
            studentAttendance.add(0, savedRecord)
            return KioskScanOutcome(
                confirmation = KioskScanConfirmation(
                    success = true,
                    title = "Student ${scope.label}",
                    subtitle = "Marked Present · Visual check for Front Office",
                    personName = user.displayName,
                    personInitials = user.initials,
                    roleOrDivision = divisionLabel,
                    timestampLabel = nowTimeLabel
                ),
                scannedStudentRecord = savedRecord
            )
        }
    }

    /**
     * Checks whether [user] is allowed to manually edit [record]:
     * - Academic/Student-facing Operational & Executive staff (`canEditStudentAttendance`): allowed within branch scope.
     * - Operational Admin (HR) is strictly excluded from Student Attendance.
     * - Regular Instructors (`canTakeClassRollCall` only): allowed ONLY for students enrolled in an active class they teach or cover.
     */
    fun canUserEditStudentAttendance(user: PortalUser, record: StudentAttendanceRecord): Boolean {
        if (user.canEditStudentAttendance) {
            return user.canViewAllBranches || record.branch in user.allBranches
        }
        if (!user.canTakeClassRollCall) return false
        if (record.branch !in user.allBranches) return false
        val student = demoUsers.firstOrNull { it.matchesUid(record.studentUid) } ?: return false
        return timetableEntries.any { batch ->
            batch.status.isActiveBatch &&
                batch.branch == record.branch &&
                batch.isTaughtBy(user) &&
                batch.includesStudent(student)
        }
    }

    fun updateStudentStatus(recordId: String, newStatus: AttendanceStatus, actorName: String) {
        val idx = studentAttendance.indexOfFirst { it.id == recordId }
        if (idx >= 0) {
            val old = studentAttendance[idx]
            studentAttendance[idx] = old.copy(status = newStatus)
            appendAudit(
                actorName = actorName,
                action = "Attendance Status Updated",
                detail = "${old.studentName} (${old.className}): ${old.status.label} -> ${newStatus.label}",
                reason = "Manual roll call / review update"
            )
        }
    }

    /**
     * Maker-Checker rule: blocks self-approval so no employee can fix their own missing Clock-Out.
     * Normalizes custom HH:mm time to "HH:mm WITA" and records the admin's reason in both the timecard & Audit Log.
     */
    fun resolveMissingClockOut(
        logId: String,
        resolvedClockOutTime: String,
        actorUid: String,
        actorName: String,
        reason: String = "Independent Maker-Checker timecard correction"
    ): Boolean {
        val idx = staffTimeLogs.indexOfFirst { it.id == logId }
        if (idx < 0) return false
        val old = staffTimeLogs[idx]
        if (old.staffUid == actorUid) return false
        val normalizedTime = normalizeWitaTime(resolvedClockOutTime) ?: return false
        if (!old.clockInTime.equals("Missing", ignoreCase = true) &&
            PayrollSummaryCalculator.parseWorkedMinutes(old.clockInTime, normalizedTime) <= 0L
        ) {
            return false
        }
        val cleanReason = reason.trim().ifBlank { "Independent Maker-Checker timecard correction" }
        staffTimeLogs[idx] = old.copy(
            clockOutTime = normalizedTime,
            note = "Verified by $actorName: $cleanReason"
        )
        appendAudit(
            actorName = actorName,
            action = "Missing Clock-Out Resolved",
            detail = "${old.staffName} (${old.date}): set Clock-Out to $normalizedTime",
            reason = cleanReason
        )
        return true
    }

    private fun normalizeWitaTime(raw: String): String? {
        val match = Regex("""^\s*(\d{1,2}):(\d{2})(?:\s*WITA)?\s*$""", RegexOption.IGNORE_CASE)
            .matchEntire(raw) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return "%02d:%02d WITA".format(h, m)
    }

    fun reissueBadge(uid: String, actorName: String): String? {
        val idx = demoUsers.indexOfFirst { it.uid == uid }
        if (idx < 0) return null
        val old = demoUsers[idx]
        val randomCode = UUID.randomUUID().toString().replace("-", "").uppercase().take(8)
        val newToken = "MLB-${randomCode.substring(0, 4)}-${randomCode.substring(4, 8)}"
        demoUsers[idx] = old.copy(badgeToken = newToken, badgeActive = true)
        appendAudit(
            actorName = actorName,
            action = "Badge Revoked & Reissued",
            detail = "${old.displayName}: ${old.badgeToken} -> $newToken",
            reason = "Lost or replaced physical ID badge"
        )
        return newToken
    }

    fun addPerson(
        displayName: String,
        email: String,
        roles: List<com.myliberty.portal.model.UserRole>,
        branches: List<Branch>,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        actorName: String
    ): PortalUser {
        val cleanId = "usr_${UUID.randomUUID().toString().take(8)}"
        val randomCode = UUID.randomUUID().toString().replace("-", "").uppercase().take(8)
        val badgeToken = "MLB-${randomCode.substring(0, 4)}-${randomCode.substring(4, 8)}"
        val isStudent = com.myliberty.portal.model.UserRole.STUDENT in roles
        val targetBranches = branches.distinct().ifEmpty { listOf(Branch.KOTA_GORONTALO) }
        val assignments = targetBranches.flatMap { branch ->
            roles.map { role ->
                RoleAssignment(
                    role = role,
                    branch = branch,
                    division = if (isStudent) studentDivision else null
                )
            }
        }
        val newUser = PortalUser(
            uid = cleanId,
            displayName = displayName.trim(),
            email = email.trim().lowercase(),
            badgeToken = badgeToken,
            badgeActive = true,
            assignments = assignments,
            studentDivision = if (isStudent) studentDivision else null,
            ageGroup = if (isStudent) ageGroup else null,
            academicLevel = if (isStudent && studentDivision?.hasAcademicLevels == true) academicLevel else null
        )
        demoUsers.add(0, newUser)
        val branchSummary = if (targetBranches.size == Branch.entries.size) {
            "All 6 Gorontalo Branches"
        } else {
            targetBranches.joinToString(", ") { it.displayName }
        }
        appendAudit(
            actorName = actorName,
            action = "User Profile Created",
            detail = "${newUser.displayName} (${roles.joinToString(", ") { it.displayName }}) · $branchSummary · Badge $badgeToken",
            reason = "Added via In-App Admin Management"
        )
        return newUser
    }

    /**
     * Updates an existing person's name, email, roles, branch(es), and student info.
     * Enforces Strict Directory Authority:
     * - Owner: full access across all 6 branches and all 14 roles.
     * - Operational Admin (HR): non-executive employees ONLY (never executives, students, or parents).
     * - Front Office & Division Manager: Students & Parents ONLY (never employees or executives).
     * - Non-owners can never grant executive roles or modify their own roles/branches.
     */
    fun updatePerson(
        targetUid: String,
        displayName: String,
        email: String,
        roles: List<UserRole>,
        branches: List<Branch>,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        actorUid: String,
        actorIsOwner: Boolean,
        actorName: String,
        actorAllowedRoles: Set<UserRole>? = null
    ): PortalUser? {
        val idx = demoUsers.indexOfFirst { it.uid == targetUid }
        if (idx < 0) return null
        val old = demoUsers[idx]
        val executiveRoles = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR)
        val cleanRoles = roles.distinct().ifEmpty { old.allRoles }
        val targetBranches = branches.distinct().ifEmpty { old.allBranches }

        if (!actorIsOwner) {
            if (old.allRoles.any { it in executiveRoles }) return null
            if (cleanRoles.any { it in executiveRoles }) return null
            if (actorAllowedRoles != null) {
                if (old.allRoles.any { it !in actorAllowedRoles }) return null
                if (cleanRoles.any { it !in actorAllowedRoles }) return null
            }
            if (targetUid == actorUid && (cleanRoles.toSet() != old.allRoles.toSet() || targetBranches.toSet() != old.allBranches.toSet())) {
                return null
            }
        }

        val isStudent = UserRole.STUDENT in cleanRoles
        val assignments = cleanRoles.flatMap { role ->
            targetBranches.map { branch ->
                RoleAssignment(role = role, branch = branch, division = if (isStudent) studentDivision else null)
            }
        }
        val updated = old.copy(
            displayName = displayName.trim().ifBlank { old.displayName },
            email = email.trim().lowercase().ifBlank { old.email.lowercase() },
            assignments = assignments,
            studentDivision = if (isStudent) studentDivision else null,
            ageGroup = if (isStudent) ageGroup else null,
            academicLevel = if (isStudent && studentDivision?.hasAcademicLevels == true) academicLevel else null
        )
        demoUsers[idx] = updated
        val branchSummary = if (targetBranches.size == Branch.entries.size) {
            "All 6 Gorontalo Branches"
        } else {
            targetBranches.joinToString(", ") { it.displayName }
        }
        appendAudit(
            actorName = actorName,
            action = "User Profile Updated",
            detail = "${updated.displayName} (${cleanRoles.joinToString(", ") { it.displayName }}) · $branchSummary",
            reason = "Edited via In-App Admin Management"
        )
        return updated
    }

    /**
     * Soft-archives (deactivates) or reactivates a person by toggling `badgeActive`.
     * Preserves all historical attendance and timecards while immediately blocking Kiosk scans when inactive.
     * Blocks self-deactivation, blocks non-owners from deactivating Executives, and enforces HR vs. Student/Parent boundaries.
     */
    fun setPersonActiveStatus(
        targetUid: String,
        active: Boolean,
        actorUid: String,
        actorIsOwner: Boolean,
        actorName: String,
        actorAllowedRoles: Set<UserRole>? = null
    ): PortalUser? {
        if (!active && targetUid == actorUid) return null
        val idx = demoUsers.indexOfFirst { it.uid == targetUid }
        if (idx < 0) return null
        val old = demoUsers[idx]
        val executiveRoles = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR)
        if (!actorIsOwner && old.allRoles.any { it in executiveRoles }) return null
        if (!actorIsOwner && actorAllowedRoles != null && old.allRoles.any { it !in actorAllowedRoles }) return null
        val updated = old.copy(badgeActive = active)
        demoUsers[idx] = updated
        appendAudit(
            actorName = actorName,
            action = if (active) "User Profile Reactivated" else "User Profile Deactivated",
            detail = "${updated.displayName} (${updated.rolesSummary}) · Badge ${updated.badgeToken}",
            reason = if (active) "Reactivated via In-App Admin Management" else "Deactivated / archived via In-App Admin Management"
        )
        return updated
    }

    fun linkGuardianToStudent(
        parentUid: String,
        studentUid: String,
        actorName: String
    ): Pair<PortalUser, PortalUser>? {
        val parentIdx = demoUsers.indexOfFirst { it.uid == parentUid }
        val student = demoUsers.firstOrNull { it.uid == studentUid }
        if (parentIdx < 0 || student == null) return null
        val oldParent = demoUsers[parentIdx]
        val updatedLinks = (oldParent.linkedStudentIds + studentUid).distinct()
        val updatedParent = oldParent.copy(linkedStudentIds = updatedLinks)
        demoUsers[parentIdx] = updatedParent
        appendAudit(
            actorName = actorName,
            action = "Guardian Link Verified",
            detail = "Linked Parent ${updatedParent.displayName} -> Student ${student.displayName}",
            reason = "Verified by Owner / Front Office / Division Manager"
        )
        return updatedParent to student
    }

    fun unlinkGuardianFromStudent(
        parentUid: String,
        studentUid: String,
        actorName: String
    ): Pair<PortalUser, PortalUser>? {
        val parentIdx = demoUsers.indexOfFirst { it.uid == parentUid }
        val student = demoUsers.firstOrNull { it.uid == studentUid }
        if (parentIdx < 0 || student == null) return null
        val oldParent = demoUsers[parentIdx]
        if (studentUid !in oldParent.linkedStudentIds) return null
        val updatedParent = oldParent.copy(linkedStudentIds = oldParent.linkedStudentIds - studentUid)
        demoUsers[parentIdx] = updatedParent
        appendAudit(
            actorName = actorName,
            action = "Guardian Link Removed",
            detail = "Unlinked Parent ${updatedParent.displayName} -/- Student ${student.displayName}",
            reason = "Removed by Owner / Front Office / Division Manager"
        )
        return updatedParent to student
    }

    fun addTimetableEntry(
        branch: Branch,
        division: Division,
        className: String,
        room: String,
        instructorName: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        actorName: String,
        maxCapacity: Int = 15,
        minQuorum: Int = 4,
        status: ClassBatchStatus = ClassBatchStatus.OPEN
    ): TimetableEntry {
        val cleanInstructor = instructorName.trim()
        val matchedInstructorUid = demoUsers.firstOrNull {
            UserRole.INSTRUCTOR in it.allRoles && it.displayName.equals(cleanInstructor, ignoreCase = true)
        }?.uid
        val entry = TimetableEntry(
            id = "tt_${UUID.randomUUID().toString().take(8)}",
            branch = branch,
            division = division,
            className = className.trim(),
            room = room.trim(),
            instructorName = cleanInstructor,
            dayOfWeek = dayOfWeek,
            startTime = startTime.trim(),
            endTime = endTime.trim(),
            ageGroup = ageGroup,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null,
            enrolledStudentIds = emptyList(),
            maxCapacity = maxCapacity.coerceIn(1, 50),
            minQuorum = minQuorum.coerceIn(1, maxCapacity.coerceIn(1, 50)),
            status = status,
            instructorUid = matchedInstructorUid
        )
        timetableEntries.add(0, entry)
        appendAudit(
            actorName = actorName,
            action = "Class Batch Created",
            detail = "${entry.className} (${entry.dayOfWeek} ${entry.startTime}-${entry.endTime}, ${entry.room}, cap ${entry.maxCapacity}) · ${branch.displayName}",
            reason = "Scheduled via Class Management"
        )
        return entry
    }

    fun updateTimetableEntry(
        entryId: String,
        branch: Branch,
        division: Division,
        className: String,
        room: String,
        instructorName: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        actorName: String,
        maxCapacity: Int? = null,
        minQuorum: Int? = null,
        status: ClassBatchStatus? = null
    ): TimetableEntry? {
        val idx = timetableEntries.indexOfFirst { it.id == entryId }
        if (idx < 0) return null
        val old = timetableEntries[idx]
        val nextCap = (maxCapacity ?: old.maxCapacity).coerceIn(old.enrolledCount.coerceAtLeast(1), 50)
        val nextStatus = status ?: old.status
        val nextInstructorName = instructorName.trim().ifBlank { old.instructorName }
        val nextInstructorUid = demoUsers.firstOrNull {
            UserRole.INSTRUCTOR in it.allRoles && it.displayName.equals(nextInstructorName, ignoreCase = true)
        }?.uid ?: if (nextInstructorName.equals(old.instructorName, ignoreCase = true)) old.instructorUid else null
        val updated = old.copy(
            branch = branch,
            division = division,
            className = className.trim().ifBlank { old.className },
            room = room.trim().ifBlank { old.room },
            instructorName = nextInstructorName,
            dayOfWeek = dayOfWeek,
            startTime = startTime.trim().ifBlank { old.startTime },
            endTime = endTime.trim().ifBlank { old.endTime },
            ageGroup = ageGroup,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null,
            maxCapacity = nextCap,
            minQuorum = (minQuorum ?: old.minQuorum).coerceIn(1, nextCap),
            status = nextStatus,
            instructorUid = nextInstructorUid
        )
        timetableEntries[idx] = updated
        appendAudit(
            actorName = actorName,
            action = "Class Batch Updated",
            detail = "${updated.className} (${updated.dayOfWeek} ${updated.startTime}-${updated.endTime}, ${updated.room}, ${updated.status.label}) · ${branch.displayName}",
            reason = "Edited via Class Management"
        )
        return updated
    }

    fun deleteTimetableEntry(entryId: String, actorName: String): TimetableEntry? {
        val idx = timetableEntries.indexOfFirst { it.id == entryId }
        if (idx < 0) return null
        val existing = timetableEntries[idx]
        // SPA Safety Guard: never delete a class batch that still has active enrolled students
        if (existing.enrolledStudentIds.isNotEmpty()) return null
        val removed = timetableEntries.removeAt(idx)
        appendAudit(
            actorName = actorName,
            action = "Class Batch Removed",
            detail = "${removed.className} (${removed.dayOfWeek} ${removed.startTime}-${removed.endTime}) · ${removed.branch.displayName}",
            reason = "Removed via Class Management"
        )
        return removed
    }

    /**
     * Enrolls an active student into a class batch.
     * STRICTLY limited to Owner (all 6 branches), branch-scoped Front Office, and branch-scoped Operational Leader.
     * Never overwrites the student's official Warrior -> Epic academic level.
     */
    fun enrollStudentInClass(
        classId: String,
        studentUid: String,
        actor: PortalUser
    ): TimetableEntry? {
        if (!actor.canManageClasses) return null
        val idx = timetableEntries.indexOfFirst { it.id == classId }
        if (idx < 0) return null
        val batch = timetableEntries[idx]
        if (!actor.isOwner && batch.branch !in actor.allBranches) return null
        if (!batch.canEnrollMoreActive(demoUsers)) return null
        val student = demoUsers.firstOrNull { it.matchesUid(studentUid) } ?: return null
        if (!student.badgeActive || UserRole.STUDENT !in student.allRoles) return null
        if (batch.branch !in student.allBranches) return null
        if (student.studentDivision != null && student.studentDivision != batch.division) return null
        if (batch.ageGroup != null && student.ageGroup != null && batch.ageGroup != student.ageGroup) return null
        if (batch.academicLevel != null && student.academicLevel != null && batch.academicLevel != student.academicLevel) return null
        if (batch.enrolledStudentIds.any { student.matchesUid(it) }) return batch

        // Prune deactivated student IDs only if needed to stay within Firestore's maxCapacity list bound.
        val baseIds = if (batch.enrolledStudentIds.distinct().size >= batch.maxCapacity) {
            batch.enrolledStudentIds.distinct().filter { enrolledId ->
                val matched = demoUsers.firstOrNull { it.matchesUid(enrolledId) }
                matched == null || (matched.badgeActive && UserRole.STUDENT in matched.allRoles)
            }
        } else {
            batch.enrolledStudentIds.distinct()
        }
        val updatedIds = baseIds + student.uid
        val updatedActiveCount = batch.copy(enrolledStudentIds = updatedIds).activeEnrolledCount(demoUsers)
        val updatedStatus = if (updatedActiveCount >= batch.maxCapacity) ClassBatchStatus.FULL else batch.status
        val updated = batch.copy(enrolledStudentIds = updatedIds, status = updatedStatus)
        timetableEntries[idx] = updated
        appendAudit(
            actorName = "${actor.displayName} (${actor.rolesSummary})",
            action = "Student Enrolled in Class",
            detail = "${student.displayName} -> ${batch.className} ($updatedActiveCount/${updated.maxCapacity})",
            reason = "Class roster placement"
        )
        return updated
    }

    fun removeStudentFromClass(
        classId: String,
        studentUid: String,
        actor: PortalUser
    ): TimetableEntry? {
        if (!actor.canManageClasses) return null
        val idx = timetableEntries.indexOfFirst { it.id == classId }
        if (idx < 0) return null
        val batch = timetableEntries[idx]
        if (!actor.isOwner && batch.branch !in actor.allBranches) return null
        val student = demoUsers.firstOrNull { it.matchesUid(studentUid) }
        val updatedIds = batch.enrolledStudentIds.filterNot { id ->
            id == studentUid || (student != null && student.matchesUid(id))
        }
        if (updatedIds.size == batch.enrolledStudentIds.size) return null
        val updatedStatus = if (batch.status == ClassBatchStatus.FULL && updatedIds.size < batch.maxCapacity) {
            ClassBatchStatus.OPEN
        } else {
            batch.status
        }
        val updated = batch.copy(enrolledStudentIds = updatedIds, status = updatedStatus)
        timetableEntries[idx] = updated
        appendAudit(
            actorName = "${actor.displayName} (${actor.rolesSummary})",
            action = "Student Removed from Class",
            detail = "${student?.displayName ?: studentUid} removed from ${batch.className}",
            reason = "Class roster adjustment"
        )
        return updated
    }

    fun transferStudentBetweenClasses(
        fromClassId: String,
        toClassId: String,
        studentUid: String,
        actor: PortalUser
    ): Pair<TimetableEntry, TimetableEntry>? {
        if (fromClassId == toClassId || !actor.canManageClasses) return null
        val fromIdx = timetableEntries.indexOfFirst { it.id == fromClassId }
        val toIdx = timetableEntries.indexOfFirst { it.id == toClassId }
        if (fromIdx < 0 || toIdx < 0) return null
        val fromBatch = timetableEntries[fromIdx]
        val toBatch = timetableEntries[toIdx]
        if (!actor.isOwner && (fromBatch.branch !in actor.allBranches || toBatch.branch !in actor.allBranches)) {
            return null
        }
        if (!toBatch.canEnrollMoreActive(demoUsers)) return null
        val student = demoUsers.firstOrNull { it.matchesUid(studentUid) } ?: return null
        if (!student.badgeActive || UserRole.STUDENT !in student.allRoles) return null
        if (fromBatch.enrolledStudentIds.none { student.matchesUid(it) }) return null
        if (toBatch.enrolledStudentIds.any { student.matchesUid(it) }) return null
        if (toBatch.branch !in student.allBranches) return null
        if (student.studentDivision != null && student.studentDivision != toBatch.division) return null

        val nextFromIds = fromBatch.enrolledStudentIds.filterNot { student.matchesUid(it) }
        val nextFromActiveCount = fromBatch.copy(enrolledStudentIds = nextFromIds).activeEnrolledCount(demoUsers)
        val nextFromStatus = if (fromBatch.status == ClassBatchStatus.FULL && nextFromActiveCount < fromBatch.maxCapacity) {
            ClassBatchStatus.OPEN
        } else {
            fromBatch.status
        }
        val updatedFrom = fromBatch.copy(enrolledStudentIds = nextFromIds, status = nextFromStatus)

        val baseToIds = if (toBatch.enrolledStudentIds.distinct().size >= toBatch.maxCapacity) {
            toBatch.enrolledStudentIds.distinct().filter { enrolledId ->
                val matched = demoUsers.firstOrNull { it.matchesUid(enrolledId) }
                matched == null || (matched.badgeActive && UserRole.STUDENT in matched.allRoles)
            }
        } else {
            toBatch.enrolledStudentIds.distinct()
        }
        val nextToIds = if (baseToIds.any { student.matchesUid(it) }) {
            baseToIds
        } else {
            baseToIds + student.uid
        }
        val nextToActiveCount = toBatch.copy(enrolledStudentIds = nextToIds).activeEnrolledCount(demoUsers)
        val nextToStatus = if (nextToActiveCount >= toBatch.maxCapacity) ClassBatchStatus.FULL else toBatch.status
        val updatedTo = toBatch.copy(enrolledStudentIds = nextToIds, status = nextToStatus)

        timetableEntries[fromIdx] = updatedFrom
        timetableEntries[toIdx] = updatedTo
        appendAudit(
            actorName = "${actor.displayName} (${actor.rolesSummary})",
            action = "Student Transferred Class",
            detail = "${student.displayName}: ${fromBatch.className} -> ${toBatch.className}",
            reason = "Class batch transfer"
        )
        return updatedFrom to updatedTo
    }

    /**
     * Posts a Branch Announcement to the Home Notice Board.
     * Strictly limited to Owner (any branch or "all") and Front Office (their assigned branch only).
     */
    fun postAnnouncement(
        title: String,
        body: String,
        branchId: String,
        pinned: Boolean,
        author: PortalUser
    ): BranchAnnouncement? {
        if (!author.canPostAnnouncements) return null
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) return null
        val authorBranchIds = author.allBranches.map { it.id }
        if (!author.isOwner) {
            if (branchId == "all" || branchId !in authorBranchIds) return null
        }
        val created = BranchAnnouncement(
            id = "ann_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            body = cleanBody,
            branchId = branchId,
            pinned = pinned,
            authorUid = author.uid,
            authorName = "${author.displayName} (${author.rolesSummary})",
            createdAtLabel = WitaClock.nowDateTimeLabelWita()
        )
        announcements.add(0, created)
        appendAudit(
            actorName = created.authorName,
            action = "Announcement Posted",
            detail = "${created.title} · ${created.branchLabel}",
            reason = "Notice board update"
        )
        return created
    }

    /**
     * Removes a Branch Announcement from the Home Notice Board.
     * Strictly limited to Owner (any notice) and Front Office (their assigned branch only).
     */
    fun deleteAnnouncement(announcementId: String, actor: PortalUser): BranchAnnouncement? {
        if (!actor.canPostAnnouncements) return null
        val idx = announcements.indexOfFirst { it.id == announcementId }
        if (idx < 0) return null
        val target = announcements[idx]
        val actorBranchIds = actor.allBranches.map { it.id }
        if (!actor.isOwner) {
            if (target.branchId == "all" || target.branchId !in actorBranchIds) return null
        }
        announcements.removeAt(idx)
        appendAudit(
            actorName = "${actor.displayName} (${actor.rolesSummary})",
            action = "Announcement Removed",
            detail = "${target.title} · ${target.branchLabel}",
            reason = "Notice board cleanup"
        )
        return target
    }

    // --- Student Intake / Admissions Cockpit ---

    data class ApprovedApplicationOutcome(
        val application: StudentApplication,
        val enrolledStudent: PortalUser,
        val createdParent: PortalUser?
    )

    fun findApplicationDuplicates(app: StudentApplication): List<String> {
        val warnings = mutableListOf<String>()
        val normEmail = app.studentEmail.trim().lowercase()
        val normName = app.studentName.trim().lowercase()

        demoUsers.forEach { u ->
            if (u.email.trim().lowercase() == normEmail) {
                warnings.add("Strong match: Existing user '${u.displayName}' already uses email ${u.email}.")
            } else if (u.displayName.trim().lowercase() == normName) {
                warnings.add("Possible match: Existing user '${u.displayName}' has the same full name.")
            }
        }
        studentApplications.forEach { other ->
            if (other.id != app.id && other.status == ApplicationStatus.PENDING) {
                if (other.studentEmail.trim().lowercase() == normEmail) {
                    warnings.add("Duplicate pending application for email ${other.studentEmail}.")
                } else if (other.studentName.trim().lowercase() == normName) {
                    warnings.add("Another pending application exists with name '${other.studentName}'.")
                }
            }
        }
        return warnings
    }

    fun submitStudentApplication(
        studentName: String,
        studentEmail: String,
        parentName: String,
        parentPhone: String,
        branch: Branch,
        division: Division,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        notes: String,
        author: PortalUser
    ): StudentApplication? {
        if (!author.canSubmitStudentIntake) return null
        if (!author.isOwner && branch !in author.allBranches) return null
        val cleanName = studentName.trim()
        val cleanEmail = studentEmail.trim().lowercase()
        val cleanParentName = parentName.trim()
        val cleanParentPhone = parentPhone.trim()
        val cleanNotes = notes.trim()
        if (cleanName.isEmpty() || cleanName.length > StudentApplication.MAX_NAME_LENGTH) return null
        if (!StudentApplication.isValidEmail(cleanEmail)) return null
        if (cleanParentName.length > StudentApplication.MAX_NAME_LENGTH) return null
        if (cleanParentPhone.length > StudentApplication.MAX_PHONE_LENGTH) return null
        if (cleanNotes.length > StudentApplication.MAX_NOTES_LENGTH) return null
        val normalizedAgeGroup = if (division.hasAgeGroups) {
            ageGroup?.takeIf { it.isKidsDivision == (division == Division.KIDS_DIVISION) }
        } else {
            null
        }
        val normalizedLevel = if (division.hasAcademicLevels) academicLevel else null
        val actorLabel = "${author.displayName} (${author.rolesSummary})".take(StudentApplication.MAX_NAME_LENGTH)
        val created = StudentApplication(
            id = "app_${UUID.randomUUID().toString().take(8)}",
            studentName = cleanName,
            studentEmail = cleanEmail,
            parentName = cleanParentName,
            parentPhone = cleanParentPhone,
            branch = branch,
            division = division,
            ageGroup = normalizedAgeGroup,
            academicLevel = normalizedLevel,
            paymentPlan = PaymentPlan.MONTHLY,
            notes = cleanNotes,
            status = ApplicationStatus.PENDING,
            submittedByUid = author.uid,
            submittedByName = actorLabel,
            createdAtLabel = WitaClock.nowDateTimeLabelWita()
        )
        studentApplications.add(0, created)
        appendAudit(
            actorName = created.submittedByName,
            action = "Student Application Submitted",
            detail = "${created.studentName} (${created.division.displayName}) · ${created.branch.displayName}",
            reason = "Student Intake walk-in / inquiry"
        )
        return created
    }

    /**
     * Strict Maker-Checker Admissions Authority: ONLY Owner, branch-scoped Division Manager,
     * and branch-scoped Operational Leader can approve a PENDING application into an active
     * `/users` Student profile + QR Badge (Operational Admin is strictly HR and excluded).
     */
    fun approveStudentApplication(
        applicationId: String,
        division: Division,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        paymentPlan: PaymentPlan,
        createParentProfile: Boolean,
        actor: PortalUser
    ): ApprovedApplicationOutcome? {
        if (!actor.canApproveStudentIntake) return null
        val idx = studentApplications.indexOfFirst { it.id == applicationId }
        if (idx < 0) return null
        val old = studentApplications[idx]
        if (old.status != ApplicationStatus.PENDING) return null
        if (!actor.isOwner && old.branch !in actor.allBranches) return null

        val normalizedAgeGroup = if (division.hasAgeGroups) {
            ageGroup?.takeIf { it.isKidsDivision == (division == Division.KIDS_DIVISION) }
        } else {
            null
        }
        val normalizedLevel = if (division.hasAcademicLevels) academicLevel else null
        val actorLabel = "${actor.displayName} (${actor.rolesSummary})".take(StudentApplication.MAX_NAME_LENGTH)
        val enrolledStudent = addPerson(
            displayName = old.studentName,
            email = old.studentEmail.trim().lowercase(),
            roles = listOf(UserRole.STUDENT),
            branches = listOf(old.branch),
            studentDivision = division,
            ageGroup = normalizedAgeGroup,
            academicLevel = normalizedLevel,
            actorName = actorLabel
        )

        var createdParent: PortalUser? = null
        if (createParentProfile && old.parentName.isNotBlank()) {
            val safeParentSlug = old.parentName.lowercase().replace(Regex("[^a-z0-9]+"), ".").trim('.').ifBlank { "parent" }
            val parentEmail = "${safeParentSlug}.${enrolledStudent.uid.takeLast(4)}@parent.myliberty.sch.id"
            val parentUser = addPerson(
                displayName = old.parentName,
                email = parentEmail,
                roles = listOf(UserRole.PARENT),
                branches = listOf(old.branch),
                studentDivision = null,
                ageGroup = null,
                academicLevel = null,
                actorName = actorLabel
            )
            val linked = linkGuardianToStudent(parentUser.uid, enrolledStudent.uid, actorLabel)
            createdParent = linked?.first ?: parentUser
        }

        val updatedApp = old.copy(
            division = division,
            ageGroup = normalizedAgeGroup,
            academicLevel = normalizedLevel,
            paymentPlan = paymentPlan,
            status = ApplicationStatus.APPROVED,
            archiveReason = null,
            enrolledStudentUid = enrolledStudent.uid,
            reviewedByName = actorLabel
        )
        studentApplications[idx] = updatedApp
        appendAudit(
            actorName = actorLabel,
            action = "Student Application Approved",
            detail = "Enrolled ${enrolledStudent.displayName} (${enrolledStudent.badgeToken}) · ${paymentPlan.label}",
            reason = "Admissions placement & enrollment"
        )
        return ApprovedApplicationOutcome(updatedApp, enrolledStudent, createdParent)
    }

    fun archiveStudentApplication(
        applicationId: String,
        reason: String,
        actor: PortalUser
    ): StudentApplication? {
        if (!actor.canArchiveStudentIntake) return null
        val idx = studentApplications.indexOfFirst { it.id == applicationId }
        if (idx < 0) return null
        val old = studentApplications[idx]
        if (old.status != ApplicationStatus.PENDING) return null
        if (!actor.isOwner && old.branch !in actor.allBranches) return null
        val cleanReason = reason.trim().ifBlank { "Archived by staff" }.take(StudentApplication.MAX_ARCHIVE_REASON_LENGTH)
        val actorLabel = "${actor.displayName} (${actor.rolesSummary})".take(StudentApplication.MAX_NAME_LENGTH)
        val updated = old.copy(
            status = ApplicationStatus.ARCHIVED,
            archiveReason = cleanReason,
            reviewedByName = actorLabel
        )
        studentApplications[idx] = updated
        appendAudit(
            actorName = actorLabel,
            action = "Student Application Archived",
            detail = "${old.studentName} (${old.branch.displayName})",
            reason = cleanReason
        )
        return updated
    }

    fun restoreStudentApplication(
        applicationId: String,
        actor: PortalUser
    ): StudentApplication? {
        if (!actor.canArchiveStudentIntake) return null
        val idx = studentApplications.indexOfFirst { it.id == applicationId }
        if (idx < 0) return null
        val old = studentApplications[idx]
        if (old.status != ApplicationStatus.ARCHIVED) return null
        if (!actor.isOwner && old.branch !in actor.allBranches) return null
        val actorLabel = "${actor.displayName} (${actor.rolesSummary})".take(StudentApplication.MAX_NAME_LENGTH)
        val updated = old.copy(
            status = ApplicationStatus.PENDING,
            archiveReason = null,
            reviewedByName = actorLabel
        )
        studentApplications[idx] = updated
        appendAudit(
            actorName = actorLabel,
            action = "Student Application Restored",
            detail = "${old.studentName} restored to Pending review",
            reason = "Reopened for admissions review"
        )
        return updated
    }

    fun rollbackCreatedStudentApplication(applicationId: String, auditId: String?) {
        studentApplications.removeAll { it.id == applicationId }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackStudentApplicationUpdate(previous: StudentApplication, auditId: String?) {
        val idx = studentApplications.indexOfFirst { it.id == previous.id }
        if (idx >= 0) {
            studentApplications[idx] = previous
        }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackApprovedStudentApplication(
        previousApp: StudentApplication,
        createdStudentUid: String,
        createdParentUid: String?,
        previousBatch: TimetableEntry?,
        auditIds: List<String>
    ) {
        val appIdx = studentApplications.indexOfFirst { it.id == previousApp.id }
        if (appIdx >= 0) {
            studentApplications[appIdx] = previousApp
        }
        demoUsers.removeAll { it.uid == createdStudentUid || (createdParentUid != null && it.uid == createdParentUid) }
        if (previousBatch != null) {
            val batchIdx = timetableEntries.indexOfFirst { it.id == previousBatch.id }
            if (batchIdx >= 0) {
                timetableEntries[batchIdx] = previousBatch
            }
        }
        if (auditIds.isNotEmpty()) {
            val ids = auditIds.toSet()
            auditLogs.removeAll { it.id in ids }
        }
    }

    /**
     * Records a student tuition payment and generates an official electronic receipt number.
     * STRICTLY limited to Owner (any branch) and Front Office (assigned branch only).
     * Operational Admin is explicitly excluded per MyLiberty policy.
     */
    fun recordTuitionPayment(
        studentUid: String,
        periodLabel: String,
        paymentPlan: PaymentPlan,
        method: PaymentMethod,
        amountDueIdr: Long,
        amountPaidIdr: Long,
        parentPhone: String,
        note: String,
        actor: PortalUser
    ): TuitionPayment? {
        if (!actor.canManageTuition) return null
        val student = demoUsers.firstOrNull { it.matchesUid(studentUid) } ?: return null
        if (!student.badgeActive || UserRole.STUDENT !in student.allRoles) return null
        val billingBranch = if (actor.isOwner) {
            student.primaryBranch
        } else {
            student.allBranches.firstOrNull { it in actor.allBranches } ?: return null
        }
        if (amountDueIdr !in 1L..100_000_000L || amountPaidIdr !in 0L..100_000_000L) return null
        val cleanPeriod = periodLabel.trim().ifBlank { today.take(7) }.take(40)
        val status = when {
            amountPaidIdr >= amountDueIdr -> TuitionStatus.PAID
            amountPaidIdr > 0L -> TuitionStatus.PARTIAL
            else -> TuitionStatus.DUE
        }
        val ymTag = today.take(7).replace("-", "")
        val suffix = UUID.randomUUID().toString().replace("-", "").uppercase().take(4)
        val receiptNo = "MLB-RCP-$ymTag-$suffix"
        val actorLabel = "${actor.displayName} (${actor.rolesSummary})".take(100)
        val created = TuitionPayment(
            id = "pay_${UUID.randomUUID().toString().take(8)}",
            receiptNumber = receiptNo,
            studentUid = student.uid,
            studentName = student.displayName.take(100),
            branch = billingBranch,
            division = student.studentDivision ?: Division.ENGLISH_COURSE,
            periodLabel = cleanPeriod,
            paymentPlan = paymentPlan,
            method = method,
            amountDueIdr = amountDueIdr,
            amountPaidIdr = amountPaidIdr,
            status = status,
            parentPhone = parentPhone.trim().take(32),
            note = note.trim().take(300),
            recordedByUid = actor.uid,
            recordedByName = actorLabel,
            createdAtLabel = WitaClock.nowDateTimeLabelWita()
        )
        tuitionPayments.add(0, created)
        appendAudit(
            actorName = actorLabel,
            action = "Tuition Payment Recorded",
            detail = "${created.studentName} ($receiptNo · ${created.method.label} · ${created.status.label})",
            reason = "Tuition billing $cleanPeriod"
        )
        return created
    }

    fun rollbackCreatedTuitionPayment(paymentId: String, auditId: String?) {
        tuitionPayments.removeAll { it.id == paymentId }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    /**
     * Records a student's 4-skill English progress report (Speaking, Listening, Reading, Writing).
     * Strictly limited to Owner, Instructor Leader (all 6 branches), or branch-scoped Instructor.
     */
    fun recordProgressReport(
        studentUid: String,
        termLabel: String,
        speakingScore: Int,
        listeningScore: Int,
        readingScore: Int,
        writingScore: Int,
        teacherNote: String,
        actor: PortalUser
    ): StudentProgressReport? {
        if (!actor.canRecordProgressReport) return null
        val student = demoUsers.firstOrNull { it.matchesUid(studentUid) } ?: return null
        if (!student.badgeActive || UserRole.STUDENT !in student.allRoles) return null
        val hasProvinceAcademicWrite = actor.isOwner || UserRole.INSTRUCTOR_LEADER in actor.allRoles
        if (!hasProvinceAcademicWrite && student.allBranches.none { it in actor.allBranches }) return null
        if (listOf(speakingScore, listeningScore, readingScore, writingScore).any { it !in 0..100 }) {
            return null
        }
        val cleanTerm = termLabel.trim().ifBlank { "Term · ${today.take(7)}" }.take(80)
        val overall = StudentProgressAnalyzer.calculateOverallScore(
            speakingScore, listeningScore, readingScore, writingScore
        )
        val division = student.studentDivision ?: Division.ENGLISH_COURSE
        val promotionReady = division.hasAcademicLevels &&
            overall >= StudentProgressAnalyzer.PROMOTION_SCORE_THRESHOLD
        val actorLabel = "${actor.displayName} (${actor.rolesSummary})"
        val created = StudentProgressReport(
            id = "prg_${UUID.randomUUID().toString().take(8)}",
            studentUid = student.uid,
            studentName = student.displayName,
            branch = student.primaryBranch,
            division = division,
            academicLevel = student.academicLevel,
            termLabel = cleanTerm,
            speakingScore = speakingScore,
            listeningScore = listeningScore,
            readingScore = readingScore,
            writingScore = writingScore,
            overallScore = overall,
            promotionReady = promotionReady,
            teacherNote = teacherNote.trim().take(500),
            instructorUid = actor.uid,
            instructorName = actorLabel,
            createdAtLabel = WitaClock.nowDateTimeLabelWita(),
            createdAtMillis = System.currentTimeMillis()
        )
        progressReports.add(0, created)
        appendAudit(
            actorName = actorLabel,
            action = "Progress Report Recorded",
            detail = "${student.displayName} ($cleanTerm · Overall $overall%)",
            reason = "Student academic evaluation"
        )
        return created
    }

    /** Strictly Owner-only removal of a progress report entered in error (matches firestore.rules). */
    fun deleteProgressReport(reportId: String, actor: PortalUser): StudentProgressReport? {
        if (!actor.isOwner) return null
        val idx = progressReports.indexOfFirst { it.id == reportId }
        if (idx < 0) return null
        val removed = progressReports.removeAt(idx)
        appendAudit(
            actorName = "${actor.displayName} (${actor.rolesSummary})",
            action = "Progress Report Deleted",
            detail = "${removed.studentName} (${removed.termLabel}, ${removed.overallScore}%)",
            reason = "Owner removed report entered in error"
        )
        return removed
    }

    /**
     * Child safety rule: only a verified linked parent can submit an excuse note for a child.
     * Supports children both before and after they claim a pre-created usr_* profile via Google Sign-In.
     */
    fun submitExcuseRequest(
        parent: PortalUser,
        studentUid: String,
        date: String,
        reason: String
    ): ExcuseRequest? {
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) return null
        val cleanDate = date.trim().ifBlank { today }
        if (!WitaClock.isValidYmd(cleanDate)) return null
        val student = demoUsers.firstOrNull { it.matchesUid(studentUid) } ?: return null
        if (!parent.isLinkedToStudent(student)) return null
        val req = ExcuseRequest(
            id = "exc_${UUID.randomUUID().toString().take(8)}",
            studentUid = student.uid,
            studentName = student.displayName,
            parentUid = parent.uid,
            parentName = parent.displayName,
            branch = student.primaryBranch,
            date = cleanDate,
            reason = cleanReason,
            status = ExcuseStatus.PENDING,
            createdAtLabel = WitaClock.nowDateTimeLabelWita()
        )
        excuseRequests.add(0, req)
        return req
    }

    /**
     * Maker-Checker rule: blocks a parent from approving/rejecting their own child's excuse request,
     * and when [actor] is supplied verifies `canReviewParentExcuses` & branch scope (excluding HR Operational Admin).
     */
    fun reviewExcuseRequest(
        requestId: String,
        approve: Boolean,
        actorUid: String,
        actorName: String,
        actor: PortalUser? = null
    ): Boolean {
        val idx = excuseRequests.indexOfFirst { it.id == requestId }
        if (idx < 0) return false
        val old = excuseRequests[idx]
        if (old.parentUid == actorUid) return false
        if (actor != null) {
            if (actor.matchesUid(old.parentUid)) return false
            if (!actor.canReviewParentExcuses) return false
            if (!actor.isOwner && old.branch !in actor.allBranches) return false
        }
        val newStatus = if (approve) ExcuseStatus.APPROVED else ExcuseStatus.REJECTED
        excuseRequests[idx] = old.copy(status = newStatus, reviewedByName = actorName)
        appendAudit(
            actorName = actorName,
            action = "Excuse Note ${newStatus.label}",
            detail = "${old.studentName} (${old.date}): ${old.reason}",
            reason = "Maker-Checker parent excuse review"
        )
        return true
    }

    /**
     * Promotes a Course student one academic rank up (Warrior -> Elite -> Master -> Grand Master -> Epic).
     * Returns the updated user, or null if not a Course student or already at Epic.
     */
    fun promoteStudentLevel(studentUid: String, actorName: String): PortalUser? {
        val idx = demoUsers.indexOfFirst { it.uid == studentUid }
        if (idx < 0) return null
        val old = demoUsers[idx]
        if (old.studentDivision?.hasAcademicLevels != true) return null
        val currentLevel = old.academicLevel ?: return null
        val levels = AcademicLevel.entries.sortedBy { it.rank }
        val nextLevel = levels.firstOrNull { it.rank > currentLevel.rank } ?: return null
        val updated = old.copy(academicLevel = nextLevel)
        demoUsers[idx] = updated
        appendAudit(
            actorName = actorName,
            action = "Student Level Promoted",
            detail = "${old.displayName}: ${currentLevel.displayName} -> ${nextLevel.displayName}",
            reason = "Course academic level progression"
        )
        return updated
    }

    /**
     * Returns enrolled students for a class batch: uses explicit `enrolledStudentIds`
     * when populated (supporting claimed UIDs), or falls back to matching branch + division + ageGroup + level.
     */
    fun getStudentsForClass(entry: TimetableEntry): List<PortalUser> {
        return demoUsers.filter { entry.includesStudent(it) }
    }

    /**
     * Records or updates a single student's CLASSROOM attendance for a specific timetable entry today (WITA).
     * Guards:
     * - Class batch must be active (not Completed or Cancelled).
     * - Today must not have a `classesSuspended` holiday/event for this branch.
     * - Student must belong to this batch (`entry.includesStudent(student)`).
     * Uses a deterministic daily ID (`cls_{timetableId}_{studentUid}_{YYYY-MM-DD}`) to prevent duplicates.
     * Returns Pair(record, isUpdate).
     */
    fun markClassRollCall(
        entry: TimetableEntry,
        studentUid: String,
        status: AttendanceStatus,
        actorName: String
    ): Pair<StudentAttendanceRecord, Boolean>? {
        if (!entry.status.isActiveBatch) return null
        if (branchEvents.any { it.suspendsClassesOn(today, entry.branch) }) return null
        val student = demoUsers.firstOrNull { it.matchesUid(studentUid) } ?: return null
        if (!entry.includesStudent(student)) return null
        val docId = "cls_${entry.id}_${student.uid}_$today"
        val existingIdx = studentAttendance.indexOfFirst { it.id == docId }
        val nowTime = WitaClock.nowTimeLabelWita()
        return if (existingIdx >= 0) {
            val old = studentAttendance[existingIdx]
            val updated = old.copy(status = status, recordedBy = actorName)
            studentAttendance[existingIdx] = updated
            appendAudit(
                actorName = actorName,
                action = "Classroom Roll Call Updated",
                detail = "${student.displayName} (${entry.className}): ${old.status.label} -> ${status.label}",
                reason = "Instructor class roll call update"
            )
            updated to true
        } else {
            val created = StudentAttendanceRecord(
                id = docId,
                studentUid = student.uid,
                studentName = student.displayName,
                branch = entry.branch,
                className = entry.className,
                date = today,
                timeLabel = nowTime,
                status = status,
                scope = CheckInScope.CLASSROOM,
                recordedBy = actorName,
                kioskDeviceId = null
            )
            studentAttendance.add(0, created)
            created to false
        }
    }

    /**
     * Staff Tasks & Leader Directives:
     * - Executives (Owner, Director, Vice Director) can create tasks for any branch or ALL 6 branches.
     * - Branch Leaders (Division Manager, Operational Leader, Operational Admin, Instructor Leader) can create tasks for their assigned branch(es).
     */
    fun createStaffTask(
        actor: PortalUser,
        branch: Branch?,
        title: String,
        details: String,
        taskType: StaffTaskType,
        priority: StaffTaskPriority,
        isPinned: Boolean,
        assigneeType: StaffTaskAssigneeType,
        assigneeValue: String,
        assigneeName: String,
        dueDateWita: String?
    ): StaffTask? {
        if (!actor.canCreateStaffTasks) return null
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null
        if (branch == null && !actor.canViewAllBranches) return null
        if (branch != null && !actor.canViewAllBranches && branch !in actor.allBranches) return null

        val rawDue = dueDateWita?.trim().orEmpty()
        if (rawDue.isNotEmpty() && !WitaClock.isValidYmd(rawDue)) return null
        val cleanDue = rawDue.takeIf { it.isNotEmpty() }

        val cleanAssigneeValue = assigneeValue.trim().ifBlank { "all" }
        var resolvedAssigneeName = assigneeName.trim().ifBlank { "All Staff" }.take(100)
        if (assigneeType == StaffTaskAssigneeType.INDIVIDUAL) {
            val target = demoUsers.firstOrNull { it.matchesUid(cleanAssigneeValue) } ?: return null
            if (!target.badgeActive || !target.isEmployee) return null
            if (branch != null && branch !in target.allBranches && !(actor.canViewAllBranches && target.canViewAllBranches)) {
                return null
            }
            // Downward delegation: branch leaders cannot assign tasks upward to Executives.
            if (!actor.canViewAllBranches && target.canViewAllBranches) return null
            resolvedAssigneeName = target.displayName.take(100)
        }

        val nowMillis = System.currentTimeMillis()
        val task = StaffTask(
            id = uniqueId("tsk"),
            branch = branch,
            title = cleanTitle.take(160),
            details = details.trim().take(600),
            taskType = taskType,
            priority = priority,
            isPinned = isPinned,
            assigneeType = assigneeType,
            assigneeValue = cleanAssigneeValue,
            assigneeName = resolvedAssigneeName,
            dueDateWita = cleanDue,
            completed = false,
            createdByUid = actor.uid,
            createdByName = actor.displayName.take(100),
            createdAtLabel = WitaClock.nowDateTimeLabelWita(),
            createdAtMillis = nowMillis
        )
        staffTasks.add(0, task)
        appendAudit(
            actorName = actor.displayName,
            action = "Staff ${taskType.label} Created",
            detail = "${task.title} -> ${task.assigneeName} (${task.branchDisplayLabel})",
            reason = "Priority: ${task.priority.label}"
        )
        return task
    }

    fun toggleStaffTaskComplete(actor: PortalUser, taskId: String): StaffTask? {
        if (!actor.isEmployee) return null
        val idx = staffTasks.indexOfFirst { it.id == taskId }
        if (idx < 0) return null
        val existing = staffTasks[idx]
        if (!existing.canBeCompletedBy(actor)) return null

        val markDone = !existing.completed
        val updated = if (markDone) {
            existing.copy(
                completed = true,
                completedByUid = actor.uid,
                completedByName = actor.displayName,
                completedAtMillis = System.currentTimeMillis()
            )
        } else {
            existing.copy(
                completed = false,
                completedByUid = null,
                completedByName = null,
                completedAtMillis = null
            )
        }
        staffTasks[idx] = updated
        appendAudit(
            actorName = actor.displayName,
            action = if (markDone) "Staff Task Completed" else "Staff Task Reopened",
            detail = "${updated.title} (${updated.branchDisplayLabel})",
            reason = if (markDone) "Completed by ${actor.displayName}" else "Reopened by ${actor.displayName}"
        )
        return updated
    }

    fun toggleStaffTaskPin(actor: PortalUser, taskId: String): StaffTask? {
        if (!actor.canCreateStaffTasks) return null
        val idx = staffTasks.indexOfFirst { it.id == taskId }
        if (idx < 0) return null
        val existing = staffTasks[idx]
        if (!actor.canViewAllBranches && (existing.branch == null || existing.branch !in actor.allBranches)) {
            return null
        }
        val updated = existing.copy(isPinned = !existing.isPinned)
        staffTasks[idx] = updated
        appendAudit(
            actorName = actor.displayName,
            action = if (updated.isPinned) "Directive Pinned" else "Directive Unpinned",
            detail = updated.title,
            reason = "Corkboard pin updated"
        )
        return updated
    }

    fun deleteStaffTask(actor: PortalUser, taskId: String): StaffTask? {
        if (!actor.canCreateStaffTasks) return null
        val idx = staffTasks.indexOfFirst { it.id == taskId }
        if (idx < 0) return null
        val existing = staffTasks[idx]
        if (!actor.canViewAllBranches && (existing.branch == null || existing.branch !in actor.allBranches)) {
            return null
        }
        staffTasks.removeAt(idx)
        appendAudit(
            actorName = actor.displayName,
            action = "Staff ${existing.taskType.label} Deleted",
            detail = "${existing.title} (${existing.branchDisplayLabel})",
            reason = "Removed by ${actor.displayName}"
        )
        return existing
    }

    fun rollbackCreatedStaffTask(taskId: String, auditId: String?) {
        staffTasks.removeAll { it.id == taskId }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackUpdatedStaffTask(previous: StaffTask, auditId: String?) {
        val idx = staffTasks.indexOfFirst { it.id == previous.id }
        if (idx >= 0) staffTasks[idx] = previous
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackDeletedStaffTask(removed: StaffTask, originalIndex: Int, auditId: String?) {
        if (staffTasks.none { it.id == removed.id }) {
            staffTasks.add(originalIndex.coerceIn(0, staffTasks.size), removed)
        }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    /**
     * Staff Leave / Day-Off Requests (Sakit, Izin, Cuti, Dinas Luar):
     * - Any active employee can submit a PENDING leave request for themselves.
     * - Leaders (Executives all 6 branches; Branch Leaders own branch) can approve/reject.
     * - Strict Maker-Checker: nobody can approve or reject their own leave request.
     */
    fun submitStaffLeaveRequest(
        actor: PortalUser,
        branch: Branch,
        leaveType: StaffLeaveType,
        startDateWita: String,
        endDateWita: String,
        dayPortion: StaffLeaveDayPortion,
        reason: String
    ): StaffLeaveRequest? {
        if (!actor.isEmployee) return null
        val cleanStart = startDateWita.trim()
        val cleanEnd = endDateWita.trim()
        val cleanReason = reason.trim()
        if (!WitaClock.isValidYmd(cleanStart) || !WitaClock.isValidYmd(cleanEnd)) return null
        if (cleanEnd < cleanStart) return null
        if (dayPortion != StaffLeaveDayPortion.FULL_DAY && cleanEnd != cleanStart) return null
        if (cleanReason.isBlank()) return null
        if (!actor.canViewAllBranches && branch !in actor.allBranches) return null

        val nowMillis = System.currentTimeMillis()
        val created = StaffLeaveRequest(
            id = uniqueId("lv"),
            staffUid = actor.uid,
            staffName = actor.displayName.take(100),
            roleLabel = actor.rolesSummary.take(100),
            branch = branch,
            leaveType = leaveType,
            startDateWita = cleanStart,
            endDateWita = cleanEnd,
            dayPortion = dayPortion,
            reason = cleanReason.take(400),
            status = StaffLeaveStatus.PENDING,
            createdAtLabel = WitaClock.nowDateTimeLabelWita(),
            createdAtMillis = nowMillis
        )
        staffLeaveRequests.add(0, created)
        appendAudit(
            actorName = actor.displayName,
            action = "Staff Leave Requested",
            detail = "${actor.displayName} · ${leaveType.label} (${created.dateRangeLabel}, ${dayPortion.label})",
            reason = cleanReason.take(200)
        )
        return created
    }

    fun reviewStaffLeaveRequest(
        actor: PortalUser,
        requestId: String,
        approve: Boolean,
        reviewNote: String = ""
    ): StaffLeaveRequest? {
        val idx = staffLeaveRequests.indexOfFirst { it.id == requestId }
        if (idx < 0) return null
        val existing = staffLeaveRequests[idx]
        // Strict Maker-Checker: never self-approve or review outside branch scope
        if (!existing.canBeReviewedBy(actor)) return null

        val nextStatus = if (approve) StaffLeaveStatus.APPROVED else StaffLeaveStatus.REJECTED
        val updated = existing.copy(
            status = nextStatus,
            reviewedByUid = actor.uid,
            reviewedByName = actor.displayName.take(100),
            reviewNote = reviewNote.trim().take(300)
        )
        staffLeaveRequests[idx] = updated
        appendAudit(
            actorName = actor.displayName,
            action = if (approve) "Staff Leave Approved" else "Staff Leave Rejected",
            detail = "${existing.staffName} · ${existing.leaveType.label} (${existing.dateRangeLabel})",
            reason = updated.reviewNote.ifBlank { if (approve) "Approved by ${actor.displayName}" else "Rejected by ${actor.displayName}" }
        )
        return updated
    }

    fun cancelStaffLeaveRequest(actor: PortalUser, requestId: String): StaffLeaveRequest? {
        val idx = staffLeaveRequests.indexOfFirst { it.id == requestId }
        if (idx < 0) return null
        val existing = staffLeaveRequests[idx]
        val isOwnPending = actor.matchesUid(existing.staffUid) && existing.status == StaffLeaveStatus.PENDING
        if (!isOwnPending && !actor.isOwner) return null

        staffLeaveRequests.removeAt(idx)
        appendAudit(
            actorName = actor.displayName,
            action = "Staff Leave Cancelled",
            detail = "${existing.staffName} · ${existing.leaveType.label} (${existing.dateRangeLabel})",
            reason = "Cancelled by ${actor.displayName}"
        )
        return existing
    }

    fun rollbackCreatedStaffLeave(requestId: String, auditId: String?) {
        staffLeaveRequests.removeAll { it.id == requestId }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackReviewedStaffLeave(previous: StaffLeaveRequest, auditId: String?) {
        val idx = staffLeaveRequests.indexOfFirst { it.id == previous.id }
        if (idx >= 0) staffLeaveRequests[idx] = previous
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackCancelledStaffLeave(removed: StaffLeaveRequest, originalIndex: Int, auditId: String?) {
        if (staffLeaveRequests.none { it.id == removed.id }) {
            staffLeaveRequests.add(originalIndex.coerceIn(0, staffLeaveRequests.size), removed)
        }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    /**
     * Front Office Daily Cash Close / Drawer Check:
     * - STRICTLY Owner (all 6 branches) and branch-scoped Front Office (Operational Admin excluded).
     * - Deterministic daily ID (`{branchId}_{YYYY-MM-DD}`) prevents duplicate closes.
     * - Automatically sums today's CASH Tuition Payments for the branch and flags any discrepancy.
     */
    fun submitDailyCashClose(
        actor: PortalUser,
        branch: Branch,
        countedCashIdr: Long,
        note: String,
        dateWita: String = today,
        overrideTodayCashSummary: Pair<Long, Int>? = null
    ): DailyCashClose? {
        if (!actor.canManageTuition) return null
        if (!actor.isOwner && branch !in actor.allBranches) return null
        if (countedCashIdr !in 0L..100_000_000_000L) return null
        val docId = "${branch.id}_$dateWita"
        if (dailyCashCloses.any { it.id == docId }) return null

        val (expectedCashIdr, receiptCount) = if (overrideTodayCashSummary != null) {
            overrideTodayCashSummary
        } else {
            val cashPaymentsToday = tuitionPayments.filter { p ->
                p.branch == branch &&
                    p.method == PaymentMethod.CASH &&
                    p.createdAtLabel.startsWith(dateWita)
            }
            cashPaymentsToday.sumOf { it.amountPaidIdr } to cashPaymentsToday.size
        }
        val varianceIdr = countedCashIdr - expectedCashIdr
        val hasDiscrepancy = varianceIdr != 0L
        val cleanNote = note.trim().take(400)
        if (hasDiscrepancy && cleanNote.isBlank()) return null

        val created = DailyCashClose(
            id = docId,
            branch = branch,
            dateWita = dateWita,
            expectedCashIdr = expectedCashIdr,
            countedCashIdr = countedCashIdr,
            varianceIdr = varianceIdr,
            cashReceiptCount = receiptCount,
            hasDiscrepancy = hasDiscrepancy,
            note = cleanNote,
            status = CashCloseStatus.SUBMITTED,
            submittedByUid = actor.uid,
            submittedByName = actor.displayName.take(100),
            createdAtLabel = WitaClock.nowDateTimeLabelWita()
        )
        dailyCashCloses.add(0, created)
        appendAudit(
            actorName = actor.displayName.take(100),
            action = if (hasDiscrepancy) "Daily Cash Close (Discrepancy)" else "Daily Cash Close (Matched)",
            detail = "${branch.displayName} ($dateWita): Expected Rp $expectedCashIdr, Counted Rp $countedCashIdr (Variance: Rp $varianceIdr)",
            reason = cleanNote.ifBlank { "End-of-day drawer check" }
        )
        return created
    }

    fun rollbackCreatedDailyCashClose(closeId: String, auditId: String?) {
        dailyCashCloses.removeAll { it.id == closeId }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackVerifiedDailyCashClose(previous: DailyCashClose, auditId: String?) {
        val idx = dailyCashCloses.indexOfFirst { it.id == previous.id }
        if (idx >= 0) dailyCashCloses[idx] = previous
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    /**
     * Maker-Checker Verification: Strictly Executives (Owner, Director, Vice Director), NEVER self.
     */
    fun verifyDailyCashClose(
        actor: PortalUser,
        closeId: String,
        verifyNote: String = ""
    ): DailyCashClose? {
        val idx = dailyCashCloses.indexOfFirst { it.id == closeId }
        if (idx < 0) return null
        val existing = dailyCashCloses[idx]
        if (!existing.canBeVerifiedBy(actor)) return null

        val updated = existing.copy(
            status = CashCloseStatus.VERIFIED,
            verifiedByUid = actor.uid,
            verifiedByName = actor.displayName,
            verifyNote = verifyNote.trim().take(300)
        )
        dailyCashCloses[idx] = updated
        appendAudit(
            actorName = actor.displayName,
            action = "Daily Cash Close Verified",
            detail = "${existing.branch.displayName} (${existing.dateWita}): Counted Rp ${existing.countedCashIdr}",
            reason = updated.verifyNote.ifBlank { "Verified by ${actor.displayName}" }
        )
        return updated
    }

    /**
     * Teaching Materials & Study Links ($0 HTTPS links only):
     * - Owner & Instructor Leader can publish for any branch or ALL 6 branches.
     * - Instructor can publish for their assigned branch(es) and delete their own links.
     */
    fun addTeachingMaterial(
        actor: PortalUser,
        title: String,
        description: String,
        url: String,
        materialType: MaterialType,
        division: Division,
        academicLevel: AcademicLevel?,
        branch: Branch?,
        audience: MaterialAudience
    ): TeachingMaterial? {
        if (!actor.canManageTeachingMaterials) return null
        val cleanTitle = title.trim()
        val cleanUrl = url.trim()
        if (cleanTitle.isBlank() || !isValidHttpsMaterialUrl(cleanUrl)) return null
        if (branch == null && !actor.canPublishAllBranchMaterials) return null
        if (branch != null && !actor.canPublishAllBranchMaterials && branch !in actor.allBranches) return null

        val nowMillis = System.currentTimeMillis()
        val created = TeachingMaterial(
            id = uniqueId("mat"),
            title = cleanTitle.take(160),
            description = description.trim().take(400),
            url = cleanUrl.take(500),
            materialType = materialType,
            division = division,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null,
            branch = branch,
            audience = audience,
            createdByUid = actor.uid,
            createdByName = actor.displayName,
            createdAtLabel = WitaClock.nowDateTimeLabelWita(),
            createdAtMillis = nowMillis
        )
        teachingMaterials.add(0, created)
        appendAudit(
            actorName = actor.displayName,
            action = "Teaching Material Added",
            detail = "${created.title} (${division.displayName}, ${created.branchDisplayLabel})",
            reason = "Audience: ${audience.label}"
        )
        return created
    }

    fun deleteTeachingMaterial(actor: PortalUser, materialId: String): TeachingMaterial? {
        val idx = teachingMaterials.indexOfFirst { it.id == materialId }
        if (idx < 0) return null
        val existing = teachingMaterials[idx]
        if (!existing.canBeDeletedBy(actor)) return null

        teachingMaterials.removeAt(idx)
        appendAudit(
            actorName = actor.displayName,
            action = "Teaching Material Deleted",
            detail = "${existing.title} (${existing.branchDisplayLabel})",
            reason = "Removed by ${actor.displayName}"
        )
        return existing
    }

    /**
     * Branch Events & Holiday Calendar:
     * - Executives can create/delete events for any branch or ALL 6 equal Gorontalo branches.
     * - Branch Event Managers (Division Manager, Operational Leader, Front Office) manage their assigned branch(es).
     */
    fun addBranchEvent(
        actor: PortalUser,
        title: String,
        description: String,
        eventType: BranchEventType,
        branch: Branch?,
        startDateWita: String,
        endDateWita: String,
        classesSuspended: Boolean,
        audience: BranchEventAudience
    ): BranchEvent? {
        if (!actor.canManageBranchEvents) return null
        val cleanTitle = title.trim()
        val cleanStart = startDateWita.trim()
        val cleanEnd = endDateWita.trim()
        if (cleanTitle.isBlank() || !WitaClock.isValidYmd(cleanStart) || !WitaClock.isValidYmd(cleanEnd) || cleanEnd < cleanStart) {
            return null
        }
        if (branch == null && !actor.canViewAllBranches) return null
        if (branch != null && !actor.canViewAllBranches && branch !in actor.allBranches) return null

        val nowMillis = System.currentTimeMillis()
        val created = BranchEvent(
            id = uniqueId("evt"),
            title = cleanTitle.take(160),
            description = description.trim().take(500),
            eventType = eventType,
            branch = branch,
            startDateWita = cleanStart,
            endDateWita = cleanEnd,
            classesSuspended = classesSuspended,
            audience = audience,
            createdByUid = actor.uid,
            createdByName = actor.displayName,
            createdAtLabel = WitaClock.nowDateTimeLabelWita(),
            createdAtMillis = nowMillis
        )
        branchEvents.add(0, created)
        appendAudit(
            actorName = actor.displayName,
            action = "Branch Event Added",
            detail = "${created.title} (${created.dateRangeLabel}, ${created.branchDisplayLabel})",
            reason = "Type: ${eventType.label}"
        )
        return created
    }

    fun deleteBranchEvent(actor: PortalUser, eventId: String): BranchEvent? {
        val idx = branchEvents.indexOfFirst { it.id == eventId }
        if (idx < 0) return null
        val existing = branchEvents[idx]
        if (!existing.canBeDeletedBy(actor)) return null

        branchEvents.removeAt(idx)
        appendAudit(
            actorName = actor.displayName,
            action = "Branch Event Deleted",
            detail = "${existing.title} (${existing.branchDisplayLabel})",
            reason = "Removed by ${actor.displayName}"
        )
        return existing
    }

    /**
     * Assigns or clears a temporary Substitute Instructor on a Class Batch without overwriting the permanent instructor.
     * Allowed strictly for Owner, Instructor Leader (all 6 branches), Operational Leader & Front Office (assigned branch).
     */
    fun setSubstituteInstructor(
        classId: String,
        substituteUid: String?,
        substituteName: String?,
        actor: PortalUser
    ): TimetableEntry? {
        if (!actor.canAssignSubstituteInstructor) return null
        val idx = timetableEntries.indexOfFirst { it.id == classId }
        if (idx < 0) return null
        val existing = timetableEntries[idx]
        val hasScope = actor.isOwner || UserRole.INSTRUCTOR_LEADER in actor.allRoles || existing.branch in actor.allBranches
        if (!hasScope) return null

        val cleanUid = substituteUid?.trim()?.takeIf { it.isNotBlank() }
        val cleanName = substituteName?.trim()?.takeIf { it.isNotBlank() }?.take(100)
        // Both must be present or both null; prevent assigning the permanent instructor as their own substitute
        val finalUid = if (cleanUid != null && cleanName != null) cleanUid else null
        val finalName = if (cleanUid != null && cleanName != null) cleanName else null
        if (finalUid != null &&
            ((existing.instructorUid != null && existing.instructorUid == finalUid) ||
                existing.instructorName.equals(finalName, ignoreCase = true))
        ) {
            return null
        }

        val updated = existing.copy(
            substituteInstructorUid = finalUid,
            substituteInstructorName = finalName
        )
        timetableEntries[idx] = updated
        appendAudit(
            actorName = actor.displayName,
            action = if (finalName != null) "Substitute Instructor Assigned" else "Substitute Instructor Cleared",
            detail = if (finalName != null) {
                "${existing.className} (${existing.branch.displayName}): Sub $finalName covering for ${existing.instructorName}"
            } else {
                "${existing.className} (${existing.branch.displayName}): Restored permanent instructor ${existing.instructorName}"
            },
            reason = "Temporary class coverage"
        )
        return updated
    }

    fun mergeMoreUsers(extraUsers: List<PortalUser>): Int {
        val existingIds = demoUsers.map { it.uid }.toMutableSet()
        var added = 0
        extraUsers.forEach { u ->
            if (existingIds.add(u.uid)) {
                demoUsers.add(u)
                added++
            }
        }
        return added
    }

    fun rollbackAddedPerson(uid: String, auditId: String?) {
        demoUsers.removeAll { it.uid == uid }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackUpdatedPerson(previous: PortalUser, auditId: String?) {
        val idx = demoUsers.indexOfFirst { it.uid == previous.uid }
        if (idx >= 0) demoUsers[idx] = previous
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackCreatedTimetable(entryId: String, auditId: String?) {
        timetableEntries.removeAll { it.id == entryId }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackUpdatedTimetable(previous: TimetableEntry, auditId: String?) {
        val idx = timetableEntries.indexOfFirst { it.id == previous.id }
        if (idx >= 0) timetableEntries[idx] = previous
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackDeletedTimetable(removed: TimetableEntry, originalIndex: Int, auditId: String?) {
        if (timetableEntries.none { it.id == removed.id }) {
            timetableEntries.add(originalIndex.coerceIn(0, timetableEntries.size), removed)
        }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    // -------------------------------------------------------------------------
    // Phase 1 Unified Maker-Checker Approval Inbox (`/approvalRequests`)
    // -------------------------------------------------------------------------

    fun submitApprovalRequest(
        actor: PortalUser,
        type: ApprovalRequestType,
        branch: Branch,
        targetEntityId: String?,
        targetLabel: String,
        studentUid: String?,
        amountIdr: Long?,
        reason: String
    ): ApprovalRequest? {
        if (!type.canBeSubmittedBy(actor, branch)) return null
        val cleanTarget = targetLabel.trim().take(160)
        val cleanReason = reason.trim().take(400)
        if (cleanTarget.isBlank() || cleanReason.length < 3) return null
        if (type.requiresAmountIdr && (amountIdr == null || amountIdr !in 1L..100_000_000L)) return null
        if (!type.requiresAmountIdr && amountIdr != null && amountIdr !in 0L..100_000_000L) return null

        val initialStatus = if (type.isLoggedMode) ApprovalRequestStatus.LOGGED else ApprovalRequestStatus.PENDING
        val nowMillis = System.currentTimeMillis()
        val req = ApprovalRequest(
            id = uniqueId("apr"),
            type = type,
            branch = branch,
            status = initialStatus,
            makerUid = actor.uid,
            makerClaimedFromUid = actor.claimedFromUid,
            makerName = actor.displayName,
            makerRoleLabel = actor.rolesSummary,
            targetEntityId = targetEntityId?.trim()?.takeIf { it.isNotBlank() },
            targetLabel = cleanTarget,
            studentUid = studentUid?.trim()?.takeIf { it.isNotBlank() },
            amountIdr = amountIdr,
            reason = cleanReason,
            createdAtLabel = WitaClock.nowDateTimeLabelWita(),
            createdAtMillis = nowMillis
        )
        approvalRequests.add(0, req)
        appendAudit(
            actorName = "${actor.displayName} (${actor.rolesSummary})",
            action = if (initialStatus == ApprovalRequestStatus.LOGGED) "Approval Logged" else "Approval Requested",
            detail = "${type.label} · ${branch.displayName} · $cleanTarget" +
                (amountIdr?.let { " · Rp $it" } ?: ""),
            reason = cleanReason
        )
        return req
    }

    fun reviewApprovalRequest(
        actor: PortalUser,
        requestId: String,
        approve: Boolean,
        decisionNote: String
    ): ApprovalRequest? {
        val idx = approvalRequests.indexOfFirst { it.id == requestId }
        if (idx < 0) return null
        val existing = approvalRequests[idx]
        if (!existing.canBeReviewedBy(actor)) return null
        val cleanNote = decisionNote.trim().take(300)
        if (!approve && cleanNote.length < 2) return null

        val nextStatus = if (approve) ApprovalRequestStatus.APPROVED else ApprovalRequestStatus.REJECTED
        val updated = existing.copy(
            status = nextStatus,
            checkerUid = actor.uid,
            checkerName = actor.displayName,
            decisionNote = cleanNote,
            decidedAtLabel = WitaClock.nowDateTimeLabelWita()
        )
        approvalRequests[idx] = updated

        appendAudit(
            actorName = "${actor.displayName} (${actor.rolesSummary})",
            action = if (approve) "Approval Request Approved" else "Approval Request Rejected",
            detail = "${existing.type.label} · ${existing.branch.displayName} · ${existing.targetLabel}",
            reason = cleanNote.ifBlank { existing.reason }
        )
        return updated
    }

    fun withdrawApprovalRequest(
        actor: PortalUser,
        requestId: String
    ): ApprovalRequest? {
        val idx = approvalRequests.indexOfFirst { it.id == requestId }
        if (idx < 0) return null
        val existing = approvalRequests[idx]
        if (!existing.canBeWithdrawnBy(actor)) return null
        val updated = existing.copy(
            status = ApprovalRequestStatus.WITHDRAWN,
            decidedAtLabel = WitaClock.nowDateTimeLabelWita()
        )
        approvalRequests[idx] = updated
        appendAudit(
            actorName = "${actor.displayName} (${actor.rolesSummary})",
            action = "Approval Request Withdrawn",
            detail = "${existing.type.label} · ${existing.branch.displayName} · ${existing.targetLabel}",
            reason = "Withdrawn by requester"
        )
        return updated
    }

    fun rollbackCreatedApprovalRequest(requestId: String, auditId: String?) {
        approvalRequests.removeAll { it.id == requestId }
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    fun rollbackUpdatedApprovalRequest(previous: ApprovalRequest, auditId: String?) {
        val idx = approvalRequests.indexOfFirst { it.id == previous.id }
        if (idx >= 0) approvalRequests[idx] = previous
        if (auditId != null) auditLogs.removeAll { it.id == auditId }
    }

    private fun uniqueId(prefix: String): String =
        "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"

    private fun appendAudit(actorName: String, action: String, detail: String, reason: String) {
        val ts = WitaClock.nowDateTimeLabelWita()
        auditLogs.add(
            0,
            AuditLogEntry(
                id = "aud_${UUID.randomUUID()}",
                timestampLabel = ts,
                actorName = actorName,
                action = action,
                detail = detail,
                reason = reason
            )
        )
    }

    companion object {
        private val HTTPS_URL_REGEX = Regex("""^https://[^\s/]+\.[^\s]+$""")
        fun isValidHttpsMaterialUrl(raw: String): Boolean {
            val clean = raw.trim()
            return clean.length in 10..500 && HTTPS_URL_REGEX.matches(clean)
        }
    }
}
