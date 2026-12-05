package com.myliberty.portal.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myliberty.portal.ai.InstructorAiHelper
import com.myliberty.portal.auth.GoogleSignInHelper
import com.myliberty.portal.data.FirebasePortalSync
import com.myliberty.portal.data.PortalRepository
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.AuditLogEntry
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.KioskPunchMode
import com.myliberty.portal.model.KioskScanConfirmation
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.RoleAssignment
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PortalTab(val label: String) {
    HOME("Home"),
    TIMETABLE("Timetable"),
    ID_KIOSK("ID / Kiosk"),
    ATTENDANCE("Attendance"),
    MANAGE("Manage")
}

data class PortalUiState(
    val currentUser: PortalUser? = null,
    val isLiveFirebaseSession: Boolean = false,
    val isCloudSyncing: Boolean = false,
    val activeAssignmentIndex: Int = 0,
    val selectedTab: PortalTab = PortalTab.HOME,
    val selectedDay: String = "Mon",
    val isKioskModeActive: Boolean = false,
    val kioskExitPin: String = "2026",
    val kioskPinError: String? = null,
    val isInstructorAiOpen: Boolean = false,
    val isAiLoading: Boolean = false,
    val aiResponse: String? = null,
    val aiError: String? = null,
    val kioskBranch: Branch = Branch.KOTA_GORONTALO,
    val kioskPunchMode: KioskPunchMode = KioskPunchMode.CLOCK_IN,
    val kioskStudentScope: CheckInScope = CheckInScope.BRANCH_ARRIVAL,
    val lastKioskConfirmation: KioskScanConfirmation? = null,
    val loginError: String? = null,
    val bannerMessage: String? = null,
    val demoUsers: List<PortalUser> = emptyList(),
    val timetable: List<TimetableEntry> = emptyList(),
    val studentAttendance: List<StudentAttendanceRecord> = emptyList(),
    val staffTimeLogs: List<StaffTimeLog> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList()
) {
    val activeAssignment: RoleAssignment?
        get() = currentUser?.assignments?.getOrNull(activeAssignmentIndex)
            ?: currentUser?.assignments?.firstOrNull()
}

