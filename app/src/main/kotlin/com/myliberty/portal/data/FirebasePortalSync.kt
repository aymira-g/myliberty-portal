package com.myliberty.portal.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.myliberty.portal.model.AuditLogEntry
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.RoleAssignment
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.UserRole
import kotlinx.coroutines.tasks.await

/**
 * Connects MyLiberty Portal to the free Firebase Spark project (`myliberty-portal-gtlo`).
 * Uses Firebase Auth (Email/Password) + Cloud Firestore with `FieldValue.serverTimestamp()`
 * so real attendance timestamps come from Google's server clock at $0 cost.
 */
class FirebasePortalSync(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val isSignedInToFirebase: Boolean
        get() = auth.currentUser != null

    val currentFirebaseUid: String?
        get() = auth.currentUser?.uid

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
        return if (doc != null && doc.exists()) {
            val roleIds = (doc.get("roles") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val branchIds = (doc.get("branchIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val primaryBranch = Branch.entries.firstOrNull { it.id == branchIds.firstOrNull() }
                ?: Branch.KOTA_GORONTALO
            val assignments = roleIds.mapNotNull { roleId ->
                UserRole.entries.firstOrNull { it.id == roleId }?.let { role ->
                    RoleAssignment(role = role, branch = primaryBranch, division = null)
                }
            }.ifEmpty {
                listOf(RoleAssignment(UserRole.STUDENT, primaryBranch, Division.ENGLISH_COURSE))
            }

            PortalUser(
                uid = uid,
                displayName = doc.getString("displayName") ?: firebaseUser.displayName ?: fallbackEmail.substringBefore("@"),
                email = firebaseUser.email ?: fallbackEmail,
                badgeToken = doc.getString("badgeToken") ?: "MLB-${uid.take(4).uppercase()}-${uid.takeLast(4).uppercase()}",
                badgeActive = doc.getBoolean("badgeActive") ?: true,
                assignments = assignments,
                linkedStudentIds = (doc.get("linkedStudentIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            )
        } else {
            PortalUser(
                uid = uid,
                displayName = firebaseUser.displayName ?: fallbackEmail.substringBefore("@"),
                email = firebaseUser.email ?: fallbackEmail,
                badgeToken = "MLB-${uid.take(4).uppercase()}-${uid.takeLast(4).uppercase()}",
                assignments = listOf(RoleAssignment(UserRole.STUDENT, Branch.KOTA_GORONTALO, Division.ENGLISH_COURSE))
            )
        }
    }

    fun signOut() {
        runCatching { auth.signOut() }
    }

    /**
     * Best-effort cloud sync to Firestore when signed in to Firebase.
     * Uses FieldValue.serverTimestamp() for tamper-resistant server time on the free Spark plan.
     */
    suspend fun syncStudentAttendance(record: StudentAttendanceRecord): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf(
            "studentUid" to record.studentUid,
            "studentName" to record.studentName,
            "branchId" to record.branch.id,
            "className" to record.className,
            "date" to record.date,
            "status" to record.status.name,
            "scope" to record.scope.name,
            "recordedByUid" to actorUid,
            "recordedAt" to FieldValue.serverTimestamp()
        )
        db.collection("attendanceRecords").document(record.id).set(payload).await()
    }

    suspend fun syncStaffTimeLog(log: StaffTimeLog): Result<Unit> = runCatching {
        val actorUid = auth.currentUser?.uid ?: return@runCatching
        val payload = hashMapOf(
            "staffUid" to log.staffUid,
            "staffName" to log.staffName,
            "branchId" to log.branch.id,
            "date" to log.date,
            "clockInTime" to log.clockInTime,
            "clockOutTime" to log.clockOutTime,
            "note" to log.note,
            "recordedByUid" to actorUid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("staffTimeLogs").document(log.id).set(payload).await()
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
}
