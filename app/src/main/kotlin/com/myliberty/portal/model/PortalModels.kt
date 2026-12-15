package com.myliberty.portal.model

import com.myliberty.portal.core.WitaClock

enum class Branch(val id: String, val displayName: String, val isPilot: Boolean = false) {
    KOTA_GORONTALO("kota_gorontalo", "Kota Gorontalo", isPilot = true),
    KAB_GORONTALO("kab_gorontalo", "Kabupaten Gorontalo"),
    KAB_BONE_BOLANGO("kab_bone_bolango", "Kabupaten Bone Bolango"),
    KAB_BOALEMO("kab_boalemo", "Kabupaten Boalemo"),
    KAB_POHUWATO("kab_pohuwato", "Kabupaten Pohuwato"),
    KAB_GORONTALO_UTARA("kab_gorontalo_utara", "Kabupaten Gorontalo Utara")
}

enum class Division(val id: String, val displayName: String, val hasAcademicLevels: Boolean) {
    ENGLISH_COURSE("english_course", "English Course", hasAcademicLevels = true),
    KIDS_DIVISION("kids_division", "Kids Course & Kindergarten", hasAcademicLevels = false),
    TOEFL("toefl", "TOEFL", hasAcademicLevels = true),
    PROFESSIONAL_SCHOOL("professional_school", "Professional School", hasAcademicLevels = false);

    val hasAgeGroups: Boolean
        get() = this == ENGLISH_COURSE || this == KIDS_DIVISION
}

enum class AcademicLevel(val id: String, val displayName: String, val rank: Int) {
    WARRIOR("warrior", "Warrior", 1),
    ELITE("elite", "Elite", 2),
    MASTER("master", "Master", 3),
    GRAND_MASTER("grand_master", "Grand Master", 4),
    EPIC("epic", "Epic", 5)
}

enum class AgeGroup(val id: String, val displayName: String, val ageOrGradeHint: String, val isKidsDivision: Boolean) {
    FRESHMAN("freshman", "Freshman", "1st–5th Grade", false),
    SOPHOMORE("sophomore", "Sophomore", "6th–9th Grade", false),
    GENERAL("general", "General", "10th Grade+", false),
    PLAYGROUP("playgroup", "Playgroup", "2–4 yo", true),
    KINDERGARTEN_A("kindergarten_a", "Kindergarten A", "4–5 yo", true),
    KINDERGARTEN_B("kindergarten_b", "Kindergarten B", "5–6 yo", true),
    KIDS_COURSE("kids_course", "Kids Course", "3–5 yo", true)
}

