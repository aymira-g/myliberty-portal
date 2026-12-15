package com.myliberty.portal

import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.data.CloudSnapshot
import com.myliberty.portal.data.OfflinePortalCache
import com.myliberty.portal.data.PortalRepository
import com.myliberty.portal.export.AttendanceCsvExporter
import com.myliberty.portal.export.BatchOutreachFormatter
import com.myliberty.portal.export.PromoLanguage
import com.myliberty.portal.export.ClassScheduleAnalyzer
import com.myliberty.portal.export.ExecutiveBranchMetricsCalculator
import com.myliberty.portal.export.PayrollSummaryCalculator
import com.myliberty.portal.export.PunctualityStatus
import com.myliberty.portal.export.ReportPeriod
import com.myliberty.portal.export.RosterCsvImporter
import com.myliberty.portal.export.StaffPunctualityCalculator
import com.myliberty.portal.export.StorageHealthCalculator
import com.myliberty.portal.export.StudentProgressAnalyzer
import com.myliberty.portal.export.StudentTuitionHealth
import com.myliberty.portal.export.TuitionReceiptFormatter
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.ApprovalRequestStatus
import com.myliberty.portal.model.ApprovalRequestType
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.BranchEventAudience
import com.myliberty.portal.model.BranchEventType
import com.myliberty.portal.model.CashCloseStatus
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.ClassBatchStatus
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.KioskPunchMode
import com.myliberty.portal.model.MaterialAudience
import com.myliberty.portal.model.MaterialType
import com.myliberty.portal.model.PaymentMethod
import com.myliberty.portal.model.PaymentPlan
import com.myliberty.portal.model.StaffLeaveDayPortion
import com.myliberty.portal.model.StaffLeaveStatus
import com.myliberty.portal.model.StaffLeaveType
import com.myliberty.portal.model.StaffTaskAssigneeType
import com.myliberty.portal.model.StaffTaskPriority
import com.myliberty.portal.model.StudentApplication
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.StaffTaskType
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.StudentProgressReport
import com.myliberty.portal.model.TuitionStatus
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.qr.BadgeCardExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

/**
 * Automated Governance & Regression Audit Tests for MyLiberty Portal.
 * Verifies every non-negotiable rule in AGENTS.md and docs/BLUEPRINT.md.
 */
class PortalGovernanceAuditTest {

    @Test
    fun equalSixGorontaloBranches_noMainOrSatelliteTerminology() {
        assertEquals(6, Branch.entries.size)
        Branch.entries.forEach { branch ->
            val lower = "${branch.id} ${branch.displayName}".lowercase()
            assertFalse("Branch must not use 'main' terminology: $lower", lower.contains("main"))
            assertFalse("Branch must not use 'satellite' terminology: $lower", lower.contains("satellite"))
        }
    }

    @Test
    fun strictDirectoryAuthority_separatesHrStaffAndStudentParentManagers() {
        val staffDir = UserRole.entries.filter { it.canManageStaffDirectory }.toSet()
        assertEquals(setOf(UserRole.OWNER, UserRole.OPERATIONAL_ADMIN), staffDir)

        val studentDir = UserRole.entries.filter { it.canManageStudentDirectory }.toSet()
        assertEquals(setOf(UserRole.OWNER, UserRole.FRONT_OFFICE, UserRole.DIVISION_MANAGER), studentDir)

        val anyDir = UserRole.entries.filter { it.canManageDirectory }.toSet()
        assertEquals(
            setOf(UserRole.OWNER, UserRole.OPERATIONAL_ADMIN, UserRole.FRONT_OFFICE, UserRole.DIVISION_MANAGER),
            anyDir
        )
    }

    @Test
    fun instructorLeaderHasProvinceWideAcademicScope_regularInstructorDoesNot() {
        assertTrue(UserRole.INSTRUCTOR_LEADER.hasProvinceWideAcademicScope)
        assertFalse(UserRole.INSTRUCTOR.hasProvinceWideAcademicScope)
    }

    @Test
    fun makerChecker_blocksSelfApprovalOnMissingClockOut() {
        val repo = PortalRepository()
        val budiMissingLog = repo.staffTimeLogs.first { it.staffUid == "usr_budi" && it.isMissingClockOut }

        // Employee tries to fix their own missed Clock-Out -> MUST be blocked
        val selfFixAllowed = repo.resolveMissingClockOut(
            logId = budiMissingLog.id,
            resolvedClockOutTime = "17:00 WITA",
            actorUid = "usr_budi",
            actorName = "Budianto Latif"
        )
        assertFalse("Self-approval MUST be blocked by Maker-Checker rule", selfFixAllowed)

        // Independent Operational Admin fixes Budianto's missed Clock-Out -> MUST succeed + write Audit Log
        val auditCountBefore = repo.auditLogs.size
        val adminFixAllowed = repo.resolveMissingClockOut(
            logId = budiMissingLog.id,
            resolvedClockOutTime = "17:00 WITA",
            actorUid = "usr_siti",
            actorName = "Siti Rahmawati (Operational Admin)"
        )
        assertTrue("Independent admin fix should succeed", adminFixAllowed)
        assertEquals(auditCountBefore + 1, repo.auditLogs.size)
    }

    @Test
    fun kioskTwoMinuteDuplicateGuard_ignoresAccidentalDoubleScan() {
        val repo = PortalRepository()
        val badge = "MLB-9Q4L-3D7K" // Nadia Yunus (Student)
        val t0 = 1_700_000_000_000L

        val first = repo.scanBadgeAtKiosk(
            badgeToken = badge,
            kioskBranch = Branch.KOTA_GORONTALO,
            punchMode = KioskPunchMode.CLOCK_IN,
            scope = CheckInScope.BRANCH_ARRIVAL,
            nowMillis = t0
        )
        assertTrue(first.confirmation.success)
        assertFalse(first.confirmation.isDuplicateIgnored)
        assertTrue("Student scan must populate scannedStudentRecord", first.scannedStudentRecord != null)
        assertTrue("Student scan must NOT populate scannedStaffTimeLog", first.scannedStaffTimeLog == null)

        // Scan again 30 seconds later -> safely ignored
        val second = repo.scanBadgeAtKiosk(
            badgeToken = badge,
            kioskBranch = Branch.KOTA_GORONTALO,
            punchMode = KioskPunchMode.CLOCK_IN,
            scope = CheckInScope.BRANCH_ARRIVAL,
            nowMillis = t0 + 30_000L
        )
        assertTrue(second.confirmation.success)
        assertTrue("Duplicate scan within 2 minutes must be ignored", second.confirmation.isDuplicateIgnored)
        assertTrue("Duplicate scan must NOT emit any record to sync", second.scannedStudentRecord == null && second.scannedStaffTimeLog == null)
    }

    @Test
    fun deterministicDailyTimecardId_preventsDuplicateOpenShiftsAndFlagsClockOutAsUpdate() {
        val repo = PortalRepository()
        val staffBadge = "MLB-4M8R-9N1C" // Dedi Hamzah (Front Office)
        val t0 = 1_700_000_000_000L

        val clockIn = repo.scanBadgeAtKiosk(staffBadge, Branch.KOTA_GORONTALO, KioskPunchMode.CLOCK_IN, CheckInScope.BRANCH_ARRIVAL, t0)
        assertTrue("Staff Clock-In must populate scannedStaffTimeLog", clockIn.scannedStaffTimeLog != null)
        assertTrue("Staff scan must NOT populate scannedStudentRecord", clockIn.scannedStudentRecord == null)
        assertFalse("First Clock-In of day must be create (isStaffUpdate == false)", clockIn.isStaffUpdate)

        // Clock out 4 hours later -> updates the SAME daily record instead of creating a second one
        val clockOut = repo.scanBadgeAtKiosk(staffBadge, Branch.KOTA_GORONTALO, KioskPunchMode.CLOCK_OUT, CheckInScope.BRANCH_ARRIVAL, t0 + 4 * 3600_000L)
        assertTrue("Staff Clock-Out must be update (isStaffUpdate == true)", clockOut.isStaffUpdate)

        val dediLogs = repo.staffTimeLogs.filter { it.staffUid == "usr_dedi" }
        assertEquals("Employee should have exactly 1 timecard record for the day", 1, dediLogs.size)
        assertTrue(dediLogs.first().clockOutTime != null)
    }

    @Test
    fun lostBadgeRevokeAndReissue_invalidatesOldBadgeAndLogsAudit() {
        val repo = PortalRepository()
        val oldToken = repo.demoUsers.first { it.uid == "stu_nadia" }.badgeToken
        val auditBefore = repo.auditLogs.size

        val newToken = repo.reissueBadge("stu_nadia", "Siti Rahmawati (Operational Admin)")
        assertTrue(newToken != null && newToken.startsWith("MLB-"))
        assertNotEquals(oldToken, newToken)
        assertEquals(auditBefore + 1, repo.auditLogs.size)

        // Old lost badge must be rejected at Kiosk
        val oldScan = repo.scanBadgeAtKiosk(oldToken, Branch.KOTA_GORONTALO, KioskPunchMode.CLOCK_IN, CheckInScope.BRANCH_ARRIVAL)
        assertFalse("Revoked/old badge token must be rejected", oldScan.confirmation.success)
    }

    @Test
    fun kioskPinFormatValidation_requiresExactlyFourDigits() {
        fun isValidKioskPin(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }
        assertTrue(isValidKioskPin("2026"))
        assertFalse(isValidKioskPin("123"))
        assertFalse(isValidKioskPin("12345"))
        assertFalse(isValidKioskPin("12ab"))
    }

    @Test
    fun printableBadgeFilename_isSafeAndEndsWithPng() {
        val repo = PortalRepository()
        val sample = repo.demoUsers.first { it.uid == "stu_aisyah" }
        val fileName = BadgeCardExporter.buildSafeBadgeFilename(sample)
        assertEquals("myliberty_badge_aisyah_suleman.png", fileName)
        assertTrue(fileName.endsWith(".png"))
    }

