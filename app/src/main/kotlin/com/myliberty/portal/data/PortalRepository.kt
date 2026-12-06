package com.myliberty.portal.data

import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.AuditLogEntry
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.ExcuseRequest
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.KioskPunchMode
import com.myliberty.portal.model.KioskScanConfirmation
import com.myliberty.portal.model.KioskScanOutcome
import com.myliberty.portal.model.PaymentPlan
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.RoleAssignment
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentApplication
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.TimetableEntry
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

    val demoUsers: MutableList<PortalUser> = mutableListOf(
        PortalUser(
            uid = "usr_rina",
            displayName = "Rina Suleman",
            email = "rina@myliberty.sch.id",
            badgeToken = "MLB-7K9P-2X4Q",
            assignments = listOf(
                RoleAssignment(com.myliberty.portal.model.UserRole.INSTRUCTOR, Branch.KOTA_GORONTALO, Division.ENGLISH_COURSE),
                RoleAssignment(com.myliberty.portal.model.UserRole.OPERATIONAL_LEADER, Branch.KOTA_GORONTALO, Division.ENGLISH_COURSE),
                RoleAssignment(com.myliberty.portal.model.UserRole.PARENT, Branch.KOTA_GORONTALO, Division.KIDS_DIVISION)
            ),
            linkedStudentIds = listOf("stu_aisyah")
        ),
        PortalUser(
            uid = "usr_siti",
            displayName = "Siti Rahmawati",
            email = "siti.admin@myliberty.sch.id",
            badgeToken = "MLB-5C8D-1F4P",
            assignments = listOf(
                RoleAssignment(com.myliberty.portal.model.UserRole.OPERATIONAL_ADMIN, Branch.KOTA_GORONTALO, null)
            )
        ),
        PortalUser(
            uid = "usr_dedi",
            displayName = "Dedi Hamzah",
            email = "dedi.fo@myliberty.sch.id",
            badgeToken = "MLB-4M8R-9N1C",
            assignments = listOf(
                RoleAssignment(com.myliberty.portal.model.UserRole.FRONT_OFFICE, Branch.KOTA_GORONTALO, null)
            )
        ),
        PortalUser(
            uid = "usr_hendra",
            displayName = "Hendra Podungge",
            email = "owner@myliberty.sch.id",
            badgeToken = "MLB-1A2Z-8W5E",
            assignments = listOf(
                RoleAssignment(com.myliberty.portal.model.UserRole.OWNER, Branch.KOTA_GORONTALO, null)
            )
        ),
        PortalUser(
            uid = "usr_budi",
            displayName = "Budianto Latif",
            email = "budi@myliberty.sch.id",
            badgeToken = "MLB-6T3V-5B2H",
            assignments = listOf(
                RoleAssignment(com.myliberty.portal.model.UserRole.JANITOR, Branch.KOTA_GORONTALO, null)
            )
        ),
        PortalUser(
            uid = "stu_nadia",
            displayName = "Nadia Yunus",
            email = "nadia.student@myliberty.sch.id",
            badgeToken = "MLB-9Q4L-3D7K",
            assignments = listOf(
                RoleAssignment(com.myliberty.portal.model.UserRole.STUDENT, Branch.KOTA_GORONTALO, Division.ENGLISH_COURSE)
            ),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.SOPHOMORE,
            academicLevel = AcademicLevel.MASTER
        ),
        PortalUser(
            uid = "stu_aisyah",
            displayName = "Aisyah Suleman",
            email = "aisyah.kids@myliberty.sch.id",
            badgeToken = "MLB-2P6X-4J9M",
            assignments = listOf(
                RoleAssignment(com.myliberty.portal.model.UserRole.STUDENT, Branch.KOTA_GORONTALO, Division.KIDS_DIVISION)
            ),
            studentDivision = Division.KIDS_DIVISION,
            ageGroup = AgeGroup.KINDERGARTEN_A,
            academicLevel = null
        )
    )

    val timetableEntries: MutableList<TimetableEntry> = mutableListOf(
        TimetableEntry(
            id = "tt_1",
            branch = Branch.KOTA_GORONTALO,
            division = Division.KIDS_DIVISION,
            className = "Kindergarten A — Morning Circle",
            room = "Kids Room 1",
            instructorName = "Ms. Siti Rahim",
            dayOfWeek = "Mon",
            startTime = "08:00",
            endTime = "10:30",
            ageGroup = AgeGroup.KINDERGARTEN_A
        ),
        TimetableEntry(
            id = "tt_2",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "English Course — Master (Sophomore)",
            room = "Room 201",
            instructorName = "Rina Suleman",
            dayOfWeek = "Mon",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = AgeGroup.SOPHOMORE,
            academicLevel = AcademicLevel.MASTER
        ),
        TimetableEntry(
            id = "tt_3",
            branch = Branch.KOTA_GORONTALO,
            division = Division.TOEFL,
            className = "TOEFL Preparation — Grand Master",
            room = "Lab B",
            instructorName = "Rina Suleman",
            dayOfWeek = "Tue",
            startTime = "16:00",
            endTime = "17:30",
            ageGroup = AgeGroup.GENERAL,
            academicLevel = AcademicLevel.GRAND_MASTER
        ),
        TimetableEntry(
            id = "tt_4",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "English Course — Warrior (Freshman)",
            room = "Room 104",
            instructorName = "Rina Suleman",
            dayOfWeek = "Wed",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR
        ),
        TimetableEntry(
            id = "tt_5",
            branch = Branch.KOTA_GORONTALO,
            division = Division.PROFESSIONAL_SCHOOL,
            className = "Business Communication",
            room = "Hall 2",
            instructorName = "Mr. Fajar Noho",
            dayOfWeek = "Thu",
            startTime = "18:30",
            endTime = "20:00",
            ageGroup = AgeGroup.GENERAL
        ),
        TimetableEntry(
            id = "tt_6",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "English Course — Master Speaking Club",
            room = "Room 201",
            instructorName = "Rina Suleman",
            dayOfWeek = "Fri",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = AgeGroup.SOPHOMORE,
            academicLevel = AcademicLevel.MASTER
        )
    )

    val studentAttendance: MutableList<StudentAttendanceRecord> = mutableListOf(
        StudentAttendanceRecord(
            id = "att_1",
            studentUid = "stu_nadia",
            studentName = "Nadia Yunus",
            branch = Branch.KOTA_GORONTALO,
            className = "English Course — Master (Sophomore)",
            date = today,
            timeLabel = "13:52 WITA",
            status = AttendanceStatus.PRESENT,
            scope = CheckInScope.BRANCH_ARRIVAL,
            recordedBy = "Kota Gorontalo Front Office Kiosk"
        ),
        StudentAttendanceRecord(
            id = "att_2",
            studentUid = "stu_aisyah",
            studentName = "Aisyah Suleman",
            branch = Branch.KOTA_GORONTALO,
            className = "Kindergarten A — Morning Circle",
            date = today,
            timeLabel = "07:54 WITA",
            status = AttendanceStatus.PRESENT,
            scope = CheckInScope.CLASSROOM,
            recordedBy = "Kota Gorontalo Kids Kiosk"
        )
    )

    val staffTimeLogs: MutableList<StaffTimeLog> = mutableListOf(
        StaffTimeLog(
            id = "usr_rina_$today",
            staffUid = "usr_rina",
            staffName = "Rina Suleman",
            roleLabel = "Instructor · Operational Leader",
            branch = Branch.KOTA_GORONTALO,
            date = today,
            clockInTime = "07:48 WITA",
            clockOutTime = null,
            kioskDeviceId = "kiosk_kota_gorontalo_fo"
        ),
        StaffTimeLog(
            id = "usr_budi_$yesterday",
            staffUid = "usr_budi",
            staffName = "Budianto Latif",
            roleLabel = "Janitor",
            branch = Branch.KOTA_GORONTALO,
            date = yesterday,
            clockInTime = "06:30 WITA",
            clockOutTime = null,
            kioskDeviceId = "kiosk_kota_gorontalo_fo",
            note = "Forgot to scan out at end of shift"
        )
    )

    val auditLogs: MutableList<AuditLogEntry> = mutableListOf(
        AuditLogEntry(
            id = "aud_1",
            timestampLabel = "$today 07:40 WITA",
            actorName = "Dedi Hamzah (Front Office)",
            action = "Guardian Link Verified",
            detail = "Linked Parent Rina Suleman -> Student Aisyah Suleman (Kindergarten A)",
            reason = "Verified family ID at Kota Gorontalo Front Office"
        )
    )

    val excuseRequests: MutableList<ExcuseRequest> = mutableListOf(
        ExcuseRequest(
            id = "exc_sample_1",
            studentUid = "stu_aisyah",
            studentName = "Aisyah Suleman",
            parentUid = "usr_rina",
            parentName = "Rina Suleman",
            branch = Branch.KOTA_GORONTALO,
            date = today,
            reason = "Clinic visit for mild fever (Kindergarten A)",
            status = ExcuseStatus.PENDING,
            createdAtLabel = "$today 07:30 WITA"
        )
    )

    val announcements: MutableList<BranchAnnouncement> = mutableListOf(
        BranchAnnouncement(
            id = "ann_pilot_welcome",
            title = "Kota Gorontalo Pilot Live",
            body = "Please scan your MyLiberty QR badge at the Front Office Kiosk when arriving and clocking out.",
            branchId = Branch.KOTA_GORONTALO.id,
            pinned = true,
            authorUid = "usr_owner",
            authorName = "Kifry Hulalata (Owner)",
            createdAtLabel = "$today 07:00 WITA"
        )
    )

    val studentApplications: MutableList<StudentApplication> = mutableListOf(
        StudentApplication(
            id = "app_sample_1",
            studentName = "Rizky Pratama",
            studentEmail = "rizky.pratama@example.com",
            parentName = "Ibu Dewi Pratama",
            parentPhone = "081244556677",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            paymentPlan = PaymentPlan.MONTHLY,
            notes = "Walk-in inquiry at Front Desk · interested in afternoon English class",
            status = ApplicationStatus.PENDING,
            submittedByUid = "usr_front_office",
            submittedByName = "Dedi Hamzah (Front Office)",
            createdAtLabel = "$today 09:15 WITA"
        )
    )

    fun findUserByEmail(email: String): PortalUser? {
        return demoUsers.firstOrNull { it.email.equals(email.trim(), ignoreCase = true) }
    }

    /**
     * Replaces local in-memory lists with live Cloud Firestore data when signed into Firebase,
     * so Kiosk scans and roll calls immediately operate on real cloud records.
     */
    fun applyCloudSnapshot(snapshot: CloudSnapshot) {
        if (snapshot.users.isNotEmpty()) {
            demoUsers.clear()
            demoUsers.addAll(snapshot.users)
        }
        if (snapshot.timetables.isNotEmpty()) {
            timetableEntries.clear()
            timetableEntries.addAll(snapshot.timetables)
        }
        if (snapshot.studentAttendance.isNotEmpty()) {
            studentAttendance.clear()
            studentAttendance.addAll(snapshot.studentAttendance)
        }
        if (snapshot.staffTimeLogs.isNotEmpty()) {
            staffTimeLogs.clear()
            staffTimeLogs.addAll(snapshot.staffTimeLogs)
        }
        if (snapshot.auditLogs.isNotEmpty()) {
            auditLogs.clear()
            auditLogs.addAll(snapshot.auditLogs)
        }
        if (snapshot.excuseRequests.isNotEmpty()) {
            excuseRequests.clear()
            excuseRequests.addAll(snapshot.excuseRequests)
        }
        if (snapshot.announcements.isNotEmpty()) {
            announcements.clear()
            announcements.addAll(snapshot.announcements)
        }
        if (snapshot.studentApplications.isNotEmpty()) {
            studentApplications.clear()
            studentApplications.addAll(snapshot.studentApplications)
        }
    }

    fun scanBadgeAtKiosk(
        badgeToken: String,
        kioskBranch: Branch,
        punchMode: KioskPunchMode,
        scope: CheckInScope,
        nowMillis: Long = System.currentTimeMillis()
    ): KioskScanOutcome {
        val cleanToken = badgeToken.trim().uppercase()
        val nowTimeLabel = WitaClock.nowTimeLabelWita()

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
                    savedLog = cur.copy(clockInTime = nowTimeLabel, kioskDeviceId = kioskDeviceId)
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
                isStaffUpdate = isUpdate
            )
        } else {
            val divisionLabel = buildString {
                append(user.studentDivision?.displayName ?: "Student")
                user.ageGroup?.let { append(" · ${it.displayName}") }
                user.academicLevel?.let { append(" · ${it.displayName}") }
            }
            val savedRecord = StudentAttendanceRecord(
                id = "att_${UUID.randomUUID()}",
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
            email = email.trim(),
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
     * Enforces Strict Directory Authority: Operational Admin cannot edit executives,
     * cannot grant executive roles, and cannot modify their own roles/branches.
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
        actorName: String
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
            email = email.trim().ifBlank { old.email },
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
     * Blocks self-deactivation and blocks Operational Admin from deactivating Executives.
     */
    fun setPersonActiveStatus(
        targetUid: String,
        active: Boolean,
        actorUid: String,
        actorIsOwner: Boolean,
        actorName: String
    ): PortalUser? {
        if (!active && targetUid == actorUid) return null
        val idx = demoUsers.indexOfFirst { it.uid == targetUid }
        if (idx < 0) return null
        val old = demoUsers[idx]
        val executiveRoles = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR)
        if (!actorIsOwner && old.allRoles.any { it in executiveRoles }) return null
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
            reason = "Verified by Owner / Operational Admin"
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
            reason = "Removed by Owner / Operational Admin"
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
        actorName: String
    ): TimetableEntry {
        val entry = TimetableEntry(
            id = "tt_${UUID.randomUUID().toString().take(8)}",
            branch = branch,
            division = division,
            className = className.trim(),
            room = room.trim(),
            instructorName = instructorName.trim(),
            dayOfWeek = dayOfWeek,
            startTime = startTime.trim(),
            endTime = endTime.trim(),
            ageGroup = ageGroup,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null
        )
        timetableEntries.add(0, entry)
        appendAudit(
            actorName = actorName,
            action = "Timetable Class Added",
            detail = "${entry.className} (${entry.dayOfWeek} ${entry.startTime}-${entry.endTime}, ${entry.room}) · ${branch.displayName}",
            reason = "Scheduled via In-App Admin Management"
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
        actorName: String
    ): TimetableEntry? {
        val idx = timetableEntries.indexOfFirst { it.id == entryId }
        if (idx < 0) return null
        val old = timetableEntries[idx]
        val updated = old.copy(
            branch = branch,
            division = division,
            className = className.trim().ifBlank { old.className },
            room = room.trim().ifBlank { old.room },
            instructorName = instructorName.trim().ifBlank { old.instructorName },
            dayOfWeek = dayOfWeek,
            startTime = startTime.trim().ifBlank { old.startTime },
            endTime = endTime.trim().ifBlank { old.endTime },
            ageGroup = ageGroup,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null
        )
        timetableEntries[idx] = updated
        appendAudit(
            actorName = actorName,
            action = "Timetable Class Updated",
            detail = "${updated.className} (${updated.dayOfWeek} ${updated.startTime}-${updated.endTime}, ${updated.room}) · ${branch.displayName}",
            reason = "Edited via In-App Admin Management"
        )
        return updated
    }

    fun deleteTimetableEntry(entryId: String, actorName: String): TimetableEntry? {
        val idx = timetableEntries.indexOfFirst { it.id == entryId }
        if (idx < 0) return null
        val removed = timetableEntries.removeAt(idx)
        appendAudit(
            actorName = actorName,
            action = "Timetable Class Removed",
            detail = "${removed.className} (${removed.dayOfWeek} ${removed.startTime}-${removed.endTime}) · ${removed.branch.displayName}",
            reason = "Removed via In-App Admin Management"
        )
        return removed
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
        val cleanEmail = studentEmail.trim()
        if (cleanName.isEmpty() || !cleanEmail.contains("@")) return null
        val created = StudentApplication(
            id = "app_${UUID.randomUUID().toString().take(8)}",
            studentName = cleanName,
            studentEmail = cleanEmail,
            parentName = parentName.trim(),
            parentPhone = parentPhone.trim(),
            branch = branch,
            division = division,
            ageGroup = ageGroup,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null,
            paymentPlan = PaymentPlan.MONTHLY,
            notes = notes.trim(),
            status = ApplicationStatus.PENDING,
            submittedByUid = author.uid,
            submittedByName = "${author.displayName} (${author.rolesSummary})",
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
     * Strict Directory Authority: ONLY Owner and branch-scoped Operational Admin can approve
     * an application into an active `/users` Student profile + QR Badge.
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
        if (!actor.canManageDirectory) return null
        val idx = studentApplications.indexOfFirst { it.id == applicationId }
        if (idx < 0) return null
        val old = studentApplications[idx]
        if (!actor.isOwner && old.branch !in actor.allBranches) return null

        val actorLabel = "${actor.displayName} (${actor.rolesSummary})"
        val enrolledStudent = addPerson(
            displayName = old.studentName,
            email = old.studentEmail,
            roles = listOf(UserRole.STUDENT),
            branches = listOf(old.branch),
            studentDivision = division,
            ageGroup = ageGroup,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null,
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
            ageGroup = ageGroup,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null,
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
        val canArchive = actor.isOwner ||
            (actor.allRoles.any { it in setOf(UserRole.OPERATIONAL_ADMIN, UserRole.FRONT_OFFICE) })
        if (!canArchive) return null
        val idx = studentApplications.indexOfFirst { it.id == applicationId }
        if (idx < 0) return null
        val old = studentApplications[idx]
        if (!actor.isOwner && old.branch !in actor.allBranches) return null
        val cleanReason = reason.trim().ifBlank { "Archived by staff" }
        val actorLabel = "${actor.displayName} (${actor.rolesSummary})"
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
        val canRestore = actor.isOwner ||
            (actor.allRoles.any { it in setOf(UserRole.OPERATIONAL_ADMIN, UserRole.FRONT_OFFICE) })
        if (!canRestore) return null
        val idx = studentApplications.indexOfFirst { it.id == applicationId }
        if (idx < 0) return null
        val old = studentApplications[idx]
        if (!actor.isOwner && old.branch !in actor.allBranches) return null
        val actorLabel = "${actor.displayName} (${actor.rolesSummary})"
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

    /**
     * Child safety rule: only a verified linked parent can submit an excuse note for a child.
     */
    fun submitExcuseRequest(
        parent: PortalUser,
        studentUid: String,
        date: String,
        reason: String
    ): ExcuseRequest? {
        if (studentUid !in parent.linkedStudentIds) return null
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) return null
        val student = demoUsers.firstOrNull { it.uid == studentUid } ?: return null
        val req = ExcuseRequest(
            id = "exc_${UUID.randomUUID().toString().take(8)}",
            studentUid = student.uid,
            studentName = student.displayName,
            parentUid = parent.uid,
            parentName = parent.displayName,
            branch = student.primaryBranch,
            date = date.trim().ifBlank { today },
            reason = cleanReason,
            status = ExcuseStatus.PENDING,
            createdAtLabel = WitaClock.nowDateTimeLabelWita()
        )
        excuseRequests.add(0, req)
        return req
    }

    /**
     * Maker-Checker rule: blocks a parent from approving/rejecting their own child's excuse request.
     */
    fun reviewExcuseRequest(
        requestId: String,
        approve: Boolean,
        actorUid: String,
        actorName: String
    ): Boolean {
        val idx = excuseRequests.indexOfFirst { it.id == requestId }
        if (idx < 0) return false
        val old = excuseRequests[idx]
        if (old.parentUid == actorUid) return false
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
     * Returns all students matching a timetable class's branch, division, age group, and academic level.
     */
    fun getStudentsForClass(entry: TimetableEntry): List<PortalUser> {
        return demoUsers.filter { u ->
            u.badgeActive &&
                com.myliberty.portal.model.UserRole.STUDENT in u.allRoles &&
                entry.branch in u.allBranches &&
                u.studentDivision == entry.division &&
                (entry.ageGroup == null || u.ageGroup == null || u.ageGroup == entry.ageGroup) &&
                (entry.academicLevel == null || u.academicLevel == null || u.academicLevel == entry.academicLevel)
        }
    }

    /**
     * Records or updates a single student's CLASSROOM attendance for a specific timetable entry today (WITA).
     * Uses a deterministic daily ID (`cls_{timetableId}_{studentUid}_{YYYY-MM-DD}`) to prevent duplicates.
     * Returns Pair(record, isUpdate).
     */
    fun markClassRollCall(
        entry: TimetableEntry,
        studentUid: String,
        status: AttendanceStatus,
        actorName: String
    ): Pair<StudentAttendanceRecord, Boolean>? {
        val student = demoUsers.firstOrNull { it.uid == studentUid } ?: return null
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
}