enum class UserRole(
    val id: String,
    val displayName: String,
    val orgGroup: String,
    val isEmployee: Boolean
) {
    OWNER("owner", "Owner", "Ownership", true),
    DIRECTOR("director", "Director", "Executives", true),
    VICE_DIRECTOR("vice_director", "Vice Director", "Executives", true),
    DIVISION_MANAGER("division_manager", "Division Manager", "Operational", true),
    OPERATIONAL_LEADER("operational_leader", "Operational Leader", "Operational", true),
    FRONT_OFFICE("front_office", "Front Office", "Operational", true),
    OPERATIONAL_ADMIN("operational_admin", "Operational Admin", "Operational", true),
    JANITOR("janitor", "Janitor", "Operational", true),
    INSTRUCTOR_LEADER("instructor_leader", "Instructor Leader", "Academics", true),
    INSTRUCTOR("instructor", "Instructor", "Academics", true),
    DIVISION_MARKETING("division_marketing", "Division Marketing", "Marketing", true),
    SOCIAL_MEDIA_MARKETING("social_media_marketing", "Social Media Marketing", "Marketing", true),
    STUDENT("student", "Student", "Learners", false),
    PARENT("parent", "Parent / Guardian", "Guardians", false);

    val canViewAllBranches: Boolean
        get() = this in setOf(OWNER, DIRECTOR, VICE_DIRECTOR)

    /** Instructor Leader oversees academics across all 6 branches. */
    val hasProvinceWideAcademicScope: Boolean
        get() = this == INSTRUCTOR_LEADER || canViewAllBranches

    val canOperateKiosk: Boolean
        get() = this in setOf(OWNER, DIRECTOR, VICE_DIRECTOR, DIVISION_MANAGER, OPERATIONAL_LEADER, FRONT_OFFICE, OPERATIONAL_ADMIN)

    val canTakeClassRollCall: Boolean
        get() = this in setOf(INSTRUCTOR, INSTRUCTOR_LEADER, FRONT_OFFICE)

    /** Staff Timecards, Payroll Summary, Missing Clock-Out fixes & Audit Log (includes HR Operational Admin). */
    val canReviewStaffTimecards: Boolean
        get() = this in setOf(OWNER, DIRECTOR, VICE_DIRECTOR, DIVISION_MANAGER, OPERATIONAL_LEADER, FRONT_OFFICE, OPERATIONAL_ADMIN)

    /** Backward-compatible alias for staff timecard/payroll/audit review scope. */
    val canEditOrReviewAttendance: Boolean
        get() = canReviewStaffTimecards

    /** Student Attendance view/edit scope (excludes HR Operational Admin). */
    val canEditStudentAttendance: Boolean
        get() = this in setOf(OWNER, DIRECTOR, VICE_DIRECTOR, DIVISION_MANAGER, OPERATIONAL_LEADER, FRONT_OFFICE)

    /** Parent Absence Excuse Note Maker-Checker approval (excludes HR Operational Admin; works at all 6 branches). */
    val canReviewParentExcuses: Boolean
        get() = this in setOf(OWNER, FRONT_OFFICE, DIVISION_MANAGER, OPERATIONAL_LEADER)

    /** Pure HR Staff Directory authority: Owner (all roles/branches) and Operational Admin (non-executive employees only). */
    val canManageStaffDirectory: Boolean
        get() = this in setOf(OWNER, OPERATIONAL_ADMIN)

    /** Student & Parent Directory + Guardian Links authority: Owner, branch Front Office, and branch Division Manager. */
    val canManageStudentDirectory: Boolean
        get() = this in setOf(OWNER, FRONT_OFFICE, DIVISION_MANAGER)

    /** Any directory management capability (Staff HR and/or Students & Parents). */
    val canManageDirectory: Boolean
        get() = canManageStaffDirectory || canManageStudentDirectory

    /** Instructor Class Helper (Gemini AI via Firebase AI Logic). */
    val canUseInstructorAi: Boolean
        get() = this in setOf(INSTRUCTOR, INSTRUCTOR_LEADER, OWNER, DIRECTOR, VICE_DIRECTOR)

    /** Branch Announcements / Notice Board: strictly Owner and Front Office. */
    val canPostAnnouncements: Boolean
        get() = this in setOf(OWNER, FRONT_OFFICE)

    /** Student Intake / Admissions: capture inquiries & view pipeline (excludes HR Operational Admin). */
    val canAccessStudentIntake: Boolean
        get() = this in setOf(OWNER, DIRECTOR, VICE_DIRECTOR, DIVISION_MANAGER, OPERATIONAL_LEADER, FRONT_OFFICE, DIVISION_MARKETING)

    /** Can submit new walk-in / inquiry applications (excludes HR Operational Admin). */
    val canSubmitStudentIntake: Boolean
        get() = this in setOf(OWNER, FRONT_OFFICE, DIVISION_MARKETING)

    /** Maker-Checker: can approve Pending Student Intake into active Student (+ optional Parent) accounts. */
    val canApproveStudentIntake: Boolean
        get() = this in setOf(OWNER, DIVISION_MANAGER, OPERATIONAL_LEADER)

    /** Can archive / restore Student Intake inquiries (excludes HR Operational Admin). */
    val canArchiveStudentIntake: Boolean
        get() = this in setOf(OWNER, DIVISION_MANAGER, OPERATIONAL_LEADER, FRONT_OFFICE)

    /** Tuition Payments & Digital Receipts: STRICTLY Owner and Front Office (Operational Admin excluded). */
    val canManageTuition: Boolean
        get() = this in setOf(OWNER, FRONT_OFFICE)

    /** Can view branch/province tuition & Daily Cash Close dashboard (Operational Admin strictly excluded). */
    val canViewTuitionDashboard: Boolean
        get() = this in setOf(OWNER, DIRECTOR, VICE_DIRECTOR, FRONT_OFFICE, OPERATIONAL_LEADER, DIVISION_MANAGER)

    /** Can record Student Academic Progress Reports (Owner, Instructor Leader, Instructor). */
    val canRecordProgressReport: Boolean
        get() = this in setOf(OWNER, INSTRUCTOR_LEADER, INSTRUCTOR)

    /** Can view branch/province At-Risk Student Alerts & Academic Progress dashboard (excludes HR Operational Admin). */
    val canViewAtRiskAlerts: Boolean
        get() = this in setOf(
            OWNER, DIRECTOR, VICE_DIRECTOR,
            INSTRUCTOR_LEADER, INSTRUCTOR,
            OPERATIONAL_LEADER, DIVISION_MANAGER
        )

    /** Class Batch Management (create/edit/enroll/transfer): STRICTLY Owner, Front Office, Operational Leader. */
    val canManageClasses: Boolean
        get() = this in setOf(OWNER, FRONT_OFFICE, OPERATIONAL_LEADER)

    /** Staff Tasks & Leader Directives: Leaders can issue, pin, edit, and remove tasks/directives. */
    val canCreateStaffTasks: Boolean
        get() = this in setOf(
            OWNER, DIRECTOR, VICE_DIRECTOR,
            DIVISION_MANAGER, OPERATIONAL_LEADER, OPERATIONAL_ADMIN, INSTRUCTOR_LEADER
        )

    /** Staff Leave Requests: Leaders who can approve/reject other staff's leave requests (Maker-Checker: never self). */
    val canReviewStaffLeave: Boolean
        get() = this in setOf(
            OWNER, DIRECTOR, VICE_DIRECTOR,
            DIVISION_MANAGER, OPERATIONAL_LEADER, OPERATIONAL_ADMIN, INSTRUCTOR_LEADER
        )

    /** Teaching Materials & Study Links: Owner, Instructor Leader (all 6 branches/'ALL'), and Instructor (assigned branch). */
    val canManageTeachingMaterials: Boolean
        get() = this in setOf(OWNER, INSTRUCTOR_LEADER, INSTRUCTOR)

    /** Open Batches & Marketing Outreach: Marketing, Front Office, Operational Leader, Division Manager & Executives. */
    val canViewOpenBatchesOutreach: Boolean
        get() = this in setOf(
            OWNER, DIRECTOR, VICE_DIRECTOR,
            DIVISION_MANAGER, OPERATIONAL_LEADER, FRONT_OFFICE,
            DIVISION_MARKETING, SOCIAL_MEDIA_MARKETING
        )

    /** Branch Events & Holiday Calendar: Executives (all 6 branches/'ALL') & Branch Event Managers (assigned branch). */
    val canManageBranchEvents: Boolean
        get() = this in setOf(
            OWNER, DIRECTOR, VICE_DIRECTOR,
            DIVISION_MANAGER, OPERATIONAL_LEADER, FRONT_OFFICE
        )

    /** Substitute Instructor Assignment: Owner, Instructor Leader (all 6 branches), Operational Leader & Front Office (assigned branch). */
    val canAssignSubstituteInstructor: Boolean
        get() = this in setOf(OWNER, INSTRUCTOR_LEADER, OPERATIONAL_LEADER, FRONT_OFFICE)

    /** Matches firestore.rules /approvalRequests read access (excludes Janitor, Marketing & Student). */
    val canReadApprovalInbox: Boolean
        get() = this in setOf(
            OWNER, DIRECTOR, VICE_DIRECTOR,
            INSTRUCTOR_LEADER, DIVISION_MANAGER, OPERATIONAL_LEADER,
            OPERATIONAL_ADMIN, FRONT_OFFICE, INSTRUCTOR, PARENT
        )
}

data class RoleAssignment(
    val role: UserRole,
    val branch: Branch,
    val division: Division? = null
)