    @Test
    fun witaClock_alwaysResolvesGorontaloDateRegardlessOfDeviceTimezone() {
        // 2026-12-05T16:30:00Z is 23:30 WIB (Dec 5 in Jakarta) but 00:30 WITA (Dec 6 in Gorontalo!)
        val instant = Instant.parse("2026-12-05T16:30:00Z")
        val originalTz = TimeZone.getDefault()
        try {
            // Simulate a phone set to Jakarta (WIB / UTC+7)
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"))
            assertEquals("2026-12-06", WitaClock.todayYmd(instant))
            assertEquals("2026-12-05", WitaClock.yesterdayYmd(instant))
            assertEquals("00:30 WITA", WitaClock.nowTimeLabelWita(instant))

            // Simulate a phone set to UTC
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals("2026-12-06", WitaClock.todayYmd(instant))
            assertEquals("00:30 WITA", WitaClock.nowTimeLabelWita(instant))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun witaClock_todayTimetableDayMapsMonToSatAndDefaultsSundayToMon() {
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"))
            // 2026-12-02 10:00 WITA is Wednesday
            assertEquals("Wed", WitaClock.todayTimetableDay(Instant.parse("2026-12-02T02:00:00Z")))
            // 2026-12-05 10:00 WITA is Saturday
            assertEquals("Sat", WitaClock.todayTimetableDay(Instant.parse("2026-12-05T02:00:00Z")))
            // 2026-12-05 16:30Z is 2026-12-06 00:30 WITA (Sunday -> defaults to Mon)
            assertEquals("Mon", WitaClock.todayTimetableDay(Instant.parse("2026-12-05T16:30:00Z")))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun parentExcuseNotes_enforcesLinkedParentAndMakerCheckerNoSelfApproval() {
        val repo = PortalRepository()
        val rina = repo.demoUsers.first { it.uid == "usr_rina" } // Linked to stu_aisyah
        val dedi = repo.demoUsers.first { it.uid == "usr_dedi" } // NOT linked to stu_aisyah

        // Unlinked user cannot submit excuse note for Aisyah
        assertTrue(repo.submitExcuseRequest(dedi, "stu_aisyah", "2026-12-05", "Test") == null)

        // Linked parent CAN submit
        val req = repo.submitExcuseRequest(rina, "stu_aisyah", "2026-12-05", "Dental checkup")
        assertTrue(req != null)

        // Self-approval by parent (Rina) MUST be blocked
        assertFalse(repo.reviewExcuseRequest(req!!.id, true, "usr_rina", "Rina Suleman", actor = rina))

        // Pure HR Operational Admin (Siti) MUST be blocked from reviewing Parent Excuses
        val siti = repo.demoUsers.first { it.uid == "usr_siti" }
        assertFalse(repo.reviewExcuseRequest(req.id, true, siti.uid, siti.displayName, actor = siti))

        // Independent Front Office (Dedi) CAN approve and appends Audit Log
        val auditBefore = repo.auditLogs.size
        assertTrue(repo.reviewExcuseRequest(req.id, true, dedi.uid, dedi.displayName, actor = dedi))
        assertEquals(auditBefore + 1, repo.auditLogs.size)
    }

    @Test
    fun csvExporter_escapesQuotesAndPreventsFormulaInjection() {
        assertEquals("\"'=SUM(A1:A2)\"", AttendanceCsvExporter.escapeCsvCell("=SUM(A1:A2)"))
        assertEquals("\"Rina, \"\"Lead\"\"\"", AttendanceCsvExporter.escapeCsvCell("Rina, \"Lead\""))
        val repo = PortalRepository()
        val studentCsv = AttendanceCsvExporter.buildStudentAttendanceCsv(repo.studentAttendance)
        assertTrue(studentCsv.contains("\"Student Name\""))
        assertTrue(studentCsv.contains("\"Nadia Yunus\""))
    }

    @Test
    fun unifiedMultiRoleUser_combinesCapabilitiesWithoutRoleSwitching() {
        val repo = PortalRepository()
        val rina = repo.demoUsers.first { it.uid == "usr_rina" } // Instructor + Operational Leader + Parent
        assertTrue(rina.canUseInstructorAi)
        assertTrue(rina.canOperateKiosk)
        assertTrue(rina.canTakeClassRollCall)
        assertTrue(rina.isParent)
        assertFalse("Instructor + Operational Leader must NOT inherit Owner/Operational Admin directory authority", rina.canManageDirectory)
    }

    @Test
    fun addPerson_withAllSixBranchesAssignsAllSixGorontaloBranches() {
        val repo = PortalRepository()
        val created = repo.addPerson(
            displayName = "Lead Province Instructor",
            email = "lead.province@myliberty.sch.id",
            roles = listOf(UserRole.INSTRUCTOR_LEADER),
            branches = Branch.entries,
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = "Kifry Hulalata (Owner)"
        )
        assertEquals(6, created.allBranches.size)
        assertTrue(created.hasProvinceWideAcademicScope)
    }

    @Test
    fun studentLevelPromotion_advancesCourseStudentToEpicAndBlocksKidsDivision() {
        val repo = PortalRepository()
        // Nadia Yunus starts at Master -> Grand Master -> Epic -> null (max rank)
        val auditBefore = repo.auditLogs.size
        val toGm = repo.promoteStudentLevel("stu_nadia", "Kifry Hulalata (Owner)")
        assertEquals(AcademicLevel.GRAND_MASTER, toGm?.academicLevel)
        val toEpic = repo.promoteStudentLevel("stu_nadia", "Kifry Hulalata (Owner)")
        assertEquals(AcademicLevel.EPIC, toEpic?.academicLevel)
        val beyondEpic = repo.promoteStudentLevel("stu_nadia", "Kifry Hulalata (Owner)")
        assertTrue("Cannot promote past Epic", beyondEpic == null)
        assertEquals(auditBefore + 2, repo.auditLogs.size)

        // Kids Division student (Aisyah) has no Warrior-Epic level -> must return null
        val kidsPromo = repo.promoteStudentLevel("stu_aisyah", "Kifry Hulalata (Owner)")
        assertTrue("Kids Division students do not use Warrior-Epic levels", kidsPromo == null)
    }

    @Test
    fun classRollCall_matchesClassRosterAndPreventsDuplicateDailyRecords() {
        val repo = PortalRepository()
        val masterClass = repo.timetableEntries.first { it.id == "tt_2" } // English Course - Master (Sophomore)
        val roster = repo.getStudentsForClass(masterClass)
        assertTrue("Nadia Yunus (Master Sophomore) must appear in tt_2 roster", roster.any { it.uid == "stu_nadia" })
        assertFalse("Aisyah (Kindergarten A) must NOT appear in English Master roster", roster.any { it.uid == "stu_aisyah" })

        val first = repo.markClassRollCall(masterClass, "stu_nadia", AttendanceStatus.PRESENT, "Rina Suleman")
        assertTrue(first != null && first.second == false)
        assertEquals(CheckInScope.CLASSROOM, first!!.first.scope)

        // Second tap updates the SAME deterministic record (isUpdate == true) and logs Audit entry
        val auditBefore = repo.auditLogs.size
        val second = repo.markClassRollCall(masterClass, "stu_nadia", AttendanceStatus.LATE, "Rina Suleman")
        assertTrue(second != null && second.second == true)
        assertEquals(first.first.id, second!!.first.id)
        assertEquals(AttendanceStatus.LATE, second.first.status)
        assertEquals(auditBefore + 1, repo.auditLogs.size)
    }

    @Test
    fun editAndDeactivatePerson_enforcesAuthorityAndBlocksKioskAndRollCall() {
        val repo = PortalRepository()
        val auditBefore = repo.auditLogs.size

        // Operational Admin must NOT be able to edit an Executive or grant an Executive role
        val blockedEditExec = repo.updatePerson(
            targetUid = "usr_owner",
            displayName = "Tampered Owner",
            email = "owner@myliberty.sch.id",
            roles = listOf(UserRole.OWNER),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorUid = "usr_op_admin",
            actorIsOwner = false,
            actorName = "Op Admin"
        )
        assertTrue("Operational Admin cannot edit an Executive", blockedEditExec == null)

        val blockedGrantExec = repo.updatePerson(
            targetUid = "usr_rina",
            displayName = "Rina Suleman",
            email = "rina@myliberty.sch.id",
            roles = listOf(UserRole.DIRECTOR),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorUid = "usr_op_admin",
            actorIsOwner = false,
            actorName = "Op Admin"
        )
        assertTrue("Operational Admin cannot grant Executive role", blockedGrantExec == null)

        // Owner CAN edit a person's name, roles, and branches
        val edited = repo.updatePerson(
            targetUid = "usr_rina",
            displayName = "Rina Suleman Updated",
            email = "rina@myliberty.sch.id",
            roles = listOf(UserRole.INSTRUCTOR_LEADER, UserRole.PARENT),
            branches = Branch.entries,
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorUid = "usr_owner",
            actorIsOwner = true,
            actorName = "Kifry Hulalata (Owner)"
        )
        assertTrue(edited != null)
        assertEquals("Rina Suleman Updated", edited!!.displayName)
        assertEquals(6, edited.allBranches.size)

        // Self-deactivation must be blocked
        val selfDeactivate = repo.setPersonActiveStatus(
            targetUid = "usr_owner",
            active = false,
            actorUid = "usr_owner",
            actorIsOwner = true,
            actorName = "Kifry Hulalata (Owner)"
        )
        assertTrue("Self-deactivation must be blocked", selfDeactivate == null)

        // Deactivating a student blocks Kiosk scan AND hides them from active Roll Call
        val deactivated = repo.setPersonActiveStatus(
            targetUid = "stu_nadia",
            active = false,
            actorUid = "usr_owner",
            actorIsOwner = true,
            actorName = "Kifry Hulalata (Owner)"
        )
        assertTrue(deactivated != null && !deactivated.badgeActive)
        val kioskAttempt = repo.scanBadgeAtKiosk(
            badgeToken = deactivated!!.badgeToken,
            kioskBranch = Branch.KOTA_GORONTALO,
            punchMode = KioskPunchMode.CLOCK_IN,
            scope = CheckInScope.BRANCH_ARRIVAL
        )
        assertFalse("Deactivated badge must be rejected at Kiosk", kioskAttempt.confirmation.success)
        val masterClass = repo.timetableEntries.first { it.id == "tt_2" }
        assertFalse(
            "Deactivated student must not appear in active classroom roll call",
            repo.getStudentsForClass(masterClass).any { it.uid == "stu_nadia" }
        )

        // Reactivating restores active status and logs Audit entries
        val reactivated = repo.setPersonActiveStatus(
            targetUid = "stu_nadia",
            active = true,
            actorUid = "usr_owner",
            actorIsOwner = true,
            actorName = "Kifry Hulalata (Owner)"
        )
        assertTrue(reactivated != null && reactivated.badgeActive)
        assertEquals(auditBefore + 3, repo.auditLogs.size)
    }

    @Test
    fun editAndDeleteTimetable_updatesAndRemovesClassWithAuditLog() {
        val repo = PortalRepository()
        val auditBefore = repo.auditLogs.size
        val updated = repo.updateTimetableEntry(
            entryId = "tt_3",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "English Course — Master Evening",
            room = "Room 204",
            instructorName = "Rina Suleman",
            dayOfWeek = "Wed",
            startTime = "16:30",
            endTime = "18:00",
            ageGroup = AgeGroup.SOPHOMORE,
            academicLevel = AcademicLevel.MASTER,
            actorName = "Kifry Hulalata (Owner)"
        )
        assertTrue(updated != null)
        assertEquals("English Course — Master Evening", updated!!.className)
        assertEquals("Wed", updated.dayOfWeek)
        assertEquals("16:30", updated.startTime)

        val removed = repo.deleteTimetableEntry("tt_3", "Kifry Hulalata (Owner)")
        assertTrue(removed != null)
        assertFalse(repo.timetableEntries.any { it.id == "tt_3" })
        assertEquals(auditBefore + 2, repo.auditLogs.size)
    }

    @Test
    fun payrollSummaryCalculator_computesStaffHoursStudentRateAndCsv() {
        assertEquals(510L, PayrollSummaryCalculator.parseWorkedMinutes("08:00 WITA", "16:30 WITA"))
        assertEquals(0L, PayrollSummaryCalculator.parseWorkedMinutes("08:00 WITA", null))
        assertEquals(0L, PayrollSummaryCalculator.parseWorkedMinutes("Missing", "17:00 WITA"))
        assertEquals("8.5 hrs", PayrollSummaryCalculator.formatHours(510L))
        assertEquals("8 hrs", PayrollSummaryCalculator.formatHours(480L))

        val students = listOf(
            StudentAttendanceRecord("s1", "u1", "Nadia", Branch.KOTA_GORONTALO, "English Master", "2026-12-03", "14:00 WITA", AttendanceStatus.PRESENT, CheckInScope.CLASSROOM, "Rina"),
            StudentAttendanceRecord("s2", "u2", "Aisyah", Branch.KOTA_GORONTALO, "Kids A", "2026-12-04", "08:15 WITA", AttendanceStatus.LATE, CheckInScope.BRANCH_ARRIVAL, "Kiosk"),
            StudentAttendanceRecord("s3", "u3", "Budi", Branch.KAB_GORONTALO, "English Warrior", "2026-12-05", "14:00 WITA", AttendanceStatus.ABSENT, CheckInScope.CLASSROOM, "Rina"),
            StudentAttendanceRecord("s4", "u4", "Old Month", Branch.KOTA_GORONTALO, "English Master", "2026-11-20", "14:00 WITA", AttendanceStatus.PRESENT, CheckInScope.CLASSROOM, "Rina")
        )
        val staff = listOf(
            StaffTimeLog("l1", "st1", "Rina Suleman", "Instructor", Branch.KOTA_GORONTALO, "2026-12-03", "08:00 WITA", "16:30 WITA"),
            StaffTimeLog("l2", "st1", "Rina Suleman", "Instructor", Branch.KOTA_GORONTALO, "2026-12-04", "08:00 WITA", null),
            StaffTimeLog("l3", "st2", "Dewi", "Front Office", Branch.KAB_GORONTALO, "2026-12-05", "09:00 WITA", "17:00 WITA")
        )

        val monthSummary = PayrollSummaryCalculator.summarize(
            period = ReportPeriod.THIS_MONTH,
            branchFilter = null,
            studentRecords = students,
            staffLogs = staff,
            todayYmd = "2026-12-06"
        )
        // Old November record excluded; 3 December student records (1 Present + 1 Late + 1 Absent = 66%)
        assertEquals(3, monthSummary.filteredStudentRecords.size)
        assertEquals(66, monthSummary.studentAttendanceRatePercent)
        // Staff hours: Rina 8.5 hrs + Dewi 8 hrs = 16.5 hrs (990 mins), 1 missing clock-out
        assertEquals(990L, monthSummary.totalStaffMinutes)
        assertEquals(1, monthSummary.totalMissingClockOuts)
        assertEquals(2, monthSummary.branchSummaries.size)

        val csv = AttendanceCsvExporter.buildPayrollSummaryCsv(monthSummary)
        assertTrue(csv.contains("\"This Month\""))
        assertTrue(csv.contains("\"Rina Suleman\""))
        assertTrue(csv.contains("\"8.5 hrs\""))
        assertTrue(csv.contains("\"Kota Gorontalo\""))
    }

    @Test
    fun announcements_restrictedStrictlyToOwnerAndBranchScopedFrontOffice() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val opAdmin = repo.demoUsers.first { UserRole.OPERATIONAL_ADMIN in it.allRoles && !it.isOwner }
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles }

        // Operational Admin & Student must be BLOCKED from posting announcements
        assertFalse(opAdmin.canPostAnnouncements)
        assertFalse(student.canPostAnnouncements)
        assertTrue(repo.postAnnouncement("Blocked", "No access", Branch.KOTA_GORONTALO.id, false, opAdmin) == null)

        // Front Office CAN post to their assigned branch, CANNOT post to "all" or another branch
        assertTrue(frontOffice.canPostAnnouncements)
        val foAllBlocked = repo.postAnnouncement("Province Notice", "Body", "all", false, frontOffice)
        assertTrue("Front Office must NOT post province-wide ('all')", foAllBlocked == null)
        val foOtherBranchBlocked = repo.postAnnouncement("Other Branch", "Body", Branch.KAB_BOALEMO.id, false, frontOffice)
        assertTrue("Front Office must NOT post to unassigned branch", foOtherBranchBlocked == null)
        val foOwnBranch = repo.postAnnouncement("Front Desk Notice", "Bring badge tomorrow", Branch.KOTA_GORONTALO.id, false, frontOffice)
        assertTrue("Front Office MUST be able to post to own branch", foOwnBranch != null)

        // Owner CAN post to "all" (All 6 Gorontalo Branches) and delete any notice
        val ownerAll = repo.postAnnouncement("Holiday Schedule", "Closed next Monday", "all", true, owner)
        assertTrue(ownerAll != null && ownerAll.branchLabel == "All 6 Gorontalo Branches")
        assertTrue("Front Office must NOT delete Owner's 'all' notice", repo.deleteAnnouncement(ownerAll!!.id, frontOffice) == null)
        assertTrue(repo.deleteAnnouncement(ownerAll.id, owner) != null)
        assertTrue(repo.deleteAnnouncement(foOwnBranch!!.id, frontOffice) != null)
    }

    @Test
    fun rosterCsvImporter_parsesValidRowsSkipsDuplicatesAndEnforcesGovernance() {
        val sampleCsv = RosterCsvImporter.buildSampleTemplateCsv()
        val parsed = RosterCsvImporter.parseRosterCsv(
            csvText = sampleCsv,
            isOwner = true,
            allowedBranches = Branch.entries,
            existingEmails = setOf("nadia.putri@myliberty.sch.id")
        )
        // 4 rows in template: 1 skipped as duplicate email -> 3 valid
        assertEquals(3, parsed.validRows.size)
        assertEquals(1, parsed.skippedReasons.size)
        val kidsRow = parsed.validRows.first { it.displayName == "Aisyah Rahman" }
        assertEquals(Division.KIDS_DIVISION, kidsRow.studentDivision)
        assertEquals(AgeGroup.KINDERGARTEN_A, kidsRow.ageGroup)
        assertTrue("Kids Division student has no Warrior-Epic level", kidsRow.academicLevel == null)

        // Operational Admin must be blocked from importing Executive roles or other branches
        val restrictedCsv = """
            Full Name,Email,Role,Branch,Division,Age Group,Academic Level
            Fake Director,fake.dir@myliberty.sch.id,Director,Kota Gorontalo,,,
            Boalemo Student,boalemo@myliberty.sch.id,Student,Kabupaten Boalemo,English Course,Freshman,Warrior
            "Putri, Multi",multi@myliberty.sch.id,Instructor; Parent,Kota Gorontalo,,,
        """.trimIndent()
        val opParsed = RosterCsvImporter.parseRosterCsv(
            csvText = restrictedCsv,
            isOwner = false,
            allowedBranches = listOf(Branch.KOTA_GORONTALO),
            existingEmails = emptySet()
        )
        assertEquals(1, opParsed.validRows.size)
        assertEquals(2, opParsed.skippedReasons.size)
        assertEquals("Putri, Multi", opParsed.validRows.first().displayName)
        assertEquals(setOf(UserRole.INSTRUCTOR, UserRole.PARENT), opParsed.validRows.first().roles.toSet())
    }

    @Test
    fun offlinePortalCache_roundTripsTimetablesAndMultiLineAnnouncements() {
        val repo = PortalRepository()
        val encodedTt = OfflinePortalCache.serializeTimetables(repo.timetableEntries)
        val decodedTt = OfflinePortalCache.deserializeTimetables(encodedTt)
        assertEquals(repo.timetableEntries.size, decodedTt.size)
        assertEquals(repo.timetableEntries.first().className, decodedTt.first().className)
        assertEquals(repo.timetableEntries.first().academicLevel, decodedTt.first().academicLevel)

        val notices = listOf(
            BranchAnnouncement(
                id = "ann_multi",
                title = "Exam Week\tSchedule",
                body = "Line 1: Bring badge\nLine 2: Arrive 15 min early\\nNote",
                branchId = "all",
                pinned = true,
                authorUid = "usr_owner",
                authorName = "Owner",
                createdAtLabel = "2026-12-06 12:30 WITA"
            )
        )
        val encodedAnn = OfflinePortalCache.serializeAnnouncements(notices)
        val decodedAnn = OfflinePortalCache.deserializeAnnouncements(encodedAnn)
        assertEquals(1, decodedAnn.size)
        assertEquals(notices.first(), decodedAnn.first())
    }

    @Test
    fun resolveMissingClockOut_validatesCustomTimeRecordsReasonAndUpdatesPayrollHours() {
        val repo = PortalRepository()
        val missingLog = repo.staffTimeLogs.first { it.isMissingClockOut }

        // Invalid time format must be rejected
        assertFalse(
            repo.resolveMissingClockOut(
                logId = missingLog.id,
                resolvedClockOutTime = "25:99",
                actorUid = "usr_owner",
                actorName = "Owner",
                reason = "Test"
            )
        )

        // Valid custom 24h time normalizes to "HH:mm WITA" and records custom reason in timecard + Audit Log
        val ok = repo.resolveMissingClockOut(
            logId = missingLog.id,
            resolvedClockOutTime = "15:30",
            actorUid = "usr_owner",
            actorName = "Kifry Hulalata (Owner)",
            reason = "Left early for doctor visit"
        )
        assertTrue(ok)
        val updated = repo.staffTimeLogs.first { it.id == missingLog.id }
        assertEquals("15:30 WITA", updated.clockOutTime)
        assertTrue(updated.note?.contains("Left early for doctor visit") == true)
        assertEquals("Left early for doctor visit", repo.auditLogs.first().reason)
    }

    @Test
    fun unlinkGuardianFromStudent_removesAccessAndLogsAudit() {
        val repo = PortalRepository()
        val auditBefore = repo.auditLogs.size
        val result = repo.unlinkGuardianFromStudent("usr_rina", "stu_aisyah", "Kifry Hulalata (Owner)")
        assertTrue(result != null)
        assertFalse("stu_aisyah" in result!!.first.linkedStudentIds)
        assertEquals(auditBefore + 1, repo.auditLogs.size)
        assertEquals("Guardian Link Removed", repo.auditLogs.first().action)
        // Once unlinked, parent can no longer submit excuse notes for that child
        assertTrue(
            repo.submitExcuseRequest(result.first, "stu_aisyah", "2026-12-06", "Sick") == null
        )
    }

    @Test
    fun studentIntake_enforcesDirectoryAuthorityDuplicateCheckAndArchiveRestore() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles }

        // Student CANNOT submit intake; Front Office CAN submit for own branch
        assertTrue(
            repo.submitStudentApplication(
                "Unauthorized", "no@test.com", "", "", Branch.KOTA_GORONTALO,
                Division.ENGLISH_COURSE, AgeGroup.FRESHMAN, AcademicLevel.WARRIOR, "", student
            ) == null
        )
        val created = repo.submitStudentApplication(
            studentName = "Salsa Intake",
            studentEmail = "salsa.intake@example.com",
            parentName = "Ibu Salsa",
            parentPhone = "081234567890",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            notes = "Walk-in",
            author = frontOffice
        )
        assertTrue(created != null && created.status == ApplicationStatus.PENDING)

        // Front Office CANNOT approve/enroll into /users (Strict Directory Authority)
        assertTrue(
            repo.approveStudentApplication(
                created!!.id, Division.ENGLISH_COURSE, AgeGroup.FRESHMAN, AcademicLevel.ELITE,
                PaymentPlan.MONTHLY, true, frontOffice
            ) == null
        )

        // Front Office CAN archive & restore
        val archived = repo.archiveStudentApplication(created.id, "Waiting for schedule", frontOffice)
        assertEquals(ApplicationStatus.ARCHIVED, archived?.status)
        val restored = repo.restoreStudentApplication(created.id, frontOffice)
        assertEquals(ApplicationStatus.PENDING, restored?.status)

