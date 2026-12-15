package com.myliberty.portal.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.myliberty.portal.BuildConfig
import com.myliberty.portal.core.WitaClock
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
import kotlinx.coroutines.tasks.await
import java.util.Date

data class CloudSnapshot(
    val users: List<PortalUser>,
    val timetables: List<TimetableEntry>,
    val studentAttendance: List<StudentAttendanceRecord>,
    val staffTimeLogs: List<StaffTimeLog>,
    val auditLogs: List<AuditLogEntry>,
    val excuseRequests: List<ExcuseRequest> = emptyList(),
    val announcements: List<BranchAnnouncement> = emptyList(),
    val studentApplications: List<StudentApplication> = emptyList(),
    val tuitionPayments: List<TuitionPayment> = emptyList(),
    val progressReports: List<StudentProgressReport> = emptyList(),
    val staffTasks: List<StaffTask> = emptyList(),
    val staffLeaveRequests: List<StaffLeaveRequest> = emptyList(),
    val dailyCashCloses: List<DailyCashClose> = emptyList(),
    val teachingMaterials: List<TeachingMaterial> = emptyList(),
    val branchEvents: List<BranchEvent> = emptyList(),
    val approvalRequests: List<ApprovalRequest> = emptyList(),
    val hasMoreUsers: Boolean = false
)

/**
 * Two-way live connector to the free Firebase Spark project (`myliberty-portal-gtlo`).
 * - Uses on-demand reads (instead of 5 always-on listeners) to keep daily Spark reads very low.
 * - Uses `FieldValue.serverTimestamp()` so real attendance times come from Google's server clock at $0 cost.
 */