data class PortalUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val badgeToken: String,
    val badgeActive: Boolean = true,
    val assignments: List<RoleAssignment>,
    val studentDivision: Division? = null,
    val ageGroup: AgeGroup? = null,
    val academicLevel: AcademicLevel? = null,
    val linkedStudentIds: List<String> = emptyList(),
    val profilePendingAdminSetup: Boolean = false,
    val claimedFromUid: String? = null
) {
    val isEmployee: Boolean get() = assignments.any { it.role.isEmployee }
    val primaryBranch: Branch get() = assignments.first().branch
    val allRoles: Set<UserRole> get() = assignments.map { it.role }.toSet()
    val allBranches: List<Branch> get() = assignments.map { it.branch }.distinct()
    val isOwner: Boolean get() = UserRole.OWNER in allRoles
    val canViewAllBranches: Boolean get() = allRoles.any { it.canViewAllBranches }
    val hasProvinceWideAcademicScope: Boolean get() = allRoles.any { it.hasProvinceWideAcademicScope }
    val canOperateKiosk: Boolean get() = allRoles.any { it.canOperateKiosk }
    val canTakeClassRollCall: Boolean get() = allRoles.any { it.canTakeClassRollCall }
    val canReviewStaffTimecards: Boolean get() = allRoles.any { it.canReviewStaffTimecards }
    val canEditOrReviewAttendance: Boolean get() = allRoles.any { it.canEditOrReviewAttendance }
    val canEditStudentAttendance: Boolean get() = allRoles.any { it.canEditStudentAttendance }
    val canReviewParentExcuses: Boolean get() = allRoles.any { it.canReviewParentExcuses }
    val canManageStaffDirectory: Boolean get() = allRoles.any { it.canManageStaffDirectory }
    val canManageStudentDirectory: Boolean get() = allRoles.any { it.canManageStudentDirectory }
    val canManageDirectory: Boolean get() = allRoles.any { it.canManageDirectory }
    val canUseInstructorAi: Boolean get() = allRoles.any { it.canUseInstructorAi }
    val canPostAnnouncements: Boolean get() = allRoles.any { it.canPostAnnouncements }
    val canAccessStudentIntake: Boolean get() = allRoles.any { it.canAccessStudentIntake }
    val canSubmitStudentIntake: Boolean get() = allRoles.any { it.canSubmitStudentIntake }
    val canApproveStudentIntake: Boolean get() = allRoles.any { it.canApproveStudentIntake }
    val canArchiveStudentIntake: Boolean get() = allRoles.any { it.canArchiveStudentIntake }

    /** Exact roles this user is permitted to create, edit, deactivate, or reissue badges for. */
    val allowedManagedRoles: List<UserRole>
        get() {
            if (isOwner) return UserRole.entries
            val executiveRoles = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR)
            val result = mutableListOf<UserRole>()
            if (canManageStaffDirectory) {
                result.addAll(UserRole.entries.filter { it.isEmployee && it !in executiveRoles })
            }
            if (canManageStudentDirectory) {
                result.add(UserRole.STUDENT)
                result.add(UserRole.PARENT)
            }
            return result.distinct()
        }

    /** True iff every role in [targetRoles] falls inside this user's permitted directory authority. */
    fun canManageTargetRoles(targetRoles: Collection<UserRole>): Boolean {
        if (targetRoles.isEmpty()) return false
        if (isOwner) return true
        val allowed = allowedManagedRoles.toSet()
        return allowed.isNotEmpty() && targetRoles.all { it in allowed }
    }
    val canManageTuition: Boolean get() = allRoles.any { it.canManageTuition }
    val canViewTuitionDashboard: Boolean get() = allRoles.any { it.canViewTuitionDashboard }
    /** Matches firestore.rules /tuitionPayments read access (Executives, Front Office, Students & linked Parents). */
    val canReadTuitionReceipts: Boolean
        get() = canViewAllBranches || canManageTuition || isParent || UserRole.STUDENT in allRoles
    /** Matches firestore.rules /approvalRequests read access (excludes pure Janitor, Marketing & Student). */
    val canAccessApprovalInbox: Boolean
        get() = allRoles.any { it.canReadApprovalInbox } || isParent
    val canRecordProgressReport: Boolean get() = allRoles.any { it.canRecordProgressReport }
    val canViewAtRiskAlerts: Boolean get() = allRoles.any { it.canViewAtRiskAlerts }
    val canOpenProgressReports: Boolean get() = canViewAtRiskAlerts || UserRole.STUDENT in allRoles || isParent
    val canManageClasses: Boolean get() = allRoles.any { it.canManageClasses }
    val canCreateStaffTasks: Boolean get() = allRoles.any { it.canCreateStaffTasks }
    val canViewStaffTasks: Boolean get() = isEmployee
    val canReviewStaffLeave: Boolean get() = allRoles.any { it.canReviewStaffLeave }
    val canAccessStaffLeave: Boolean get() = isEmployee
    val canManageTeachingMaterials: Boolean get() = allRoles.any { it.canManageTeachingMaterials }
    val canPublishAllBranchMaterials: Boolean get() = isOwner || UserRole.INSTRUCTOR_LEADER in allRoles
    val canViewOpenBatchesOutreach: Boolean get() = allRoles.any { it.canViewOpenBatchesOutreach }
    val canManageBranchEvents: Boolean get() = allRoles.any { it.canManageBranchEvents }
    val canAssignSubstituteInstructor: Boolean get() = allRoles.any { it.canAssignSubstituteInstructor }
    val isParent: Boolean get() = UserRole.PARENT in allRoles || linkedStudentIds.isNotEmpty()
    val rolesSummary: String get() = assignments.map { it.role.displayName }.distinct().joinToString(" · ")
    val initials: String
        get() = displayName.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

    /** Matches either the user's live Firebase UID or the pre-created usr_* UID they claimed on first login. */
    fun matchesUid(targetUid: String): Boolean = uid == targetUid || (claimedFromUid != null && claimedFromUid == targetUid)

    /** Matches a linked child even after the child claims their pre-created usr_* profile into a live Google UID. */
    fun isLinkedToStudent(student: PortalUser): Boolean = linkedStudentIds.any { student.matchesUid(it) }

    /** All UIDs (live + pre-login claimed placeholder) belonging to this parent's linked children. */
    fun resolvedLinkedStudentUids(allUsers: List<PortalUser>): Set<String> {
        val result = linkedStudentIds.toMutableSet()
        allUsers.filter { isLinkedToStudent(it) }.forEach { child ->
            result.add(child.uid)
            child.claimedFromUid?.let { result.add(it) }
        }
        return result
    }
}

enum class ClassBatchStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    FULL("Full"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    val isActiveBatch: Boolean
        get() = this == OPEN || this == IN_PROGRESS || this == FULL
}

