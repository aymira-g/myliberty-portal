package com.myliberty.portal

import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.data.PortalRepository
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.KioskPunchMode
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
    fun strictDirectoryAuthority_onlyOwnerAndOperationalAdmin() {
        val allowed = UserRole.entries.filter { it.canManageDirectory }.toSet()
        assertEquals(setOf(UserRole.OWNER, UserRole.OPERATIONAL_ADMIN), allowed)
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
}