class FirebasePortalSync(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val isSignedInToFirebase: Boolean
        get() = auth.currentUser != null

    val currentFirebaseUid: String?
        get() = auth.currentUser?.uid

    private var connectedEmulatorHost: String? = null

    val isUsingLocalEmulator: Boolean
        get() = connectedEmulatorHost != null

    /**
     * Debug-only: switches Firebase Auth (port 9099) and Firestore (port 8088)
     * to the local PC Firebase Emulator Suite so live production data is never touched.
     */
    fun connectToLocalEmulator(host: String): Result<String> = runCatching {
        check(BuildConfig.DEBUG) { "Local Sandbox Emulator is only available in debug builds." }
        val cleanHost = host.trim().ifBlank { "10.0.2.2" }
        if (connectedEmulatorHost != null) {
            return@runCatching connectedEmulatorHost!!
        }
        auth.useEmulator(cleanHost, 9099)
        db.useEmulator(cleanHost, 8088)
        connectedEmulatorHost = cleanHost
        cleanHost
    }

    suspend fun signInWithEmail(email: String, password: String): Result<PortalUser> = runCatching {
        val authResult = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val firebaseUser = authResult.user ?: error("Sign-in did not return a user.")
        loadPortalUser(firebaseUser, fallbackEmail = email)
    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<PortalUser> = runCatching {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val authResult = auth.signInWithCredential(credential).await()
        val firebaseUser = authResult.user ?: error("Google Sign-In did not return a user.")
        loadPortalUser(firebaseUser, fallbackEmail = firebaseUser.email ?: "google-user@myliberty.sch.id")
    }

    private suspend fun loadPortalUser(firebaseUser: FirebaseUser, fallbackEmail: String): PortalUser {
        val uid = firebaseUser.uid
        val doc = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
        if (doc != null && doc.exists()) {
            return parsePortalUser(doc, fallbackEmail)
        }

        // Safe $0 first-login linking: if an Owner or Operational Admin pre-created a
        // usr_... profile for this user's verified email (via Manage -> People, Bulk CSV,
        // or Student Intake), claim it automatically into /users/{uid}.
        val claimedUser = tryClaimPreCreatedProfile(firebaseUser)
        if (claimedUser != null) {
            return claimedUser
        }

        return PortalUser(
            uid = uid,
            displayName = firebaseUser.displayName ?: fallbackEmail.substringBefore("@"),
            email = (firebaseUser.email ?: fallbackEmail).trim().lowercase(),
            badgeToken = "MLB-${uid.take(4).uppercase()}-${uid.takeLast(4).uppercase()}",
            assignments = listOf(RoleAssignment(UserRole.STUDENT, Branch.KOTA_GORONTALO, Division.ENGLISH_COURSE)),
            profilePendingAdminSetup = true
        )
    }

    private suspend fun tryClaimPreCreatedProfile(firebaseUser: FirebaseUser): PortalUser? {
        val verifiedEmail = firebaseUser.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        if (!firebaseUser.isEmailVerified) return null

        val matchingDocs = runCatching {
            db.collection("users")
                .whereEqualTo("email", verifiedEmail)
                .limit(5)
                .get()
                .await()
                .documents
        }.getOrNull().orEmpty()

        val placeholderDoc = matchingDocs.firstOrNull { d ->
            d.id.startsWith("usr_") &&
                d.id != firebaseUser.uid &&
                (d.getBoolean("badgeActive") == true)
        } ?: return null

        val payload = hashMapOf<String, Any?>(
            "displayName" to placeholderDoc.getString("displayName"),
            "email" to (placeholderDoc.getString("email") ?: verifiedEmail).trim().lowercase(),
            "roles" to (placeholderDoc.get("roles") as? List<*>),
            "branchIds" to (placeholderDoc.get("branchIds") as? List<*>),
            "badgeToken" to placeholderDoc.getString("badgeToken"),
            "badgeActive" to (placeholderDoc.getBoolean("badgeActive") ?: true),
            "claimedFromUid" to placeholderDoc.id
        )
        placeholderDoc.get("linkedStudentIds")?.let { payload["linkedStudentIds"] = it }
        placeholderDoc.getString("studentDivision")?.let { payload["studentDivision"] = it }
        placeholderDoc.getString("ageGroup")?.let { payload["ageGroup"] = it }
        placeholderDoc.getString("academicLevel")?.let { payload["academicLevel"] = it }

        val claimSaved = runCatching {
            db.collection("users").document(firebaseUser.uid).set(payload).await()
        }.isSuccess
        if (!claimSaved) return null

        // Clean up the old usr_* placeholder doc so Manage -> People has no duplicate entry
        runCatching { db.collection("users").document(placeholderDoc.id).delete().await() }

        val freshDoc = runCatching { db.collection("users").document(firebaseUser.uid).get().await() }.getOrNull()
        return if (freshDoc != null && freshDoc.exists()) {
            parsePortalUser(freshDoc, verifiedEmail)
        } else {
            parsePortalUser(placeholderDoc, verifiedEmail).copy(
                uid = firebaseUser.uid,
                claimedFromUid = placeholderDoc.id
            )
        }
    }

    suspend fun restoreExistingSession(): Result<PortalUser?> = runCatching {
        val firebaseUser = auth.currentUser ?: return@runCatching null
        loadPortalUser(
            firebaseUser = firebaseUser,
            fallbackEmail = firebaseUser.email ?: "user@myliberty.sch.id"
        )
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> = runCatching {
        val cleanEmail = email.trim()
        require(cleanEmail.isNotBlank() && cleanEmail.contains("@")) {
            "Please enter a valid email address."
        }
        auth.sendPasswordResetEmail(cleanEmail).await()
    }

    fun signOut() {
        runCatching { auth.signOut() }
    }

    /**
     * Pulls live data from Cloud Firestore scoped cleanly to the signed-in user's role & branch(es),
     * matching our hardened `firestore.rules`.
     */
    suspend fun fetchLiveSnapshot(user: PortalUser): Result<CloudSnapshot> = runCatching {
        val uid = auth.currentUser?.uid ?: error("Not signed in to Firebase.")
        val selfUids = listOfNotNull(uid, user.claimedFromUid).distinct()
        val branchIds = user.assignments.map { it.branch.id }.distinct().ifEmpty { listOf(Branch.KOTA_GORONTALO.id) }

        // 1. Directory Users (resolving pre-login usr_* linked children even after they claim a Google UID)
        val users = runCatching {
            when {
                user.canViewAllBranches ->
                    db.collection("users")
                        .orderBy(com.google.firebase.firestore.FieldPath.documentId())
                        .limit(200).get().await().documents.map { parsePortalUser(it) }
                user.canEditOrReviewAttendance || user.canTakeClassRollCall ->
                    db.collection("users")
                        .whereArrayContainsAny("branchIds", branchIds.take(10))
                        .orderBy(com.google.firebase.firestore.FieldPath.documentId())
                        .limit(200).get().await()
                        .documents.map { parsePortalUser(it) }
                user.linkedStudentIds.isNotEmpty() -> {
                    val linkedChildren = user.linkedStudentIds.take(10).mapNotNull { childId ->
                        val direct = runCatching { db.collection("users").document(childId).get().await() }
                            .getOrNull()
                            ?.takeIf { it.exists() }
                        val resolvedDoc = direct ?: runCatching {
                            db.collection("users")
                                .whereEqualTo("claimedFromUid", childId)
                                .limit(1)
                                .get()
                                .await()
                                .documents
                                .firstOrNull()
                        }.getOrNull()
                        resolvedDoc?.let { parsePortalUser(it) }
                    }
                    (listOf(user) + linkedChildren).distinctBy { it.uid }
                }
                else -> listOf(user)
            }
        }.getOrDefault(listOf(user))

        val resolvedChildUids = user.resolvedLinkedStudentUids(users).take(10)

        // 2. Timetables (province-wide for Executives & Instructor Leader; branch-scoped otherwise)
        val timetables = runCatching {
            val snap = if (user.hasProvinceWideAcademicScope) {
                db.collection("timetables").limit(200).get().await()
            } else {
                db.collection("timetables").whereIn("branchId", branchIds.take(10)).limit(200).get().await()
            }
            snap.documents.mapNotNull { parseTimetable(it) }
        }.getOrDefault(emptyList())

        // 3. Student Attendance (newest first on unfiltered queries + sorted newest first in memory; HR Op Admin excluded)
        val studentAttendance = runCatching {
            val snap = when {
                user.hasProvinceWideAcademicScope ->
                    db.collection("attendanceRecords")
                        .orderBy("recordedAt", Query.Direction.DESCENDING)
                        .limit(200).get().await()
                user.canEditStudentAttendance || user.canTakeClassRollCall ->
                    db.collection("attendanceRecords").whereIn("branchId", branchIds.take(10)).limit(200).get().await()
                resolvedChildUids.isNotEmpty() ->
                    db.collection("attendanceRecords").whereIn("studentUid", resolvedChildUids).limit(100).get().await()
                UserRole.STUDENT in user.allRoles && selfUids.size > 1 ->
                    db.collection("attendanceRecords").whereIn("studentUid", selfUids).limit(100).get().await()
                UserRole.STUDENT in user.allRoles ->
                    db.collection("attendanceRecords").whereEqualTo("studentUid", uid).limit(100).get().await()
                else -> return@runCatching emptyList()
            }
            snap.documents
                .sortedByDescending { it.getTimestamp("recordedAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseStudentAttendance(it) }
        }.getOrDefault(emptyList())

        // 4. Staff Timecards (newest date first)
        val staffTimeLogs = runCatching {
            if (!user.isEmployee) return@runCatching emptyList()
            val snap = when {
                user.canViewAllBranches ->
                    db.collection("staffTimeLogs")
                        .orderBy("date", Query.Direction.DESCENDING)
                        .limit(200).get().await()
                user.canEditOrReviewAttendance ->
                    db.collection("staffTimeLogs").whereIn("branchId", branchIds.take(10)).limit(200).get().await()
                selfUids.size > 1 ->
                    db.collection("staffTimeLogs").whereIn("staffUid", selfUids).limit(100).get().await()
                else ->
                    db.collection("staffTimeLogs").whereEqualTo("staffUid", uid).limit(100).get().await()
            }
            snap.documents
                .sortedByDescending { it.getString("date").orEmpty() }
                .mapNotNull { parseStaffTimeLog(it) }
        }.getOrDefault(emptyList())

        // 5. Append-Only Audit Logs (newest first)
        val auditLogs = runCatching {
            if (!user.canEditOrReviewAttendance) return@runCatching emptyList()
            val snap = if (user.canViewAllBranches) {
                db.collection("auditLogs")
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(100).get().await()
            } else {
                db.collection("auditLogs").whereIn("branchId", branchIds.take(10)).limit(100).get().await()
            }
            snap.documents
                .sortedByDescending { it.getTimestamp("timestamp")?.toDate()?.time ?: 0L }
                .mapNotNull { parseAuditLog(it) }
        }.getOrDefault(emptyList())

        // 6. Parent Digital Excuse Notes (newest first; HR Operational Admin strictly excluded)
        val excuseRequests = runCatching {
            val snap = when {
                user.canViewAllBranches ->
                    db.collection("excuseRequests")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(100).get().await()
                user.canReviewParentExcuses || user.canEditStudentAttendance || user.canTakeClassRollCall ->
                    db.collection("excuseRequests").whereIn("branchId", branchIds.take(10)).limit(100).get().await()
                user.isParent ->
                    db.collection("excuseRequests").whereEqualTo("parentUid", uid).limit(50).get().await()
                else -> return@runCatching emptyList()
            }
            snap.documents
                .sortedByDescending { it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseExcuseRequest(it) }
        }.getOrDefault(emptyList())

        // 7. Branch Announcements / Notice Board (newest first)
        val announcements = runCatching {
            val snap = if (user.canViewAllBranches) {
                db.collection("announcements")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(50).get().await()
            } else {
                val allowedTargets = (branchIds + "all").distinct().take(10)
                db.collection("announcements").whereIn("branchId", allowedTargets).limit(50).get().await()
            }
            snap.documents
                .sortedByDescending { it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseAnnouncement(it) }
        }.getOrDefault(emptyList())

        // 8. Student Intake Applications (newest first)
        val studentApplications = runCatching {
            if (!user.canAccessStudentIntake) return@runCatching emptyList()
            val snap = if (user.canViewAllBranches) {
                db.collection("studentApplications")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(100).get().await()
            } else {
                db.collection("studentApplications").whereIn("branchId", branchIds.take(10)).limit(100).get().await()
            }
            snap.documents
                .sortedByDescending { it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseStudentApplication(it) }
        }.getOrDefault(emptyList())

        // 9. Tuition Payments & Digital Receipts (newest first)
        val tuitionPayments = runCatching {
            val snap = when {
                user.canViewAllBranches ->
                    db.collection("tuitionPayments")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(150).get().await()
                user.canManageTuition ->
                    db.collection("tuitionPayments")
                        .whereIn("branchId", branchIds.take(10))
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(150).get().await()
                resolvedChildUids.isNotEmpty() ->
                    db.collection("tuitionPayments").whereIn("studentUid", resolvedChildUids).limit(50).get().await()
                UserRole.STUDENT in user.allRoles && selfUids.size > 1 ->
                    db.collection("tuitionPayments").whereIn("studentUid", selfUids).limit(50).get().await()
                UserRole.STUDENT in user.allRoles ->
                    db.collection("tuitionPayments").whereEqualTo("studentUid", uid).limit(50).get().await()
                else -> return@runCatching emptyList()
            }
            snap.documents
                .sortedByDescending { it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseTuitionPayment(it) }
        }.getOrDefault(emptyList())

        // 10. Student Academic Progress Reports (newest first)
        val progressReports = runCatching {
            val snap = when {
                user.hasProvinceWideAcademicScope ->
                    db.collection("progressReports")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(150).get().await()
                user.canViewAtRiskAlerts ->
                    db.collection("progressReports").whereIn("branchId", branchIds.take(10)).limit(150).get().await()
                resolvedChildUids.isNotEmpty() ->
                    db.collection("progressReports").whereIn("studentUid", resolvedChildUids).limit(50).get().await()
                UserRole.STUDENT in user.allRoles && selfUids.size > 1 ->
                    db.collection("progressReports").whereIn("studentUid", selfUids).limit(50).get().await()
                UserRole.STUDENT in user.allRoles ->
                    db.collection("progressReports").whereEqualTo("studentUid", uid).limit(50).get().await()
                else -> return@runCatching emptyList()
            }
            snap.documents
                .sortedByDescending { it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseProgressReport(it) }
        }.getOrDefault(emptyList())

        // 11. Staff Tasks & Leader Directives (staff-only; students & parents excluded)
        val staffTasks = runCatching {
            if (!user.isEmployee) return@runCatching emptyList()
            val snap = if (user.canViewAllBranches) {
                db.collection("staffTasks")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(120).get().await()
            } else {
                val allowedBranches = (branchIds + "ALL").distinct().take(10)
                db.collection("staffTasks")
                    .whereIn("branchId", allowedBranches)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(120).get().await()
            }
            snap.documents
                .sortedByDescending { it.getLong("createdAtMillis") ?: it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseStaffTask(it) }
        }.getOrDefault(emptyList())

        // 12. Staff Leave / Day-Off Requests (staff-only; students & parents excluded)
        // Always merges a dedicated PENDING queue for reviewers so older unreviewed requests
        // can never disappear behind the 120-record Spark history cap.
        val staffLeaveRequests = runCatching {
            if (!user.isEmployee) return@runCatching emptyList()
            val historyDocs = when {
                user.canViewAllBranches ->
                    db.collection("staffLeaveRequests")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(120).get().await().documents
                user.canReviewStaffLeave ->
                    db.collection("staffLeaveRequests")
                        .whereIn("branchId", branchIds.take(10))
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(120).get().await().documents
                selfUids.size > 1 ->
                    db.collection("staffLeaveRequests")
                        .whereIn("staffUid", selfUids)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(60).get().await().documents
                else ->
                    db.collection("staffLeaveRequests")
                        .whereEqualTo("staffUid", uid)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(60).get().await().documents
            }
            val pendingDocs = runCatching {
                when {
                    user.canViewAllBranches ->
                        db.collection("staffLeaveRequests")
                            .whereEqualTo("status", StaffLeaveStatus.PENDING.id)
                            .get().await().documents
                    user.canReviewStaffLeave ->
                        db.collection("staffLeaveRequests")
                            .whereIn("branchId", branchIds.take(10))
                            .whereEqualTo("status", StaffLeaveStatus.PENDING.id)
                            .get().await().documents
                    else -> emptyList()
                }
            }.getOrDefault(emptyList())

            (pendingDocs + historyDocs)
                .associateBy { it.id }
                .values
                .sortedByDescending { it.getLong("createdAtMillis") ?: it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseStaffLeaveRequest(it) }
        }.getOrDefault(emptyList())

        // 13. Front Office Daily Cash Closes (strictly Executives + branch Front Office; Operational Admin excluded)
        val dailyCashCloses = runCatching {
            val snap = when {
                user.canViewAllBranches ->
                    db.collection("dailyCashCloses")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(90).get().await()
                user.canViewTuitionDashboard ->
                    db.collection("dailyCashCloses")
                        .whereIn("branchId", branchIds.take(10))
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(90).get().await()
                else -> return@runCatching emptyList()
            }
            snap.documents
                .sortedByDescending { it.getString("dateWita") ?: "" }
                .mapNotNull { parseDailyCashClose(it) }
        }.getOrDefault(emptyList())

        // 14. Teaching Materials & Study Links ($0 HTTPS links)
        val teachingMaterials = runCatching {
            val allowedBranches = (branchIds + "ALL").distinct().take(10)
            val snap = when {
                user.hasProvinceWideAcademicScope ->
                    db.collection("teachingMaterials")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(120).get().await()
                user.isEmployee ->
                    db.collection("teachingMaterials")
                        .whereIn("branchId", allowedBranches)
                        .limit(120).get().await()
                else ->
                    db.collection("teachingMaterials")
                        .whereEqualTo("audience", MaterialAudience.STUDENTS_AND_PARENTS.id)
                        .whereIn("branchId", allowedBranches)
                        .limit(80).get().await()
            }
            snap.documents
                .sortedByDescending { it.getLong("createdAtMillis") ?: it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
                .mapNotNull { parseTeachingMaterial(it) }
        }.getOrDefault(emptyList())

        // 15. Branch Events & Holiday Calendar
        val branchEvents = runCatching {
            val allowedBranches = (branchIds + "ALL").distinct().take(10)
            val snap = when {
                user.canViewAllBranches ->
                    db.collection("branchEvents")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(100).get().await()
                user.isEmployee ->
                    db.collection("branchEvents")
                        .whereIn("branchId", allowedBranches)
                        .limit(100).get().await()
                else ->
                    db.collection("branchEvents")
                        .whereEqualTo("audience", BranchEventAudience.ALL_USERS.id)
                        .whereIn("branchId", allowedBranches)
                        .limit(60).get().await()
            }
            snap.documents
                .sortedByDescending { it.getString("startDateWita") ?: "" }
                .mapNotNull { parseBranchEvent(it) }
        }.getOrDefault(emptyList())

        // 16. Phase 1 Unified Maker-Checker Approval Requests (100% pending reachability + parent child-only approved notices)
        val approvalRequests = runCatching {
            val merged = LinkedHashMap<String, ApprovalRequest>()
            when {
                user.canViewAllBranches || user.hasProvinceWideAcademicScope -> {
                    val recent = db.collection("approvalRequests")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(120).get().await()
                    recent.documents.mapNotNull { parseApprovalRequest(it) }.forEach { merged[it.id] = it }
                    val pending = db.collection("approvalRequests")
                        .whereEqualTo("status", ApprovalRequestStatus.PENDING.id)
                        .limit(100).get().await()
                    pending.documents.mapNotNull { parseApprovalRequest(it) }.forEach { merged[it.id] = it }
                }
                user.isEmployee -> {
                    val recent = db.collection("approvalRequests")
                        .whereIn("branchId", branchIds.take(10))
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(120).get().await()
                    recent.documents.mapNotNull { parseApprovalRequest(it) }.forEach { merged[it.id] = it }
                    val pending = db.collection("approvalRequests")
                        .whereIn("branchId", branchIds.take(10))
                        .whereEqualTo("status", ApprovalRequestStatus.PENDING.id)
                        .limit(100).get().await()
                    pending.documents.mapNotNull { parseApprovalRequest(it) }.forEach { merged[it.id] = it }
                }
                user.isParent && user.linkedStudentIds.isNotEmpty() -> {
                    val childIds = user.linkedStudentIds.distinct().take(10)
                    val approved = db.collection("approvalRequests")
                        .whereIn("studentUid", childIds)
                        .whereEqualTo("status", ApprovalRequestStatus.APPROVED.id)
                        .limit(60).get().await()
                    approved.documents
                        .mapNotNull { parseApprovalRequest(it) }
                        .filter { it.type.notifyParentOnApprove }
                        .forEach { merged[it.id] = it }
                }
            }
            merged.values.sortedByDescending { it.createdAtMillis }
        }.getOrDefault(emptyList())

        CloudSnapshot(
            users = users,
            timetables = timetables,
            studentAttendance = studentAttendance,
            staffTimeLogs = staffTimeLogs,
            auditLogs = auditLogs,
            excuseRequests = excuseRequests,
            announcements = announcements,
            studentApplications = studentApplications,
            tuitionPayments = tuitionPayments,
            progressReports = progressReports,
            staffTasks = staffTasks,
            staffLeaveRequests = staffLeaveRequests,
            dailyCashCloses = dailyCashCloses,
            teachingMaterials = teachingMaterials,
            branchEvents = branchEvents,
            approvalRequests = approvalRequests,
            hasMoreUsers = users.size >= 200
        )
    }

    /**
     * On-demand cursor pagination for directories exceeding 200 profiles ($0 on Spark).
     * Zero extra reads on normal logins; only called when Owner / Op Admin taps "Load More Profiles".
     */
    suspend fun fetchMoreUsers(
        user: PortalUser,
        afterUid: String,
        pageSize: Long = 200L
    ): Result<List<PortalUser>> = runCatching {
        if (auth.currentUser == null) error("Sign in first.")
        val branchIds = user.assignments.map { it.branch.id }.distinct().ifEmpty { listOf(user.primaryBranch.id) }
        val snap = when {
            user.canViewAllBranches ->
                db.collection("users")
                    .orderBy(com.google.firebase.firestore.FieldPath.documentId())
                    .startAfter(afterUid)
                    .limit(pageSize)
                    .get().await()
            user.canManageDirectory ->
                db.collection("users")
                    .whereArrayContainsAny("branchIds", branchIds.take(10))
                    .orderBy(com.google.firebase.firestore.FieldPath.documentId())
                    .startAfter(afterUid)
                    .limit(pageSize)
                    .get().await()
            else -> return@runCatching emptyList()
        }
        snap.documents.map { parsePortalUser(it) }
    }

    /** 1-read cloud duplicate-email check across the full /users collection. */
    suspend fun userEmailExistsInCloud(email: String): Result<Boolean> = runCatching {
        if (auth.currentUser == null) return@runCatching false
        val normalized = email.trim().lowercase()
        val snap = db.collection("users")
            .whereEqualTo("email", normalized)
            .limit(1)
            .get()
            .await()
        !snap.isEmpty
    }

    /**
     * 1-Tap Cloud Setup for Owner / Operational Admin:
     * - Owner: seeds all 6 equal Gorontalo branches and registers approved Kiosk devices (`kiosk_{branch}_fo`) for all 6 branches.
     * - Operational Admin: registers the approved Kiosk device for their assigned branch (`targetBranch`).
     */
    suspend fun initializeKotaGorontaloCloud(
        isOwner: Boolean,
        actorName: String,
        starterTimetables: List<TimetableEntry>,
        targetBranch: Branch = Branch.KOTA_GORONTALO,
        canSyncTimetables: Boolean = isOwner
    ): Result<String> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Please sign in with a real Firebase account first.")
        var createdItems = 0

        if (isOwner) {
            Branch.entries.forEach { branch ->
                // Exact schema required by isValidBranch() in firestore.rules
                val branchPayload = hashMapOf(
                    "displayName" to branch.displayName,
                    "isPilot" to branch.isPilot,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("branches").document(branch.id).set(branchPayload, SetOptions.merge()).await()
                createdItems++

                val branchKioskId = "kiosk_${branch.id}_fo"
                val kioskPayload = hashMapOf(
                    "branchId" to branch.id,
                    "label" to "${branch.displayName} Front Office Kiosk",
                    "active" to true,
                    "registeredByUid" to actorUid
                )
                db.collection("kioskDevices").document(branchKioskId).set(kioskPayload, SetOptions.merge()).await()
                createdItems++
            }
        } else {
            // Register the approved Kiosk device for the Operational Admin's assigned branch
            val kioskId = "kiosk_${targetBranch.id}_fo"
            val kioskPayload = hashMapOf(
                "branchId" to targetBranch.id,
                "label" to "${targetBranch.displayName} Front Office Kiosk",
                "active" to true,
                "registeredByUid" to actorUid
            )
            db.collection("kioskDevices").document(kioskId).set(kioskPayload, SetOptions.merge()).await()
            createdItems++
        }

        if (canSyncTimetables) {
            val branchTimetables = if (isOwner) {
                starterTimetables
            } else {
                starterTimetables.filter { it.branch == targetBranch }
            }
            branchTimetables.forEach { entry ->
                syncTimetableEntry(entry).getOrThrow()
                createdItems++
            }
        }

        val auditBranchId = if (isOwner) Branch.KOTA_GORONTALO.id else targetBranch.id
        val summaryLabel = if (isOwner) {
            "Registered Kiosk devices for all 6 equal Gorontalo branches"
        } else {
            "Registered Kiosk 'kiosk_${targetBranch.id}_fo'"
        }
        val auditPayload = hashMapOf(
            "actorUid" to actorUid,
            "actorName" to actorName,
            "branchId" to auditBranchId,
            "action" to "Branch Cloud Setup",
            "detail" to "$summaryLabel and synced $createdItems starter cloud records",
            "reason" to "MyLiberty cloud provisioning",
            "timestamp" to FieldValue.serverTimestamp()
        )
        db.collection("auditLogs").add(auditPayload).await()

        "Cloud setup complete! $summaryLabel and synced $createdItems records to Firestore."
    }

    suspend fun syncStudentAttendance(record: StudentAttendanceRecord): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf<String, Any?>(
            "studentUid" to record.studentUid,
            "studentName" to record.studentName,
            "branchId" to record.branch.id,
            "className" to record.className,
            "date" to record.date,
            "status" to record.status.name,
            "scope" to record.scope.name,
            "kioskDeviceId" to record.kioskDeviceId,
            "recordedByUid" to actorUid,
            "recordedAt" to FieldValue.serverTimestamp()
        )
        db.collection("attendanceRecords").document(record.id).set(payload).await()
    }

    /**
     * Updates ONLY mutable status fields on an existing attendance record so immutable
     * fields (`studentUid`, `branchId`, `date`, `recordedAt`) remain untouched per `firestore.rules`.
     */
    suspend fun updateStudentAttendanceStatus(
        recordId: String,
        newStatus: AttendanceStatus
    ): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val updates = mapOf<String, Any>(
            "status" to newStatus.name,
            "recordedByUid" to actorUid
        )
        db.collection("attendanceRecords").document(recordId).update(updates).await()
    }

    suspend fun syncStaffTimeLog(
        log: StaffTimeLog,
        isUpdate: Boolean = false,
        punchMode: KioskPunchMode? = null
    ): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val deterministicId = "${log.staffUid}_${log.date}"
        val docRef = db.collection("staffTimeLogs").document(deterministicId)
        val kioskId = log.kioskDeviceId ?: "kiosk_${log.branch.id}_fo"
        if (isUpdate) {
            val updates: HashMap<String, Any?> = when (punchMode) {
                KioskPunchMode.CLOCK_IN -> hashMapOf(
                    "clockInTime" to log.clockInTime,
                    "clockInAt" to FieldValue.serverTimestamp(),
                    "kioskDeviceId" to kioskId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                KioskPunchMode.CLOCK_OUT -> hashMapOf(
                    "clockOutTime" to log.clockOutTime,
                    "clockOutAt" to FieldValue.serverTimestamp(),
                    "kioskDeviceId" to kioskId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                null -> hashMapOf(
                    "clockOutTime" to log.clockOutTime,
                    "clockOutAt" to FieldValue.serverTimestamp(),
                    "note" to log.note,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.update(updates).await()
        } else {
            val isDirectClockOutOnly = punchMode == KioskPunchMode.CLOCK_OUT &&
                log.clockInTime.equals("Missing", ignoreCase = true)
            val payload = hashMapOf<String, Any?>(
                "staffUid" to log.staffUid,
                "staffName" to log.staffName,
                "branchId" to log.branch.id,
                "date" to log.date,
                "clockInTime" to log.clockInTime,
                "clockOutTime" to log.clockOutTime,
                "kioskDeviceId" to kioskId,
                "note" to log.note,
                "recordedByUid" to actorUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isDirectClockOutOnly) {
                payload["clockOutAt"] = FieldValue.serverTimestamp()
            } else {
                payload["clockInAt"] = FieldValue.serverTimestamp()
            }
            docRef.set(payload).await()
        }
    }

    suspend fun syncAuditLog(entry: AuditLogEntry, branchId: String): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf(
            "actorUid" to actorUid,
            "actorName" to entry.actorName,
            "branchId" to branchId,
            "action" to entry.action,
            "detail" to entry.detail,
            "reason" to entry.reason,
            "timestamp" to FieldValue.serverTimestamp()
        )
        db.collection("auditLogs").document(entry.id).set(payload).await()
    }

    private fun userProfilePayload(user: PortalUser): HashMap<String, Any?> {
        val payload = hashMapOf<String, Any?>(
            "displayName" to user.displayName,
            "email" to user.email.trim().lowercase(),
            "badgeToken" to user.badgeToken,
            "badgeActive" to user.badgeActive,
            "roles" to user.assignments.map { it.role.id }.distinct(),
            "branchIds" to user.assignments.map { it.branch.id }.distinct(),
            "linkedStudentIds" to user.linkedStudentIds,
            "studentDivision" to user.studentDivision?.id,
            "ageGroup" to user.ageGroup?.id,
            "academicLevel" to user.academicLevel?.id
        )
        user.claimedFromUid?.let { payload["claimedFromUid"] = it }
        return payload
    }

    suspend fun syncUserProfile(user: PortalUser): Result<Unit> = runCatching {
        if (auth.currentUser == null) return@runCatching
        db.collection("users").document(user.uid).set(userProfilePayload(user)).await()
    }

    suspend fun syncGuardianLink(
        parentUid: String,
        studentUid: String,
        branchId: String
    ): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val docId = "${parentUid}_${studentUid}"
        val payload = hashMapOf(
            "parentUid" to parentUid,
            "studentUid" to studentUid,
            "branchId" to branchId,
            "verifiedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("guardianLinks").document(docId).set(payload).await()
    }

    suspend fun deleteGuardianLink(parentUid: String, studentUid: String): Result<Unit> = runCatching {
        if (auth.currentUser == null) return@runCatching
        val docId = "${parentUid}_${studentUid}"
        db.collection("guardianLinks").document(docId).delete().await()
    }

    /** Atomically updates parent.linkedStudentIds AND creates /guardianLinks/{parent}_{student} in one WriteBatch ($0). */
    suspend fun linkGuardianAtomic(
        parent: PortalUser,
        studentUid: String,
        branchId: String
    ): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val docId = "${parent.uid}_${studentUid}"
        val linkPayload = hashMapOf(
            "parentUid" to parent.uid,
            "studentUid" to studentUid,
            "branchId" to branchId,
            "verifiedByUid" to actorUid,
            "createdAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        batch.set(db.collection("users").document(parent.uid), userProfilePayload(parent))
        batch.set(db.collection("guardianLinks").document(docId), linkPayload)
        batch.commit().await()
    }

    /** Atomically updates parent.linkedStudentIds AND deletes /guardianLinks/{parent}_{student} in one WriteBatch ($0). */
    suspend fun unlinkGuardianAtomic(
        parent: PortalUser,
        studentUid: String
    ): Result<Unit> = runCatching {
        if (auth.currentUser == null) error("Sign in first.")
        val docId = "${parent.uid}_${studentUid}"
        val batch = db.batch()
        batch.set(db.collection("users").document(parent.uid), userProfilePayload(parent))
        batch.delete(db.collection("guardianLinks").document(docId))
        batch.commit().await()
    }

    private fun timetablePayload(entry: TimetableEntry): HashMap<String, Any?> = hashMapOf(
        "branchId" to entry.branch.id,
        "divisionId" to entry.division.id,
        "className" to entry.className,
        "room" to entry.room,
        "instructorName" to entry.instructorName,
        "dayOfWeek" to entry.dayOfWeek,
        "startTime" to entry.startTime,
        "endTime" to entry.endTime,
        "ageGroup" to entry.ageGroup?.id,
        "academicLevel" to entry.academicLevel?.id,
        "enrolledStudentIds" to entry.enrolledStudentIds,
        "maxCapacity" to entry.maxCapacity.coerceIn(1, 50),
        "minQuorum" to entry.minQuorum.coerceIn(1, entry.maxCapacity.coerceIn(1, 50)),
        "status" to entry.status.name,
        "substituteInstructorUid" to entry.substituteInstructorUid,
        "substituteInstructorName" to entry.substituteInstructorName,
        "instructorUid" to entry.instructorUid
    )

    suspend fun syncTimetableEntry(entry: TimetableEntry): Result<Unit> = runCatching {
        if (auth.currentUser == null) return@runCatching
        db.collection("timetables").document(entry.id).set(timetablePayload(entry)).await()
    }

    /** Atomically commits both source and destination Class Batches in a single Firestore WriteBatch ($0). */
    suspend fun syncTimetableTransferAtomic(
        updatedFrom: TimetableEntry,
        updatedTo: TimetableEntry
    ): Result<Unit> = runCatching {
        if (auth.currentUser == null) return@runCatching
        val batch = db.batch()
        batch.set(db.collection("timetables").document(updatedFrom.id), timetablePayload(updatedFrom))
        batch.set(db.collection("timetables").document(updatedTo.id), timetablePayload(updatedTo))
        batch.commit().await()
    }

    /** Narrow substitute-only update so Instructor Leader can assign/clear substitutes without full batch write permissions. */
    suspend fun updateTimetableSubstitute(
        classId: String,
        substituteUid: String?,
        substituteName: String?
    ): Result<Unit> = runCatching {
        if (auth.currentUser == null) return@runCatching
        val updates = hashMapOf<String, Any?>(
            "substituteInstructorUid" to substituteUid,
            "substituteInstructorName" to substituteName
        )
        db.collection("timetables").document(classId).update(updates).await()
    }

    suspend fun deleteTimetableEntry(entryId: String): Result<Unit> = runCatching {
        if (auth.currentUser == null) return@runCatching
        db.collection("timetables").document(entryId).delete().await()
    }

    suspend fun createExcuseRequest(req: ExcuseRequest): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf(
            "studentUid" to req.studentUid,
            "studentName" to req.studentName,
            "parentUid" to actorUid,
            "parentName" to req.parentName,
            "branchId" to req.branch.id,
            "date" to req.date,
            "reason" to req.reason,
            "status" to ExcuseStatus.PENDING.name,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("excuseRequests").document(req.id).set(payload).await()
    }

    suspend fun reviewExcuseRequest(
        requestId: String,
        newStatus: ExcuseStatus,
        reviewerName: String
    ): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val updates = mapOf<String, Any>(
            "status" to newStatus.name,
            "reviewedByUid" to actorUid,
            "reviewedByName" to reviewerName,
            "reviewedAt" to FieldValue.serverTimestamp()
        )
        db.collection("excuseRequests").document(requestId).update(updates).await()
    }

    suspend fun createAnnouncement(announcement: BranchAnnouncement): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf(
            "title" to announcement.title,
            "body" to announcement.body,
            "branchId" to announcement.branchId,
            "pinned" to announcement.pinned,
            "authorUid" to actorUid,
            "authorName" to announcement.authorName,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("announcements").document(announcement.id).set(payload).await()
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> = runCatching {
        if (auth.currentUser == null) return@runCatching
        db.collection("announcements").document(announcementId).delete().await()
    }

    suspend fun createStudentApplication(app: StudentApplication): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf<String, Any?>(
            "studentName" to app.studentName,
            "studentEmail" to app.studentEmail,
            "parentName" to app.parentName,
            "parentPhone" to app.parentPhone,
            "branchId" to app.branch.id,
            "divisionId" to app.division.id,
            "ageGroup" to app.ageGroup?.id,
            "academicLevel" to app.academicLevel?.id,
            "paymentPlan" to app.paymentPlan.name,
            "notes" to app.notes,
            "status" to ApplicationStatus.PENDING.name,
            "submittedByUid" to actorUid,
            "submittedByName" to app.submittedByName,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("studentApplications").document(app.id).set(payload).await()
    }

    private fun studentApplicationUpdatePayload(
        app: StudentApplication,
        actorUid: String
    ): HashMap<String, Any?> = hashMapOf(
        "divisionId" to app.division.id,
        "ageGroup" to app.ageGroup?.id,
        "academicLevel" to app.academicLevel?.id,
        "paymentPlan" to app.paymentPlan.name,
        "status" to app.status.name,
        "archiveReason" to app.archiveReason,
        "enrolledStudentUid" to app.enrolledStudentUid,
        "reviewedByUid" to actorUid,
        "reviewedByName" to app.reviewedByName,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun updateStudentApplication(app: StudentApplication): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        db.collection("studentApplications")
            .document(app.id)
            .update(studentApplicationUpdatePayload(app, actorUid))
            .await()
    }

    /**
     * Atomically commits Student profile, optional Parent profile + Guardian link,
     * optional Class Batch enrollment, and StudentApplication status update in one
     * Firestore WriteBatch ($0 on Spark) so partial enrollments cannot happen.
     */
    suspend fun approveStudentApplicationAtomic(
        application: StudentApplication,
        enrolledStudent: PortalUser,
        createdParent: PortalUser?,
        enrolledBatch: TimetableEntry?
    ): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val batch = db.batch()
        batch.set(
            db.collection("users").document(enrolledStudent.uid),
            userProfilePayload(enrolledStudent)
        )
        if (createdParent != null) {
            batch.set(
                db.collection("users").document(createdParent.uid),
                userProfilePayload(createdParent)
            )
            val linkDocId = "${createdParent.uid}_${enrolledStudent.uid}"
            val linkPayload = hashMapOf(
                "parentUid" to createdParent.uid,
                "studentUid" to enrolledStudent.uid,
                "branchId" to application.branch.id,
                "verifiedByUid" to actorUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.set(db.collection("guardianLinks").document(linkDocId), linkPayload)
        }
        if (enrolledBatch != null) {
            batch.set(
                db.collection("timetables").document(enrolledBatch.id),
                timetablePayload(enrolledBatch)
            )
        }
        batch.update(
            db.collection("studentApplications").document(application.id),
            studentApplicationUpdatePayload(application, actorUid)
        )
        batch.commit().await()
    }

    /**
     * Fetches ALL of today's CASH tuition receipts for a single branch directly from Firestore
     * (no 150-record cap, using the free branchId+createdAt composite index) so Daily Cash Close
     * calculates expectedCashIdr and cashReceiptCount from a complete, up-to-date server set.
     */
    suspend fun fetchBranchTodayCashSummary(
        branchId: String,
        startOfTodayWita: Date
    ): Result<Pair<Long, Int>> = runCatching {
        if (auth.currentUser == null) error("Sign in first.")
        val snap = db.collection("tuitionPayments")
            .whereEqualTo("branchId", branchId)
            .whereGreaterThanOrEqualTo("createdAt", com.google.firebase.Timestamp(startOfTodayWita))
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .get()
            .await()
        val cashDocs = snap.documents.filter { it.getString("method") == PaymentMethod.CASH.name }
        val totalPaid = cashDocs.sumOf { it.getLong("amountPaidIdr") ?: 0L }
        totalPaid to cashDocs.size
    }

    suspend fun createTuitionPayment(payment: TuitionPayment): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf<String, Any?>(
            "receiptNumber" to payment.receiptNumber,
            "studentUid" to payment.studentUid,
            "studentName" to payment.studentName,
            "branchId" to payment.branch.id,
            "divisionId" to payment.division.id,
            "periodLabel" to payment.periodLabel,
            "paymentPlan" to payment.paymentPlan.name,
            "method" to payment.method.name,
            "amountDueIdr" to payment.amountDueIdr,
            "amountPaidIdr" to payment.amountPaidIdr,
            "status" to payment.status.name,
            "parentPhone" to payment.parentPhone,
            "note" to payment.note,
            "recordedByUid" to actorUid,
            "recordedByName" to payment.recordedByName,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("tuitionPayments").document(payment.id).set(payload).await()
    }

    suspend fun createProgressReport(report: StudentProgressReport): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf<String, Any?>(
            "studentUid" to report.studentUid,
            "studentName" to report.studentName,
            "branchId" to report.branch.id,
            "divisionId" to report.division.id,
            "academicLevel" to report.academicLevel?.id,
            "termLabel" to report.termLabel,
            "speakingScore" to report.speakingScore,
            "listeningScore" to report.listeningScore,
            "readingScore" to report.readingScore,
            "writingScore" to report.writingScore,
            "overallScore" to report.overallScore,
            "promotionReady" to report.promotionReady,
            "teacherNote" to report.teacherNote,
            "instructorUid" to actorUid,
            "instructorName" to report.instructorName,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("progressReports").document(report.id).set(payload).await()
    }

    suspend fun deleteProgressReport(reportId: String): Result<Unit> = runCatching {
        if (auth.currentUser == null) return@runCatching
        db.collection("progressReports").document(reportId).delete().await()
    }

    // --- Firestore Document Parsers ---
    private fun parsePortalUser(doc: DocumentSnapshot, fallbackEmail: String = ""): PortalUser {
        val uid = doc.id
        val roleIds = (doc.get("roles") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val branchIds = (doc.get("branchIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val parsedBranches = branchIds.mapNotNull { bId -> Branch.entries.firstOrNull { it.id == bId } }
            .ifEmpty { listOf(Branch.KOTA_GORONTALO) }
        val studentDiv = Division.entries.firstOrNull { it.id == doc.getString("studentDivision") }
        val ageGroup = AgeGroup.entries.firstOrNull { it.id == doc.getString("ageGroup") }
        val level = AcademicLevel.entries.firstOrNull { it.id == doc.getString("academicLevel") }
        val parsedRoles = roleIds.mapNotNull { rId -> UserRole.entries.firstOrNull { it.id == rId } }
            .ifEmpty { listOf(UserRole.STUDENT) }
        val assignments = parsedRoles.flatMap { role ->
            parsedBranches.map { branch ->
                RoleAssignment(role = role, branch = branch, division = studentDiv)
            }
        }
        val email = doc.getString("email") ?: fallbackEmail
        return PortalUser(
            uid = uid,
            displayName = doc.getString("displayName") ?: email.substringBefore("@").ifBlank { "MyLiberty User" },
            email = email,
            badgeToken = doc.getString("badgeToken") ?: "MLB-${uid.take(4).uppercase()}-${uid.takeLast(4).uppercase()}",
            badgeActive = doc.getBoolean("badgeActive") ?: true,
            assignments = assignments,
            studentDivision = studentDiv,
            ageGroup = ageGroup,
            academicLevel = level,
            linkedStudentIds = (doc.get("linkedStudentIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            claimedFromUid = doc.getString("claimedFromUid")
        )
    }

    private fun parseTimetable(doc: DocumentSnapshot): TimetableEntry? {
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: return null
        val division = Division.entries.firstOrNull { it.id == doc.getString("divisionId") } ?: return null
        return TimetableEntry(
            id = doc.id,
            branch = branch,
            division = division,
            className = doc.getString("className") ?: return null,
            room = doc.getString("room") ?: "TBD",
            instructorName = doc.getString("instructorName") ?: "Instructor",
            dayOfWeek = doc.getString("dayOfWeek") ?: "Mon",
            startTime = doc.getString("startTime") ?: "08:00",
            endTime = doc.getString("endTime") ?: "09:30",
            ageGroup = AgeGroup.entries.firstOrNull { it.id == doc.getString("ageGroup") },
            academicLevel = AcademicLevel.entries.firstOrNull { it.id == doc.getString("academicLevel") },
            enrolledStudentIds = (doc.get("enrolledStudentIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            maxCapacity = (doc.getLong("maxCapacity") ?: 15L).toInt().coerceIn(1, 50),
            minQuorum = (doc.getLong("minQuorum") ?: 4L).toInt().coerceIn(1, 50),
            status = ClassBatchStatus.entries.firstOrNull { it.name == doc.getString("status") } ?: ClassBatchStatus.OPEN,
            substituteInstructorUid = doc.getString("substituteInstructorUid"),
            substituteInstructorName = doc.getString("substituteInstructorName"),
            instructorUid = doc.getString("instructorUid")
        )
    }

    private fun parseStudentAttendance(doc: DocumentSnapshot): StudentAttendanceRecord? {
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: Branch.KOTA_GORONTALO
        val status = AttendanceStatus.entries.firstOrNull { it.name == doc.getString("status") } ?: AttendanceStatus.PRESENT
        val scope = CheckInScope.entries.firstOrNull { it.name == doc.getString("scope") } ?: CheckInScope.BRANCH_ARRIVAL
        val ts = doc.getTimestamp("recordedAt")?.toDate()
        val timeLabel = ts?.let { WitaClock.formatTimeWita(it) } ?: "Synced"
        return StudentAttendanceRecord(
            id = doc.id,
            studentUid = doc.getString("studentUid") ?: return null,
            studentName = doc.getString("studentName") ?: "Student",
            branch = branch,
            className = doc.getString("className") ?: "Class",
            date = doc.getString("date") ?: "",
            timeLabel = timeLabel,
            status = status,
            scope = scope,
            recordedBy = doc.getString("recordedByUid") ?: "Kiosk",
            kioskDeviceId = doc.getString("kioskDeviceId")
        )
    }

    private fun parseStaffTimeLog(doc: DocumentSnapshot): StaffTimeLog? {
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: Branch.KOTA_GORONTALO
        val inTs = doc.getTimestamp("clockInAt")?.toDate()
        val outTs = doc.getTimestamp("clockOutAt")?.toDate()
        return StaffTimeLog(
            id = doc.id,
            staffUid = doc.getString("staffUid") ?: return null,
            staffName = doc.getString("staffName") ?: "Staff",
            roleLabel = "Staff",
            branch = branch,
            date = doc.getString("date") ?: "",
            clockInTime = doc.getString("clockInTime") ?: inTs?.let { WitaClock.formatTimeWita(it) } ?: "Recorded",
            clockOutTime = doc.getString("clockOutTime") ?: outTs?.let { WitaClock.formatTimeWita(it) },
            kioskDeviceId = doc.getString("kioskDeviceId"),
            note = doc.getString("note")
        )
    }

    private fun parseAuditLog(doc: DocumentSnapshot): AuditLogEntry? {
        val ts = doc.getTimestamp("timestamp")?.toDate() ?: Date()
        return AuditLogEntry(
            id = doc.id,
            timestampLabel = WitaClock.formatDateTimeWita(ts),
            actorName = doc.getString("actorName") ?: doc.getString("actorUid") ?: "Staff",
            action = doc.getString("action") ?: return null,
            detail = doc.getString("detail") ?: "",
            reason = doc.getString("reason") ?: ""
        )
    }

    private fun parseExcuseRequest(doc: DocumentSnapshot): ExcuseRequest? {
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: Branch.KOTA_GORONTALO
        val status = ExcuseStatus.entries.firstOrNull { it.name == doc.getString("status") } ?: ExcuseStatus.PENDING
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        return ExcuseRequest(
            id = doc.id,
            studentUid = doc.getString("studentUid") ?: return null,
            studentName = doc.getString("studentName") ?: "Student",
            parentUid = doc.getString("parentUid") ?: return null,
            parentName = doc.getString("parentName") ?: "Parent",
            branch = branch,
            date = doc.getString("date") ?: WitaClock.todayYmd(),
            reason = doc.getString("reason") ?: "",
            status = status,
            reviewedByName = doc.getString("reviewedByName"),
            createdAtLabel = WitaClock.formatDateTimeWita(ts)
        )
    }

    private fun parseAnnouncement(doc: DocumentSnapshot): BranchAnnouncement? {
        val title = doc.getString("title") ?: return null
        val body = doc.getString("body") ?: return null
        val branchId = doc.getString("branchId") ?: Branch.KOTA_GORONTALO.id
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        return BranchAnnouncement(
            id = doc.id,
            title = title,
            body = body,
            branchId = branchId,
            pinned = doc.getBoolean("pinned") ?: false,
            authorUid = doc.getString("authorUid") ?: "",
            authorName = doc.getString("authorName") ?: "MyLiberty Staff",
            createdAtLabel = WitaClock.formatDateTimeWita(ts)
        )
    }

    private fun parseStudentApplication(doc: DocumentSnapshot): StudentApplication? {
        val studentName = doc.getString("studentName") ?: return null
        val studentEmail = doc.getString("studentEmail") ?: return null
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: Branch.KOTA_GORONTALO
        val division = Division.entries.firstOrNull { it.id == doc.getString("divisionId") } ?: Division.ENGLISH_COURSE
        val ageGroup = AgeGroup.entries.firstOrNull { it.id == doc.getString("ageGroup") }
        val level = AcademicLevel.entries.firstOrNull { it.id == doc.getString("academicLevel") }
        val plan = PaymentPlan.entries.firstOrNull { it.name == doc.getString("paymentPlan") } ?: PaymentPlan.MONTHLY
        val status = ApplicationStatus.entries.firstOrNull { it.name == doc.getString("status") } ?: ApplicationStatus.PENDING
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        return StudentApplication(
            id = doc.id,
            studentName = studentName,
            studentEmail = studentEmail,
            parentName = doc.getString("parentName").orEmpty(),
            parentPhone = doc.getString("parentPhone").orEmpty(),
            branch = branch,
            division = division,
            ageGroup = ageGroup,
            academicLevel = level,
            paymentPlan = plan,
            notes = doc.getString("notes").orEmpty(),
            status = status,
            archiveReason = doc.getString("archiveReason"),
            enrolledStudentUid = doc.getString("enrolledStudentUid"),
            submittedByUid = doc.getString("submittedByUid").orEmpty(),
            submittedByName = doc.getString("submittedByName") ?: "Staff",
            reviewedByName = doc.getString("reviewedByName"),
            createdAtLabel = WitaClock.formatDateTimeWita(ts)
        )
    }

    private fun parseTuitionPayment(doc: DocumentSnapshot): TuitionPayment? {
        val receiptNo = doc.getString("receiptNumber") ?: return null
        val studentUid = doc.getString("studentUid") ?: return null
        val studentName = doc.getString("studentName") ?: "Student"
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: Branch.KOTA_GORONTALO
        val division = Division.entries.firstOrNull { it.id == doc.getString("divisionId") } ?: Division.ENGLISH_COURSE
        val plan = PaymentPlan.entries.firstOrNull { it.name == doc.getString("paymentPlan") } ?: PaymentPlan.MONTHLY
        val method = PaymentMethod.entries.firstOrNull { it.name == doc.getString("method") } ?: PaymentMethod.CASH
        val status = TuitionStatus.entries.firstOrNull { it.name == doc.getString("status") } ?: TuitionStatus.PAID
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        return TuitionPayment(
            id = doc.id,
            receiptNumber = receiptNo,
            studentUid = studentUid,
            studentName = studentName,
            branch = branch,
            division = division,
            periodLabel = doc.getString("periodLabel") ?: "",
            paymentPlan = plan,
            method = method,
            amountDueIdr = doc.getLong("amountDueIdr") ?: 0L,
            amountPaidIdr = doc.getLong("amountPaidIdr") ?: 0L,
            status = status,
            parentPhone = doc.getString("parentPhone").orEmpty(),
            note = doc.getString("note").orEmpty(),
            recordedByUid = doc.getString("recordedByUid").orEmpty(),
            recordedByName = doc.getString("recordedByName") ?: "Staff",
            createdAtLabel = WitaClock.formatDateTimeWita(ts)
        )
    }

    private fun parseProgressReport(doc: DocumentSnapshot): StudentProgressReport? {
        val studentUid = doc.getString("studentUid") ?: return null
        val studentName = doc.getString("studentName") ?: "Student"
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: Branch.KOTA_GORONTALO
        val division = Division.entries.firstOrNull { it.id == doc.getString("divisionId") } ?: Division.ENGLISH_COURSE
        val level = AcademicLevel.entries.firstOrNull { it.id == doc.getString("academicLevel") }
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        return StudentProgressReport(
            id = doc.id,
            studentUid = studentUid,
            studentName = studentName,
            branch = branch,
            division = division,
            academicLevel = level,
            termLabel = doc.getString("termLabel") ?: "",
            speakingScore = (doc.getLong("speakingScore") ?: 0L).toInt(),
            listeningScore = (doc.getLong("listeningScore") ?: 0L).toInt(),
            readingScore = (doc.getLong("readingScore") ?: 0L).toInt(),
            writingScore = (doc.getLong("writingScore") ?: 0L).toInt(),
            overallScore = (doc.getLong("overallScore") ?: 0L).toInt(),
            promotionReady = doc.getBoolean("promotionReady") ?: false,
            teacherNote = doc.getString("teacherNote").orEmpty(),
            instructorUid = doc.getString("instructorUid").orEmpty(),
            instructorName = doc.getString("instructorName") ?: "Instructor",
            createdAtLabel = WitaClock.formatDateTimeWita(ts),
            createdAtMillis = ts.time
        )
    }

    suspend fun pushStaffTask(task: StaffTask): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val payload = hashMapOf<String, Any?>(
            "id" to task.id,
            "branchId" to task.branchIdOrAll,
            "title" to task.title,
            "details" to task.details,
            "taskType" to task.taskType.id,
            "priority" to task.priority.id,
            "isPinned" to task.isPinned,
            "assigneeType" to task.assigneeType.id,
            "assigneeValue" to task.assigneeValue,
            "assigneeName" to task.assigneeName,
            "dueDateWita" to task.dueDateWita,
            "completed" to false,
            "completedByUid" to null,
            "completedByName" to null,
            "completedAtMillis" to null,
            "createdByUid" to actorUid,
            "createdByName" to task.createdByName,
            "createdAtMillis" to task.createdAtMillis,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("staffTasks").document(task.id).set(payload).await()
    }

    suspend fun updateStaffTaskCompletion(task: StaffTask): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val updates = hashMapOf<String, Any?>(
            "completed" to task.completed,
            "completedByUid" to if (task.completed) actorUid else null,
            "completedByName" to if (task.completed) task.completedByName else null,
            "completedAtMillis" to if (task.completed) (task.completedAtMillis ?: System.currentTimeMillis()) else null,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("staffTasks").document(task.id).update(updates).await()
    }

    suspend fun updateStaffTaskPin(task: StaffTask): Result<Unit> = runCatching {
        val updates = hashMapOf<String, Any?>(
            "isPinned" to task.isPinned,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("staffTasks").document(task.id).update(updates).await()
    }

    suspend fun deleteStaffTask(taskId: String): Result<Unit> = runCatching {
        db.collection("staffTasks").document(taskId).delete().await()
    }

    private fun parseStaffTask(doc: DocumentSnapshot): StaffTask? {
        val title = doc.getString("title") ?: return null
        val branchId = doc.getString("branchId") ?: "ALL"
        val branch = if (branchId == "ALL") null else Branch.entries.firstOrNull { it.id == branchId }
        val taskType = StaffTaskType.entries.firstOrNull { it.id == doc.getString("taskType") } ?: StaffTaskType.DIRECTIVE
        val priority = StaffTaskPriority.entries.firstOrNull { it.id == doc.getString("priority") } ?: StaffTaskPriority.NORMAL
        val assigneeType = StaffTaskAssigneeType.entries.firstOrNull { it.id == doc.getString("assigneeType") } ?: StaffTaskAssigneeType.ALL_STAFF
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        val createdAtMillis = doc.getLong("createdAtMillis") ?: ts.time
        return StaffTask(
            id = doc.id,
            branch = branch,
            title = title,
            details = doc.getString("details").orEmpty(),
            taskType = taskType,
            priority = priority,
            isPinned = doc.getBoolean("isPinned") ?: false,
            assigneeType = assigneeType,
            assigneeValue = doc.getString("assigneeValue") ?: "all",
            assigneeName = doc.getString("assigneeName") ?: "All Staff",
            dueDateWita = doc.getString("dueDateWita"),
            completed = doc.getBoolean("completed") ?: false,
            completedByUid = doc.getString("completedByUid"),
            completedByName = doc.getString("completedByName"),
            completedAtMillis = doc.getLong("completedAtMillis"),
            createdByUid = doc.getString("createdByUid").orEmpty(),
            createdByName = doc.getString("createdByName") ?: "Leader",
            createdAtLabel = WitaClock.formatDateTimeWita(ts),
            createdAtMillis = createdAtMillis
        )
    }

    suspend fun pushStaffLeaveRequest(req: StaffLeaveRequest): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val payload = hashMapOf<String, Any?>(
            "id" to req.id,
            "staffUid" to actorUid,
            "staffName" to req.staffName,
            "roleLabel" to req.roleLabel,
            "branchId" to req.branch.id,
            "leaveType" to req.leaveType.id,
            "startDateWita" to req.startDateWita,
            "endDateWita" to req.endDateWita,
            "dayPortion" to req.dayPortion.id,
            "reason" to req.reason,
            "status" to StaffLeaveStatus.PENDING.id,
            "reviewedByUid" to null,
            "reviewedByName" to null,
            "reviewNote" to "",
            "createdAtMillis" to req.createdAtMillis,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("staffLeaveRequests").document(req.id).set(payload).await()
    }

    suspend fun reviewStaffLeaveRequest(req: StaffLeaveRequest): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val updates = hashMapOf<String, Any?>(
            "status" to req.status.id,
            "reviewedByUid" to actorUid,
            "reviewedByName" to (req.reviewedByName ?: "Leader"),
            "reviewNote" to req.reviewNote,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("staffLeaveRequests").document(req.id).update(updates).await()
    }

    suspend fun deleteStaffLeaveRequest(requestId: String): Result<Unit> = runCatching {
        db.collection("staffLeaveRequests").document(requestId).delete().await()
    }

    private fun parseStaffLeaveRequest(doc: DocumentSnapshot): StaffLeaveRequest? {
        val staffUid = doc.getString("staffUid") ?: return null
        val staffName = doc.getString("staffName") ?: "Staff"
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: Branch.KOTA_GORONTALO
        val leaveType = StaffLeaveType.entries.firstOrNull { it.id == doc.getString("leaveType") } ?: StaffLeaveType.IZIN
        val dayPortion = StaffLeaveDayPortion.entries.firstOrNull { it.id == doc.getString("dayPortion") } ?: StaffLeaveDayPortion.FULL_DAY
        val status = StaffLeaveStatus.entries.firstOrNull { it.id == doc.getString("status") } ?: StaffLeaveStatus.PENDING
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        val createdAtMillis = doc.getLong("createdAtMillis") ?: ts.time
        return StaffLeaveRequest(
            id = doc.id,
            staffUid = staffUid,
            staffName = staffName,
            roleLabel = doc.getString("roleLabel") ?: "Staff",
            branch = branch,
            leaveType = leaveType,
            startDateWita = doc.getString("startDateWita") ?: WitaClock.todayYmd(),
            endDateWita = doc.getString("endDateWita") ?: WitaClock.todayYmd(),
            dayPortion = dayPortion,
            reason = doc.getString("reason").orEmpty(),
            status = status,
            reviewedByUid = doc.getString("reviewedByUid"),
            reviewedByName = doc.getString("reviewedByName"),
            reviewNote = doc.getString("reviewNote").orEmpty(),
            createdAtLabel = WitaClock.formatDateTimeWita(ts),
            createdAtMillis = createdAtMillis
        )
    }

    suspend fun pushDailyCashClose(close: DailyCashClose): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val payload = hashMapOf<String, Any?>(
            "id" to close.id,
            "branchId" to close.branch.id,
            "dateWita" to close.dateWita,
            "expectedCashIdr" to close.expectedCashIdr,
            "countedCashIdr" to close.countedCashIdr,
            "varianceIdr" to close.varianceIdr,
            "cashReceiptCount" to close.cashReceiptCount,
            "hasDiscrepancy" to close.hasDiscrepancy,
            "note" to close.note,
            "status" to CashCloseStatus.SUBMITTED.id,
            "submittedByUid" to actorUid,
            "submittedByName" to close.submittedByName,
            "verifiedByUid" to null,
            "verifiedByName" to null,
            "verifyNote" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("dailyCashCloses").document(close.id).set(payload).await()
    }

    suspend fun verifyDailyCashClose(close: DailyCashClose): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val updates = hashMapOf<String, Any?>(
            "status" to CashCloseStatus.VERIFIED.id,
            "verifiedByUid" to actorUid,
            "verifiedByName" to (close.verifiedByName ?: "Executive"),
            "verifyNote" to close.verifyNote,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("dailyCashCloses").document(close.id).update(updates).await()
    }

    private fun parseDailyCashClose(doc: DocumentSnapshot): DailyCashClose? {
        val dateWita = doc.getString("dateWita") ?: return null
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: Branch.KOTA_GORONTALO
        val status = CashCloseStatus.entries.firstOrNull { it.id == doc.getString("status") } ?: CashCloseStatus.SUBMITTED
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        return DailyCashClose(
            id = doc.id,
            branch = branch,
            dateWita = dateWita,
            expectedCashIdr = doc.getLong("expectedCashIdr") ?: 0L,
            countedCashIdr = doc.getLong("countedCashIdr") ?: 0L,
            varianceIdr = doc.getLong("varianceIdr") ?: 0L,
            cashReceiptCount = (doc.getLong("cashReceiptCount") ?: 0L).toInt(),
            hasDiscrepancy = doc.getBoolean("hasDiscrepancy") ?: false,
            note = doc.getString("note").orEmpty(),
            status = status,
            submittedByUid = doc.getString("submittedByUid").orEmpty(),
            submittedByName = doc.getString("submittedByName") ?: "Front Office",
            verifiedByUid = doc.getString("verifiedByUid"),
            verifiedByName = doc.getString("verifiedByName"),
            verifyNote = doc.getString("verifyNote").orEmpty(),
            createdAtLabel = WitaClock.formatDateTimeWita(ts)
        )
    }

    suspend fun pushTeachingMaterial(material: TeachingMaterial): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val payload = hashMapOf<String, Any?>(
            "id" to material.id,
            "title" to material.title,
            "description" to material.description,
            "url" to material.url,
            "materialType" to material.materialType.id,
            "divisionId" to material.division.id,
            "academicLevel" to material.academicLevel?.id,
            "branchId" to material.branchIdOrAll,
            "audience" to material.audience.id,
            "createdByUid" to actorUid,
            "createdByName" to material.createdByName,
            "createdAtMillis" to material.createdAtMillis,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("teachingMaterials").document(material.id).set(payload).await()
    }

    suspend fun deleteTeachingMaterial(materialId: String): Result<Unit> = runCatching {
        db.collection("teachingMaterials").document(materialId).delete().await()
    }

    private fun parseTeachingMaterial(doc: DocumentSnapshot): TeachingMaterial? {
        val title = doc.getString("title") ?: return null
        val url = doc.getString("url") ?: return null
        val branchId = doc.getString("branchId") ?: "ALL"
        val branch = if (branchId == "ALL") null else Branch.entries.firstOrNull { it.id == branchId }
        val division = Division.entries.firstOrNull { it.id == doc.getString("divisionId") } ?: Division.ENGLISH_COURSE
        val level = AcademicLevel.entries.firstOrNull { it.id == doc.getString("academicLevel") }
        val type = MaterialType.entries.firstOrNull { it.id == doc.getString("materialType") } ?: MaterialType.LINK
        val audience = MaterialAudience.entries.firstOrNull { it.id == doc.getString("audience") }
            ?: MaterialAudience.STUDENTS_AND_PARENTS
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        val createdAtMillis = doc.getLong("createdAtMillis") ?: ts.time
        return TeachingMaterial(
            id = doc.id,
            title = title,
            description = doc.getString("description").orEmpty(),
            url = url,
            materialType = type,
            division = division,
            academicLevel = level,
            branch = branch,
            audience = audience,
            createdByUid = doc.getString("createdByUid").orEmpty(),
            createdByName = doc.getString("createdByName") ?: "Instructor",
            createdAtLabel = WitaClock.formatDateTimeWita(ts),
            createdAtMillis = createdAtMillis
        )
    }

    suspend fun pushBranchEvent(event: BranchEvent): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val payload = hashMapOf<String, Any?>(
            "id" to event.id,
            "title" to event.title,
            "description" to event.description,
            "eventType" to event.eventType.id,
            "branchId" to event.branchIdOrAll,
            "startDateWita" to event.startDateWita,
            "endDateWita" to event.endDateWita,
            "classesSuspended" to event.classesSuspended,
            "audience" to event.audience.id,
            "createdByUid" to actorUid,
            "createdByName" to event.createdByName,
            "createdAtMillis" to event.createdAtMillis,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("branchEvents").document(event.id).set(payload).await()
    }

    suspend fun deleteBranchEvent(eventId: String): Result<Unit> = runCatching {
        db.collection("branchEvents").document(eventId).delete().await()
    }

    private fun parseBranchEvent(doc: DocumentSnapshot): BranchEvent? {
        val title = doc.getString("title") ?: return null
        val branchId = doc.getString("branchId") ?: "ALL"
        val branch = if (branchId == "ALL") null else Branch.entries.firstOrNull { it.id == branchId }
        val type = BranchEventType.entries.firstOrNull { it.id == doc.getString("eventType") } ?: BranchEventType.HOLIDAY
        val audience = BranchEventAudience.entries.firstOrNull { it.id == doc.getString("audience") }
            ?: BranchEventAudience.ALL_USERS
        val ts = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        val createdAtMillis = doc.getLong("createdAtMillis") ?: ts.time
        return BranchEvent(
            id = doc.id,
            title = title,
            description = doc.getString("description").orEmpty(),
            eventType = type,
            branch = branch,
            startDateWita = doc.getString("startDateWita") ?: WitaClock.todayYmd(),
            endDateWita = doc.getString("endDateWita") ?: WitaClock.todayYmd(),
            classesSuspended = doc.getBoolean("classesSuspended") ?: false,
            audience = audience,
            createdByUid = doc.getString("createdByUid").orEmpty(),
            createdByName = doc.getString("createdByName") ?: "Leader",
            createdAtLabel = WitaClock.formatDateTimeWita(ts),
            createdAtMillis = createdAtMillis
        )
    }

    suspend fun createApprovalRequest(req: ApprovalRequest): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val payload = hashMapOf<String, Any?>(
            "type" to req.type.id,
            "branchId" to req.branch.id,
            "status" to req.status.id,
            "makerUid" to actorUid,
            "makerClaimedFromUid" to req.makerClaimedFromUid,
            "makerName" to req.makerName,
            "makerRoleLabel" to req.makerRoleLabel,
            "targetEntityId" to req.targetEntityId,
            "targetLabel" to req.targetLabel,
            "studentUid" to req.studentUid,
            "amountIdr" to req.amountIdr,
            "reason" to req.reason,
            "notifyRoles" to req.type.notifyRoles.map { it.name.lowercase() },
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("approvalRequests").document(req.id).set(payload).await()
    }

    suspend fun reviewApprovalRequest(
        requestId: String,
        approve: Boolean,
        checkerName: String,
        decisionNote: String
    ): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: error("Sign in first.")
        val updates = hashMapOf<String, Any>(
            "status" to if (approve) ApprovalRequestStatus.APPROVED.id else ApprovalRequestStatus.REJECTED.id,
            "checkerUid" to actorUid,
            "checkerName" to checkerName,
            "decisionNote" to decisionNote.trim().take(300),
            "decidedAt" to FieldValue.serverTimestamp()
        )
        db.collection("approvalRequests").document(requestId).update(updates).await()
    }

    suspend fun withdrawApprovalRequest(requestId: String): Result<Unit> = runCatching {
        if (auth.currentUser == null) error("Sign in first.")
        val updates = hashMapOf<String, Any>(
            "status" to ApprovalRequestStatus.WITHDRAWN.id,
            "decidedAt" to FieldValue.serverTimestamp()
        )
        db.collection("approvalRequests").document(requestId).update(updates).await()
    }

    private fun parseApprovalRequest(doc: DocumentSnapshot): ApprovalRequest? {
        val type = ApprovalRequestType.fromId(doc.getString("type")) ?: return null
        val branch = Branch.entries.firstOrNull { it.id == doc.getString("branchId") } ?: return null
        val status = ApprovalRequestStatus.entries.firstOrNull { it.id == doc.getString("status") }
            ?: ApprovalRequestStatus.PENDING
        val createdDate = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        val decidedDate = doc.getTimestamp("decidedAt")?.toDate()
        return ApprovalRequest(
            id = doc.id,
            type = type,
            branch = branch,
            status = status,
            makerUid = doc.getString("makerUid").orEmpty(),
            makerClaimedFromUid = doc.getString("makerClaimedFromUid"),
            makerName = doc.getString("makerName") ?: "Staff",
            makerRoleLabel = doc.getString("makerRoleLabel").orEmpty(),
            targetEntityId = doc.getString("targetEntityId"),
            targetLabel = doc.getString("targetLabel").orEmpty(),
            studentUid = doc.getString("studentUid"),
            amountIdr = doc.getLong("amountIdr"),
            reason = doc.getString("reason").orEmpty(),
            checkerUid = doc.getString("checkerUid"),
            checkerName = doc.getString("checkerName"),
            decisionNote = doc.getString("decisionNote").orEmpty(),
            createdAtLabel = WitaClock.formatDateTimeWita(createdDate),
            createdAtMillis = createdDate.time,
            decidedAtLabel = decidedDate?.let { WitaClock.formatDateTimeWita(it) }
        )
    }
}