data class TimetableEntry(
    val id: String,
    val branch: Branch,
    val division: Division,
    val className: String,
    val room: String,
    val instructorName: String,
    val dayOfWeek: String, // "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"
    val startTime: String,
    val endTime: String,
    val ageGroup: AgeGroup? = null,
    val academicLevel: AcademicLevel? = null,
    val enrolledStudentIds: List<String> = emptyList(),
    val maxCapacity: Int = 15,
    val minQuorum: Int = 4,
    val status: ClassBatchStatus = ClassBatchStatus.OPEN,
    val substituteInstructorUid: String? = null,
    val substituteInstructorName: String? = null,
    val instructorUid: String? = null
) {
    val enrolledCount: Int get() = enrolledStudentIds.distinct().size
    val openSeats: Int get() = (maxCapacity - enrolledCount).coerceAtLeast(0)
    val isFull: Boolean get() = enrolledCount >= maxCapacity || status == ClassBatchStatus.FULL
    val isUnderQuorum: Boolean get() = status.isActiveBatch && enrolledCount < minQuorum
    val canEnrollMore: Boolean get() = status.isActiveBatch && status != ClassBatchStatus.FULL && enrolledCount < maxCapacity
    val hasSubstitute: Boolean get() = !substituteInstructorName.isNullOrBlank()
    val effectiveInstructorName: String get() = substituteInstructorName?.takeIf { it.isNotBlank() } ?: instructorName

    /**
     * Counts seats held by active students (keeping roster history intact when a student is deactivated).
     * Unloaded IDs (e.g. beyond directory pagination) are still counted conservatively so classes never overbook.
     */
    fun activeEnrolledCount(users: List<PortalUser>): Int {
        if (users.isEmpty()) return enrolledCount
        return enrolledStudentIds.distinct().count { enrolledId ->
            val matched = users.firstOrNull { it.matchesUid(enrolledId) }
            matched == null || (matched.badgeActive && UserRole.STUDENT in matched.allRoles)
        }
    }

    fun activeOpenSeats(users: List<PortalUser>): Int =
        (maxCapacity - activeEnrolledCount(users)).coerceAtLeast(0)

    fun isActiveFull(users: List<PortalUser>): Boolean =
        activeEnrolledCount(users) >= maxCapacity || status == ClassBatchStatus.FULL

    fun isActiveUnderQuorum(users: List<PortalUser>): Boolean =
        status.isActiveBatch && activeEnrolledCount(users) < minQuorum

    fun canEnrollMoreActive(users: List<PortalUser>): Boolean =
        status.isActiveBatch && status != ClassBatchStatus.FULL && activeEnrolledCount(users) < maxCapacity

    /** Resolves the permanent instructor's live display name via [instructorUid], falling back to saved [instructorName]. */
    fun resolvedInstructorName(users: List<PortalUser>): String {
        if (!instructorUid.isNullOrBlank() && users.isNotEmpty()) {
            users.firstOrNull { it.matchesUid(instructorUid) }?.displayName?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return instructorName
    }

    /** Resolves the temporary substitute's live display name via [substituteInstructorUid], falling back to saved name. */
    fun resolvedSubstituteName(users: List<PortalUser>): String? {
        if (!substituteInstructorUid.isNullOrBlank() && users.isNotEmpty()) {
            users.firstOrNull { it.matchesUid(substituteInstructorUid) }?.displayName?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return substituteInstructorName?.takeIf { it.isNotBlank() }
    }

    /** Resolves whoever is actively teaching this batch (substitute first, then permanent instructor). */
    fun resolvedEffectiveInstructorName(users: List<PortalUser>): String =
        resolvedSubstituteName(users) ?: resolvedInstructorName(users)

    /** Matches either the permanent instructor or an active temporary substitute (UID first, name fallback). */
    fun isTaughtBy(user: PortalUser): Boolean {
        if (!substituteInstructorUid.isNullOrBlank() && user.matchesUid(substituteInstructorUid)) return true
        if (!instructorUid.isNullOrBlank() && user.matchesUid(instructorUid)) return true
        if (!substituteInstructorName.isNullOrBlank() &&
            substituteInstructorName.equals(user.displayName, ignoreCase = true)
        ) return true
        return instructorName.equals(user.displayName, ignoreCase = true)
    }

    /**
     * Checks whether a student belongs to this class batch: uses explicit `enrolledStudentIds`
     * when populated (supporting claimed UIDs), or falls back to branch + division + ageGroup + level.
     */
    fun includesStudent(student: PortalUser): Boolean {
        if (!student.badgeActive || UserRole.STUDENT !in student.allRoles) return false
        if (enrolledStudentIds.isNotEmpty()) {
            return enrolledStudentIds.any { enrolledId -> student.matchesUid(enrolledId) }
        }
        return branch in student.allBranches &&
            student.studentDivision == division &&
            (ageGroup == null || student.ageGroup == null || student.ageGroup == ageGroup) &&
            (academicLevel == null || student.academicLevel == null || student.academicLevel == academicLevel)
    }

    /** True when this class belongs to the user as an Instructor, Student, or Parent of an enrolled child. */
    fun isRelevantToUser(user: PortalUser, allUsers: List<PortalUser>): Boolean {
        if (UserRole.INSTRUCTOR in user.allRoles && isTaughtBy(user)) return true
        if (UserRole.STUDENT in user.allRoles && includesStudent(user)) return true
        if (user.isParent) {
            val linkedChildren = allUsers.filter { user.isLinkedToStudent(it) }
            if (linkedChildren.any { includesStudent(it) }) return true
        }
        return false
    }
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    LATE("Late"),
    ABSENT("Absent"),
    EXCUSED("Excused")
}

enum class CheckInScope(val label: String) {
    BRANCH_ARRIVAL("Front Office Arrival"),
    CLASSROOM("Classroom Attendance")
}

data class StudentAttendanceRecord(
    val id: String,
    val studentUid: String,
    val studentName: String,
    val branch: Branch,
    val className: String,
    val date: String,
    val timeLabel: String,
    val status: AttendanceStatus,
    val scope: CheckInScope,
    val recordedBy: String,
    val kioskDeviceId: String? = null
)

enum class KioskPunchMode(val label: String) {
    CLOCK_IN("Clock In"),
    CLOCK_OUT("Clock Out")
}

data class StaffTimeLog(
    val id: String,
    val staffUid: String,
    val staffName: String,
    val roleLabel: String,
    val branch: Branch,
    val date: String, // YYYY-MM-DD
    val clockInTime: String,
    val clockOutTime: String? = null,
    val kioskDeviceId: String? = null,
    val note: String? = null
) {
    /**
     * Spark-plan safe rule: no paid midnight background job needed.
     * Any past day's Clock-In with no Clock-Out is flagged as incomplete whenever viewed.
     */
    val isMissingClockOut: Boolean
        get() = clockOutTime == null && date < WitaClock.todayYmd()
}

data class KioskScanConfirmation(
    val success: Boolean,
    val title: String,
    val subtitle: String,
    val personName: String,
    val personInitials: String,
    val roleOrDivision: String,
    val timestampLabel: String,
    val isDuplicateIgnored: Boolean = false
)

/**
 * Exact outcome of a single Kiosk badge scan so Firebase sync ONLY uploads
 * the specific record that was actually scanned (never both student & staff).
 */
data class KioskScanOutcome(
    val confirmation: KioskScanConfirmation,
    val scannedStudentRecord: StudentAttendanceRecord? = null,
    val scannedStaffTimeLog: StaffTimeLog? = null,
    val isStaffUpdate: Boolean = false,
    val staffPunchMode: KioskPunchMode? = null
)

data class AuditLogEntry(
    val id: String,
    val timestampLabel: String,
    val actorName: String,
    val action: String,
    val detail: String,
    val reason: String
)

enum class ExcuseStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

data class ExcuseRequest(
    val id: String,
    val studentUid: String,
    val studentName: String,
    val parentUid: String,
    val parentName: String,
    val branch: Branch,
    val date: String,
    val reason: String,
    val status: ExcuseStatus = ExcuseStatus.PENDING,
    val reviewedByName: String? = null,
    val createdAtLabel: String
) {
    companion object {
        const val MAX_NAME_LENGTH = 100
        const val MAX_EMAIL_LENGTH = 254
        const val MAX_PHONE_LENGTH = 32
        const val MAX_NOTES_LENGTH = 500
        const val MAX_ARCHIVE_REASON_LENGTH = 300

        private val EMAIL_REGEX = Regex("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")

        fun isValidEmail(raw: String): Boolean {
            val clean = raw.trim().lowercase()
            return clean.length in 3..MAX_EMAIL_LENGTH && EMAIL_REGEX.matches(clean)
        }

        fun normalizeIndonesianWaNumber(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return when {
                digits.isEmpty() -> ""
                digits.startsWith("0") -> "62" + digits.drop(1)
                digits.startsWith("62") -> digits
                digits.startsWith("8") -> "62$digits"
                else -> digits
            }
        }

        fun hasCallableWhatsAppDigits(raw: String): Boolean =
            normalizeIndonesianWaNumber(raw).length >= 9
    }
}

data class BranchAnnouncement(
    val id: String,
    val title: String,
    val body: String,
    val branchId: String, // "all" or Branch.id (e.g. "kota_gorontalo")
    val pinned: Boolean = false,
    val authorUid: String,
    val authorName: String,
    val createdAtLabel: String
) {
    val branchLabel: String
        get() = if (branchId == "all") {
            "All 6 Gorontalo Branches"
        } else {
            Branch.entries.firstOrNull { it.id == branchId }?.displayName ?: branchId
        }
}

enum class ApplicationStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    ARCHIVED("Archived")
}

enum class PaymentPlan(val label: String) {
    MONTHLY("Monthly"),
    PER_TERM("Per Term"),
    FULL_COURSE("Full Course")
}

data class StudentApplication(
    val id: String,
    val studentName: String,
    val studentEmail: String,
    val parentName: String = "",
    val parentPhone: String = "",
    val branch: Branch,
    val division: Division,
    val ageGroup: AgeGroup? = null,
    val academicLevel: AcademicLevel? = null,
    val paymentPlan: PaymentPlan = PaymentPlan.MONTHLY,
    val notes: String = "",
    val status: ApplicationStatus = ApplicationStatus.PENDING,
    val archiveReason: String? = null,
    val enrolledStudentUid: String? = null,
    val submittedByUid: String,
    val submittedByName: String,
    val reviewedByName: String? = null,
    val createdAtLabel: String
) {
    companion object {
        const val MAX_NAME_LENGTH = 100
        const val MAX_EMAIL_LENGTH = 254
        const val MAX_PHONE_LENGTH = 32
        const val MAX_NOTES_LENGTH = 500
        const val MAX_ARCHIVE_REASON_LENGTH = 300

        private val EMAIL_REGEX = Regex("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")

        fun isValidEmail(raw: String): Boolean {
            val clean = raw.trim().lowercase()
            return clean.length in 3..MAX_EMAIL_LENGTH && EMAIL_REGEX.matches(clean)
        }

        fun normalizeIndonesianWaNumber(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return when {
                digits.isEmpty() -> ""
                digits.startsWith("0") -> "62" + digits.drop(1)
                digits.startsWith("62") -> digits
                digits.startsWith("8") -> "62$digits"
                else -> digits
            }
        }

        fun hasCallableWhatsAppDigits(raw: String): Boolean =
            normalizeIndonesianWaNumber(raw).length >= 9
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    QRIS("QRIS")
}

enum class TuitionStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partial"),
    DUE("Due")
}

data class TuitionPayment(
    val id: String,
    val receiptNumber: String,
    val studentUid: String,
    val studentName: String,
    val branch: Branch,
    val division: Division,
    val periodLabel: String,
    val paymentPlan: PaymentPlan,
    val method: PaymentMethod,
    val amountDueIdr: Long,
    val amountPaidIdr: Long,
    val status: TuitionStatus,
    val parentPhone: String = "",
    val note: String = "",
    val recordedByUid: String,
    val recordedByName: String,
    val createdAtLabel: String
)

data class StudentProgressReport(
    val id: String,
    val studentUid: String,
    val studentName: String,
    val branch: Branch,
    val division: Division,
    val academicLevel: AcademicLevel? = null,
    val termLabel: String,
    val speakingScore: Int,
    val listeningScore: Int,
    val readingScore: Int,
    val writingScore: Int,
    val overallScore: Int,
    val promotionReady: Boolean,
    val teacherNote: String = "",
    val instructorUid: String,
    val instructorName: String,
    val createdAtLabel: String,
    val createdAtMillis: Long = 0L
)

data class AtRiskStudentAlert(
    val student: PortalUser,
    val reasons: List<String>,
    val latestScore: Int?,
    val attendanceRatePercent: Int?,
    val isHighPriority: Boolean
)

enum class StaffTaskType(val id: String, val label: String) {
    DIRECTIVE("DIRECTIVE", "Directive"),
    TASK("TASK", "Task")
}

enum class StaffTaskPriority(val id: String, val label: String) {
    NORMAL("NORMAL", "Normal"),
    HIGH("HIGH", "High"),
    URGENT("URGENT", "Urgent")
}

enum class StaffTaskAssigneeType(val id: String, val label: String) {
    ALL_STAFF("ALL_STAFF", "All Staff"),
    ROLE("ROLE", "By Role"),
    INDIVIDUAL("INDIVIDUAL", "Specific Person")
}

data class StaffTask(
    val id: String,
    /** null means "ALL" (All 6 equal Gorontalo branches — Executive directive). */
    val branch: Branch? = null,
    val title: String,
    val details: String = "",
    val taskType: StaffTaskType = StaffTaskType.DIRECTIVE,
    val priority: StaffTaskPriority = StaffTaskPriority.NORMAL,
    val isPinned: Boolean = false,
    val assigneeType: StaffTaskAssigneeType = StaffTaskAssigneeType.ALL_STAFF,
    val assigneeValue: String = "all",
    val assigneeName: String = "All Branch Staff",
    val dueDateWita: String? = null,
    val completed: Boolean = false,
    val completedByUid: String? = null,
    val completedByName: String? = null,
    val completedAtMillis: Long? = null,
    val createdByUid: String,
    val createdByName: String,
    val createdAtLabel: String,
    val createdAtMillis: Long = 0L
) {
    val branchIdOrAll: String get() = branch?.id ?: "ALL"
    val branchDisplayLabel: String get() = branch?.displayName ?: "All 6 Branches"

    fun isVisibleTo(user: PortalUser): Boolean {
        if (!user.isEmployee) return false
        if (user.canViewAllBranches) return true
        return branch == null || branch in user.allBranches
    }

    fun isAssignedTo(user: PortalUser): Boolean {
        if (!isVisibleTo(user)) return false
        return when (assigneeType) {
            StaffTaskAssigneeType.ALL_STAFF -> true
            StaffTaskAssigneeType.ROLE -> user.allRoles.any { it.id == assigneeValue }
            StaffTaskAssigneeType.INDIVIDUAL -> user.matchesUid(assigneeValue)
        }
    }

    fun canBeManagedBy(user: PortalUser): Boolean {
        if (!user.canCreateStaffTasks) return false
        if (user.canViewAllBranches) return true
        return branch != null && branch in user.allBranches
    }

    /** Option A: Assigned staff (or anyone in branch for ALL_STAFF) plus branch/executive task leaders. */
    fun canBeCompletedBy(user: PortalUser): Boolean {
        if (!isVisibleTo(user)) return false
        return isAssignedTo(user) || canBeManagedBy(user)
    }
}

enum class StaffLeaveType(val id: String, val label: String, val hint: String) {
    SAKIT("SAKIT", "Sick Leave", "Medical or doctor rest"),
    IZIN("IZIN", "Permitted Absence", "Personal or family matter"),
    CUTI("CUTI", "Annual Leave", "Scheduled break or vacation"),
    DINAS_LUAR("DINAS_LUAR", "Official Duty", "Off-site event or competition")
}

enum class StaffLeaveDayPortion(val id: String, val label: String) {
    FULL_DAY("FULL_DAY", "Full Day"),
    HALF_DAY_AM("HALF_DAY_AM", "Half Day (Morning)"),
    HALF_DAY_PM("HALF_DAY_PM", "Half Day (Afternoon)")
}

enum class StaffLeaveStatus(val id: String, val label: String) {
    PENDING("PENDING", "Pending Review"),
    APPROVED("APPROVED", "Approved"),
    REJECTED("REJECTED", "Rejected")
}

data class StaffLeaveRequest(
    val id: String,
    val staffUid: String,
    val staffName: String,
    val roleLabel: String,
    val branch: Branch,
    val leaveType: StaffLeaveType,
    val startDateWita: String,
    val endDateWita: String,
    val dayPortion: StaffLeaveDayPortion = StaffLeaveDayPortion.FULL_DAY,
    val reason: String,
    val status: StaffLeaveStatus = StaffLeaveStatus.PENDING,
    val reviewedByUid: String? = null,
    val reviewedByName: String? = null,
    val reviewNote: String = "",
    val createdAtLabel: String,
    val createdAtMillis: Long = 0L
) {
    val dateRangeLabel: String
        get() = if (startDateWita == endDateWita) startDateWita else "$startDateWita → $endDateWita"

    fun isVisibleTo(user: PortalUser): Boolean {
        if (!user.isEmployee) return false
        if (user.canViewAllBranches) return true
        if (user.matchesUid(staffUid)) return true
        return user.canReviewStaffLeave && branch in user.allBranches
    }

    /** Maker-Checker: Leaders can review pending requests in their branch, NEVER their own. */
    fun canBeReviewedBy(user: PortalUser): Boolean {
        if (status != StaffLeaveStatus.PENDING) return false
        if (!user.canReviewStaffLeave) return false
        if (user.matchesUid(staffUid)) return false
        return user.canViewAllBranches || branch in user.allBranches
    }
}

enum class CashCloseStatus(val id: String, val label: String) {
    SUBMITTED("SUBMITTED", "Submitted"),
    VERIFIED("VERIFIED", "Verified")
}

data class DailyCashClose(
    val id: String,
    val branch: Branch,
    val dateWita: String,
    val expectedCashIdr: Long,
    val countedCashIdr: Long,
    val varianceIdr: Long,
    val cashReceiptCount: Int,
    val hasDiscrepancy: Boolean,
    val note: String = "",
    val status: CashCloseStatus = CashCloseStatus.SUBMITTED,
    val submittedByUid: String,
    val submittedByName: String,
    val verifiedByUid: String? = null,
    val verifiedByName: String? = null,
    val verifyNote: String = "",
    val createdAtLabel: String
) {
    /**
     * Maker-Checker: Branch-scoped Operational Leader, Division Manager, or Owner (backup) can verify
     * a submitted Daily Cash Close (Operational Admin excluded; NEVER their own).
     * Owner, Director, and Vice Director have province-wide visibility (notified).
     */
    fun canBeVerifiedBy(user: PortalUser): Boolean {
        if (status != CashCloseStatus.SUBMITTED) return false
        val isAuthorizedVerifier = user.isOwner ||
            ((UserRole.OPERATIONAL_LEADER in user.allRoles || UserRole.DIVISION_MANAGER in user.allRoles) &&
                branch in user.allBranches)
        if (!isAuthorizedVerifier) return false
        return !user.matchesUid(submittedByUid)
    }
}

enum class MaterialType(val id: String, val label: String) {
    SLIDES("SLIDES", "Slides"),
    PDF_DOC("PDF_DOC", "PDF / Doc"),
    VIDEO("VIDEO", "Video"),
    WORKSHEET("WORKSHEET", "Worksheet"),
    LINK("LINK", "Web Link")
}

enum class MaterialAudience(val id: String, val label: String) {
    INSTRUCTORS_ONLY("INSTRUCTORS_ONLY", "Instructors Only"),
    STUDENTS_AND_PARENTS("STUDENTS_AND_PARENTS", "Students & Parents")
}

data class TeachingMaterial(
    val id: String,
    val title: String,
    val description: String = "",
    val url: String,
    val materialType: MaterialType = MaterialType.LINK,
    val division: Division = Division.ENGLISH_COURSE,
    val academicLevel: AcademicLevel? = null,
    /** null means "ALL" (Official curriculum across all 6 equal Gorontalo branches). */
    val branch: Branch? = null,
    val audience: MaterialAudience = MaterialAudience.STUDENTS_AND_PARENTS,
    val createdByUid: String,
    val createdByName: String,
    val createdAtLabel: String,
    val createdAtMillis: Long = 0L
) {
    val branchIdOrAll: String get() = branch?.id ?: "ALL"
    val branchDisplayLabel: String get() = branch?.displayName ?: "All 6 Branches"

    fun isVisibleTo(user: PortalUser): Boolean {
        val branchOk = user.hasProvinceWideAcademicScope || branch == null || branch in user.allBranches
        if (!branchOk) return false
        if (user.isEmployee) return true
        return audience == MaterialAudience.STUDENTS_AND_PARENTS
    }

    fun canBeDeletedBy(user: PortalUser): Boolean {
        if (user.canPublishAllBranchMaterials) return true
        return UserRole.INSTRUCTOR in user.allRoles && user.matchesUid(createdByUid)
    }

    /**
     * Builds a shareable WhatsApp/text message ONLY for public Students & Parents materials.
     * Enforces privacy in logic by returning null for INSTRUCTORS_ONLY resources.
     */
    fun buildPublicShareMessage(): String? {
        if (audience == MaterialAudience.INSTRUCTORS_ONLY) return null
        return buildString {
            appendLine("*MY LIBERTY INTERNATIONAL ENGLISH SCHOOL*")
            appendLine("${materialType.label}: *$title*")
            append("${division.displayName}")
            academicLevel?.let { append(" · ${it.displayName}") }
            appendLine()
            if (description.isNotBlank()) appendLine(description)
            appendLine("Link: $url")
        }.trim()
    }
}

enum class BranchEventType(val id: String, val label: String) {
    HOLIDAY("HOLIDAY", "Holiday"),
    PLACEMENT_TEST("PLACEMENT_TEST", "Placement Test"),
    WORKSHOP("WORKSHOP", "Workshop"),
    COMPETITION("COMPETITION", "Competition"),
    MEETING("MEETING", "Staff Meeting")
}

enum class BranchEventAudience(val id: String, val label: String) {
    ALL_USERS("ALL_USERS", "Everyone (Students & Parents)"),
    STAFF_ONLY("STAFF_ONLY", "Staff Only")
}

data class BranchEvent(
    val id: String,
    val title: String,
    val description: String = "",
    val eventType: BranchEventType = BranchEventType.HOLIDAY,
    /** null means "ALL" (All 6 equal Gorontalo branches). */
    val branch: Branch? = null,
    val startDateWita: String,
    val endDateWita: String,
    val classesSuspended: Boolean = false,
    val audience: BranchEventAudience = BranchEventAudience.ALL_USERS,
    val createdByUid: String,
    val createdByName: String,
    val createdAtLabel: String,
    val createdAtMillis: Long = 0L
) {
    val branchIdOrAll: String get() = branch?.id ?: "ALL"
    val branchDisplayLabel: String get() = branch?.displayName ?: "All 6 Branches"
    val dateRangeLabel: String
        get() = if (startDateWita == endDateWita) startDateWita else "$startDateWita → $endDateWita"

    fun isVisibleTo(user: PortalUser): Boolean {
        val branchOk = user.canViewAllBranches || branch == null || branch in user.allBranches
        if (!branchOk) return false
        if (user.isEmployee) return true
        return audience == BranchEventAudience.ALL_USERS
    }

    fun canBeDeletedBy(user: PortalUser): Boolean {
        if (!user.canManageBranchEvents) return false
        if (user.canViewAllBranches) return true
        return branch != null && branch in user.allBranches
    }

    /** True if this event suspends classes on [dateYmd] for [targetBranch] (or all 6 equal branches). */
    fun suspendsClassesOn(dateYmd: String, targetBranch: Branch?): Boolean {
        if (!classesSuspended) return false
        if (dateYmd < startDateWita || dateYmd > endDateWita) return false
        return branch == null || targetBranch == null || branch == targetBranch
    }
}

enum class ApprovalRequestType(
    val id: String,
    val label: String,
    val domainLabel: String,
    val isLoggedMode: Boolean,
    val makerRoles: Set<UserRole>,
    val checkerRoles: Set<UserRole>,
    val notifyRoles: Set<UserRole>,
    val notifyParentOnApprove: Boolean,
    val requiresAmountIdr: Boolean,
    val targetsUserAccount: Boolean
) {
    TUITION_RECEIPT_VOID(
        id = "TUITION_RECEIPT_VOID",
        label = "Tuition Receipt Void",
        domainLabel = "Finance",
        isLoggedMode = false,
        makerRoles = setOf(UserRole.FRONT_OFFICE, UserRole.OWNER),
        checkerRoles = setOf(UserRole.OPERATIONAL_LEADER, UserRole.DIVISION_MANAGER, UserRole.OWNER),
        notifyRoles = setOf(UserRole.VICE_DIRECTOR, UserRole.DIRECTOR, UserRole.OWNER),
        notifyParentOnApprove = true,
        requiresAmountIdr = true,
        targetsUserAccount = false
    ),
    TUITION_REFUND(
        id = "TUITION_REFUND",
        label = "Tuition Refund",
        domainLabel = "Finance",
        isLoggedMode = false,
        makerRoles = setOf(UserRole.FRONT_OFFICE, UserRole.OWNER),
        checkerRoles = setOf(UserRole.VICE_DIRECTOR, UserRole.DIRECTOR, UserRole.OWNER),
        notifyRoles = setOf(UserRole.OPERATIONAL_LEADER, UserRole.OWNER, UserRole.DIVISION_MANAGER),
        notifyParentOnApprove = true,
        requiresAmountIdr = true,
        targetsUserAccount = false
    ),
    TUITION_SPECIAL_DISCOUNT(
        id = "TUITION_SPECIAL_DISCOUNT",
        label = "Tuition Special Discount",
        domainLabel = "Finance",
        isLoggedMode = false,
        makerRoles = setOf(UserRole.OPERATIONAL_LEADER, UserRole.DIVISION_MANAGER, UserRole.OWNER),
        checkerRoles = setOf(UserRole.DIRECTOR, UserRole.OWNER),
        notifyRoles = setOf(UserRole.VICE_DIRECTOR, UserRole.DIVISION_MANAGER),
        notifyParentOnApprove = true,
        requiresAmountIdr = true,
        targetsUserAccount = false
    ),
    STAFF_ACCOUNT_DEACTIVATION(
        id = "STAFF_ACCOUNT_DEACTIVATION",
        label = "Staff Account Deactivation",
        domainLabel = "Staff",
        isLoggedMode = false,
        makerRoles = setOf(UserRole.OPERATIONAL_ADMIN, UserRole.OWNER),
        checkerRoles = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR),
        notifyRoles = setOf(UserRole.DIVISION_MANAGER, UserRole.OPERATIONAL_LEADER, UserRole.INSTRUCTOR_LEADER),
        notifyParentOnApprove = false,
        requiresAmountIdr = false,
        targetsUserAccount = true
    ),
    NEW_STAFF_ACCOUNT_ACTIVATION(
        id = "NEW_STAFF_ACCOUNT_ACTIVATION",
        label = "New Staff Account Activation",
        domainLabel = "Staff",
        isLoggedMode = true,
        makerRoles = setOf(UserRole.OPERATIONAL_ADMIN, UserRole.OWNER),
        checkerRoles = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR),
        notifyRoles = setOf(UserRole.DIVISION_MANAGER, UserRole.OPERATIONAL_LEADER, UserRole.INSTRUCTOR_LEADER),
        notifyParentOnApprove = false,
        requiresAmountIdr = false,
        targetsUserAccount = true
    ),
    STUDENT_WITHDRAWAL(
        id = "STUDENT_WITHDRAWAL",
        label = "Student Withdrawal",
        domainLabel = "Students",
        isLoggedMode = false,
        makerRoles = setOf(UserRole.FRONT_OFFICE, UserRole.OWNER),
        checkerRoles = setOf(UserRole.VICE_DIRECTOR, UserRole.DIRECTOR, UserRole.OWNER),
        notifyRoles = setOf(UserRole.INSTRUCTOR_LEADER),
        notifyParentOnApprove = false,
        requiresAmountIdr = false,
        targetsUserAccount = true
    ),
    STUDENT_ENROLLMENT_FREEZE(
        id = "STUDENT_ENROLLMENT_FREEZE",
        label = "Student Enrollment Freeze",
        domainLabel = "Students",
        isLoggedMode = false,
        makerRoles = setOf(UserRole.FRONT_OFFICE, UserRole.OWNER),
        checkerRoles = setOf(UserRole.OWNER, UserRole.DIVISION_MANAGER, UserRole.OPERATIONAL_LEADER),
        notifyRoles = setOf(UserRole.INSTRUCTOR_LEADER),
        notifyParentOnApprove = true,
        requiresAmountIdr = false,
        targetsUserAccount = true
    );

    fun canBeSubmittedBy(user: PortalUser, branch: Branch): Boolean {
        if (!user.badgeActive) return false
        if (user.isOwner) return true
        if (user.allRoles.none { it in makerRoles }) return false
        return user.canViewAllBranches || branch in user.allBranches
    }

    companion object {
        fun fromId(raw: String?): ApprovalRequestType? =
            entries.firstOrNull { it.id == raw }
    }
}