        // Owner CAN approve -> creates Student + Parent + Guardian Link + QR Badge
        val outcome = repo.approveStudentApplication(
            created.id, Division.ENGLISH_COURSE, AgeGroup.FRESHMAN, AcademicLevel.ELITE,
            PaymentPlan.PER_TERM, true, owner
        )
        assertTrue(outcome != null)
        assertEquals(ApplicationStatus.APPROVED, outcome!!.application.status)
        assertEquals(AcademicLevel.ELITE, outcome.enrolledStudent.academicLevel)
        val createdParent = outcome.createdParent
        assertTrue(createdParent != null && outcome.enrolledStudent.uid in createdParent.linkedStudentIds)
    }

    @Test
    fun tuitionPayments_strictlyOwnerAndBranchFrontOffice_blocksOperationalAdmin() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val opAdmin = repo.demoUsers.first { UserRole.OPERATIONAL_ADMIN in it.allRoles }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val student = repo.demoUsers.first { it.uid == "stu_nadia" }

        // Operational Admin is EXPLICITLY EXCLUDED from recording tuition payments
        assertFalse("Operational Admin must NOT have canManageTuition", opAdmin.canManageTuition)
        assertFalse("Operational Admin must NOT see Tuition dashboard", opAdmin.canViewTuitionDashboard)
        assertTrue(
            repo.recordTuitionPayment(
                studentUid = student.uid,
                periodLabel = "January 2027",
                paymentPlan = PaymentPlan.MONTHLY,
                method = PaymentMethod.CASH,
                amountDueIdr = 350_000L,
                amountPaidIdr = 350_000L,
                parentPhone = "081234567890",
                note = "Blocked ops attempt",
                actor = opAdmin
            ) == null
        )

        // Front Office CAN record for own branch (Kota Gorontalo) -> status auto-computes PARTIAL
        val partial = repo.recordTuitionPayment(
            studentUid = student.uid,
            periodLabel = "January 2027",
            paymentPlan = PaymentPlan.MONTHLY,
            method = PaymentMethod.QRIS,
            amountDueIdr = 350_000L,
            amountPaidIdr = 200_000L,
            parentPhone = "0812-3456-7890",
            note = "First installment",
            actor = frontOffice
        )
        assertTrue(partial != null)
        assertEquals(TuitionStatus.PARTIAL, partial!!.status)
        assertEquals(150_000L, partial.amountDueIdr - partial.amountPaidIdr)

        // Front Office is BLOCKED from recording for another Gorontalo branch
        val otherBranchStudent = repo.addPerson(
            displayName = "Boalemo Student",
            email = "boalemo.student@example.com",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KAB_BOALEMO),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        assertTrue(
            repo.recordTuitionPayment(
                studentUid = otherBranchStudent.uid,
                periodLabel = "January 2027",
                paymentPlan = PaymentPlan.MONTHLY,
                method = PaymentMethod.CASH,
                amountDueIdr = 350_000L,
                amountPaidIdr = 350_000L,
                parentPhone = "",
                note = "",
                actor = frontOffice
            ) == null
        )

        // Owner CAN record across any of the 6 Gorontalo branches -> status auto-computes PAID
        val paid = repo.recordTuitionPayment(
            studentUid = otherBranchStudent.uid,
            periodLabel = "January 2027",
            paymentPlan = PaymentPlan.PER_TERM,
            method = PaymentMethod.BANK_TRANSFER,
            amountDueIdr = 1_000_000L,
            amountPaidIdr = 1_000_000L,
            parentPhone = "081234567890",
            note = "Paid in full",
            actor = owner
        )
        assertTrue(paid != null && paid.status == TuitionStatus.PAID)

        // Formatter verifies IDR, WhatsApp number normalization, Receipt text, and CSV
        assertEquals("Rp 350.000", TuitionReceiptFormatter.formatIdr(350_000L))
        assertEquals("6281234567890", TuitionReceiptFormatter.normalizeWhatsAppNumber("0812-3456-7890"))
        val waText = TuitionReceiptFormatter.buildWhatsAppReceiptMessage(partial)
        assertTrue(waText.contains("MY LIBERTY INTERNATIONAL ENGLISH SCHOOL"))
        assertTrue(waText.contains("Rp 200.000"))
        assertTrue(waText.contains("Rp 150.000"))
        val csv = TuitionReceiptFormatter.buildTuitionPaymentsCsv(listOf(partial, paid!!))
        assertTrue(csv.contains("\"Receipt No\""))
        assertTrue(csv.contains("\"Nadia Yunus\""))
    }

    @Test
    fun studentProgressAndAtRiskAnalyzer_enforcesInstructorAuthorityAndFlagsLowScoresOrAttendance() {
        val repo = PortalRepository()
        val instructor = repo.demoUsers.first { it.uid == "usr_rina" }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val student = repo.demoUsers.first { it.uid == "stu_nadia" }

        // Front Office CANNOT record academic progress reports
        assertFalse(frontOffice.canRecordProgressReport)
        assertTrue(
            repo.recordProgressReport(
                studentUid = student.uid,
                termLabel = "Term 1 · 2027",
                speakingScore = 80,
                listeningScore = 80,
                readingScore = 80,
                writingScore = 80,
                teacherNote = "Blocked",
                actor = frontOffice
            ) == null
        )

        // Instructor CAN record for own branch; overall auto-calculates & promotionReady triggers at >= 70%
        val report = repo.recordProgressReport(
            studentUid = student.uid,
            termLabel = "Term 1 · 2027",
            speakingScore = 76,
            listeningScore = 80,
            readingScore = 74,
            writingScore = 70,
            teacherNote = "Great progress in reading comprehension.",
            actor = instructor
        )
        assertTrue(report != null)
        assertEquals(75, report!!.overallScore)
        assertTrue(report.promotionReady)

        // Share message contains student name, scores, and MY LIBERTY header
        val shareText = StudentProgressAnalyzer.buildParentShareMessage(report)
        assertTrue(shareText.contains("MY LIBERTY INTERNATIONAL ENGLISH SCHOOL"))
        assertTrue(shareText.contains("Nadia Yunus"))
        assertTrue(shareText.contains("Overall Average:* 75%"))

        // Low score (< 65%) automatically flags student as At-Risk
        val lowReport = repo.recordProgressReport(
            studentUid = student.uid,
            termLabel = "Term 2 · 2027",
            speakingScore = 55,
            listeningScore = 60,
            readingScore = 58,
            writingScore = 59,
            teacherNote = "Needs extra speaking drills",
            actor = instructor
        )
        assertTrue(lowReport != null && !lowReport.promotionReady)
        val alerts = StudentProgressAnalyzer.evaluateAtRiskStudents(
            users = repo.demoUsers,
            attendanceRecords = repo.studentAttendance,
            progressReports = repo.progressReports,
            todayYmd = WitaClock.todayYmd()
        )
        assertTrue(
            "Student with latest score < 65% must be flagged At-Risk",
            alerts.any { it.student.uid == student.uid && it.reasons.any { r -> r.contains("Low academic score") } }
        )
    }

    @Test
    fun executiveBranchCockpit_coversAllSixEqualBranchesAndExcludesOperationalLeader() {
        // Strictly Owner, Director, Vice Director — Operational Leader MUST be excluded
        assertTrue(UserRole.OWNER.canViewAllBranches)
        assertTrue(UserRole.DIRECTOR.canViewAllBranches)
        assertTrue(UserRole.VICE_DIRECTOR.canViewAllBranches)
        assertFalse(
            "Operational Leader must be excluded from Executive 6-Branch Cockpit",
            UserRole.OPERATIONAL_LEADER.canViewAllBranches
        )

        val repo = PortalRepository()
        val summary = ExecutiveBranchMetricsCalculator.calculate(
            users = repo.demoUsers,
            studentAttendance = repo.studentAttendance,
            staffTimeLogs = repo.staffTimeLogs,
            studentApplications = repo.studentApplications,
            excuseRequests = repo.excuseRequests,
            tuitionPayments = repo.tuitionPayments,
            progressReports = repo.progressReports,
            todayYmd = WitaClock.todayYmd()
        )
        assertEquals(6, summary.branchSnapshots.size)
        val kota = summary.branchSnapshots.first { it.branch == Branch.KOTA_GORONTALO }
        assertTrue("Kota Gorontalo pilot should have active students", kota.activeStudents >= 2)
        assertTrue("Kota Gorontalo pilot should aggregate collected tuition", kota.tuitionCollectedIdr > 0L)
        assertTrue("Bottleneck radar should detect pilot missing clock-out", summary.totalMissingClockOuts >= 1)
        assertTrue("Bottleneck radar should detect pilot pending intake", summary.totalPendingIntake >= 1)
    }

    @Test
    fun addPerson_normalizesEmailToLowercase_andClaimedUidMatchesHistory() {
        val repo = PortalRepository()
        val added = repo.addPerson(
            displayName = "Fajar Ismail",
            email = "  Fajar.Ismail@MyLiberty.SCH.ID ",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = "Owner"
        )
        assertEquals("fajar.ismail@myliberty.sch.id", added.email)
        assertTrue(added.uid.startsWith("usr_"))

        val claimed = added.copy(
            uid = "firebase_uid_fajar_999",
            claimedFromUid = added.uid
        )
        assertTrue(claimed.matchesUid("firebase_uid_fajar_999"))
        assertTrue(claimed.matchesUid(added.uid))
        assertFalse(claimed.matchesUid("usr_someone_else"))
    }

    @Test
    fun liveSessionResetAndEmptyCloudSnapshot_neverLeavePilotDemoDataBehind() {
        val repo = PortalRepository()
        assertTrue("Seed repo starts with demo tuition receipts", repo.tuitionPayments.isNotEmpty())
        val liveOwner = repo.demoUsers.first { it.isOwner }.copy(uid = "live_owner_uid")

        // Clearing for live session immediately removes fake demo data
        repo.clearForLiveSession(liveOwner)
        assertEquals(1, repo.demoUsers.size)
        assertTrue(repo.tuitionPayments.isEmpty())
        assertTrue(repo.studentAttendance.isEmpty())
        assertTrue(repo.studentApplications.isEmpty())

        // Empty live cloud snapshot keeps empty lists clean (never restores demo records)
        repo.applyCloudSnapshot(
            CloudSnapshot(
                users = listOf(liveOwner),
                timetables = emptyList(),
                studentAttendance = emptyList(),
                staffTimeLogs = emptyList(),
                auditLogs = emptyList()
            )
        )
        assertTrue(repo.tuitionPayments.isEmpty())
        assertTrue(repo.announcements.isEmpty())
        assertTrue(repo.progressReports.isEmpty())

        // Sign-out resets cleanly back to PilotSeedData without lingering live records
        repo.resetToPilotSeedData()
        assertTrue(repo.demoUsers.none { it.uid == "live_owner_uid" })
        assertTrue(repo.tuitionPayments.isNotEmpty())
    }

    @Test
    fun kioskStaffPunches_preserveMorningClockInAndTrackExactPunchMode() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val janitor = repo.addPerson(
            displayName = "Pak Hendra (Bone Bolango)",
            email = "hendra.bb@myliberty.sch.id",
            roles = listOf(UserRole.JANITOR),
            branches = listOf(Branch.KAB_BONE_BOLANGO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val baseTime = 1_765_000_000_000L

        val firstIn = repo.scanBadgeAtKiosk(
            badgeToken = janitor.badgeToken,
            kioskBranch = Branch.KAB_BONE_BOLANGO,
            punchMode = KioskPunchMode.CLOCK_IN,
            scope = CheckInScope.BRANCH_ARRIVAL,
            nowMillis = baseTime
        )
        assertTrue(firstIn.confirmation.success)
        assertEquals(KioskPunchMode.CLOCK_IN, firstIn.staffPunchMode)
        assertEquals("kiosk_kab_bone_bolango_fo", firstIn.scannedStaffTimeLog?.kioskDeviceId)
        val originalInTime = firstIn.scannedStaffTimeLog?.clockInTime

        // Second Clock-In after 3 minutes does not corrupt original morning Clock-In and stays CLOCK_IN mode
        val repeatIn = repo.scanBadgeAtKiosk(
            badgeToken = janitor.badgeToken,
            kioskBranch = Branch.KAB_BONE_BOLANGO,
            punchMode = KioskPunchMode.CLOCK_IN,
            scope = CheckInScope.BRANCH_ARRIVAL,
            nowMillis = baseTime + 180_000L
        )
        assertEquals(KioskPunchMode.CLOCK_IN, repeatIn.staffPunchMode)
        assertEquals(originalInTime, repeatIn.scannedStaffTimeLog?.clockInTime)
        assertEquals(null, repeatIn.scannedStaffTimeLog?.clockOutTime)

        // Evening Clock-Out updates only Clock-Out with CLOCK_OUT punch mode
        val clockOut = repo.scanBadgeAtKiosk(
            badgeToken = janitor.badgeToken,
            kioskBranch = Branch.KAB_BONE_BOLANGO,
            punchMode = KioskPunchMode.CLOCK_OUT,
            scope = CheckInScope.BRANCH_ARRIVAL,
            nowMillis = baseTime + 360_000L
        )
        assertEquals(KioskPunchMode.CLOCK_OUT, clockOut.staffPunchMode)
        assertTrue(clockOut.isStaffUpdate)
        assertTrue(clockOut.scannedStaffTimeLog?.clockOutTime != null)
    }

    @Test
    fun claimedStudentProfile_preservesParentLinkingExcusesAndLatestProgressAtRiskOrder() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }

        val placeholderStudent = repo.addPerson(
            displayName = "Rafi Pratama",
            email = "rafi.pratama@example.com",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KAB_GORONTALO),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        val parent = repo.addPerson(
            displayName = "Ibu Rafi",
            email = "ibu.rafi@example.com",
            roles = listOf(UserRole.PARENT),
            branches = listOf(Branch.KAB_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val linkedParent = repo.linkGuardianToStudent(parent.uid, placeholderStudent.uid, owner.displayName)!!.first

        // Simulate student claiming their pre-created usr_* profile on first Google Sign-In
        val claimedStudent = placeholderStudent.copy(
            uid = "fb_rafi_live_uid",
            claimedFromUid = placeholderStudent.uid
        )
        val stuIdx = repo.demoUsers.indexOfFirst { it.uid == placeholderStudent.uid }
        repo.demoUsers[stuIdx] = claimedStudent

        assertTrue(linkedParent.isLinkedToStudent(claimedStudent))
        val resolvedUids = linkedParent.resolvedLinkedStudentUids(repo.demoUsers)
        assertTrue(placeholderStudent.uid in resolvedUids)
        assertTrue(claimedStudent.uid in resolvedUids)

        // Parent can still submit an excuse note using the student's new live UID
        val excuse = repo.submitExcuseRequest(linkedParent, claimedStudent.uid, WitaClock.todayYmd(), "Family event")
        assertTrue(excuse != null && excuse.studentUid == claimedStudent.uid)

        // At-Risk analyzer matches claimed pre-login records AND selects the newest report by createdAtMillis
        val olderLowReport = StudentProgressReport(
            id = "prg_old",
            studentUid = placeholderStudent.uid,
            studentName = claimedStudent.displayName,
            branch = Branch.KAB_GORONTALO,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.WARRIOR,
            termLabel = "Term 1",
            speakingScore = 50,
            listeningScore = 50,
            readingScore = 50,
            writingScore = 50,
            overallScore = 50,
            promotionReady = false,
            instructorUid = "inst_1",
            instructorName = "Instructor",
            createdAtLabel = "2026-10-01",
            createdAtMillis = 1_000L
        )
        val newerStrongReport = olderLowReport.copy(
            id = "prg_new",
            studentUid = claimedStudent.uid,
            termLabel = "Term 2",
            speakingScore = 88,
            listeningScore = 86,
            readingScore = 84,
            writingScore = 82,
            overallScore = 85,
            promotionReady = true,
            createdAtLabel = "2026-12-01",
            createdAtMillis = 2_000L
        )

        // Even if the older low report appears first in the list, the newer 85% report wins (not flagged At-Risk)
        val alerts = StudentProgressAnalyzer.evaluateAtRiskStudents(
            users = listOf(claimedStudent),
            attendanceRecords = emptyList(),
            progressReports = listOf(olderLowReport, newerStrongReport),
            todayYmd = WitaClock.todayYmd()
        )
        assertTrue("Student improved to 85% in newer report and should not be flagged At-Risk", alerts.isEmpty())
    }

    @Test
    fun classBatchManagement_enforcesOwnerFrontOfficeOpsLeaderAuthorityCapacityTransferAndConflictDetection() {
        // Strictly Owner, Front Office, Operational Leader — Operational Admin excluded from Class Batch writes
        assertTrue(UserRole.OWNER.canManageClasses)
        assertTrue(UserRole.FRONT_OFFICE.canManageClasses)
        assertTrue(UserRole.OPERATIONAL_LEADER.canManageClasses)
        assertFalse("Operational Admin must NOT manage Class Batches", UserRole.OPERATIONAL_ADMIN.canManageClasses)
        assertFalse(UserRole.INSTRUCTOR.canManageClasses)
        assertFalse(UserRole.STUDENT.canManageClasses)

        val repo = PortalRepository()
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val opAdmin = repo.demoUsers.first { UserRole.OPERATIONAL_ADMIN in it.allRoles }
        val nadia = repo.demoUsers.first { it.uid == "stu_nadia" }

        val batchA = repo.addTimetableEntry(
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Warrior Morning Batch",
            room = "Room 301",
            instructorName = "Rina Suleman",
            dayOfWeek = "Fri",
            startTime = "09:00",
            endTime = "10:30",
            ageGroup = nadia.ageGroup,
            academicLevel = nadia.academicLevel,
            actorName = frontOffice.displayName,
            maxCapacity = 1,
            minQuorum = 4,
            status = ClassBatchStatus.OPEN
        )
        val batchB = repo.addTimetableEntry(
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Warrior Overlap Batch",
            room = "Room 301",
            instructorName = "Rina Suleman",
            dayOfWeek = "Fri",
            startTime = "10:00",
            endTime = "11:30",
            ageGroup = nadia.ageGroup,
            academicLevel = nadia.academicLevel,
            actorName = frontOffice.displayName,
            maxCapacity = 10,
            minQuorum = 4,
            status = ClassBatchStatus.OPEN
        )

        // Conflict detector catches BOTH overlapping Room 301 and Instructor Rina Suleman
        val conflicts = ClassScheduleAnalyzer.findScheduleConflicts(listOf(batchA, batchB))
        assertTrue("Must detect Room conflict", conflicts.any { it.type == "Room" && it.resourceName == "Room 301" })
        assertTrue("Must detect Instructor conflict", conflicts.any { it.type == "Instructor" && it.resourceName == "Rina Suleman" })

        // Operational Admin is BLOCKED from enrolling
        assertTrue(repo.enrollStudentInClass(batchA.id, nadia.uid, opAdmin) == null)

        // Front Office CAN enroll -> fills 1/1 seat -> auto-marks FULL, and does NOT overwrite Nadia's Master level
        val enrolledA = repo.enrollStudentInClass(batchA.id, nadia.uid, frontOffice)
        assertTrue(enrolledA != null && enrolledA.status == ClassBatchStatus.FULL)
        assertEquals(AcademicLevel.MASTER, repo.demoUsers.first { it.uid == nadia.uid }.academicLevel)

        // Non-empty batch CANNOT be deleted while student is enrolled
        assertTrue("Must block deleting non-empty batch", repo.deleteTimetableEntry(batchA.id, frontOffice.displayName) == null)

        // Transfer moves Nadia from batchA -> batchB, reopens batchA, and now empty batchA CAN be deleted
        val transferred = repo.transferStudentBetweenClasses(batchA.id, batchB.id, nadia.uid, frontOffice)
        assertTrue(transferred != null)
        assertEquals(0, transferred!!.first.enrolledCount)
        assertEquals(ClassBatchStatus.OPEN, transferred.first.status)
        assertEquals(1, transferred.second.enrolledCount)
        assertTrue(repo.deleteTimetableEntry(batchA.id, frontOffice.displayName) != null)
    }

    @Test
    fun staffTasksAndDirectives_enforcesRoleScopeAndStaffOnlyAccess() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val opLeader = repo.demoUsers.first { UserRole.OPERATIONAL_LEADER in it.allRoles }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles }

        // Executive (Owner) CAN create an ALL-6-branches pinned directive
        val execDirective = repo.createStaffTask(
            actor = owner,
            branch = null,
            title = "Prepare Q1 placement tests",
            details = "All 6 equal Gorontalo branches",
            taskType = StaffTaskType.DIRECTIVE,
            priority = StaffTaskPriority.URGENT,
            isPinned = true,
            assigneeType = StaffTaskAssigneeType.ALL_STAFF,
            assigneeValue = "all",
            assigneeName = "All 6 Branches Staff",
            dueDateWita = WitaClock.todayYmd()
        )
        assertTrue("Owner must be able to create ALL-branches directive", execDirective != null)

        // Branch leader (Operational Leader) CANNOT create an ALL-branches directive, CAN create branch task
        val illegalAll = repo.createStaffTask(
            actor = opLeader,
            branch = null,
            title = "Unauthorized province directive",
            details = "",
            taskType = StaffTaskType.DIRECTIVE,
            priority = StaffTaskPriority.NORMAL,
            isPinned = false,
            assigneeType = StaffTaskAssigneeType.ALL_STAFF,
            assigneeValue = "all",
            assigneeName = "All Staff",
            dueDateWita = null
        )
        assertTrue("Branch leader must NOT create ALL-branches directive", illegalAll == null)

        val branchTask = repo.createStaffTask(
            actor = opLeader,
            branch = Branch.KOTA_GORONTALO,
            title = "Check Front Desk badges",
            details = "Verify spares",
            taskType = StaffTaskType.TASK,
            priority = StaffTaskPriority.HIGH,
            isPinned = false,
            assigneeType = StaffTaskAssigneeType.ROLE,
            assigneeValue = UserRole.FRONT_OFFICE.id,
            assigneeName = UserRole.FRONT_OFFICE.displayName,
            dueDateWita = null
        )
        assertTrue("Branch leader must be able to create branch task", branchTask != null)

        // Non-leader staff (Front Office) CANNOT create or delete tasks, CAN complete assigned task
        val foCreate = repo.createStaffTask(
            actor = frontOffice,
            branch = Branch.KOTA_GORONTALO,
            title = "Front Office unauthorized create",
            details = "",
            taskType = StaffTaskType.TASK,
            priority = StaffTaskPriority.NORMAL,
            isPinned = false,
            assigneeType = StaffTaskAssigneeType.ALL_STAFF,
            assigneeValue = "all",
            assigneeName = "All Staff",
            dueDateWita = null
        )
        assertTrue("Front Office must NOT create staff tasks", foCreate == null)
        assertTrue("Front Office must NOT delete staff tasks", repo.deleteStaffTask(frontOffice, branchTask!!.id) == null)

        val completed = repo.toggleStaffTaskComplete(frontOffice, branchTask.id)
        assertTrue("Front Office must be able to mark branch task completed", completed != null && completed.completed)
        assertEquals(frontOffice.uid, completed!!.completedByUid)

        // Student CANNOT view or toggle staff tasks
        assertFalse("Student must NOT see staff tasks", branchTask.isVisibleTo(student))
        assertTrue("Student must NOT toggle staff tasks", repo.toggleStaffTaskComplete(student, branchTask.id) == null)

        // Operational Leader CAN pin/delete their branch task
        assertTrue(repo.toggleStaffTaskPin(opLeader, branchTask.id)?.isPinned == true)
        assertTrue(repo.deleteStaffTask(opLeader, branchTask.id) != null)
    }

    @Test
    fun staffLeaveRequests_enforcesMakerCheckerNoSelfApprovalAndStaffOnlyScope() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val opLeader = repo.demoUsers.first { UserRole.OPERATIONAL_LEADER in it.allRoles }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles }
        val today = WitaClock.todayYmd()

        // Student CANNOT submit staff leave
        val studentReq = repo.submitStaffLeaveRequest(
            actor = student,
            branch = Branch.KOTA_GORONTALO,
            leaveType = StaffLeaveType.SAKIT,
            startDateWita = today,
            endDateWita = today,
            dayPortion = StaffLeaveDayPortion.FULL_DAY,
            reason = "Student should be blocked"
        )
        assertTrue("Student must NOT submit staff leave", studentReq == null)

        // End date earlier than start date MUST be rejected
        val badDates = repo.submitStaffLeaveRequest(
            actor = frontOffice,
            branch = Branch.KOTA_GORONTALO,
            leaveType = StaffLeaveType.CUTI,
            startDateWita = "2026-12-20",
            endDateWita = "2026-12-18",
            dayPortion = StaffLeaveDayPortion.FULL_DAY,
            reason = "Invalid date order"
        )
        assertTrue("End date before start date must be rejected", badDates == null)

        // Operational Leader submits their own leave -> CANNOT self-approve (Maker-Checker!)
        val leaderLeave = repo.submitStaffLeaveRequest(
            actor = opLeader,
            branch = Branch.KOTA_GORONTALO,
            leaveType = StaffLeaveType.DINAS_LUAR,
            startDateWita = today,
            endDateWita = today,
            dayPortion = StaffLeaveDayPortion.FULL_DAY,
            reason = "Attending provincial English competition"
        )
        assertTrue(leaderLeave != null)
        assertFalse("Leader must NOT self-approve own leave", leaderLeave!!.canBeReviewedBy(opLeader))
        assertTrue("Self-approval review must return null", repo.reviewStaffLeaveRequest(opLeader, leaderLeave.id, true) == null)

        // Owner (different person) CAN approve Operational Leader's leave
        val approved = repo.reviewStaffLeaveRequest(owner, leaderLeave.id, approve = true, reviewNote = "Safe travels!")
        assertTrue(approved != null && approved.status == StaffLeaveStatus.APPROVED)
        assertEquals(owner.uid, approved!!.reviewedByUid)

        // Employee can cancel own PENDING leave, but NOT an already APPROVED leave
        assertTrue("Cannot cancel already-approved leave", repo.cancelStaffLeaveRequest(opLeader, leaderLeave.id) == null)
        val foPending = repo.submitStaffLeaveRequest(
            actor = frontOffice,
            branch = Branch.KOTA_GORONTALO,
            leaveType = StaffLeaveType.IZIN,
            startDateWita = today,
            endDateWita = today,
            dayPortion = StaffLeaveDayPortion.HALF_DAY_AM,
            reason = "Personal errand"
        )
        assertTrue(foPending != null)
        assertTrue("Employee can cancel own PENDING leave", repo.cancelStaffLeaveRequest(frontOffice, foPending!!.id) != null)
    }

    @Test
    fun dailyCashClose_enforcesStrictFinanceRoleAndMakerCheckerVerification() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val opAdmin = repo.demoUsers.first { UserRole.OPERATIONAL_ADMIN in it.allRoles }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val today = WitaClock.todayYmd()

        // Operational Admin is EXPLICITLY EXCLUDED from Daily Cash Close
        assertTrue(
            "Operational Admin must be blocked from Daily Cash Close",
            repo.submitDailyCashClose(opAdmin, Branch.KOTA_GORONTALO, 500_000L, "Should fail", today) == null
        )

        // Compute today's expected cash in Kota Gorontalo pilot data
        val expectedCash = repo.tuitionPayments
            .filter { it.branch == Branch.KOTA_GORONTALO && it.method == PaymentMethod.CASH && it.createdAtLabel.startsWith(today) }
            .sumOf { it.amountPaidIdr }

        // Discrepancy without an explanation note MUST be rejected
        assertTrue(
            "Discrepancy without note must be blocked",
            repo.submitDailyCashClose(frontOffice, Branch.KOTA_GORONTALO, expectedCash - 20_000L, "", today) == null
        )

        // Front Office submits drawer close WITH explanation note -> flagged as discrepancy
        val submitted = repo.submitDailyCashClose(
            actor = frontOffice,
            branch = Branch.KOTA_GORONTALO,
            countedCashIdr = expectedCash - 20_000L,
            note = "Rp 20.000 used for urgent marker purchase (receipt in drawer)",
            dateWita = today
        )
        assertTrue(submitted != null)
        assertEquals("${Branch.KOTA_GORONTALO.id}_$today", submitted!!.id)
        assertTrue(submitted.hasDiscrepancy)
        assertEquals(-20_000L, submitted.varianceIdr)

        // Duplicate close on the same branch/day MUST be blocked
        assertTrue(
            "Duplicate daily cash close must be blocked",
            repo.submitDailyCashClose(frontOffice, Branch.KOTA_GORONTALO, expectedCash, "Dup", today) == null
        )

        // Front Office CANNOT verify own close; Owner (Executive, different person) CAN verify
        assertTrue("Front Office cannot verify cash close", repo.verifyDailyCashClose(frontOffice, submitted.id) == null)
        val verified = repo.verifyDailyCashClose(owner, submitted.id, "Receipt checked")
        assertTrue(verified != null && verified.status == CashCloseStatus.VERIFIED)
        assertEquals(owner.uid, verified!!.verifiedByUid)
    }

    @Test
    fun teachingMaterials_enforcesHttpsLinksAudiencePrivacyAndAcademicWriteRoles() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val instructor = repo.demoUsers.first { UserRole.INSTRUCTOR in it.allRoles }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles }

        // Non-HTTPS URL MUST be rejected
        val badUrl = repo.addTeachingMaterial(
            actor = owner,
            title = "Bad Link",
            description = "",
            url = "http://insecure.example.com/file.pdf",
            materialType = MaterialType.PDF_DOC,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.WARRIOR,
            branch = null,
            audience = MaterialAudience.STUDENTS_AND_PARENTS
        )
        assertTrue("Non-HTTPS URL must be rejected", badUrl == null)

        // Front Office CANNOT publish teaching materials
        val foAdd = repo.addTeachingMaterial(
            actor = frontOffice,
            title = "Front Office Material",
            description = "",
            url = "https://drive.google.com/file/d/test",
            materialType = MaterialType.LINK,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.WARRIOR,
            branch = Branch.KOTA_GORONTALO,
            audience = MaterialAudience.STUDENTS_AND_PARENTS
        )
        assertTrue("Front Office must NOT publish teaching materials", foAdd == null)

        // Regular Instructor CANNOT publish ALL-6-branches material, CAN publish branch material
        val instrAll = repo.addTeachingMaterial(
            actor = instructor,
            title = "Province Deck",
            description = "",
            url = "https://docs.google.com/presentation/d/test",
            materialType = MaterialType.SLIDES,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.ELITE,
            branch = null,
            audience = MaterialAudience.INSTRUCTORS_ONLY
        )
        assertTrue("Regular Instructor must NOT publish ALL-branches material", instrAll == null)

        val instrPrivate = repo.addTeachingMaterial(
            actor = instructor,
            title = "Teacher Answer Key",
            description = "Internal only",
            url = "https://drive.google.com/file/d/answer-key",
            materialType = MaterialType.PDF_DOC,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.ELITE,
            branch = Branch.KOTA_GORONTALO,
            audience = MaterialAudience.INSTRUCTORS_ONLY
        )
        assertTrue(instrPrivate != null)

        // Student CANNOT see INSTRUCTORS_ONLY materials
        assertFalse("Student must NOT see INSTRUCTORS_ONLY materials", instrPrivate!!.isVisibleTo(student))
        assertTrue("Instructor CAN see INSTRUCTORS_ONLY materials", instrPrivate.isVisibleTo(instructor))

        // Owner CAN publish ALL-branches student study guide -> Student CAN see it
        val publicGuide = repo.addTeachingMaterial(
            actor = owner,
            title = "Warrior Study Guide",
            description = "Public student guide",
            url = "https://docs.google.com/document/d/warrior-guide",
            materialType = MaterialType.WORKSHEET,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.WARRIOR,
            branch = null,
            audience = MaterialAudience.STUDENTS_AND_PARENTS
        )
        assertTrue(publicGuide != null && publicGuide.isVisibleTo(student))
        assertTrue("Instructor can delete own material", repo.deleteTeachingMaterial(instructor, instrPrivate.id) != null)
        assertTrue("Instructor cannot delete Owner's material", repo.deleteTeachingMaterial(instructor, publicGuide!!.id) == null)
    }

    @Test
    fun staffPunctuality_enforces15MinInstructorPreClassCutoffAndBranchShiftCutoff() {
        val mondayYmd = "2026-12-07"
        val mondayClass = com.myliberty.portal.model.TimetableEntry(
            id = "tt_punc_1",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Morning English Class",
            room = "Room 101",
            instructorName = "Rina Suleman",
            dayOfWeek = "Mon",
            startTime = "09:00",
            endTime = "10:30"
        )
        val timetables = listOf(mondayClass)
        val rinaOnTime = StaffTimeLog(
            id = "usr_rina_$mondayYmd",
            staffUid = "usr_rina",
            staffName = "Rina Suleman",
            roleLabel = "Instructor · Operational Leader",
            branch = Branch.KOTA_GORONTALO,
            date = mondayYmd,
            clockInTime = "08:40 WITA",
            clockOutTime = "17:00 WITA",
            kioskDeviceId = "kiosk_kota_gorontalo_fo"
        )
        val rinaLateForCutoff = rinaOnTime.copy(clockInTime = "08:52 WITA")
        val foLate = StaffTimeLog(
            id = "usr_fo_$mondayYmd",
            staffUid = "usr_front_office",
            staffName = "Dedi Hamzah",
            roleLabel = "Front Office",
            branch = Branch.KOTA_GORONTALO,
            date = mondayYmd,
            clockInTime = "08:12 WITA",
            clockOutTime = "17:00 WITA",
            kioskDeviceId = "kiosk_kota_gorontalo_fo"
        )

        val resOnTime = StaffPunctualityCalculator.evaluateTimeLog(rinaOnTime, timetables)
        assertEquals(PunctualityStatus.ON_TIME, resOnTime.status)
        assertEquals("On Time", resOnTime.badgeLabel)

        val resLate = StaffPunctualityCalculator.evaluateTimeLog(rinaLateForCutoff, timetables)
        assertEquals(PunctualityStatus.LATE, resLate.status)
        assertEquals(7, resLate.minutesLate)
        assertEquals("Late +7m", resLate.badgeLabel)

        val resFo = StaffPunctualityCalculator.evaluateTimeLog(foLate, timetables)
        assertEquals(PunctualityStatus.LATE, resFo.status)
        assertEquals(12, resFo.minutesLate)
        assertEquals("Late +12m", resFo.badgeLabel)

        val summary = StaffPunctualityCalculator.summarize(listOf(rinaOnTime, foLate), timetables)
        assertEquals(2, summary.totalEvaluated)
        assertEquals(1, summary.onTimeCount)
        assertEquals(1, summary.lateCount)
        assertEquals(50, summary.onTimeRatePercent)
    }

    @Test
    fun openBatchesOutreach_prioritizesUnderQuorumAndFormatsPromoMessage() {
        val repo = PortalRepository()
        val underQuorum = com.myliberty.portal.model.TimetableEntry(
            id = "tt_outreach_1",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Warrior Afternoon Batch",
            room = "Room 102",
            instructorName = "Rina Suleman",
            dayOfWeek = "Tue",
            startTime = "15:00",
            endTime = "16:30",
            academicLevel = AcademicLevel.WARRIOR,
            enrolledStudentIds = listOf("stu_1"),
            maxCapacity = 10,
            minQuorum = 4,
            status = ClassBatchStatus.OPEN
        )
        val fullBatch = underQuorum.copy(
            id = "tt_outreach_full",
            className = "Full Class",
            enrolledStudentIds = (1..10).map { "stu_$it" },
            status = ClassBatchStatus.FULL
        )
        val summary = BatchOutreachFormatter.summarizeOpenBatches(listOf(fullBatch, underQuorum))
        assertEquals(1, summary.openBatches.size)
        assertEquals(1, summary.needsQuorumCount)
        assertEquals(9, summary.totalOpenSeats)

        val promo = BatchOutreachFormatter.buildPromoMessage(underQuorum, PromoLanguage.ENGLISH)
        assertTrue(promo.contains("MY LIBERTY INTERNATIONAL ENGLISH SCHOOL"))
        assertTrue(promo.contains("Warrior Afternoon Batch"))
        assertTrue(promo.contains("3 more student(s) needed to launch"))
        assertTrue(UserRole.DIVISION_MARKETING.canViewOpenBatchesOutreach)
        assertTrue(UserRole.SOCIAL_MEDIA_MARKETING.canViewOpenBatchesOutreach)
        assertFalse(UserRole.STUDENT.canViewOpenBatchesOutreach)
    }

    @Test
    fun branchEvents_enforcesRoleScopeDateValidationAndStaffOnlyPrivacy() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val opAdmin = repo.demoUsers.first { UserRole.OPERATIONAL_ADMIN in it.allRoles }
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles }
        val today = WitaClock.todayYmd()

        // End date before start date MUST be rejected
        assertTrue(
            repo.addBranchEvent(
                actor = owner,
                title = "Bad Dates",
                description = "",
                eventType = BranchEventType.HOLIDAY,
                branch = null,
                startDateWita = "2026-12-20",
                endDateWita = "2026-12-18",
                classesSuspended = true,
                audience = BranchEventAudience.ALL_USERS
            ) == null
        )

        // Operational Admin CANNOT post branch events
        assertTrue(
            repo.addBranchEvent(
                actor = opAdmin,
                title = "Unauthorized Op Admin Event",
                description = "",
                eventType = BranchEventType.MEETING,
                branch = Branch.KOTA_GORONTALO,
                startDateWita = today,
                endDateWita = today,
                classesSuspended = false,
                audience = BranchEventAudience.STAFF_ONLY
            ) == null
        )

        // Owner CAN post ALL-6-branches Holiday -> Student CAN see it
        val holiday = repo.addBranchEvent(
            actor = owner,
            title = "National Holiday",
            description = "All 6 branches closed",
            eventType = BranchEventType.HOLIDAY,
            branch = null,
            startDateWita = today,
            endDateWita = today,
            classesSuspended = true,
            audience = BranchEventAudience.ALL_USERS
        )
        assertTrue(holiday != null && holiday.isVisibleTo(student))

        // Front Office CANNOT post ALL-branches, CAN post branch STAFF_ONLY meeting -> Student CANNOT see it
        assertTrue(
            repo.addBranchEvent(
                actor = frontOffice,
                title = "FO All Branches",
                description = "",
                eventType = BranchEventType.WORKSHOP,
                branch = null,
                startDateWita = today,
                endDateWita = today,
                classesSuspended = false,
                audience = BranchEventAudience.ALL_USERS
            ) == null
        )
        val staffMeeting = repo.addBranchEvent(
            actor = frontOffice,
            title = "Front Desk Briefing",
            description = "Internal staff only",
            eventType = BranchEventType.MEETING,
            branch = Branch.KOTA_GORONTALO,
            startDateWita = today,
            endDateWita = today,
            classesSuspended = false,
            audience = BranchEventAudience.STAFF_ONLY
        )
        assertTrue(staffMeeting != null)
        assertFalse("Student must NOT see STAFF_ONLY meetings", staffMeeting!!.isVisibleTo(student))
        assertTrue("Front Office can delete own branch event", repo.deleteBranchEvent(frontOffice, staffMeeting.id) != null)
    }

    @Test
    fun substituteInstructor_enforcesAcademicAndOpsScopeAndPreservesPermanentTeacher() {
        val repo = PortalRepository()
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val opAdmin = repo.demoUsers.first { UserRole.OPERATIONAL_ADMIN in it.allRoles }
        val targetBatch = repo.timetableEntries.first()
        val originalInstructor = targetBatch.instructorName

        // Operational Admin is DENIED assigning substitute
        assertTrue(
            "Operational Admin must NOT assign substitute instructor",
            repo.setSubstituteInstructor(targetBatch.id, "usr_sub_1", "Sub Teacher", opAdmin) == null
        )

        // Front Office CAN assign substitute without overwriting permanent instructorName
        val assigned = repo.setSubstituteInstructor(targetBatch.id, "usr_sub_1", "Sub Teacher", frontOffice)
        assertTrue(assigned != null && assigned.hasSubstitute)
        assertEquals(originalInstructor, assigned!!.instructorName)
        assertEquals("Sub Teacher", assigned.effectiveInstructorName)

        // Clearing substitute restores permanent instructor
        val cleared = repo.setSubstituteInstructor(targetBatch.id, null, null, frontOffice)
        assertTrue(cleared != null && !cleared.hasSubstitute)
        assertEquals(originalInstructor, cleared!!.effectiveInstructorName)
    }

    @Test
    fun storageHealthCalculator_countsLoadedRecordsAndIdentifiesOverOneYearArchiveLogs() {
        val repo = PortalRepository()
        val oldAtt = StudentAttendanceRecord(
            id = "att_old_2025",
            studentUid = "stu_nadia",
            studentName = "Nadia Yunus",
            branch = Branch.KOTA_GORONTALO,
            className = "Old Class",
            date = "2025-01-15",
            timeLabel = "08:00 WITA",
            status = AttendanceStatus.PRESENT,
            scope = CheckInScope.BRANCH_ARRIVAL,
            recordedBy = "Front Office"
        )
        val state = com.myliberty.portal.ui.PortalUiState(
            demoUsers = repo.demoUsers,
            timetable = repo.timetableEntries,
            studentAttendance = repo.studentAttendance + oldAtt,
            staffTimeLogs = repo.staffTimeLogs,
            auditLogs = repo.auditLogs
        )
        val summary = StorageHealthCalculator.evaluate(state, todayYmd = "2026-12-08")
        assertTrue("Total document count must include loaded collections", summary.totalDocuments > 0)
        assertTrue("Spark free quota label must reference 1 GB Free Spark", summary.sparkFreeQuotaPercentLabel.contains("1 GB Free Spark"))
        assertEquals(1, summary.archiveEligibleAttendanceCount)
        assertEquals(1, StorageHealthCalculator.filterArchiveEligibleAttendance(state.studentAttendance, "2026-12-08").size)
    }

    @Test
    fun offlinePortalCache_roundTripsEventsAndTasks_andProtectsStaffOnlyTasks() {
        val repo = PortalRepository()
        val serializedEvents = OfflinePortalCache.serializeBranchEvents(repo.branchEvents)
        val restoredEvents = OfflinePortalCache.deserializeBranchEvents(serializedEvents)
        assertEquals(repo.branchEvents.size, restoredEvents.size)
        assertEquals(repo.branchEvents.first().title, restoredEvents.first().title)
        assertEquals(repo.branchEvents.first().classesSuspended, restoredEvents.first().classesSuspended)

        val serializedTasks = OfflinePortalCache.serializeStaffTasks(repo.staffTasks)
        val restoredTasks = OfflinePortalCache.deserializeStaffTasks(serializedTasks)
        assertEquals(repo.staffTasks.size, restoredTasks.size)
        assertEquals(repo.staffTasks.first().title, restoredTasks.first().title)
        assertEquals(repo.staffTasks.first().isPinned, restoredTasks.first().isPinned)

        // Privacy guard: a Parent or Student signing in on a shared tablet must NOT see cached Staff Tasks
        val nonEmployee = repo.demoUsers.first { !it.isEmployee }
        repo.clearForLiveSession(
            user = nonEmployee,
            cachedBranchEvents = restoredEvents,
            cachedStaffTasks = restoredTasks
        )
        assertTrue("Non-employee must never receive cached staff tasks", repo.staffTasks.isEmpty())
        assertTrue(
            "Non-employee must only receive public branch events",
            repo.branchEvents.all { it.audience == BranchEventAudience.ALL_USERS }
        )
    }

    @Test
    fun timetableAuditUpgrades_enforceRosterMembershipHolidayBlockInstructorUidAndFullCache() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val studentA = repo.demoUsers.first { UserRole.STUDENT in it.allRoles }
        val studentB = repo.addPerson(
            displayName = "Budi OtherBatch",
            email = "budi.other@myliberty.sch.id",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(studentA.primaryBranch),
            studentDivision = studentA.studentDivision,
            ageGroup = studentA.ageGroup,
            academicLevel = studentA.academicLevel,
            actorName = owner.displayName
        )
        val instructor = repo.demoUsers.first { UserRole.INSTRUCTOR in it.allRoles }

        // 1. Batch with explicit enrolledStudentIds ONLY includes studentA (blocks studentB in roll call!)
        val batch = repo.addTimetableEntry(
            branch = studentA.primaryBranch,
            division = studentA.studentDivision ?: Division.ENGLISH_COURSE,
            className = "Warrior A · 15:30",
            room = "Room 1",
            instructorName = instructor.displayName,
            dayOfWeek = "Mon",
            startTime = "15:30",
            endTime = "17:00",
            ageGroup = studentA.ageGroup,
            academicLevel = studentA.academicLevel,
            actorName = owner.displayName,
            maxCapacity = 10,
            minQuorum = 4
        ).copy(
            enrolledStudentIds = listOf(studentA.uid),
            substituteInstructorUid = "usr_sub_9",
            substituteInstructorName = "Sub Teacher"
        )
        assertEquals(instructor.uid, batch.instructorUid)
        assertTrue(batch.isTaughtBy(instructor))
        assertTrue(batch.includesStudent(studentA))
        assertFalse("Student not in enrolledStudentIds must be excluded", batch.includesStudent(studentB))
        assertTrue(
            "markClassRollCall must reject student not enrolled in this batch",
            repo.markClassRollCall(batch, studentB.uid, AttendanceStatus.PRESENT, instructor.displayName) == null
        )
        assertTrue(
            "markClassRollCall must allow enrolled student",
            repo.markClassRollCall(batch, studentA.uid, AttendanceStatus.PRESENT, instructor.displayName) != null
        )

        // 2. Completed / Cancelled batch blocks roll call
        val completedBatch = batch.copy(status = ClassBatchStatus.COMPLETED)
        assertTrue(
            "Completed batch must block roll call",
            repo.markClassRollCall(completedBatch, studentA.uid, AttendanceStatus.PRESENT, instructor.displayName) == null
        )

        // 3. Holiday with classesSuspended blocks roll call today
        val today = WitaClock.todayYmd()
        repo.addBranchEvent(
            actor = owner,
            title = "National Holiday",
            description = "Branch closed",
            eventType = BranchEventType.HOLIDAY,
            branch = studentA.primaryBranch,
            startDateWita = today,
            endDateWita = today,
            classesSuspended = true,
            audience = BranchEventAudience.ALL_USERS
        )
        assertTrue(
            "Suspended holiday must block roll call today",
            repo.markClassRollCall(batch, studentA.uid, AttendanceStatus.PRESENT, instructor.displayName) == null
        )

        // 4. OfflinePortalCache preserves full TimetableEntry batch details
        val restored = OfflinePortalCache.deserializeTimetables(OfflinePortalCache.serializeTimetables(listOf(batch))).first()
        assertEquals(listOf(studentA.uid), restored.enrolledStudentIds)
        assertEquals(10, restored.maxCapacity)
        assertEquals(4, restored.minQuorum)
        assertEquals(batch.status, restored.status)
        assertEquals("usr_sub_9", restored.substituteInstructorUid)
        assertEquals("Sub Teacher", restored.substituteInstructorName)
        assertEquals(instructor.uid, restored.instructorUid)
    }

    @Test
    fun branchEventsAuditUpgrades_rejectImpossibleCalendarDates() {
        assertTrue(WitaClock.isValidYmd("2026-12-08"))
        assertTrue("2028 is a leap year", WitaClock.isValidYmd("2028-02-29"))
        assertFalse("Feb 31 does not exist", WitaClock.isValidYmd("2026-02-31"))
        assertFalse("2026 is not a leap year", WitaClock.isValidYmd("2026-02-29"))
        assertFalse("April 31 does not exist", WitaClock.isValidYmd("2026-04-31"))
        assertFalse("Month 13 does not exist", WitaClock.isValidYmd("2026-13-01"))

        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        assertTrue(
            "Repository must reject impossible calendar dates like 2026-02-31",
            repo.addBranchEvent(
                actor = owner,
                title = "Bad Date Holiday",
                description = "",
                eventType = BranchEventType.HOLIDAY,
                branch = null,
                startDateWita = "2026-02-31",
                endDateWita = "2026-02-31",
                classesSuspended = true,
                audience = BranchEventAudience.ALL_USERS
            ) == null
        )
    }

    @Test
    fun kioskAuditUpgrades_guardParentBadgesCrossBranchNonBadgeQrDuplicateArrivalAndClassRoster() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles }
        val baseTime = 1_766_000_000_000L

        // 1. Non-MLB QR code rejected cleanly
        val badQr = repo.scanBadgeAtKiosk("WIFI:S:MyLiberty;;", student.primaryBranch, KioskPunchMode.CLOCK_IN, CheckInScope.BRANCH_ARRIVAL, baseTime)
        assertFalse(badQr.confirmation.success)
        assertTrue(badQr.confirmation.title.contains("Not a MyLiberty Badge"))

        // 2. Parent-only badge verifies visitor without creating StudentAttendanceRecord
        val parentOnly = repo.addPerson(
            displayName = "Ibu Dewi",
            email = "ibu.dewi@example.com",
            roles = listOf(UserRole.PARENT),
            branches = listOf(student.primaryBranch),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val beforeCount = repo.studentAttendance.size
        val parentScan = repo.scanBadgeAtKiosk(parentOnly.badgeToken, student.primaryBranch, KioskPunchMode.CLOCK_IN, CheckInScope.BRANCH_ARRIVAL, baseTime)
        assertTrue(parentScan.confirmation.success)
        assertTrue(parentScan.confirmation.isDuplicateIgnored)
        assertEquals("Parent scan must NOT add student attendance", beforeCount, repo.studentAttendance.size)

        // 3. Cross-branch student scan is blocked
        val otherBranch = Branch.entries.first { it != student.primaryBranch }
        val wrongBranch = repo.scanBadgeAtKiosk(student.badgeToken, otherBranch, KioskPunchMode.CLOCK_IN, CheckInScope.BRANCH_ARRIVAL, baseTime)
        assertFalse("Student from another branch must be rejected", wrongBranch.confirmation.success)
        assertTrue(wrongBranch.confirmation.title.contains("Wrong Branch"))

        // 4. Deterministic daily Student Arrival ID blocks duplicate even after 5 minutes (> 2 min window)
        val firstArrival = repo.scanBadgeAtKiosk(student.badgeToken, student.primaryBranch, KioskPunchMode.CLOCK_IN, CheckInScope.BRANCH_ARRIVAL, baseTime)
        assertTrue(firstArrival.confirmation.success && firstArrival.scannedStudentRecord != null)
        val secondArrival = repo.scanBadgeAtKiosk(student.badgeToken, student.primaryBranch, KioskPunchMode.CLOCK_IN, CheckInScope.BRANCH_ARRIVAL, baseTime + 300_000L)
        assertTrue(secondArrival.confirmation.success && secondArrival.confirmation.isDuplicateIgnored)
        assertTrue("Second arrival must NOT create a duplicate record", secondArrival.scannedStudentRecord == null)

        // 5. Classroom Kiosk scan enforces selected Class Batch roster & deterministic cls_ ID
        val emptyOtherBatch = repo.addTimetableEntry(
            branch = student.primaryBranch,
            division = student.studentDivision ?: Division.ENGLISH_COURSE,
            className = "Other Batch",
            room = "Room 5",
            instructorName = "Teacher X",
            dayOfWeek = "Tue",
            startTime = "10:00",
            endTime = "11:30",
            ageGroup = student.ageGroup,
            academicLevel = student.academicLevel,
            actorName = owner.displayName
        )
        val idx = repo.timetableEntries.indexOfFirst { it.id == emptyOtherBatch.id }
        repo.timetableEntries[idx] = emptyOtherBatch.copy(enrolledStudentIds = listOf("some_other_student_uid"))
        val notEnrolled = repo.scanBadgeAtKiosk(
            badgeToken = student.badgeToken,
            kioskBranch = student.primaryBranch,
            punchMode = KioskPunchMode.CLOCK_IN,
            scope = CheckInScope.CLASSROOM,
            nowMillis = baseTime + 600_000L,
            selectedClassBatchId = emptyOtherBatch.id
        )
        assertFalse("Student not in selected batch must be rejected", notEnrolled.confirmation.success)
        assertTrue(notEnrolled.confirmation.title.contains("Not Enrolled"))

        repo.timetableEntries[idx] = emptyOtherBatch.copy(enrolledStudentIds = listOf(student.uid))
        val enrolledScan = repo.scanBadgeAtKiosk(
            badgeToken = student.badgeToken,
            kioskBranch = student.primaryBranch,
            punchMode = KioskPunchMode.CLOCK_IN,
            scope = CheckInScope.CLASSROOM,
            nowMillis = baseTime + 600_000L,
            selectedClassBatchId = emptyOtherBatch.id
        )
        assertTrue(enrolledScan.confirmation.success && enrolledScan.scannedStudentRecord != null)
        assertTrue(enrolledScan.scannedStudentRecord!!.id.startsWith("cls_${emptyOtherBatch.id}_${student.uid}_"))
    }

    @Test
    fun attendanceAuditUpgrades_enforceClockOutAfterClockInExcuseDatesAndInstructorScope() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val staffMember = repo.demoUsers.first { it.isEmployee && !it.isOwner }
        val missingLog = StaffTimeLog(
            id = "${staffMember.uid}_2026-12-07",
            staffUid = staffMember.uid,
            staffName = staffMember.displayName,
            roleLabel = staffMember.rolesSummary,
            branch = staffMember.primaryBranch,
            date = "2026-12-07",
            clockInTime = "08:30 WITA",
            clockOutTime = null,
            kioskDeviceId = "kiosk_${staffMember.primaryBranch.id}_fo"
        )
        repo.staffTimeLogs.add(0, missingLog)

        // 1. Clock-Out earlier than Clock-In (07:00 < 08:30) is rejected
        assertFalse(
            "Clock-Out before Clock-In must be rejected",
            repo.resolveMissingClockOut(missingLog.id, "07:00", owner.uid, owner.displayName, "Too early")
        )
        assertTrue(
            "Clock-Out after Clock-In must succeed",
            repo.resolveMissingClockOut(missingLog.id, "17:00", owner.uid, owner.displayName, "Valid closing time")
        )

        // 2. Parent Excuse Note rejects impossible calendar dates like 2026-02-29
        val parent = repo.demoUsers.first { it.linkedStudentIds.isNotEmpty() }
        val childUid = parent.linkedStudentIds.first()
        assertTrue(
            "Excuse note with non-leap 2026-02-29 must be rejected",
            repo.submitExcuseRequest(parent, childUid, "2026-02-29", "Clinic") == null
        )
        assertTrue(
            "Excuse note with valid calendar date must succeed",
            repo.submitExcuseRequest(parent, childUid, "2026-12-09", "Clinic") != null
        )

        // 3. Pure Instructor can only edit students in their own assigned classes (Front Office keeps branch-wide access)
        val pureInstructor = repo.addPerson(
            displayName = "Ms. Solo Teacher",
            email = "solo.teacher@myliberty.sch.id",
            roles = listOf(UserRole.INSTRUCTOR),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val sampleRecord = repo.studentAttendance.first { it.branch == Branch.KOTA_GORONTALO }
        assertFalse(
            "Pure Instructor without that student in their class must NOT edit their attendance",
            repo.canUserEditStudentAttendance(pureInstructor, sampleRecord)
        )
        assertTrue(
            "Front Office retains branch-wide manual attendance correction",
            repo.canUserEditStudentAttendance(frontOffice, sampleRecord)
        )
    }

    @Test
    fun classBatchesAuditUpgrades_enforceDivisionBranchTransferSelfSubAndCapacity50() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val instructor = repo.demoUsers.first { UserRole.INSTRUCTOR in it.allRoles }
        val courseStudent = repo.demoUsers.first {
            UserRole.STUDENT in it.allRoles && it.studentDivision == Division.ENGLISH_COURSE
        }
        val otherBranch = Branch.entries.first { it != courseStudent.primaryBranch }

        // 1. Capacity capped at 50 & minQuorum clamped <= maxCapacity
        val courseBatch = repo.addTimetableEntry(
            branch = courseStudent.primaryBranch,
            division = Division.ENGLISH_COURSE,
            className = "Audit Batch A",
            room = "Room A",
            instructorName = instructor.displayName,
            dayOfWeek = "Mon",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = courseStudent.ageGroup,
            academicLevel = courseStudent.academicLevel,
            actorName = owner.displayName,
            maxCapacity = 90,
            minQuorum = 60
        )
        assertEquals(50, courseBatch.maxCapacity)
        assertEquals(50, courseBatch.minQuorum)

        // 2. Wrong-division & wrong-branch enrollment blocked
        val kidsBatch = repo.addTimetableEntry(
            branch = courseStudent.primaryBranch,
            division = Division.KIDS_DIVISION,
            className = "Kids Batch",
            room = "Room K",
            instructorName = instructor.displayName,
            dayOfWeek = "Tue",
            startTime = "09:00",
            endTime = "10:30",
            ageGroup = AgeGroup.KIDS_COURSE,
            academicLevel = null,
            actorName = owner.displayName
        )
        assertTrue("Course student must NOT be enrolled in Kids batch", repo.enrollStudentInClass(kidsBatch.id, courseStudent.uid, owner) == null)

        val otherBranchBatch = repo.addTimetableEntry(
            branch = otherBranch,
            division = Division.ENGLISH_COURSE,
            className = "Other Branch Batch",
            room = "Room B",
            instructorName = instructor.displayName,
            dayOfWeek = "Wed",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        assertTrue("Student from another branch must NOT be enrolled", repo.enrollStudentInClass(otherBranchBatch.id, courseStudent.uid, owner) == null)

        // 3. Transfer requires student actually enrolled in source batch
        val destBatch = repo.addTimetableEntry(
            branch = courseStudent.primaryBranch,
            division = Division.ENGLISH_COURSE,
            className = "Audit Batch B",
            room = "Room B2",
            instructorName = instructor.displayName,
            dayOfWeek = "Thu",
            startTime = "14:00",
            endTime = "15:30",
            ageGroup = courseStudent.ageGroup,
            academicLevel = courseStudent.academicLevel,
            actorName = owner.displayName
        )
        assertTrue("Transfer must fail if student is NOT in source batch", repo.transferStudentBetweenClasses(courseBatch.id, destBatch.id, courseStudent.uid, owner) == null)
        assertTrue(repo.enrollStudentInClass(courseBatch.id, courseStudent.uid, owner) != null)
        assertTrue("Transfer succeeds once enrolled in source batch", repo.transferStudentBetweenClasses(courseBatch.id, destBatch.id, courseStudent.uid, owner) != null)

        // 4. Cannot assign permanent instructor as their own substitute
        assertTrue(
            "Permanent instructor must NOT be assigned as their own substitute",
            repo.setSubstituteInstructor(courseBatch.id, instructor.uid, instructor.displayName, owner) == null
        )
    }

    @Test
    fun progressAuditUpgrades_enforceActiveStudentOwnerDeleteAndUniquePromoReadyCount() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val instructor = repo.demoUsers.first { UserRole.INSTRUCTOR in it.allRoles }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }

        // 1. Non-student or deactivated student rejected by recordProgressReport
        assertTrue(
            "Cannot record progress report for a non-student account",
            repo.recordProgressReport(frontOffice.uid, "Term 1", 80, 80, 80, 80, "", owner) == null
        )
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles && it.studentDivision == Division.ENGLISH_COURSE }
        val r1 = repo.recordProgressReport(student.uid, "Term 1", 80, 80, 80, 80, "Good", instructor)
        val r2 = repo.recordProgressReport(student.uid, "Term 2", 85, 85, 85, 85, "Great", instructor)
        assertTrue(r1 != null && r2 != null)

        // 2. countPromotionReadyStudents counts unique students by latest report (not 2 historical reports!)
        assertEquals(1, StudentProgressAnalyzer.countPromotionReadyStudents(listOf(r1!!, r2!!)))

        // 3. Delete progress report is strictly Owner-only
        assertTrue("Instructor must NOT delete progress reports", repo.deleteProgressReport(r2.id, instructor) == null)
        assertTrue("Owner CAN delete progress report entered in error", repo.deleteProgressReport(r2.id, owner) != null)
    }

    @Test
    fun teachingMaterialsAuditUpgrades_enforceStrictHttpsUrlAndInstructorOnlyShareGuard() {
        assertTrue(PortalRepository.isValidHttpsMaterialUrl("https://drive.google.com/file/d/abc"))
        assertFalse("URL with spaces must be rejected", PortalRepository.isValidHttpsMaterialUrl("https://drive.google.com/my file"))
        assertFalse("URL without domain dot must be rejected", PortalRepository.isValidHttpsMaterialUrl("https://notadomain"))
        assertFalse("HTTP link must be rejected", PortalRepository.isValidHttpsMaterialUrl("http://drive.google.com/a"))

        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val internalGuide = repo.addTeachingMaterial(
            actor = owner,
            title = "Answer Key",
            description = "Teachers only",
            url = "https://docs.google.com/document/d/key1",
            materialType = MaterialType.PDF_DOC,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.WARRIOR,
            branch = null,
            audience = MaterialAudience.INSTRUCTORS_ONLY
        )
        assertTrue(internalGuide != null)
        assertTrue("Instructors Only material must NEVER build a public share message", internalGuide!!.buildPublicShareMessage() == null)

        val publicGuide = repo.addTeachingMaterial(
            actor = owner,
            title = "Unit 1 Study Sheet",
            description = "Practice at home",
            url = "https://docs.google.com/document/d/unit1",
            materialType = MaterialType.WORKSHEET,
            division = Division.ENGLISH_COURSE,
            academicLevel = AcademicLevel.WARRIOR,
            branch = null,
            audience = MaterialAudience.STUDENTS_AND_PARENTS
        )
        assertTrue(publicGuide?.buildPublicShareMessage()?.contains("https://docs.google.com/document/d/unit1") == true)
    }

    @Test
    fun instructorAiAuditUpgrades_deduplicatesAttendanceLocallyWithZeroStudentNamesSent() {
        val arrival = StudentAttendanceRecord(
            id = "arr_stu1_kota_2026-12-08",
            studentUid = "stu_secret_1",
            studentName = "Nadia Rahmawati",
            branch = Branch.KOTA_GORONTALO,
            className = "English Course",
            date = "2026-12-08",
            timeLabel = "15:15 WITA",
            status = AttendanceStatus.PRESENT,
            scope = CheckInScope.BRANCH_ARRIVAL,
            recordedBy = "Kiosk"
        )
        val classroom = StudentAttendanceRecord(
            id = "cls_batch1_stu1_2026-12-08",
            studentUid = "stu_secret_1",
            studentName = "Nadia Rahmawati",
            branch = Branch.KOTA_GORONTALO,
            className = "Warrior A",
            date = "2026-12-08",
            timeLabel = "15:40 WITA",
            status = AttendanceStatus.LATE,
            scope = CheckInScope.CLASSROOM,
            recordedBy = "Instructor"
        )
        val prompt = com.myliberty.portal.ai.InstructorAiHelper.buildAnonymousAttendancePrompt(
            branch = Branch.KOTA_GORONTALO,
            records = listOf(arrival, classroom)
        )
        assertTrue("Prompt must deduplicate to 1 unique student", prompt.contains("Unique students recorded today: 1"))
        assertTrue("Classroom status (Late) must take precedence over Arrival", prompt.contains("Present=0, Late=1, Absent=0, Excused=0"))
        assertFalse("Prompt must NEVER send student names (PII) to external Gemini API", prompt.contains("Nadia"))
        assertFalse("Prompt must NEVER send student surnames to external Gemini API", prompt.contains("Rahmawati"))
    }

    @Test
    fun studentIntakeAuditUpgrades_enforceEmailStatusLockBatchMatchWaNormalizationAndRollback() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }

        // 1. Strict email parity & WhatsApp normalization (including bare 812...)
        assertFalse("a@b must be rejected to match firestore.rules", StudentApplication.isValidEmail("a@b"))
        assertTrue(StudentApplication.isValidEmail("  Nadia.Putri@Example.COM  "))
        assertEquals("628123456789", StudentApplication.normalizeIndonesianWaNumber("0812-3456-789"))
        assertEquals("628123456789", StudentApplication.normalizeIndonesianWaNumber("+62 812 3456 789"))
        assertEquals("628123456789", StudentApplication.normalizeIndonesianWaNumber("8123456789"))
        assertFalse(StudentApplication.hasCallableWhatsAppDigits("---"))

        // 2. Reject invalid email & strip ageGroup for TOEFL
        assertTrue(
            repo.submitStudentApplication(
                studentName = "Invalid Email",
                studentEmail = "a@b",
                parentName = "",
                parentPhone = "",
                branch = Branch.KOTA_GORONTALO,
                division = Division.ENGLISH_COURSE,
                ageGroup = AgeGroup.FRESHMAN,
                academicLevel = AcademicLevel.WARRIOR,
                notes = "",
                author = owner
            ) == null
        )
        val toeflApp = repo.submitStudentApplication(
            studentName = "Rizky Pratama",
            studentEmail = "Rizky.Pratama@Example.COM",
            parentName = "Bapak Hendra",
            parentPhone = "81234567890",
            branch = Branch.KOTA_GORONTALO,
            division = Division.TOEFL,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.ELITE,
            notes = "Walk-in",
            author = owner
        )
        assertTrue(toeflApp != null)
        assertEquals("rizky.pratama@example.com", toeflApp!!.studentEmail)
        assertEquals("TOEFL must clear ageGroup", null, toeflApp.ageGroup)
        assertEquals(AcademicLevel.ELITE, toeflApp.academicLevel)

        // 3. Status-lock transitions: ARCHIVED cannot jump directly to APPROVED; APPROVED is locked
        val archived = repo.archiveStudentApplication(toeflApp.id, "Waiting schedule", owner)
        assertEquals(ApplicationStatus.ARCHIVED, archived?.status)
        assertTrue(
            "ARCHIVED application must not be approved before restoring",
            repo.approveStudentApplication(toeflApp.id, Division.TOEFL, null, AcademicLevel.ELITE, PaymentPlan.MONTHLY, false, owner) == null
        )
        val restored = repo.restoreStudentApplication(toeflApp.id, owner)
        assertEquals(ApplicationStatus.PENDING, restored?.status)

        val beforeAppSnapshot = repo.studentApplications.first { it.id == toeflApp.id }
        val outcome = repo.approveStudentApplication(
            applicationId = toeflApp.id,
            division = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            paymentPlan = PaymentPlan.MONTHLY,
            createParentProfile = true,
            actor = owner
        )
        assertTrue(outcome != null)
        assertEquals(ApplicationStatus.APPROVED, outcome!!.application.status)
        assertTrue(
            "APPROVED application cannot be re-approved",
            repo.approveStudentApplication(toeflApp.id, Division.ENGLISH_COURSE, AgeGroup.FRESHMAN, AcademicLevel.WARRIOR, PaymentPlan.MONTHLY, false, owner) == null
        )
        assertTrue(
            "APPROVED application cannot be archived",
            repo.archiveStudentApplication(toeflApp.id, "Oops", owner) == null
        )
        assertTrue(
            "APPROVED application cannot be restored to PENDING",
            repo.restoreStudentApplication(toeflApp.id, owner) == null
        )

        // 4. Class batch placement checks ageGroup & academicLevel
        val wrongLevelBatch = repo.addTimetableEntry(
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Epic Evening",
            room = "Room 9",
            instructorName = "Ms. Sari",
            dayOfWeek = "Wed",
            startTime = "16:00",
            endTime = "17:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.EPIC,
            actorName = owner.displayName
        )
        assertTrue(
            "Must reject enrolling Warrior student into Epic batch",
            repo.enrollStudentInClass(wrongLevelBatch.id, outcome.enrolledStudent.uid, owner) == null
        )
        val matchingBatch = repo.addTimetableEntry(
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Warrior Freshman",
            room = "Room 1",
            instructorName = "Ms. Sari",
            dayOfWeek = "Mon",
            startTime = "15:00",
            endTime = "16:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        val enrolledBatch = repo.enrollStudentInClass(matchingBatch.id, outcome.enrolledStudent.uid, owner)
        assertTrue(enrolledBatch != null && outcome.enrolledStudent.uid in enrolledBatch.enrolledStudentIds)

        // 5. Rollback of failed atomic approval cleanly restores app, removes student/parent, and restores batch
        repo.rollbackApprovedStudentApplication(
            previousApp = beforeAppSnapshot,
            createdStudentUid = outcome.enrolledStudent.uid,
            createdParentUid = outcome.createdParent?.uid,
            previousBatch = matchingBatch,
            auditIds = emptyList()
        )
        assertEquals(ApplicationStatus.PENDING, repo.studentApplications.first { it.id == toeflApp.id }.status)
        assertFalse(repo.demoUsers.any { it.uid == outcome.enrolledStudent.uid })
        assertFalse(repo.demoUsers.any { it.uid == outcome.createdParent?.uid })
        assertTrue(repo.timetableEntries.first { it.id == matchingBatch.id }.enrolledStudentIds.isEmpty())
    }

    @Test
    fun openBatchesAuditUpgrades_excludeManuallyFullDeduplicateRosterAndFormatIdEnPromos() {
        // 1. Manually marked FULL batch with unused capacity must stay active on Timetable
        //    but be excluded from canEnrollMore and Open Batches outreach
        val manuallyFull = TimetableEntry(
            id = "tt_manual_full",
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Capped Early Batch",
            room = "Room 104",
            instructorName = "Ms. Rina",
            dayOfWeek = "Tue",
            startTime = "15:00",
            endTime = "16:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            enrolledStudentIds = listOf("stu_1", "stu_2"),
            maxCapacity = 10,
            minQuorum = 4,
            status = ClassBatchStatus.FULL
        )
        assertTrue("FULL class must remain active on Timetable", manuallyFull.status.isActiveBatch)
        assertFalse("Manually FULL class must NOT allow enrollment", manuallyFull.canEnrollMore)

        // 2. Duplicate student IDs in roster must NOT inflate enrolledCount or skew openSeats
        val openWithDupIds = TimetableEntry(
            id = "tt_open_dup",
            branch = Branch.KAB_BONE_BOLANGO,
            division = Division.TOEFL,
            className = "TOEFL Intensive",
            room = "Room 202",
            instructorName = "Mr. Aldi",
            dayOfWeek = "Thu",
            startTime = "18:30",
            endTime = "20:00",
            ageGroup = AgeGroup.GENERAL, // TOEFL does not use age groups
            academicLevel = AcademicLevel.ELITE,
            enrolledStudentIds = listOf("stu_a", "stu_a", "stu_b"),
            maxCapacity = 8,
            minQuorum = 4,
            status = ClassBatchStatus.OPEN
        )
        assertEquals("enrolledCount must deduplicate roster IDs", 2, openWithDupIds.enrolledCount)
        assertEquals(6, BatchOutreachFormatter.openSeatsFor(openWithDupIds))
        assertEquals(2, BatchOutreachFormatter.neededForQuorum(openWithDupIds))

        val summary = BatchOutreachFormatter.summarizeOpenBatches(listOf(manuallyFull, openWithDupIds))
        assertEquals("Manually FULL batch must be excluded from outreach", 1, summary.openBatches.size)
        assertEquals(openWithDupIds.id, summary.openBatches.first().id)
        assertEquals(6, summary.totalOpenSeats)

        // 3. Bahasa Indonesia & English promo copy omits internal room and irrelevant TOEFL ageGroup
        val idPromo = BatchOutreachFormatter.buildPromoMessage(openWithDupIds, PromoLanguage.INDONESIAN)
        assertTrue(idPromo.contains("Pendaftaran Dibuka"))
        assertTrue(idPromo.contains("butuh 2 siswa lagi"))
        assertFalse("Public promo should omit internal room number", idPromo.contains("Room 202"))
        assertFalse("TOEFL promo must omit Age Group", idPromo.contains("Kelompok Usia"))

        val enPromo = BatchOutreachFormatter.buildPromoMessage(openWithDupIds, PromoLanguage.ENGLISH)
        assertTrue(enPromo.contains("Open Enrollment"))
        assertTrue(enPromo.contains("2 more student(s) needed to launch"))
        assertFalse(enPromo.contains("Room 202"))
        assertFalse(enPromo.contains("Age Group"))
    }

    @Test
    fun tuitionAndCashCloseAuditUpgrades_enforceAmountDueActiveStudentLiveCashSummaryAndRollback() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val director = repo.addPerson(
            displayName = "Ibu Director",
            email = "director.test@myliberty.sch.id",
            roles = listOf(UserRole.DIRECTOR),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val student = repo.demoUsers.first { UserRole.STUDENT in it.allRoles && it.badgeActive }

        // 1. Reject 0-due / empty receipts, >100M IDR, and non-student / inactive student
        assertTrue(
            "0/0 tuition receipt must be rejected",
            repo.recordTuitionPayment(student.uid, "2026-12", PaymentPlan.MONTHLY, PaymentMethod.CASH, 0L, 0L, "", "", owner) == null
        )
        assertTrue(
            "0-due with non-zero paid must be rejected",
            repo.recordTuitionPayment(student.uid, "2026-12", PaymentPlan.MONTHLY, PaymentMethod.CASH, 0L, 50_000L, "", "", owner) == null
        )
        assertTrue(
            ">100M IDR must be rejected to match firestore.rules",
            repo.recordTuitionPayment(student.uid, "2026-12", PaymentPlan.MONTHLY, PaymentMethod.CASH, 100_000_001L, 100_000_001L, "", "", owner) == null
        )
        assertTrue(
            "Non-student profile must be rejected",
            repo.recordTuitionPayment(director.uid, "2026-12", PaymentPlan.MONTHLY, PaymentMethod.CASH, 350_000L, 350_000L, "", "", owner) == null
        )

        // 2. Exact PAID / PARTIAL / DUE math & rollback on cloud failure
        val dueReceipt = repo.recordTuitionPayment(student.uid, "2026-12", PaymentPlan.MONTHLY, PaymentMethod.QRIS, 350_000L, 0L, "", "", owner)
        assertEquals(com.myliberty.portal.model.TuitionStatus.DUE, dueReceipt?.status)
        val partialReceipt = repo.recordTuitionPayment(student.uid, "2026-12", PaymentPlan.MONTHLY, PaymentMethod.QRIS, 350_000L, 150_000L, "", "", owner)
        assertEquals(com.myliberty.portal.model.TuitionStatus.PARTIAL, partialReceipt?.status)
        val overpaidReceipt = repo.recordTuitionPayment(student.uid, "2026-12", PaymentPlan.MONTHLY, PaymentMethod.CASH, 350_000L, 400_000L, "", "", owner)
        assertEquals(com.myliberty.portal.model.TuitionStatus.PAID, overpaidReceipt?.status)

        val auditId = repo.auditLogs.firstOrNull()?.id
        repo.rollbackCreatedTuitionPayment(overpaidReceipt!!.id, auditId)
        assertFalse(repo.tuitionPayments.any { it.id == overpaidReceipt.id })

        // 3. Daily Cash Close uses authoritative live cash summary override & rolls back cleanly
        val testDate = "2026-12-28"
        assertTrue(
            "Discrepancy vs live summary without note must be blocked",
            repo.submitDailyCashClose(owner, Branch.KOTA_GORONTALO, 500_000L, "", dateWita = testDate, overrideTodayCashSummary = 700_000L to 2) == null
        )
        val close = repo.submitDailyCashClose(
            actor = owner,
            branch = Branch.KOTA_GORONTALO,
            countedCashIdr = 700_000L,
            note = "Matched live server total",
            dateWita = testDate,
            overrideTodayCashSummary = 700_000L to 2
        )
        assertTrue(close != null && !close.hasDiscrepancy && close.cashReceiptCount == 2)
        val opsLeader = repo.addPerson(
            displayName = "Cash Checker Ops Leader",
            email = "cash.opsleader@myliberty.sch.id",
            roles = listOf(UserRole.OPERATIONAL_LEADER),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        assertTrue("Director is Notify-only for Daily Cash Close", repo.verifyDailyCashClose(director, close!!.id, "FYI") == null)
        val verified = repo.verifyDailyCashClose(opsLeader, close.id, "Checked cash box")
        assertEquals(CashCloseStatus.VERIFIED, verified?.status)

        repo.rollbackVerifiedDailyCashClose(close, repo.auditLogs.firstOrNull()?.id)
        assertEquals(CashCloseStatus.SUBMITTED, repo.dailyCashCloses.first { it.id == close.id }.status)

        repo.rollbackCreatedDailyCashClose(close.id, null)
        assertFalse(repo.dailyCashCloses.any { it.id == close.id })
    }

    @Test
    fun staffTasksAuditUpgrades_enforceOptionACompletionDownwardDelegationDueDatesAndRollback() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val opAdmin = repo.demoUsers.first { UserRole.OPERATIONAL_ADMIN in it.allRoles }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val instructor = repo.addPerson(
            displayName = "Rina Pure Instructor",
            email = "rina.pure@myliberty.sch.id",
            roles = listOf(UserRole.INSTRUCTOR),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val otherBranchStaff = repo.addPerson(
            displayName = "Budi Bone Bolango",
            email = "budi.bb@myliberty.sch.id",
            roles = listOf(UserRole.FRONT_OFFICE),
            branches = listOf(Branch.KAB_BONE_BOLANGO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )

        // 1. Reject impossible due dates (2026-02-31) and malformed due strings
        assertTrue(
            "Impossible due date 2026-02-31 must be rejected",
            repo.createStaffTask(
                actor = owner,
                branch = Branch.KOTA_GORONTALO,
                title = "Bad Date Task",
                details = "",
                taskType = StaffTaskType.TASK,
                priority = StaffTaskPriority.NORMAL,
                isPinned = false,
                assigneeType = StaffTaskAssigneeType.ALL_STAFF,
                assigneeValue = "all",
                assigneeName = "All Staff",
                dueDateWita = "2026-02-31"
            ) == null
        )

        // 2. Downward delegation & branch check on INDIVIDUAL tasks
        assertTrue(
            "Branch leader must NOT assign individual task upward to Owner/Executive",
            repo.createStaffTask(
                actor = opAdmin,
                branch = Branch.KOTA_GORONTALO,
                title = "Upward Task",
                details = "",
                taskType = StaffTaskType.TASK,
                priority = StaffTaskPriority.HIGH,
                isPinned = false,
                assigneeType = StaffTaskAssigneeType.INDIVIDUAL,
                assigneeValue = owner.uid,
                assigneeName = owner.displayName,
                dueDateWita = "2026-12-20"
            ) == null
        )
        assertTrue(
            "Branch leader must NOT assign individual task to staff outside target branch",
            repo.createStaffTask(
                actor = opAdmin,
                branch = Branch.KOTA_GORONTALO,
                title = "Wrong Branch Assignee",
                details = "",
                taskType = StaffTaskType.TASK,
                priority = StaffTaskPriority.NORMAL,
                isPinned = false,
                assigneeType = StaffTaskAssigneeType.INDIVIDUAL,
                assigneeValue = otherBranchStaff.uid,
                assigneeName = otherBranchStaff.displayName,
                dueDateWita = null
            ) == null
        )

        // 3. Option A completion: personal task assigned to Front Office CANNOT be checked off by Instructor,
        //    but CAN be checked off by Front Office (assignee) or Op Admin (branch leader)
        val foTask = repo.createStaffTask(
            actor = opAdmin,
            branch = Branch.KOTA_GORONTALO,
            title = "Prepare Front Desk Binder",
            details = "Print enrollment forms",
            taskType = StaffTaskType.TASK,
            priority = StaffTaskPriority.HIGH,
            isPinned = false,
            assigneeType = StaffTaskAssigneeType.INDIVIDUAL,
            assigneeValue = frontOffice.uid,
            assigneeName = frontOffice.displayName,
            dueDateWita = "2026-12-20"
        )
        assertTrue(foTask != null)
        assertFalse("Unassigned colleague must NOT complete another person's task", foTask!!.canBeCompletedBy(instructor))
        assertTrue(repo.toggleStaffTaskComplete(instructor, foTask.id) == null)
        assertTrue("Assignee must be able to complete their own task", foTask.canBeCompletedBy(frontOffice))
        assertTrue("Branch leader must be able to complete/reopen branch task", foTask.canBeCompletedBy(opAdmin))

        val completed = repo.toggleStaffTaskComplete(frontOffice, foTask.id)
        assertEquals(true, completed?.completed)

        // 4. Rollback helpers restore previous state cleanly
        repo.rollbackUpdatedStaffTask(foTask, repo.auditLogs.firstOrNull()?.id)
        assertEquals(false, repo.staffTasks.first { it.id == foTask.id }.completed)

        val idxBeforeDelete = repo.staffTasks.indexOfFirst { it.id == foTask.id }
        val removed = repo.deleteStaffTask(opAdmin, foTask.id)
        assertTrue(removed != null && repo.staffTasks.none { it.id == foTask.id })
        repo.rollbackDeletedStaffTask(removed!!, idxBeforeDelete, repo.auditLogs.firstOrNull()?.id)
        assertTrue(repo.staffTasks.any { it.id == foTask.id })

        repo.rollbackCreatedStaffTask(foTask.id, null)
        assertFalse(repo.staffTasks.any { it.id == foTask.id })
    }

    @Test
    fun staffLeaveAuditUpgrades_enforceStrictDatesSingleDayHalfDayAndRollback() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val fo = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }

        // 1. Reject impossible calendar dates (2026-02-31)
        assertTrue(
            "Impossible leave date 2026-02-31 must be rejected",
            repo.submitStaffLeaveRequest(
                actor = fo,
                branch = Branch.KOTA_GORONTALO,
                leaveType = StaffLeaveType.SAKIT,
                startDateWita = "2026-02-31",
                endDateWita = "2026-02-31",
                dayPortion = StaffLeaveDayPortion.FULL_DAY,
                reason = "Doctor visit"
            ) == null
        )

        // 2. Half-day leave must be locked to a single calendar day (endDate == startDate)
        assertTrue(
            "Multi-day half-day leave must be rejected",
            repo.submitStaffLeaveRequest(
                actor = fo,
                branch = Branch.KOTA_GORONTALO,
                leaveType = StaffLeaveType.IZIN,
                startDateWita = "2026-12-15",
                endDateWita = "2026-12-16",
                dayPortion = StaffLeaveDayPortion.HALF_DAY_PM,
                reason = "Afternoon errand"
            ) == null
        )
        val halfDayOk = repo.submitStaffLeaveRequest(
            actor = fo,
            branch = Branch.KOTA_GORONTALO,
            leaveType = StaffLeaveType.IZIN,
            startDateWita = "2026-12-15",
            endDateWita = "2026-12-15",
            dayPortion = StaffLeaveDayPortion.HALF_DAY_PM,
            reason = "Afternoon shift covered by Budi"
        )
        assertTrue(halfDayOk != null && halfDayOk.status == StaffLeaveStatus.PENDING)

        // 3. Review & cancel rollbacks restore previous state cleanly
        val reviewed = repo.reviewStaffLeaveRequest(owner, halfDayOk!!.id, approve = true, reviewNote = "Covered by Budi")
        assertEquals(StaffLeaveStatus.APPROVED, reviewed?.status)
        repo.rollbackReviewedStaffLeave(halfDayOk, repo.auditLogs.firstOrNull()?.id)
        assertEquals(StaffLeaveStatus.PENDING, repo.staffLeaveRequests.first { it.id == halfDayOk.id }.status)

        val idxBeforeCancel = repo.staffLeaveRequests.indexOfFirst { it.id == halfDayOk.id }
        val cancelled = repo.cancelStaffLeaveRequest(fo, halfDayOk.id)
        assertTrue(cancelled != null && repo.staffLeaveRequests.none { it.id == halfDayOk.id })
        repo.rollbackCancelledStaffLeave(cancelled!!, idxBeforeCancel, repo.auditLogs.firstOrNull()?.id)
        assertTrue(repo.staffLeaveRequests.any { it.id == halfDayOk.id })

        repo.rollbackCreatedStaffLeave(halfDayOk.id, null)
        assertFalse(repo.staffLeaveRequests.any { it.id == halfDayOk.id })
    }

    @Test
    fun manageDirectoryAuditUpgrades_enforceClassAuthorityPaginationMergeAndRollbacks() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val pureOpAdmin = repo.addPerson(
            displayName = "Pure Op Admin",
            email = "pure.opadmin@myliberty.sch.id",
            roles = listOf(UserRole.OPERATIONAL_ADMIN),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )

        // 1. Pure Operational Admin manages Directory, NOT Timetables/Classes
        assertTrue(pureOpAdmin.canManageDirectory)
        assertFalse("Pure Op Admin must NOT see or mutate Timetables", pureOpAdmin.canManageClasses)

        // 2. Directory cursor pagination merge deduplicates by UID
        val extra = repo.addPerson(
            displayName = "Paginated User 201",
            email = "user201@myliberty.sch.id",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KAB_GORONTALO),
            studentDivision = Division.TOEFL,
            ageGroup = null,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        repo.rollbackAddedPerson(extra.uid, repo.auditLogs.firstOrNull()?.id)
        assertFalse(repo.demoUsers.any { it.uid == extra.uid })
        assertEquals(1, repo.mergeMoreUsers(listOf(extra, owner)))
        assertEquals("Duplicate UID must not be merged twice", 0, repo.mergeMoreUsers(listOf(extra)))
        assertTrue(repo.demoUsers.any { it.uid == extra.uid })

        // 3. Updated person & timetable rollbacks cleanly restore prior state
        val promoted = repo.promoteStudentLevel(extra.uid, owner.displayName)
        assertEquals(AcademicLevel.ELITE, promoted?.academicLevel)
        repo.rollbackUpdatedPerson(extra, repo.auditLogs.firstOrNull()?.id)
        assertEquals(AcademicLevel.WARRIOR, repo.demoUsers.first { it.uid == extra.uid }.academicLevel)

        val tt = repo.addTimetableEntry(
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Rollback Test Class",
            room = "Room 5",
            instructorName = "Ms. Rina",
            dayOfWeek = "Sat",
            startTime = "09:00",
            endTime = "10:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        val updatedTt = repo.updateTimetableEntry(
            entryId = tt.id,
            branch = tt.branch,
            division = tt.division,
            className = "Renamed Class",
            room = tt.room,
            instructorName = tt.instructorName,
            dayOfWeek = tt.dayOfWeek,
            startTime = tt.startTime,
            endTime = tt.endTime,
            ageGroup = tt.ageGroup,
            academicLevel = tt.academicLevel,
            actorName = owner.displayName
        )
        assertEquals("Renamed Class", updatedTt?.className)
        repo.rollbackUpdatedTimetable(tt, repo.auditLogs.firstOrNull()?.id)
        assertEquals("Rollback Test Class", repo.timetableEntries.first { it.id == tt.id }.className)

        val idxBeforeDelete = repo.timetableEntries.indexOfFirst { it.id == tt.id }
        val removed = repo.deleteTimetableEntry(tt.id, owner.displayName)
        assertTrue(removed != null && repo.timetableEntries.none { it.id == tt.id })
        repo.rollbackDeletedTimetable(removed!!, idxBeforeDelete, repo.auditLogs.firstOrNull()?.id)
        assertTrue(repo.timetableEntries.any { it.id == tt.id })

        repo.rollbackCreatedTimetable(tt.id, null)
        assertFalse(repo.timetableEntries.any { it.id == tt.id })
    }

    @Test
    fun crossScreenPolish_activeSeatCountsAndLiveInstructorNamesStayConsistent() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }

        val instructor = repo.addPerson(
            displayName = "Ms. Original Name",
            email = "orig.instructor@myliberty.sch.id",
            roles = listOf(UserRole.INSTRUCTOR),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val stu1 = repo.addPerson(
            displayName = "Active Student One",
            email = "active.one@myliberty.sch.id",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        val stu2 = repo.addPerson(
            displayName = "Active Student Two",
            email = "active.two@myliberty.sch.id",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )

        // Create a 1-seat batch (auto-links instructorUid by matching instructor.displayName)
        val batch = repo.addTimetableEntry(
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Cross-Screen Polish Batch",
            room = "Room 9",
            instructorName = instructor.displayName,
            dayOfWeek = "Wed",
            startTime = "15:00",
            endTime = "16:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName,
            maxCapacity = 1,
            minQuorum = 1
        )
        assertEquals(instructor.uid, batch.instructorUid)
        assertTrue(repo.enrollStudentInClass(batch.id, stu1.uid, owner) != null)

        // 1. Deactivating stu1 preserves roster history, frees active seat, and allows enrolling stu2
        assertTrue(
            repo.setPersonActiveStatus(
                targetUid = stu1.uid,
                active = false,
                actorUid = owner.uid,
                actorIsOwner = true,
                actorName = owner.displayName
            ) != null
        )
        val afterDeactivate = repo.timetableEntries.first { it.id == batch.id }
        assertTrue("Roster history should still include deactivated student until freed", stu1.uid in afterDeactivate.enrolledStudentIds)
        assertEquals(0, afterDeactivate.activeEnrolledCount(repo.demoUsers))
        assertEquals(1, afterDeactivate.activeOpenSeats(repo.demoUsers))
        assertEquals(1, BatchOutreachFormatter.openSeatsFor(afterDeactivate, repo.demoUsers))
        assertEquals(0, ClassScheduleAnalyzer.computeKpis(listOf(afterDeactivate), repo.demoUsers).totalEnrolled)

        // When batch is reopened, enrolling stu2 prunes deactivated stu1 so list size stays <= maxCapacity
        val reopened = repo.updateTimetableEntry(
            entryId = batch.id,
            branch = batch.branch,
            division = batch.division,
            className = batch.className,
            room = batch.room,
            instructorName = batch.instructorName,
            dayOfWeek = batch.dayOfWeek,
            startTime = batch.startTime,
            endTime = batch.endTime,
            ageGroup = batch.ageGroup,
            academicLevel = batch.academicLevel,
            actorName = owner.displayName,
            status = ClassBatchStatus.OPEN
        )!!
        val enrolledStu2 = repo.enrollStudentInClass(reopened.id, stu2.uid, owner)
        assertTrue("New active student must be able to take the freed seat", enrolledStu2 != null)
        assertEquals(1, enrolledStu2!!.enrolledStudentIds.size)
        assertTrue(stu2.uid in enrolledStu2.enrolledStudentIds)
        assertFalse(stu1.uid in enrolledStu2.enrolledStudentIds)

        // 2. Renaming instructor in Directory resolves live name without rewriting /timetables
        val renamed = repo.updatePerson(
            targetUid = instructor.uid,
            displayName = "Ms. Updated Name",
            email = instructor.email,
            roles = instructor.allRoles.toList(),
            branches = instructor.allBranches.toList(),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorUid = owner.uid,
            actorIsOwner = true,
            actorName = owner.displayName
        )
        assertTrue(renamed != null)
        val latestBatch = repo.timetableEntries.first { it.id == batch.id }
        assertEquals("Ms. Updated Name", latestBatch.resolvedInstructorName(repo.demoUsers))
        assertEquals("Ms. Updated Name", latestBatch.resolvedEffectiveInstructorName(repo.demoUsers))
    }

    @Test
    fun phase1ApprovalInbox_enforcesAllSevenRulesNoSelfApprovalParentPrivacyAndCashCloseCheckers() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val frontOffice = repo.demoUsers.first { UserRole.FRONT_OFFICE in it.allRoles }
        val opAdmin = repo.demoUsers.first { UserRole.OPERATIONAL_ADMIN in it.allRoles }
        val seededParent = repo.demoUsers.first { it.isParent && it.linkedStudentIds.isNotEmpty() }
        val childUid = seededParent.linkedStudentIds.first()
        val pureParentBase = repo.addPerson(
            displayName = "Pure Parent P1",
            email = "pure.parent.p1@myliberty.sch.id",
            roles = listOf(UserRole.PARENT),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        repo.linkGuardianToStudent(pureParentBase.uid, childUid, owner.displayName)
        val parent = repo.demoUsers.first { it.uid == pureParentBase.uid }
        val opsLeader = repo.addPerson(
            displayName = "Ops Leader P1",
            email = "ops.leader.p1@myliberty.sch.id",
            roles = listOf(UserRole.OPERATIONAL_LEADER),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val otherBranch = Branch.entries.first { it != Branch.KOTA_GORONTALO }
        val otherBranchOpsLeader = repo.addPerson(
            displayName = "Other Branch Ops Leader",
            email = "other.branch.ops@myliberty.sch.id",
            roles = listOf(UserRole.OPERATIONAL_LEADER),
            branches = listOf(otherBranch),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val director = repo.addPerson(
            displayName = "Director P1",
            email = "director.p1@myliberty.sch.id",
            roles = listOf(UserRole.DIRECTOR),
            branches = Branch.entries,
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )

        // 1. Tuition Receipt Void: Front Office submits -> same-branch Ops Leader OR Owner backup approves; cross-branch Ops Leader denied
        val voidReq = repo.submitApprovalRequest(
            actor = frontOffice,
            type = ApprovalRequestType.TUITION_RECEIPT_VOID,
            branch = Branch.KOTA_GORONTALO,
            targetEntityId = "rcpt_001",
            targetLabel = "Receipt #ML-001",
            studentUid = childUid,
            amountIdr = 350_000L,
            reason = "Duplicate cash receipt entry"
        )
        assertTrue(voidReq != null && voidReq.status == ApprovalRequestStatus.PENDING)
        assertFalse("Parent must NOT see PENDING void request", voidReq!!.isVisibleTo(parent))
        assertFalse("Other-branch Ops Leader cannot approve Kota Gorontalo void", voidReq.canBeReviewedBy(otherBranchOpsLeader))
        assertTrue("Same-branch Ops Leader can approve", voidReq.canBeReviewedBy(opsLeader))
        assertTrue("Owner backup can approve", voidReq.canBeReviewedBy(owner))
        assertFalse("Front Office maker cannot self-approve", voidReq.canBeReviewedBy(frontOffice))

        // Reject without reason is blocked; approve succeeds and makes child's notice visible to Parent
        assertTrue(repo.reviewApprovalRequest(opsLeader, voidReq.id, approve = false, decisionNote = "") == null)
        val approvedVoid = repo.reviewApprovalRequest(owner, voidReq.id, approve = true, decisionNote = "Verified duplicate")
        assertEquals(ApprovalRequestStatus.APPROVED, approvedVoid?.status)
        assertTrue("Parent MUST see own child's APPROVED tuition void", approvedVoid!!.isVisibleTo(parent))

        // 2. Student Enrollment Freeze: Front Office only (Parent blocked as Maker); Division Manager, Ops Leader or Owner approves (HR Op Admin excluded)
        assertTrue(
            "Parent cannot submit Student Enrollment Freeze",
            repo.submitApprovalRequest(parent, ApprovalRequestType.STUDENT_ENROLLMENT_FREEZE, Branch.KOTA_GORONTALO, childUid, "My Child", childUid, null, "Vacation") == null
        )
        val freezeReq = repo.submitApprovalRequest(
            actor = frontOffice,
            type = ApprovalRequestType.STUDENT_ENROLLMENT_FREEZE,
            branch = Branch.KOTA_GORONTALO,
            targetEntityId = childUid,
            targetLabel = "Linked Student",
            studentUid = childUid,
            amountIdr = null,
            reason = "Family travel for 1 month"
        )
        assertTrue(freezeReq != null && freezeReq.canBeReviewedBy(opsLeader) && freezeReq.canBeReviewedBy(owner))
        assertFalse("Pure HR Operational Admin must NOT review Student Enrollment Freeze", freezeReq!!.canBeReviewedBy(opAdmin))

        // 3. New Staff Account Activation uses LOGGED mode; Maker can withdraw a pending request
        val newStaffLog = repo.submitApprovalRequest(
            actor = opAdmin,
            type = ApprovalRequestType.NEW_STAFF_ACCOUNT_ACTIVATION,
            branch = Branch.KOTA_GORONTALO,
            targetEntityId = opsLeader.uid,
            targetLabel = opsLeader.displayName,
            studentUid = null,
            amountIdr = null,
            reason = "New hire onboarding"
        )
        assertEquals(ApprovalRequestStatus.LOGGED, newStaffLog?.status)

        val discountReq = repo.submitApprovalRequest(
            actor = opsLeader,
            type = ApprovalRequestType.TUITION_SPECIAL_DISCOUNT,
            branch = Branch.KOTA_GORONTALO,
            targetEntityId = "stu_disc",
            targetLabel = "Sibling Discount",
            studentUid = childUid,
            amountIdr = 100_000L,
            reason = "Two siblings enrolled"
        )
        assertTrue(discountReq != null && discountReq.canBeReviewedBy(director) && !discountReq.canBeReviewedBy(opsLeader))
        val withdrawn = repo.withdrawApprovalRequest(opsLeader, discountReq!!.id)
        assertEquals(ApprovalRequestStatus.WITHDRAWN, withdrawn?.status)

        // 4. Role alignment parity: Janitor & Marketing have no Approval Inbox; Ops Leader opens Cash Close only
        val janitor = repo.addPerson(
            displayName = "Branch Janitor",
            email = "janitor.p1@myliberty.sch.id",
            roles = listOf(UserRole.JANITOR),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val socialMarketing = repo.addPerson(
            displayName = "Social Media Staff",
            email = "smm.p1@myliberty.sch.id",
            roles = listOf(UserRole.SOCIAL_MEDIA_MARKETING),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        assertFalse("Janitor must NOT see Approval Inbox", janitor.canAccessApprovalInbox)
        assertFalse("Social Media Marketing must NOT see Approval Inbox", socialMarketing.canAccessApprovalInbox)
        assertFalse("Janitor must NOT see approval request records", approvedVoid.isVisibleTo(janitor))
        assertTrue("Ops Leader has Daily Cash Close dashboard access", opsLeader.canViewTuitionDashboard)
        assertFalse("Pure Ops Leader does NOT read /tuitionPayments receipts", opsLeader.canReadTuitionReceipts)
    }

    @Test
    fun tuitionHealthBadge_evaluatesPaidPartialDueNoRecordAndClaimedStudentUid() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }
        val baseStudent = repo.addPerson(
            displayName = "Health Badge Student",
            email = "health.badge@myliberty.sch.id",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )

        // 1. No receipts yet -> NO_RECORD
        assertEquals(
            StudentTuitionHealth.NO_RECORD,
            TuitionReceiptFormatter.evaluateStudentTuitionHealth(baseStudent, repo.tuitionPayments)
        )

        // 2. Record DUE -> PARTIAL -> PAID and confirm newest receipt wins
        assertTrue(
            repo.recordTuitionPayment(
                studentUid = baseStudent.uid,
                periodLabel = "Dec 2026",
                paymentPlan = PaymentPlan.MONTHLY,
                method = PaymentMethod.CASH,
                amountDueIdr = 300_000L,
                amountPaidIdr = 0L,
                parentPhone = "",
                note = "",
                actor = owner
            ) != null
        )
        assertEquals(
            StudentTuitionHealth.DUE,
            TuitionReceiptFormatter.evaluateStudentTuitionHealth(baseStudent, repo.tuitionPayments)
        )
        assertTrue(
            repo.recordTuitionPayment(
                studentUid = baseStudent.uid,
                periodLabel = "Dec 2026",
                paymentPlan = PaymentPlan.MONTHLY,
                method = PaymentMethod.CASH,
                amountDueIdr = 300_000L,
                amountPaidIdr = 150_000L,
                parentPhone = "",
                note = "",
                actor = owner
            ) != null
        )
        assertEquals(
            StudentTuitionHealth.PARTIAL,
            TuitionReceiptFormatter.evaluateStudentTuitionHealth(baseStudent, repo.tuitionPayments)
        )
        assertTrue(
            repo.recordTuitionPayment(
                studentUid = baseStudent.uid,
                periodLabel = "Dec 2026",
                paymentPlan = PaymentPlan.MONTHLY,
                method = PaymentMethod.BANK_TRANSFER,
                amountDueIdr = 300_000L,
                amountPaidIdr = 300_000L,
                parentPhone = "",
                note = "",
                actor = owner
            ) != null
        )
        assertEquals(
            StudentTuitionHealth.PAID,
            TuitionReceiptFormatter.evaluateStudentTuitionHealth(baseStudent, repo.tuitionPayments)
        )

        // 3. Claimed student account still resolves latest receipt via claimedFromUid
        val claimedStudent = baseStudent.copy(uid = "firebase_live_uid_999", claimedFromUid = baseStudent.uid)
        assertEquals(
            StudentTuitionHealth.PAID,
            TuitionReceiptFormatter.evaluateStudentTuitionHealth(claimedStudent, repo.tuitionPayments)
        )
    }

    @Test
    fun storageHealthDataHygiene_countsApprovalRequestsUnlinkedParentsInactiveSeatsAndUnlinkedInstructors() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }

        val unlinkedParent = repo.addPerson(
            displayName = "Unlinked Parent Hygiene",
            email = "unlinked.parent@myliberty.sch.id",
            roles = listOf(UserRole.PARENT),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val stu = repo.addPerson(
            displayName = "Inactive Roster Student",
            email = "inactive.roster@myliberty.sch.id",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KOTA_GORONTALO),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        val legacyBatch = repo.addTimetableEntry(
            branch = Branch.KOTA_GORONTALO,
            division = Division.ENGLISH_COURSE,
            className = "Legacy Unlinked Batch",
            room = "Room 7",
            instructorName = "External Guest Teacher",
            dayOfWeek = "Thu",
            startTime = "16:00",
            endTime = "17:30",
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )
        assertTrue(repo.enrollStudentInClass(legacyBatch.id, stu.uid, owner) != null)
        assertTrue(
            repo.setPersonActiveStatus(stu.uid, active = false, actorUid = owner.uid, actorIsOwner = true, actorName = owner.displayName) != null
        )
        val req = repo.submitApprovalRequest(
            actor = owner,
            type = ApprovalRequestType.STUDENT_WITHDRAWAL,
            branch = Branch.KOTA_GORONTALO,
            targetEntityId = stu.uid,
            targetLabel = stu.displayName,
            studentUid = stu.uid,
            amountIdr = null,
            reason = "Moving out of town"
        )
        assertTrue(req != null)

        val deactivatedStu = repo.demoUsers.first { it.uid == stu.uid }
        val state = com.myliberty.portal.ui.PortalUiState(
            demoUsers = listOf(unlinkedParent, deactivatedStu),
            timetable = listOf(repo.timetableEntries.first { it.id == legacyBatch.id }),
            approvalRequests = repo.approvalRequests.toList()
        )
        val summary = StorageHealthCalculator.evaluate(state)
        assertEquals(4, summary.totalDocuments) // 2 users + 1 timetable + 1 approval request
        assertEquals(1, summary.unlinkedParentCount)
        assertEquals(1, summary.inactiveRosterSeatsCount)
        assertEquals(1, summary.unlinkedInstructorBatchCount)
        assertEquals(3, summary.totalHygieneFlags)
        assertTrue(summary.hygieneSummaryLabel.contains("1 unlinked parent(s)"))
        assertTrue(summary.hygieneSummaryLabel.contains("1 inactive student(s) on rosters"))
        assertTrue(summary.hygieneSummaryLabel.contains("1 batch(es) missing instructor ID"))
    }

    @Test
    fun hrVsStudentParentSplit_enforcesPureHrOpAdminAndSixBranchStudentAuthority() {
        val repo = PortalRepository()
        val owner = repo.demoUsers.first { it.isOwner }

        // Provision a 5-branch roster team (Boalemo: 1 Division Manager + 1 Front Office + 1 Instructor + 1 HR Op Admin)
        val hrOpAdmin = repo.addPerson(
            displayName = "Boalemo HR Admin",
            email = "hr.boalemo@myliberty.sch.id",
            roles = listOf(UserRole.OPERATIONAL_ADMIN),
            branches = listOf(Branch.KAB_BOALEMO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val divManager = repo.addPerson(
            displayName = "Boalemo Division Manager",
            email = "divmgr.boalemo@myliberty.sch.id",
            roles = listOf(UserRole.DIVISION_MANAGER),
            branches = listOf(Branch.KAB_BOALEMO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val branchFo = repo.addPerson(
            displayName = "Boalemo Front Office",
            email = "fo.boalemo@myliberty.sch.id",
            roles = listOf(UserRole.FRONT_OFFICE),
            branches = listOf(Branch.KAB_BOALEMO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val branchInstructor = repo.addPerson(
            displayName = "Boalemo Instructor",
            email = "instr.boalemo@myliberty.sch.id",
            roles = listOf(UserRole.INSTRUCTOR),
            branches = listOf(Branch.KAB_BOALEMO),
            studentDivision = null,
            ageGroup = null,
            academicLevel = null,
            actorName = owner.displayName
        )
        val branchStudent = repo.addPerson(
            displayName = "Boalemo Student",
            email = "student.boalemo@myliberty.sch.id",
            roles = listOf(UserRole.STUDENT),
            branches = listOf(Branch.KAB_BOALEMO),
            studentDivision = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            actorName = owner.displayName
        )

        // 1. Operational Admin (HR) is strictly Staff & Instructors only — ZERO Student/Parent access
        assertTrue(hrOpAdmin.canManageStaffDirectory)
        assertFalse(hrOpAdmin.canManageStudentDirectory)
        assertTrue(hrOpAdmin.canManageTargetRoles(listOf(UserRole.INSTRUCTOR)))
        assertFalse(hrOpAdmin.canManageTargetRoles(listOf(UserRole.STUDENT)))
        assertFalse(hrOpAdmin.canManageTargetRoles(listOf(UserRole.PARENT)))
        assertFalse(hrOpAdmin.canManageTargetRoles(listOf(UserRole.DIRECTOR)))
        assertFalse(hrOpAdmin.canAccessStudentIntake)
        assertFalse(hrOpAdmin.canSubmitStudentIntake)
        assertFalse(hrOpAdmin.canApproveStudentIntake)
        assertFalse(hrOpAdmin.canArchiveStudentIntake)
        assertFalse(hrOpAdmin.canReviewParentExcuses)
        assertFalse(hrOpAdmin.canTakeClassRollCall)
        assertFalse(hrOpAdmin.canEditStudentAttendance)
        assertFalse(hrOpAdmin.canViewAtRiskAlerts)
        assertTrue("HR Op Admin keeps Staff Timecards & Payroll", hrOpAdmin.canReviewStaffTimecards)

        // Repository blocks HR Op Admin from editing or deactivating a Student, but allows editing a non-exec Instructor
        assertTrue(
            repo.updatePerson(
                targetUid = branchStudent.uid,
                displayName = "Blocked HR Edit",
                email = branchStudent.email,
                roles = listOf(UserRole.STUDENT),
                branches = listOf(Branch.KAB_BOALEMO),
                studentDivision = Division.ENGLISH_COURSE,
                ageGroup = AgeGroup.FRESHMAN,
                academicLevel = AcademicLevel.WARRIOR,
                actorUid = hrOpAdmin.uid,
                actorIsOwner = false,
                actorName = hrOpAdmin.displayName,
                actorAllowedRoles = hrOpAdmin.allowedManagedRoles.toSet()
            ) == null
        )
        assertTrue(
            repo.updatePerson(
                targetUid = branchInstructor.uid,
                displayName = "Boalemo Senior Instructor",
                email = branchInstructor.email,
                roles = listOf(UserRole.INSTRUCTOR),
                branches = listOf(Branch.KAB_BOALEMO),
                studentDivision = null,
                ageGroup = null,
                academicLevel = null,
                actorUid = hrOpAdmin.uid,
                actorIsOwner = false,
                actorName = hrOpAdmin.displayName,
                actorAllowedRoles = hrOpAdmin.allowedManagedRoles.toSet()
            ) != null
        )

        // 2. Front Office & Division Manager manage Students & Parents ONLY (blocked from Staff/Executives)
        assertTrue(branchFo.canManageStudentDirectory && !branchFo.canManageStaffDirectory)
        assertTrue(divManager.canManageStudentDirectory && !divManager.canManageStaffDirectory)
        assertTrue(branchFo.canManageTargetRoles(listOf(UserRole.STUDENT, UserRole.PARENT)))
        assertFalse(branchFo.canManageTargetRoles(listOf(UserRole.INSTRUCTOR)))
        assertFalse(divManager.canManageTargetRoles(listOf(UserRole.FRONT_OFFICE)))
        assertTrue(
            repo.setPersonActiveStatus(
                targetUid = branchInstructor.uid,
                active = false,
                actorUid = branchFo.uid,
                actorIsOwner = false,
                actorName = branchFo.displayName,
                actorAllowedRoles = branchFo.allowedManagedRoles.toSet()
            ) == null
        )

        // 3. Student Intake Maker-Checker works cleanly at every 1-DivMgr + 1-FO branch
        val intake = repo.submitStudentApplication(
            studentName = "Boalemo Applicant",
            studentEmail = "applicant.boalemo@example.com",
            parentName = "Ibu Applicant",
            parentPhone = "081234567899",
            branch = Branch.KAB_BOALEMO,
            division = Division.ENGLISH_COURSE,
            ageGroup = AgeGroup.FRESHMAN,
            academicLevel = AcademicLevel.WARRIOR,
            notes = "Walk-in at Boalemo",
            author = branchFo
        )
        assertTrue(intake != null)
        assertTrue("HR Op Admin blocked from approving intake", repo.approveStudentApplication(intake!!.id, Division.ENGLISH_COURSE, AgeGroup.FRESHMAN, AcademicLevel.WARRIOR, PaymentPlan.MONTHLY, true, hrOpAdmin) == null)
        assertTrue("Front Office Maker cannot self-approve intake", repo.approveStudentApplication(intake.id, Division.ENGLISH_COURSE, AgeGroup.FRESHMAN, AcademicLevel.WARRIOR, PaymentPlan.MONTHLY, true, branchFo) == null)
        val approved = repo.approveStudentApplication(intake.id, Division.ENGLISH_COURSE, AgeGroup.FRESHMAN, AcademicLevel.WARRIOR, PaymentPlan.MONTHLY, true, divManager)
        assertTrue("Branch Division Manager approves Student Intake cleanly", approved != null && approved.application.status == ApplicationStatus.APPROVED)

        // 4. Roster CSV Importer enforces HR vs. Student/Parent role split
        val mixedCsv = """
            Full Name,Email,Role,Branch,Division,Age Group,Academic Level
            New Teacher,new.teacher@myliberty.sch.id,Instructor,Kabupaten Boalemo,,,
            New Learner,new.learner@myliberty.sch.id,Student,Kabupaten Boalemo,English Course,Freshman,Warrior
        """.trimIndent()
        val hrParse = RosterCsvImporter.parseRosterCsv(
            csvText = mixedCsv,
            isOwner = false,
            allowedBranches = listOf(Branch.KAB_BOALEMO),
            existingEmails = emptySet(),
            allowedRoles = hrOpAdmin.allowedManagedRoles.toSet()
        )
        assertEquals(1, hrParse.validRows.size)
        assertEquals("New Teacher", hrParse.validRows.first().displayName)
        assertEquals(1, hrParse.skippedReasons.size)

        val foParse = RosterCsvImporter.parseRosterCsv(
            csvText = mixedCsv,
            isOwner = false,
            allowedBranches = listOf(Branch.KAB_BOALEMO),
            existingEmails = emptySet(),
            allowedRoles = branchFo.allowedManagedRoles.toSet()
        )
        assertEquals(1, foParse.validRows.size)
        assertEquals("New Learner", foParse.validRows.first().displayName)
        assertEquals(1, foParse.skippedReasons.size)
    }
}