class PortalViewModel(
    private val repository: PortalRepository = PortalRepository(),
    private val firebaseSync: FirebasePortalSync = FirebasePortalSync(),
    private val instructorAi: InstructorAiHelper = InstructorAiHelper()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PortalUiState(
            demoUsers = repository.demoUsers.toList(),
            timetable = repository.timetableEntries,
            studentAttendance = repository.studentAttendance.toList(),
            staffTimeLogs = repository.staffTimeLogs.toList(),
            auditLogs = repository.auditLogs.toList()
        )
    )
    val uiState: StateFlow<PortalUiState> = _uiState.asStateFlow()

    fun signInWithEmail(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(loginError = "Please enter your email and password.") }
            return
        }
        // Try live Firebase Authentication first; fall back to local pilot demo accounts if offline/not yet created.
        viewModelScope.launch {
            val firebaseResult = firebaseSync.signInWithEmail(email, password)
            if (firebaseResult.isSuccess) {
                val user = firebaseResult.getOrThrow()
                _uiState.update {
                    it.copy(
                        currentUser = user,
                        isLiveFirebaseSession = true,
                        activeAssignmentIndex = 0,
                        selectedTab = PortalTab.HOME,
                        isKioskModeActive = false,
                        loginError = null,
                        bannerMessage = "Live Firebase Sync Connected · ${user.displayName}"
                    )
                }
                refreshFromFirebase()
            } else {
                val localUser = repository.findUserByEmail(email)
                if (localUser != null) {
                    signInAs(localUser)
                } else {
                    _uiState.update {
                        it.copy(
                            loginError = firebaseResult.exceptionOrNull()?.localizedMessage
                                ?: "Account not found. Try a Quick Pilot Preview account below!"
                        )
                    }
                }
            }
        }
    }

    fun signInWithGoogleWorkspace(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(loginError = null) }
            val tokenResult = GoogleSignInHelper.requestGoogleIdToken(context)
            if (tokenResult.isFailure) {
                _uiState.update {
                    it.copy(
                        loginError = tokenResult.exceptionOrNull()?.localizedMessage
                            ?: "Google Sign-In failed."
                    )
                }
                return@launch
            }
            val idToken = tokenResult.getOrThrow()
            val authResult = firebaseSync.signInWithGoogleIdToken(idToken)
            if (authResult.isSuccess) {
                val user = authResult.getOrThrow()
                _uiState.update {
                    it.copy(
                        currentUser = user,
                        isLiveFirebaseSession = true,
                        activeAssignmentIndex = 0,
                        selectedTab = PortalTab.HOME,
                        isKioskModeActive = false,
                        loginError = null,
                        bannerMessage = "Signed in with Google · ${user.displayName}"
                    )
                }
                refreshFromFirebase()
            } else {
                _uiState.update {
                    it.copy(
                        loginError = authResult.exceptionOrNull()?.localizedMessage
                            ?: "Firebase Google Sign-In failed."
                    )
                }
            }
        }
    }

    fun signInAs(user: PortalUser) {
        _uiState.update {
            it.copy(
                currentUser = user,
                isLiveFirebaseSession = false,
                activeAssignmentIndex = 0,
                selectedTab = PortalTab.HOME,
                isKioskModeActive = false,
                loginError = null,
                bannerMessage = "Pilot Preview Mode · ${user.displayName}"
            )
        }
    }

    fun signOut() {
        firebaseSync.signOut()
        _uiState.update {
            it.copy(
                currentUser = null,
                isLiveFirebaseSession = false,
                activeAssignmentIndex = 0,
                isKioskModeActive = false,
                lastKioskConfirmation = null,
                bannerMessage = null
            )
        }
    }

    fun selectRoleAssignment(index: Int) {
        _uiState.update { state ->
            val newRole = state.currentUser?.assignments?.getOrNull(index)?.role
            val nextTab = if (state.selectedTab == PortalTab.MANAGE && newRole?.canManageDirectory != true) {
                PortalTab.HOME
            } else {
                state.selectedTab
            }
            state.copy(activeAssignmentIndex = index, selectedTab = nextTab, bannerMessage = null)
        }
    }

    fun selectTab(tab: PortalTab) {
        _uiState.update { it.copy(selectedTab = tab, isInstructorAiOpen = false, bannerMessage = null) }
    }

    fun setInstructorAiOpen(open: Boolean) {
        _uiState.update { it.copy(isInstructorAiOpen = open, aiError = null) }
    }

    fun generateClassWarmup(
        division: Division,
        ageGroup: AgeGroup,
        academicLevel: AcademicLevel?,
        topic: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true, aiError = null) }
            val result = instructorAi.generateClassWarmup(division, ageGroup, academicLevel, topic)
            _uiState.update {
                if (result.isSuccess) {
                    it.copy(isAiLoading = false, aiResponse = result.getOrNull(), aiError = null)
                } else {
                    it.copy(
                        isAiLoading = false,
                        aiError = friendlyAiError(result.exceptionOrNull())
                    )
                }
            }
        }
    }

    fun summarizeAttendanceWithAi() {
        val state = _uiState.value
        val branch = state.activeAssignment?.branch ?: Branch.KOTA_GORONTALO
        viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true, aiError = null) }
            val result = instructorAi.summarizeAttendance(branch, state.studentAttendance)
            _uiState.update {
                if (result.isSuccess) {
                    it.copy(isAiLoading = false, aiResponse = result.getOrNull(), aiError = null)
                } else {
                    it.copy(
                        isAiLoading = false,
                        aiError = friendlyAiError(result.exceptionOrNull())
                    )
                }
            }
        }
    }

    fun askInstructorAiQuestion(
        division: Division,
        academicLevel: AcademicLevel?,
        question: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true, aiError = null) }
            val result = instructorAi.askClassQuestion(division, academicLevel, question)
            _uiState.update {
                if (result.isSuccess) {
                    it.copy(isAiLoading = false, aiResponse = result.getOrNull(), aiError = null)
                } else {
                    it.copy(
                        isAiLoading = false,
                        aiError = friendlyAiError(result.exceptionOrNull())
                    )
                }
            }
        }
    }

    private fun friendlyAiError(error: Throwable?): String {
        val msg = error?.localizedMessage ?: "Unknown error"
        return if (msg.contains("PERMISSION_DENIED", ignoreCase = true) || msg.contains("not enabled", ignoreCase = true)) {
            "Firebase AI Logic isn't enabled yet on myliberty-portal-gtlo. Open Firebase Console -> AI Logic -> click Get Started (Free Gemini Developer API)."
        } else {
            msg
        }
    }

    fun selectDay(day: String) {
        _uiState.update { it.copy(selectedDay = day) }
    }

    fun setKioskMode(active: Boolean) {
        _uiState.update {
            it.copy(
                isKioskModeActive = active,
                kioskPinError = null,
                lastKioskConfirmation = null
            )
        }
    }

    fun updateKioskExitPin(newPin: String): Boolean {
        val clean = newPin.trim()
        if (clean.length != 4 || !clean.all { it.isDigit() }) {
            _uiState.update { it.copy(kioskPinError = "Kiosk PIN must be exactly 4 digits.") }
            return false
        }
        _uiState.update {
            it.copy(
                kioskExitPin = clean,
                kioskPinError = null,
                bannerMessage = "Kiosk exit PIN updated"
            )
        }
        return true
    }

    fun tryExitKioskWithPin(enteredPin: String): Boolean {
        val expected = _uiState.value.kioskExitPin
        return if (enteredPin.trim() == expected) {
            _uiState.update {
                it.copy(
                    isKioskModeActive = false,
                    kioskPinError = null,
                    lastKioskConfirmation = null,
                    bannerMessage = "Kiosk Mode unlocked by Staff PIN"
                )
            }
            true
        } else {
            _uiState.update { it.copy(kioskPinError = "Incorrect 4-digit Staff PIN. Kiosk remains locked.") }
            false
        }
    }

    fun clearKioskConfirmation() {
        _uiState.update { it.copy(lastKioskConfirmation = null) }
    }

    fun setKioskPunchMode(mode: KioskPunchMode) {
        _uiState.update { it.copy(kioskPunchMode = mode) }
    }

    fun setKioskStudentScope(scope: CheckInScope) {
        _uiState.update { it.copy(kioskStudentScope = scope) }
    }

    fun scanBadgeAtKiosk(badgeToken: String) {
        val state = _uiState.value
        val result = repository.scanBadgeAtKiosk(
            badgeToken = badgeToken,
            kioskBranch = state.kioskBranch,
            punchMode = state.kioskPunchMode,
            scope = state.kioskStudentScope
        )
        val latestStudent = repository.studentAttendance.firstOrNull()
        val latestStaff = repository.staffTimeLogs.firstOrNull()

        _uiState.update {
            it.copy(
                lastKioskConfirmation = result,
                studentAttendance = repository.studentAttendance.toList(),
                staffTimeLogs = repository.staffTimeLogs.toList(),
                auditLogs = repository.auditLogs.toList()
            )
        }

        if (state.isLiveFirebaseSession && result.success && !result.isDuplicateIgnored) {
            viewModelScope.launch {
                latestStudent?.let { firebaseSync.syncStudentAttendance(it) }
                latestStaff?.let { firebaseSync.syncStaffTimeLog(it) }
            }
        }
    }

    fun cycleStudentAttendance(recordId: String, current: AttendanceStatus) {
        val order = AttendanceStatus.entries
        val next = order[(order.indexOf(current) + 1) % order.size]
        val state = _uiState.value
        val actor = state.currentUser?.displayName ?: "Staff"
        repository.updateStudentStatus(recordId, next, actor)
        val updatedRec = repository.studentAttendance.firstOrNull { it.id == recordId }
        val latestAudit = repository.auditLogs.firstOrNull()

        _uiState.update {
            it.copy(
                studentAttendance = repository.studentAttendance.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Updated status to ${next.label} (logged in Audit History)"
            )
        }

        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                updatedRec?.let { firebaseSync.syncStudentAttendance(it) }
                latestAudit?.let { firebaseSync.syncAuditLog(it, state.kioskBranch.id) }
            }
        }
    }

    fun resolveMissingClockOut(logId: String) {
        val state = _uiState.value
        val currentUser = state.currentUser ?: return
        val actor = currentUser.displayName
        val ok = repository.resolveMissingClockOut(
            logId = logId,
            resolvedClockOutTime = "17:00 WITA",
            actorUid = currentUser.uid,
            actorName = actor
        )
        if (!ok) {
            _uiState.update {
                it.copy(bannerMessage = "Self-approval blocked: another authorized admin must fix your own missed Clock-Out.")
            }
            return
        }
        val updatedLog = repository.staffTimeLogs.firstOrNull { it.id == logId }
        val latestAudit = repository.auditLogs.firstOrNull()

        _uiState.update {
            it.copy(
                staffTimeLogs = repository.staffTimeLogs.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Missing Clock-Out fixed (Maker-Checker) & logged in Audit History"
            )
        }

        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                updatedLog?.let { firebaseSync.syncStaffTimeLog(it, isUpdate = true) }
                latestAudit?.let { firebaseSync.syncAuditLog(it, state.kioskBranch.id) }
            }
        }
    }

    fun reissueCurrentUserBadge() {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val newToken = repository.reissueBadge(user.uid, user.displayName) ?: return
        val updatedUser = repository.demoUsers.firstOrNull { it.uid == user.uid } ?: user.copy(badgeToken = newToken)
        val latestAudit = repository.auditLogs.firstOrNull()

        _uiState.update {
            it.copy(
                currentUser = updatedUser,
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Old badge disabled. New badge code: $newToken"
            )
        }

        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                latestAudit?.let { firebaseSync.syncAuditLog(it, state.kioskBranch.id) }
            }
        }
    }

    fun addPerson(
        displayName: String,
        email: String,
        roles: List<UserRole>,
        branch: Branch,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) {
        val state = _uiState.value
        val activeRole = state.activeAssignment?.role ?: return
        if (!activeRole.canManageDirectory) return
        val actor = state.currentUser?.displayName ?: activeRole.displayName
        val created = repository.addPerson(
            displayName = displayName,
            email = email,
            roles = roles,
            branch = branch,
            studentDivision = studentDivision,
            ageGroup = ageGroup,
            academicLevel = academicLevel,
            actorName = "$actor (${activeRole.displayName})"
        )
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Added ${created.displayName} · Badge QR: ${created.badgeToken}"
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                firebaseSync.syncUserProfile(created)
                latestAudit?.let { firebaseSync.syncAuditLog(it, branch.id) }
            }
        }
    }

    fun linkGuardian(parentUid: String, studentUid: String) {
        val state = _uiState.value
        val activeRole = state.activeAssignment?.role ?: return
        if (!activeRole.canManageDirectory) return
        val actor = state.currentUser?.displayName ?: activeRole.displayName
        val linked = repository.linkGuardianToStudent(
            parentUid = parentUid,
            studentUid = studentUid,
            actorName = "$actor (${activeRole.displayName})"
        ) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        val branchId = linked.second.primaryBranch.id
        _uiState.update {
            it.copy(
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Linked ${linked.first.displayName} → ${linked.second.displayName}"
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                firebaseSync.syncUserProfile(linked.first)
                firebaseSync.syncGuardianLink(linked.first.uid, linked.second.uid, branchId)
                latestAudit?.let { firebaseSync.syncAuditLog(it, branchId) }
            }
        }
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
        academicLevel: AcademicLevel?
    ) {
        val state = _uiState.value
        val activeRole = state.activeAssignment?.role ?: return
        if (!activeRole.canManageDirectory) return
        val actor = state.currentUser?.displayName ?: activeRole.displayName
        val entry = repository.addTimetableEntry(
            branch = branch,
            division = division,
            className = className,
            room = room,
            instructorName = instructorName,
            dayOfWeek = dayOfWeek,
            startTime = startTime,
            endTime = endTime,
            ageGroup = ageGroup,
            academicLevel = academicLevel,
            actorName = "$actor (${activeRole.displayName})"
        )
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Added '${entry.className}' to ${entry.dayOfWeek} Timetable"
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                firebaseSync.syncTimetableEntry(entry)
                latestAudit?.let { firebaseSync.syncAuditLog(it, branch.id) }
            }
        }
    }

    fun refreshFromFirebase() {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val activeRole = state.activeAssignment?.role ?: return
        if (!state.isLiveFirebaseSession) {
            _uiState.update { it.copy(bannerMessage = "Pilot Preview Mode — sign in with Email or Google to sync live cloud data.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudSyncing = true) }
            val result = firebaseSync.fetchLiveSnapshot(user, activeRole)
            if (result.isSuccess) {
                val snapshot = result.getOrThrow()
                repository.applyCloudSnapshot(snapshot)
                _uiState.update {
                    it.copy(
                        isCloudSyncing = false,
                        demoUsers = repository.demoUsers.toList(),
                        timetable = repository.timetableEntries.toList(),
                        studentAttendance = repository.studentAttendance.toList(),
                        staffTimeLogs = repository.staffTimeLogs.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Synced live from Firebase (${snapshot.timetables.size} classes, ${snapshot.studentAttendance.size} check-ins)"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isCloudSyncing = false,
                        bannerMessage = "Cloud sync note: ${result.exceptionOrNull()?.localizedMessage ?: "unable to refresh"}"
                    )
                }
            }
        }
    }

    fun runKotaGorontaloCloudSetup() {
        val state = _uiState.value
        val activeRole = state.activeAssignment?.role ?: return
        if (!activeRole.canManageDirectory) return
        if (!state.isLiveFirebaseSession) {
            _uiState.update {
                it.copy(bannerMessage = "Sign in with a real Firebase Owner or Operational Admin account first to initialize cloud data.")
            }
            return
        }
        val actor = state.currentUser?.displayName ?: activeRole.displayName
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudSyncing = true) }
            val result = firebaseSync.initializeKotaGorontaloCloud(
                isOwner = activeRole == UserRole.OWNER,
                actorName = "$actor (${activeRole.displayName})",
                starterTimetables = repository.timetableEntries.toList()
            )
            _uiState.update {
                it.copy(
                    isCloudSyncing = false,
                    bannerMessage = result.getOrElse { err ->
                        "Cloud setup failed: ${err.localizedMessage ?: "check Firestore rules & role"}"
                    }
                )
            }
            if (result.isSuccess) refreshFromFirebase()
        }
    }
}