enum class ApprovalRequestStatus(val id: String, val label: String) {
    PENDING("PENDING", "Pending"),
    APPROVED("APPROVED", "Approved"),
    REJECTED("REJECTED", "Rejected"),
    WITHDRAWN("WITHDRAWN", "Withdrawn"),
    LOGGED("LOGGED", "Logged")
}

/**
 * Phase 1 unified Maker-Checker Approval Request stored in `/approvalRequests/{id}`.
 * Enforces strict Maker != Checker identity separation across both `uid` and `claimedFromUid`,
 * same-branch scoping for branch leaders, and child-only approved visibility for Parents.
 */
data class ApprovalRequest(
    val id: String,
    val type: ApprovalRequestType,
    val branch: Branch,
    val status: ApprovalRequestStatus = ApprovalRequestStatus.PENDING,
    val makerUid: String,
    val makerClaimedFromUid: String? = null,
    val makerName: String,
    val makerRoleLabel: String,
    val targetEntityId: String? = null,
    val targetLabel: String,
    val studentUid: String? = null,
    val amountIdr: Long? = null,
    val reason: String,
    val checkerUid: String? = null,
    val checkerName: String? = null,
    val decisionNote: String = "",
    val createdAtLabel: String,
    val createdAtMillis: Long = 0L,
    val decidedAtLabel: String? = null
) {
    val isPending: Boolean get() = status == ApprovalRequestStatus.PENDING

    fun isOverdue(nowMillis: Long): Boolean =
        isPending && createdAtMillis > 0L && (nowMillis - createdAtMillis) >= 48L * 60L * 60L * 1000L

    fun isMaker(user: PortalUser): Boolean =
        user.matchesUid(makerUid) || (!makerClaimedFromUid.isNullOrBlank() && user.matchesUid(makerClaimedFromUid))

    fun canBeReviewedBy(user: PortalUser): Boolean {
        if (!user.badgeActive || status != ApprovalRequestStatus.PENDING) return false
        if (isMaker(user)) return false
        val roleMatches = user.allRoles.any { it in type.checkerRoles }
        if (!roleMatches) return false
        return user.canViewAllBranches || branch in user.allBranches
    }

    fun canBeWithdrawnBy(user: PortalUser): Boolean =
        user.badgeActive && status == ApprovalRequestStatus.PENDING && (isMaker(user) || user.isOwner)

    fun isNotifiedTo(user: PortalUser): Boolean {
        if (!user.badgeActive) return false
        if (user.isEmployee) {
            val roleMatches = user.allRoles.any { it in type.notifyRoles }
            if (!roleMatches) return false
            return user.canViewAllBranches || user.hasProvinceWideAcademicScope || branch in user.allBranches
        }
        if (user.isParent && type.notifyParentOnApprove && status == ApprovalRequestStatus.APPROVED) {
            return !studentUid.isNullOrBlank() && studentUid in user.linkedStudentIds
        }
        return false
    }

    fun isVisibleTo(user: PortalUser): Boolean {
        if (!user.badgeActive) return false
        if (user.canViewAllBranches || user.hasProvinceWideAcademicScope) return true
        val isBranchApprovalStaff = user.allRoles.any {
            it in setOf(
                UserRole.FRONT_OFFICE,
                UserRole.OPERATIONAL_LEADER,
                UserRole.OPERATIONAL_ADMIN,
                UserRole.DIVISION_MANAGER,
                UserRole.INSTRUCTOR
            )
        }
        if (isBranchApprovalStaff && branch in user.allBranches) return true
        return isNotifiedTo(user)
    }
}
