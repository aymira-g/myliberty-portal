package com.myliberty.portal.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myliberty.portal.ai.InstructorAiHelper
import com.myliberty.portal.auth.GoogleSignInHelper
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.data.FirebasePortalSync
import com.myliberty.portal.data.OfflinePortalCache
import com.myliberty.portal.data.PortalRepository
import com.myliberty.portal.export.ParsedRosterRow
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.ApprovalRequest
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.AuditLogEntry
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.BranchEvent
import com.myliberty.portal.model.BranchEventAudience
import com.myliberty.portal.model.BranchEventType
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.ClassBatchStatus
import com.myliberty.portal.model.DailyCashClose
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.ExcuseRequest
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.KioskPunchMode
import com.myliberty.portal.model.KioskScanConfirmation
import com.myliberty.portal.model.MaterialAudience
import com.myliberty.portal.model.MaterialType
import com.myliberty.portal.model.PaymentMethod
import com.myliberty.portal.model.PaymentPlan
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.RoleAssignment
import com.myliberty.portal.model.StaffLeaveDayPortion
import com.myliberty.portal.model.StaffLeaveRequest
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
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.theme.AppThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PortalTab(val label: String) {
    HOME("Overview"),
    TIMETABLE("Timetable"),
    ID_KIOSK("ID / Kiosk"),
    ATTENDANCE("Attendance"),
    MANAGE("Manage Directory")
}

enum class PortalOverlay(val title: String) {
    APPROVAL_INBOX("Approval Inbox"),
    STAFF_TASKS("Tasks & Directives"),
    STAFF_LEAVE("Staff Leave"),
    CLASS_MANAGEMENT("Class Batches"),
    OPEN_BATCHES("Open Batches"),
    BRANCH_EVENTS("Events & Holidays"),
    STUDENT_INTAKE("Student Intake"),
    TUITION("Tuition & Receipts"),
    PROGRESS("Progress & Alerts"),
    TEACHING_MATERIALS("Teaching Materials"),
    INSTRUCTOR_AI("Instructor AI")
}

data class PortalUiState(
    val currentUser: PortalUser? = null,
    val isLiveFirebaseSession: Boolean = false,
    val isCloudSyncing: Boolean = false,
    val hasMoreDirectoryUsers: Boolean = false,
    val isLoadingMoreUsers: Boolean = false,
    val activeAssignmentIndex: Int = 0,
    val selectedTab: PortalTab = PortalTab.HOME,
    val selectedDay: String = WitaClock.todayTimetableDay(),
    val isKioskModeActive: Boolean = false,
    val kioskExitPin: String = "2026",
    val kioskSoundEnabled: Boolean = true,
    val kioskPinError: String? = null,
    val activeOverlay: PortalOverlay? = null,
    val isAiLoading: Boolean = false,
    val aiResponse: String? = null,
    val aiError: String? = null,
    val kioskBranch: Branch = Branch.KOTA_GORONTALO,
    val kioskPunchMode: KioskPunchMode = KioskPunchMode.CLOCK_IN,
    val kioskStudentScope: CheckInScope = CheckInScope.BRANCH_ARRIVAL,
    val kioskSelectedClassId: String? = null,
    val lastKioskConfirmation: KioskScanConfirmation? = null,
    val isRestoringSession: Boolean = false,
    val isSigningIn: Boolean = false,
    val loginError: String? = null,
    val loginNotice: String? = null,
    val bannerMessage: String? = null,
    val demoUsers: List<PortalUser> = emptyList(),
    val timetable: List<TimetableEntry> = emptyList(),
    val studentAttendance: List<StudentAttendanceRecord> = emptyList(),
    val staffTimeLogs: List<StaffTimeLog> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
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
    val lastOfflineCacheLabel: String? = null,
    val localSandboxHost: String? = null,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val parentIndonesianMode: Boolean = false
) {
    val activeAssignment: RoleAssignment?
        get() = currentUser?.assignments?.getOrNull(activeAssignmentIndex)
            ?: currentUser?.assignments?.firstOrNull()
}

class PortalViewModel(
    internal val repository: PortalRepository = PortalRepository(),
    internal val firebaseSync: FirebasePortalSync = FirebasePortalSync(),
    private val instructorAi: InstructorAiHelper = InstructorAiHelper()
) : ViewModel() {

    internal val _uiState = MutableStateFlow(
        PortalUiState(
            demoUsers = repository.demoUsers.toList(),
            timetable = repository.timetableEntries,
            studentAttendance = repository.studentAttendance.toList(),
            staffTimeLogs = repository.staffTimeLogs.toList(),
            auditLogs = repository.auditLogs.toList(),
            excuseRequests = repository.excuseRequests.toList(),
            announcements = repository.announcements.toList(),
            studentApplications = repository.studentApplications.toList(),
            tuitionPayments = repository.tuitionPayments.toList(),
            progressReports = repository.progressReports.toList(),
            staffTasks = repository.staffTasks.toList(),
            staffLeaveRequests = repository.staffLeaveRequests.toList(),
            dailyCashCloses = repository.dailyCashCloses.toList(),
            teachingMaterials = repository.teachingMaterials.toList(),
            branchEvents = repository.branchEvents.toList(),
            approvalRequests = repository.approvalRequests.toList()
        )
    )
    val uiState: StateFlow<PortalUiState> = _uiState.asStateFlow()

    private var appContext: Context? = null
    private var hasAttemptedSessionRestore: Boolean = false
    private var failedKioskPinAttempts: Int = 0
    private var kioskPinLockedUntilMillis: Long = 0L
    private var activeAiJob: Job? = null

    /**
     * Attaches the application context once so Timetable & Notice Board are immediately
     * restored from the phone's local offline cache and automatically saved on every sync/edit.
     */
    fun attachOfflineCache(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val savedPin = OfflinePortalCache.loadKioskExitPin(ctx)
        val savedSound = OfflinePortalCache.loadKioskSoundEnabled(ctx)
        val savedTheme = AppThemeMode.fromId(OfflinePortalCache.loadThemeMode(ctx))
        val savedParentId = OfflinePortalCache.loadParentIndonesianMode(ctx)
        val cached = OfflinePortalCache.load(ctx)
        if (cached != null) {
            if (cached.timetables.isNotEmpty()) {
                repository.timetableEntries.clear()
                repository.timetableEntries.addAll(cached.timetables)
            }
            if (cached.announcements.isNotEmpty()) {
                repository.announcements.clear()
                repository.announcements.addAll(cached.announcements)
            }
            if (cached.branchEvents.isNotEmpty()) {
                repository.branchEvents.clear()
                repository.branchEvents.addAll(cached.branchEvents)
            }
            if (cached.staffTasks.isNotEmpty()) {
                repository.staffTasks.clear()
                repository.staffTasks.addAll(cached.staffTasks)
            }
        }
        _uiState.update {
            it.copy(
                kioskExitPin = savedPin ?: it.kioskExitPin,
                kioskSoundEnabled = savedSound,
                themeMode = savedTheme,
                parentIndonesianMode = savedParentId,
                timetable = repository.timetableEntries.toList(),
                announcements = repository.announcements.toList(),
                branchEvents = repository.branchEvents.toList(),
                approvalRequests = repository.approvalRequests.toList(),
                staffTasks = repository.staffTasks.toList(),
                lastOfflineCacheLabel = cached?.savedAtLabel ?: it.lastOfflineCacheLabel
            )
        }
    }

    fun cycleThemeMode() {
        val nextMode = _uiState.value.themeMode.next()
        appContext?.let { OfflinePortalCache.saveThemeMode(it, nextMode.id) }
        _uiState.update {
            it.copy(
                themeMode = nextMode,
                bannerMessage = if (it.currentUser != null) "Appearance set to ${nextMode.label} Mode" else it.bannerMessage
            )
        }
    }

    /** Parent-only language toggle (English / Bahasa Indonesia); staff & students remain English-only. */
    fun toggleParentLanguage() {
        val next = !_uiState.value.parentIndonesianMode
        appContext?.let { OfflinePortalCache.saveParentIndonesianMode(it, next) }
        _uiState.update { it.copy(parentIndonesianMode = next) }
    }

    internal fun persistOfflineCache() {
        val ctx = appContext ?: return
        val currentUser = _uiState.value.currentUser
        val savedAt = OfflinePortalCache.save(
            context = ctx,
            timetables = repository.timetableEntries.toList(),
            announcements = repository.announcements.toList(),
            branchEvents = repository.branchEvents.toList(),
            staffTasks = if (currentUser?.isEmployee == true) repository.staffTasks.toList() else emptyList()
        )
        _uiState.update { it.copy(lastOfflineCacheLabel = savedAt) }
    }

    fun connectToLocalSandbox(host: String) {
        val result = firebaseSync.connectToLocalEmulator(host)
        if (result.isSuccess) {
            val activeHost = result.getOrThrow()
            _uiState.update {
                it.copy(
                    localSandboxHost = activeHost,
                    loginError = null,
                    bannerMessage = "Connected to Local PC Sandbox ($activeHost) · Live DB untouched"
                )
            }
        } else {
            _uiState.update {
                it.copy(loginError = "Could not connect to Local Sandbox: ${result.exceptionOrNull()?.localizedMessage ?: "restart app first"}")
            }
        }
    }

    /**
     * Automatically restores an already signed-in Firebase session when the user reopens the app
     * so staff, students, and parents don't have to sign in again every time.
     */
    fun restoreFirebaseSessionIfSignedIn() {
        if (hasAttemptedSessionRestore) return
        hasAttemptedSessionRestore = true
        if (_uiState.value.currentUser != null || !firebaseSync.isSignedInToFirebase) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRestoringSession = true, loginError = null) }
            val result = firebaseSync.restoreExistingSession()
            val restoredUser = result.getOrNull()
            if (restoredUser != null) {
                prepareLiveSessionState(
                    user = restoredUser,
                    banner = if (restoredUser.profilePendingAdminSetup) {
                        "Welcome back — waiting for Owner or Operational Admin to assign your MyLiberty role & branch."
                    } else {
                        "Welcome back · ${restoredUser.displayName}"
                    }
                )
                refreshFromFirebase()
            } else {
                _uiState.update { it.copy(isRestoringSession = false) }
            }
        }
    }

    /**
     * Immediately clears fake pilot demo records before live Firestore data finishes loading
     * (preserving only device-cached timetables & notices for offline viewing) and locks
     * the Kiosk branch to the signed-in user's assigned branch.
     */
    private fun prepareLiveSessionState(user: PortalUser, banner: String) {
        val cached = appContext?.let { OfflinePortalCache.load(it) }
        repository.clearForLiveSession(
            user = user,
            cachedTimetables = cached?.timetables.orEmpty(),
            cachedAnnouncements = cached?.announcements.orEmpty(),
            cachedBranchEvents = cached?.branchEvents.orEmpty(),
            cachedStaffTasks = cached?.staffTasks.orEmpty()
        )
        _uiState.update {
            it.copy(
                currentUser = user,
                isLiveFirebaseSession = true,
                isRestoringSession = false,
                isSigningIn = false,
                activeAssignmentIndex = 0,
                kioskBranch = user.primaryBranch,
                selectedTab = PortalTab.HOME,
                isKioskModeActive = false,
                activeOverlay = null,
                loginError = null,
                loginNotice = null,
                bannerMessage = banner,
                demoUsers = repository.demoUsers.toList(),
                timetable = repository.timetableEntries.toList(),
                studentAttendance = repository.studentAttendance.toList(),
                staffTimeLogs = repository.staffTimeLogs.toList(),
                auditLogs = repository.auditLogs.toList(),
                excuseRequests = repository.excuseRequests.toList(),
                announcements = repository.announcements.toList(),
                studentApplications = repository.studentApplications.toList(),
                tuitionPayments = repository.tuitionPayments.toList(),
                progressReports = repository.progressReports.toList(),
                staffTasks = repository.staffTasks.toList(),
                staffLeaveRequests = repository.staffLeaveRequests.toList(),
                dailyCashCloses = repository.dailyCashCloses.toList(),
                teachingMaterials = repository.teachingMaterials.toList(),
                branchEvents = repository.branchEvents.toList(),
                approvalRequests = repository.approvalRequests.toList()
            )
        }
    }

    fun sendPasswordReset(email: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            _uiState.update {
                it.copy(
                    loginError = "Please enter your email address first so we can send a reset link.",
                    loginNotice = null
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, loginError = null, loginNotice = null) }
            val result = firebaseSync.sendPasswordResetEmail(cleanEmail)
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSigningIn = false,
                        loginError = null,
                        loginNotice = "Password reset link sent to $cleanEmail. Check your inbox (and spam folder)."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSigningIn = false,
                        loginError = result.exceptionOrNull()?.localizedMessage
                            ?: "Could not send password reset email. Please check the email address."
                    )
                }
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun signInWithEmail(email: String, password: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(loginError = "Please enter your email and password.", loginNotice = null) }
            return
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            _uiState.update {
                it.copy(
                    loginError = "Please enter a valid email address (for example: name@myliberty.sch.id).",
                    loginNotice = null
                )
            }
            return
        }
        if (cleanEmail.endsWith("@sandbox.myliberty.local", ignoreCase = true) && _uiState.value.localSandboxHost == null) {
            _uiState.update {
                it.copy(
                    loginError = "Sandbox emails only work when connected to your PC's Local Sandbox. To test here right now, scroll down and tap any Debug Pilot Preview card.",
                    loginNotice = null
                )
            }
            return
        }
        // Try live Firebase Authentication first; in debug builds fall back to offline pilot demo accounts if matched.
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, loginError = null, loginNotice = null) }
            val firebaseResult = firebaseSync.signInWithEmail(cleanEmail, password)
            if (firebaseResult.isSuccess) {
                val user = firebaseResult.getOrThrow()
                val banner = if (user.profilePendingAdminSetup) {
                    "Signed in — waiting for Owner or Operational Admin to assign your MyLiberty role & branch."
                } else {
                    "Live Firebase Sync Connected · ${user.displayName}"
                }
                prepareLiveSessionState(user = user, banner = banner)
                refreshFromFirebase()
            } else {
                val localUser = if (com.myliberty.portal.BuildConfig.DEBUG && _uiState.value.localSandboxHost == null) {
                    repository.findUserByEmail(cleanEmail)
                } else {
                    null
                }
                if (localUser != null) {
                    signInAs(localUser)
                } else {
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            loginError = formatFriendlyAuthError(firebaseResult.exceptionOrNull())
                        )
                    }
                }
            }
        }
    }

    private fun formatFriendlyAuthError(error: Throwable?): String {
        val raw = error?.localizedMessage.orEmpty()
        return when {
            raw.contains("credential is incorrect", ignoreCase = true) ||
                raw.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                raw.contains("password is invalid", ignoreCase = true) ||
                raw.contains("no user record", ignoreCase = true) ->
                "Email or password didn't match. Check for typos, tap 'Continue with Google Workspace' if you sign in with Google, or tap 'Forgot Password?' to set a password."
            raw.contains("badly formatted", ignoreCase = true) ->
                "Please enter a valid email address."
            raw.contains("network", ignoreCase = true) ->
                "No internet connection. Please check your Wi-Fi or mobile data and try again."
            raw.contains("too-many-requests", ignoreCase = true) ||
                raw.contains("unusual activity", ignoreCase = true) ->
                "Too many sign-in attempts. Please wait a minute and try again."
            raw.isNotBlank() -> raw
            else -> "Unable to sign in. Please check your email and password."
        }
    }

    fun signInWithGoogleWorkspace(context: Context) {
        if (_uiState.value.isSigningIn) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, loginError = null) }
            when (val tokenResult = GoogleSignInHelper.requestGoogleIdToken(context)) {
                GoogleSignInHelper.GoogleSignInResult.Cancelled -> {
                    _uiState.update { it.copy(isSigningIn = false) }
                    return@launch
                }
                is GoogleSignInHelper.GoogleSignInResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            loginError = tokenResult.message
                        )
                    }
                    return@launch
                }
                is GoogleSignInHelper.GoogleSignInResult.Success -> {
                    val authResult = firebaseSync.signInWithGoogleIdToken(tokenResult.idToken)
                    if (authResult.isSuccess) {
                        val user = authResult.getOrThrow()
                        val banner = if (user.profilePendingAdminSetup) {
                            "Signed in with Google — waiting for Owner or Operational Admin to assign your role & branch."
                        } else {
                            "Signed in with Google · ${user.displayName}"
                        }
                        prepareLiveSessionState(user = user, banner = banner)
                        refreshFromFirebase()
                    } else {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                loginError = authResult.exceptionOrNull()?.localizedMessage
                                    ?: "Firebase Google Sign-In failed."
                            )
                        }
                    }
                }
            }
        }
    }

    fun signInAs(user: PortalUser) {
        _uiState.update {
            it.copy(
                currentUser = user,
                isLiveFirebaseSession = false,
                isSigningIn = false,
                activeAssignmentIndex = 0,
                kioskBranch = user.primaryBranch,
                selectedTab = PortalTab.HOME,
                isKioskModeActive = false,
                activeOverlay = null,
                loginError = null,
                bannerMessage = "Pilot Preview Mode · ${user.displayName}"
            )
        }
    }

    fun signOut() {
        activeAiJob?.cancel()
        activeAiJob = null
        val ctx = appContext
        if (ctx != null) {
            viewModelScope.launch {
                GoogleSignInHelper.clearCredentialState(ctx)
                firebaseSync.signOut()
            }
        } else {
            firebaseSync.signOut()
        }
        // Wipe previous live user's records from memory so shared branch tablets never leak data
        repository.resetToPilotSeedData()
        _uiState.update {
            it.copy(
                currentUser = null,
                isLiveFirebaseSession = false,
                isSigningIn = false,
                isAiLoading = false,
                activeAssignmentIndex = 0,
                kioskBranch = Branch.KOTA_GORONTALO,
                selectedTab = PortalTab.HOME,
                isKioskModeActive = false,
                activeOverlay = null,
                aiResponse = null,
                aiError = null,
                lastKioskConfirmation = null,
                bannerMessage = null,
                demoUsers = repository.demoUsers.toList(),
                timetable = repository.timetableEntries.toList(),
                studentAttendance = repository.studentAttendance.toList(),
                staffTimeLogs = repository.staffTimeLogs.toList(),
                auditLogs = repository.auditLogs.toList(),
                excuseRequests = repository.excuseRequests.toList(),
                announcements = repository.announcements.toList(),
                studentApplications = repository.studentApplications.toList(),
                tuitionPayments = repository.tuitionPayments.toList(),
                progressReports = repository.progressReports.toList(),
                staffTasks = repository.staffTasks.toList(),
                staffLeaveRequests = repository.staffLeaveRequests.toList(),
                dailyCashCloses = repository.dailyCashCloses.toList(),
                teachingMaterials = repository.teachingMaterials.toList(),
                branchEvents = repository.branchEvents.toList(),
                approvalRequests = repository.approvalRequests.toList()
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
        _uiState.update {
            it.copy(
                selectedTab = tab,
                activeOverlay = null,
                bannerMessage = null
            )
        }
    }

    fun openOverlay(overlay: PortalOverlay) {
        _uiState.update {
            it.copy(
                activeOverlay = overlay,
                aiError = if (overlay == PortalOverlay.INSTRUCTOR_AI) null else it.aiError
            )
        }
    }

    fun closeAllOverlays() {
        _uiState.update { it.copy(activeOverlay = null) }
    }

    fun clearAiResponse() {
        _uiState.update { it.copy(aiResponse = null, aiError = null) }
    }

    fun generateClassWarmup(
        division: Division,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        topic: String
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canUseInstructorAi || state.isAiLoading) return
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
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

    fun summarizeAttendanceWithAi(targetBranch: Branch? = null) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canUseInstructorAi || state.isAiLoading) return
        val requested = targetBranch ?: state.activeAssignment?.branch ?: user.primaryBranch
        val branch = if (user.canViewAllBranches || user.hasProvinceWideAcademicScope || requested in user.allBranches) {
            requested
        } else {
            user.primaryBranch
        }
        val todayYmd = WitaClock.todayYmd()
        val todaysBranchRecords = state.studentAttendance.filter {
            it.date == todayYmd && it.branch == branch
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true, aiError = null) }
            val result = instructorAi.summarizeAttendance(branch, todaysBranchRecords)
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
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canUseInstructorAi || state.isAiLoading) return
        val cleanQuestion = question.trim().take(400)
        if (cleanQuestion.isBlank()) return
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true, aiError = null) }
            val result = instructorAi.askClassQuestion(division, academicLevel, cleanQuestion)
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
        return when {
            msg.contains("PERMISSION_DENIED", ignoreCase = true) || msg.contains("not enabled", ignoreCase = true) ->
                "Firebase AI Logic isn't enabled yet on myliberty-portal-gtlo. Open Firebase Console -> AI Logic -> click Get Started (Free Gemini Developer API)."
            msg.contains("UnknownHost", ignoreCase = true) ||
                msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("network", ignoreCase = true) ||
                msg.contains("ConnectException", ignoreCase = true) ->
                "No internet connection. Please check branch Wi-Fi and try again."
            msg.contains("429", ignoreCase = true) ||
                msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                msg.contains("quota", ignoreCase = true) ->
                "Free Gemini AI rate limit reached. Please wait 1 minute and try again."
            else -> msg
        }
    }

    fun selectDay(day: String) {
        _uiState.update { it.copy(selectedDay = day) }
    }

    fun setKioskMode(active: Boolean) {
        if (active) {
            failedKioskPinAttempts = 0
            kioskPinLockedUntilMillis = 0L
        }
        _uiState.update {
            it.copy(
                isKioskModeActive = active,
                kioskPinError = null,
                lastKioskConfirmation = null
            )
        }
    }

    fun clearKioskPinError() {
        _uiState.update { it.copy(kioskPinError = null) }
    }

    fun updateKioskExitPin(newPin: String): Boolean {
        val clean = newPin.trim()
        if (clean.length != 4 || !clean.all { it.isDigit() }) {
            _uiState.update { it.copy(kioskPinError = "Kiosk PIN must be exactly 4 digits.") }
            return false
        }
        appContext?.let { OfflinePortalCache.saveKioskExitPin(it, clean) }
        _uiState.update {
            it.copy(
                kioskExitPin = clean,
                kioskPinError = null,
                bannerMessage = "Kiosk exit PIN updated & saved on this device"
            )
        }
        return true
    }

    fun setKioskSoundEnabled(enabled: Boolean) {
        appContext?.let { OfflinePortalCache.saveKioskSoundEnabled(it, enabled) }
        _uiState.update { it.copy(kioskSoundEnabled = enabled) }
    }

    fun tryExitKioskWithPin(enteredPin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < kioskPinLockedUntilMillis) {
            val secsLeft = ((kioskPinLockedUntilMillis - now) / 1000L).coerceAtLeast(1L)
            _uiState.update {
                it.copy(kioskPinError = "Too many wrong PIN tries. Wait ${secsLeft}s before trying again.")
            }
            return false
        }
        val expected = _uiState.value.kioskExitPin
        return if (enteredPin.trim() == expected) {
            failedKioskPinAttempts = 0
            kioskPinLockedUntilMillis = 0L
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
            failedKioskPinAttempts++
            val errMsg = if (failedKioskPinAttempts >= 5) {
                kioskPinLockedUntilMillis = now + 30_000L
                failedKioskPinAttempts = 0
                "5 incorrect PIN attempts. Kiosk unlock paused for 30 seconds."
            } else {
                "Incorrect 4-digit Staff PIN (${5 - failedKioskPinAttempts} tries left)."
            }
            _uiState.update { it.copy(kioskPinError = errMsg) }
            false
        }
    }

    fun clearKioskConfirmation() {
        _uiState.update { it.copy(lastKioskConfirmation = null) }
    }

    fun setKioskBranch(branch: Branch) {
        val user = _uiState.value.currentUser ?: return
        if (!user.canViewAllBranches && branch !in user.allBranches) return
        _uiState.update { it.copy(kioskBranch = branch, kioskSelectedClassId = null) }
    }

    fun setKioskPunchMode(mode: KioskPunchMode) {
        _uiState.update { it.copy(kioskPunchMode = mode) }
    }

    fun setKioskStudentScope(scope: CheckInScope) {
        _uiState.update { it.copy(kioskStudentScope = scope) }
    }

    fun setKioskSelectedClassId(classId: String?) {
        _uiState.update { it.copy(kioskSelectedClassId = classId) }
    }

    fun scanBadgeAtKiosk(badgeToken: String) {
        val state = _uiState.value
        val cleanToken = badgeToken.trim().uppercase()
        val matchedUser = repository.demoUsers.firstOrNull { it.badgeToken.equals(cleanToken, ignoreCase = true) }
        val today = WitaClock.todayYmd()
        val previousStaffLog = matchedUser?.let { u ->
            repository.staffTimeLogs.firstOrNull { it.id == "${u.uid}_$today" }
        }

        val outcome = repository.scanBadgeAtKiosk(
            badgeToken = badgeToken,
            kioskBranch = state.kioskBranch,
            punchMode = state.kioskPunchMode,
            scope = state.kioskStudentScope,
            selectedClassBatchId = if (state.kioskStudentScope == CheckInScope.CLASSROOM) state.kioskSelectedClassId else null
        )
        val result = outcome.confirmation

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
                val syncResult = when {
                    outcome.scannedStudentRecord != null ->
                        firebaseSync.syncStudentAttendance(outcome.scannedStudentRecord)
                    outcome.scannedStaffTimeLog != null ->
                        firebaseSync.syncStaffTimeLog(
                            log = outcome.scannedStaffTimeLog,
                            isUpdate = outcome.isStaffUpdate,
                            punchMode = outcome.staffPunchMode
                        )
                    else -> Result.success(Unit)
                }
                syncResult.onFailure { err ->
                    // Roll back local record cleanly (restoring previous morning Clock-In on failed Clock-Out!)
                    outcome.scannedStudentRecord?.let { rec ->
                        repository.studentAttendance.removeAll { it.id == rec.id }
                    }
                    outcome.scannedStaffTimeLog?.let { log ->
                        val idx = repository.staffTimeLogs.indexOfFirst { it.id == log.id }
                        if (previousStaffLog != null) {
                            if (idx >= 0) repository.staffTimeLogs[idx] = previousStaffLog
                            else repository.staffTimeLogs.add(0, previousStaffLog)
                        } else if (idx >= 0) {
                            repository.staffTimeLogs.removeAt(idx)
                        }
                    }
                    repository.clearLastScanLock(badgeToken)
                    _uiState.update {
                        it.copy(
                            studentAttendance = repository.studentAttendance.toList(),
                            staffTimeLogs = repository.staffTimeLogs.toList(),
                            lastKioskConfirmation = KioskScanConfirmation(
                                success = false,
                                title = "Cloud Save Failed — Please Retry Scan",
                                subtitle = err.localizedMessage ?: "Check branch Wi-Fi and scan badge again.",
                                personName = result.personName,
                                personInitials = result.personInitials,
                                roleOrDivision = result.roleOrDivision,
                                timestampLabel = result.timestampLabel
                            ),
                            bannerMessage = "Cloud save failed (Kiosk scan): ${err.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                }
            }
        }
    }

    fun cycleStudentAttendance(recordId: String, current: AttendanceStatus) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val previousRecord = repository.studentAttendance.firstOrNull { it.id == recordId } ?: return
        if (!repository.canUserEditStudentAttendance(user, previousRecord)) {
            _uiState.update {
                it.copy(bannerMessage = "Instructors can only edit attendance for students in their own assigned classes.")
            }
            return
        }
        val order = AttendanceStatus.entries
        val next = order[(order.indexOf(current) + 1) % order.size]
        val actor = user.displayName
        repository.updateStudentStatus(recordId, next, actor)
        val latestAudit = repository.auditLogs.firstOrNull()

        _uiState.update {
            it.copy(
                studentAttendance = repository.studentAttendance.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving ${next.label} to Firebase..."
                } else {
                    "Updated status to ${next.label} (Pilot Preview)"
                }
            )
        }

        val targetRecordBranchId = previousRecord.branch.id

        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val updateRes = firebaseSync.updateStudentAttendanceStatus(recordId, next)
                if (updateRes.isFailure) {
                    val idx = repository.studentAttendance.indexOfFirst { it.id == recordId }
                    if (idx >= 0) repository.studentAttendance[idx] = previousRecord
                    _uiState.update {
                        it.copy(
                            studentAttendance = repository.studentAttendance.toList(),
                            bannerMessage = "Cloud save failed: ${updateRes.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, targetRecordBranchId) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved ${next.label}, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved ${next.label} to Firebase & Audit Log")
                    }
                }
            }
        }
    }

    fun resolveMissingClockOut(logId: String, clockOutTime: String, reason: String) {
        val state = _uiState.value
        val currentUser = state.currentUser ?: return
        val actor = "${currentUser.displayName} (${currentUser.rolesSummary})"
        val target = repository.staffTimeLogs.firstOrNull { it.id == logId }
        if (target != null && currentUser.matchesUid(target.staffUid)) {
            _uiState.update {
                it.copy(bannerMessage = "Self-approval blocked: another authorized admin must fix your own missed Clock-Out.")
            }
            return
        }
        val ok = repository.resolveMissingClockOut(
            logId = logId,
            resolvedClockOutTime = clockOutTime,
            actorUid = currentUser.uid,
            actorName = actor,
            reason = reason
        )
        if (!ok) {
            _uiState.update {
                it.copy(bannerMessage = "Please enter a valid 24-hour Clock-Out time after Clock-In (e.g. 16:30).")
            }
            return
        }
        val updatedLog = repository.staffTimeLogs.firstOrNull { it.id == logId }
        val latestAudit = repository.auditLogs.firstOrNull()
        val auditBranchId = updatedLog?.branch?.id ?: currentUser.primaryBranch.id

        _uiState.update {
            it.copy(
                staffTimeLogs = repository.staffTimeLogs.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving Clock-Out (${updatedLog?.clockOutTime}) to Firebase..."
                } else {
                    "Missing Clock-Out fixed (${updatedLog?.clockOutTime} · Maker-Checker)"
                }
            )
        }

        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val logRes = updatedLog?.let { firebaseSync.syncStaffTimeLog(it, isUpdate = true, punchMode = null) } ?: Result.success(Unit)
                if (logRes.isFailure) {
                    if (target != null) {
                        val idx = repository.staffTimeLogs.indexOfFirst { it.id == logId }
                        if (idx >= 0) repository.staffTimeLogs[idx] = target
                    }
                    _uiState.update {
                        it.copy(
                            staffTimeLogs = repository.staffTimeLogs.toList(),
                            bannerMessage = "Cloud save failed: ${logRes.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, auditBranchId) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Clock-Out saved, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved Clock-Out (${updatedLog?.clockOutTime}) to Firebase & Audit Log")
                    }
                }
            }
        }
    }

    fun reissueCurrentUserBadge() {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageStaffDirectory) return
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
                val profileRes = firebaseSync.syncUserProfile(updatedUser)
                if (profileRes.isFailure) {
                    val idx = repository.demoUsers.indexOfFirst { it.uid == user.uid }
                    if (idx >= 0) repository.demoUsers[idx] = user
                    _uiState.update {
                        it.copy(
                            currentUser = user,
                            demoUsers = repository.demoUsers.toList(),
                            bannerMessage = "Cloud save failed (Reissue Badge): ${profileRes.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                latestAudit?.let { firebaseSync.syncAuditLog(it, user.primaryBranch.id) }?.onFailure { err ->
                    _uiState.update {
                        it.copy(bannerMessage = "Badge saved, but Audit Log sync failed: ${err.localizedMessage ?: "rejected"}")
                    }
                }
            }
        }
    }

    fun addPerson(
        displayName: String,
        email: String,
        roles: List<UserRole>,
        branches: List<Branch>,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageDirectory) return
        val cleanName = displayName.trim().take(100)
        val cleanEmail = email.trim().lowercase()
        if (cleanName.isEmpty() || !StudentApplication.isValidEmail(cleanEmail)) {
            _uiState.update { it.copy(bannerMessage = "Please enter a valid full name and email address.") }
            return
        }
        val executiveRoles = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR)
        if (!user.isOwner && roles.any { it in executiveRoles }) {
            _uiState.update { it.copy(bannerMessage = "Permission blocked: only Owner can grant Executive roles.") }
            return
        }
        if (!user.canManageTargetRoles(roles)) {
            val detail = when {
                user.canManageStaffDirectory && !user.canManageStudentDirectory ->
                    "Operational Admin (HR) can only add non-executive Staff & Instructor profiles."
                user.canManageStudentDirectory && !user.canManageStaffDirectory ->
                    "Front Office and Division Manager can only add Student & Parent profiles."
                else -> "You do not have permission to assign the selected role(s)."
            }
            _uiState.update { it.copy(bannerMessage = "Permission blocked: $detail") }
            return
        }
        val targetBranches = branches.distinct().ifEmpty { listOf(user.primaryBranch) }
        if (!user.isOwner && targetBranches.any { it !in user.allBranches }) {
            _uiState.update { it.copy(bannerMessage = "Permission blocked: you can only add profiles in your assigned branch.") }
            return
        }
        if (repository.demoUsers.any { it.email.trim().lowercase() == cleanEmail }) {
            _uiState.update { it.copy(bannerMessage = "A profile with email $cleanEmail already exists in the directory.") }
            return
        }
        val effectiveDiv = if (UserRole.STUDENT in roles) studentDivision else null
        val effectiveAge = if (effectiveDiv != null && effectiveDiv.hasAgeGroups) ageGroup else null
        val effectiveLevel = if (effectiveDiv != null && effectiveDiv.hasAcademicLevels) academicLevel else null
        val actor = "${user.displayName} (${user.rolesSummary})"

        if (!state.isLiveFirebaseSession) {
            val created = repository.addPerson(
                displayName = cleanName,
                email = cleanEmail,
                roles = roles,
                branches = targetBranches,
                studentDivision = effectiveDiv,
                ageGroup = effectiveAge,
                academicLevel = effectiveLevel,
                actorName = actor
            )
            _uiState.update {
                it.copy(
                    demoUsers = repository.demoUsers.toList(),
                    auditLogs = repository.auditLogs.toList(),
                    bannerMessage = "Added ${created.displayName} · Badge QR: ${created.badgeToken}"
                )
            }
            return
        }

        _uiState.update { it.copy(bannerMessage = "Checking directory & saving $cleanName to Firebase...") }
        viewModelScope.launch {
            val existsRes = firebaseSync.userEmailExistsInCloud(cleanEmail)
            if (existsRes.isSuccess && existsRes.getOrDefault(false)) {
                _uiState.update {
                    it.copy(bannerMessage = "Email $cleanEmail already exists in Firebase directory — profile not created.")
                }
                return@launch
            }
            val created = repository.addPerson(
                displayName = cleanName,
                email = cleanEmail,
                roles = roles,
                branches = targetBranches,
                studentDivision = effectiveDiv,
                ageGroup = effectiveAge,
                academicLevel = effectiveLevel,
                actorName = actor
            )
            val latestAudit = repository.auditLogs.firstOrNull()
            val primaryBranchId = targetBranches.first().id
            _uiState.update {
                it.copy(
                    demoUsers = repository.demoUsers.toList(),
                    auditLogs = repository.auditLogs.toList()
                )
            }
            val res = firebaseSync.syncUserProfile(created)
            if (res.isFailure) {
                repository.rollbackAddedPerson(created.uid, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        demoUsers = repository.demoUsers.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not save profile to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                    )
                }
                return@launch
            }
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, primaryBranchId) } ?: Result.success(Unit)
            _uiState.update {
                it.copy(
                    bannerMessage = if (auditRes.isFailure) {
                        "Saved ${created.displayName} (${created.badgeToken}), but audit log failed to sync."
                    } else {
                        "Saved ${created.displayName} (${created.badgeToken}) to Firebase!"
                    }
                )
            }
        }
    }

    fun linkGuardian(parentUid: String, studentUid: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageStudentDirectory) return
        if (parentUid == studentUid) return
        val previousParent = repository.demoUsers.firstOrNull { it.uid == parentUid } ?: return
        val student = repository.demoUsers.firstOrNull { it.uid == studentUid } ?: return
        if (!previousParent.badgeActive || !student.badgeActive) {
            _uiState.update { it.copy(bannerMessage = "Both Parent and Student must be active to create a guardian link.") }
            return
        }
        if (!user.isOwner && (!user.canManageTargetRoles(previousParent.allRoles) || !user.canManageTargetRoles(student.allRoles))) {
            _uiState.update { it.copy(bannerMessage = "Only Owner can link a staff member who is also a parent.") }
            return
        }
        if (!user.isOwner && (previousParent.allBranches.none { it in user.allBranches } || student.allBranches.none { it in user.allBranches })) {
            _uiState.update { it.copy(bannerMessage = "You can only link Parents and Students in your assigned branch.") }
            return
        }
        if (student.uid in previousParent.linkedStudentIds) {
            _uiState.update { it.copy(bannerMessage = "${previousParent.displayName} is already linked to ${student.displayName}.") }
            return
        }
        val actor = "${user.displayName} (${user.rolesSummary})"
        val linked = repository.linkGuardianToStudent(
            parentUid = parentUid,
            studentUid = studentUid,
            actorName = actor
        ) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        val branchId = linked.second.primaryBranch.id
        _uiState.update {
            it.copy(
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving verified link ${linked.first.displayName} → ${linked.second.displayName}..."
                } else {
                    "Linked ${linked.first.displayName} → ${linked.second.displayName}"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.linkGuardianAtomic(linked.first, linked.second.uid, branchId)
                if (res.isFailure) {
                    repository.rollbackUpdatedPerson(previousParent, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            demoUsers = repository.demoUsers.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not save guardian link to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, branchId) } ?: Result.success(Unit)
                _uiState.update {
                    it.copy(
                        bannerMessage = if (auditRes.isFailure) {
                            "Linked ${linked.first.displayName} → ${linked.second.displayName}, but audit log failed to sync."
                        } else {
                            "Linked ${linked.first.displayName} → ${linked.second.displayName} in Firebase!"
                        }
                    )
                }
            }
        }
    }

    fun unlinkGuardian(parentUid: String, studentUid: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageStudentDirectory) return
        val previousParent = repository.demoUsers.firstOrNull { it.uid == parentUid } ?: return
        val student = repository.demoUsers.firstOrNull { it.uid == studentUid } ?: return
        if (!user.isOwner && (!user.canManageTargetRoles(previousParent.allRoles) || !user.canManageTargetRoles(student.allRoles))) {
            _uiState.update { it.copy(bannerMessage = "Only Owner can unlink a staff member who is also a parent.") }
            return
        }
        if (!user.isOwner && (previousParent.allBranches.none { it in user.allBranches } || student.allBranches.none { it in user.allBranches })) {
            _uiState.update { it.copy(bannerMessage = "You can only unlink Parents and Students in your assigned branch.") }
            return
        }
        val actor = "${user.displayName} (${user.rolesSummary})"
        val unlinked = repository.unlinkGuardianFromStudent(
            parentUid = parentUid,
            studentUid = studentUid,
            actorName = actor
        ) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        val branchId = unlinked.second.primaryBranch.id
        _uiState.update {
            it.copy(
                currentUser = if (it.currentUser?.uid == parentUid) unlinked.first else it.currentUser,
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Removing guardian link in Firebase..."
                } else {
                    "Unlinked ${unlinked.first.displayName} from ${unlinked.second.displayName}"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.unlinkGuardianAtomic(unlinked.first, unlinked.second.uid)
                if (res.isFailure) {
                    repository.rollbackUpdatedPerson(previousParent, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            currentUser = if (it.currentUser?.uid == parentUid) previousParent else it.currentUser,
                            demoUsers = repository.demoUsers.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not remove guardian link in Firebase — restored: ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, branchId) } ?: Result.success(Unit)
                _uiState.update {
                    it.copy(
                        bannerMessage = if (auditRes.isFailure) {
                            "Unlinked ${unlinked.first.displayName} from ${unlinked.second.displayName}, but audit log failed to sync."
                        } else {
                            "Unlinked ${unlinked.first.displayName} from ${unlinked.second.displayName}"
                        }
                    )
                }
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
        val user = state.currentUser ?: return
        if (!user.canManageClasses) return
        if (!user.isOwner && branch !in user.allBranches) return
        val actor = "${user.displayName} (${user.rolesSummary})"
        val entry = repository.addTimetableEntry(
            branch = branch,
            division = division,
            className = className,
            room = room,
            instructorName = instructorName,
            dayOfWeek = dayOfWeek,
            startTime = startTime,
            endTime = endTime,
            ageGroup = if (division.hasAgeGroups) ageGroup else null,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null,
            actorName = actor
        )
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving '${entry.className}' to Firebase..."
                } else {
                    "Added '${entry.className}' to ${entry.dayOfWeek} Timetable"
                }
            )
        }
        if (!state.isLiveFirebaseSession) {
            persistOfflineCache()
            return
        }
        viewModelScope.launch {
            val res = firebaseSync.syncTimetableEntry(entry)
            if (res.isFailure) {
                repository.rollbackCreatedTimetable(entry.id, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        timetable = repository.timetableEntries.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not save timetable to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                    )
                }
                persistOfflineCache()
                return@launch
            }
            persistOfflineCache()
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, branch.id) } ?: Result.success(Unit)
            _uiState.update {
                it.copy(
                    bannerMessage = if (auditRes.isFailure) {
                        "Added '${entry.className}', but audit log failed to sync."
                    } else {
                        "Added '${entry.className}' to ${entry.dayOfWeek} Timetable!"
                    }
                )
            }
        }
    }

    fun loadMoreDirectoryUsers() {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!state.isLiveFirebaseSession || !user.canManageDirectory || state.isLoadingMoreUsers || !state.hasMoreDirectoryUsers) return
        val lastUid = repository.demoUsers.maxOfOrNull { it.uid } ?: return
        _uiState.update { it.copy(isLoadingMoreUsers = true) }
        viewModelScope.launch {
            val res = firebaseSync.fetchMoreUsers(user, afterUid = lastUid, pageSize = 200L)
            if (res.isSuccess) {
                val extra = res.getOrThrow()
                val added = repository.mergeMoreUsers(extra)
                _uiState.update {
                    it.copy(
                        isLoadingMoreUsers = false,
                        hasMoreDirectoryUsers = extra.size >= 200,
                        demoUsers = repository.demoUsers.toList(),
                        bannerMessage = if (added > 0) "Loaded $added more profiles from Firebase." else "All profiles are loaded."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoadingMoreUsers = false,
                        bannerMessage = "Could not load more profiles: ${res.exceptionOrNull()?.localizedMessage ?: "network error"}"
                    )
                }
            }
        }
    }

    fun refreshFromFirebase() {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!state.isLiveFirebaseSession) {
            _uiState.update { it.copy(bannerMessage = "Pilot Preview Mode — sign in with Email or Google to sync live cloud data.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudSyncing = true) }
            val result = firebaseSync.fetchLiveSnapshot(user)
            if (result.isSuccess) {
                val snapshot = result.getOrThrow()
                repository.applyCloudSnapshot(snapshot)
                persistOfflineCache()
                _uiState.update {
                    it.copy(
                        isCloudSyncing = false,
                        hasMoreDirectoryUsers = snapshot.hasMoreUsers,
                        demoUsers = repository.demoUsers.toList(),
                        timetable = repository.timetableEntries.toList(),
                        studentAttendance = repository.studentAttendance.toList(),
                        staffTimeLogs = repository.staffTimeLogs.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        excuseRequests = repository.excuseRequests.toList(),
                        announcements = repository.announcements.toList(),
                        studentApplications = repository.studentApplications.toList(),
                        tuitionPayments = repository.tuitionPayments.toList(),
                        progressReports = repository.progressReports.toList(),
                        staffTasks = repository.staffTasks.toList(),
                        staffLeaveRequests = repository.staffLeaveRequests.toList(),
                        dailyCashCloses = repository.dailyCashCloses.toList(),
                        teachingMaterials = repository.teachingMaterials.toList(),
                        branchEvents = repository.branchEvents.toList(),
                approvalRequests = repository.approvalRequests.toList(),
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
        val user = state.currentUser ?: return
        if (!user.canManageStaffDirectory) return
        if (!state.isLiveFirebaseSession) {
            _uiState.update {
                it.copy(bannerMessage = "Sign in with a real Firebase Owner or Operational Admin account first to initialize cloud data.")
            }
            return
        }
        val actor = "${user.displayName} (${user.rolesSummary})"
        viewModelScope.launch {
            _uiState.update { it.copy(isCloudSyncing = true) }
            val result = firebaseSync.initializeKotaGorontaloCloud(
                isOwner = user.isOwner,
                actorName = actor,
                starterTimetables = repository.timetableEntries.toList(),
                targetBranch = user.primaryBranch,
                canSyncTimetables = user.canManageClasses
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

    fun submitExcuseNote(studentUid: String, date: String, reason: String) {
        val state = _uiState.value
        val parent = state.currentUser ?: return
        val created = repository.submitExcuseRequest(parent, studentUid, date, reason)
        if (created == null) {
            _uiState.update { it.copy(bannerMessage = "Please select a linked child and enter a reason.") }
            return
        }
        _uiState.update {
            it.copy(
                excuseRequests = repository.excuseRequests.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Sending excuse note for ${created.studentName} to Firebase..."
                } else {
                    "Excuse note submitted for ${created.studentName} (Pilot Preview)"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.createExcuseRequest(created)
                if (res.isFailure) {
                    repository.excuseRequests.removeAll { it.id == created.id }
                    _uiState.update {
                        it.copy(
                            excuseRequests = repository.excuseRequests.toList(),
                            bannerMessage = "Cloud save failed (Excuse Note): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Excuse note saved to Firebase for Admin review")
                    }
                }
            }
        }
    }

    fun reviewExcuseNote(requestId: String, approve: Boolean) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canReviewParentExcuses) return
        val previousExcuse = repository.excuseRequests.firstOrNull { it.id == requestId } ?: return
        if (!user.isOwner && previousExcuse.branch !in user.allBranches) return
        if (user.matchesUid(previousExcuse.parentUid)) {
            _uiState.update {
                it.copy(bannerMessage = "Self-approval blocked: another leader must review your own child's excuse note.")
            }
            return
        }
        val reviewerLabel = "${user.displayName} (${user.rolesSummary})"
        val ok = repository.reviewExcuseRequest(requestId, approve, user.uid, reviewerLabel, actor = user)
        if (!ok) {
            _uiState.update {
                it.copy(bannerMessage = "Could not review excuse note: verify permissions and no self-approval.")
            }
            return
        }
        val newStatus = if (approve) ExcuseStatus.APPROVED else ExcuseStatus.REJECTED
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                excuseRequests = repository.excuseRequests.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving ${newStatus.label} decision to Firebase..."
                } else {
                    "Excuse note ${newStatus.label} & logged in Audit History"
                }
            )
        }
        val excuseBranchId = previousExcuse.branch.id
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val revRes = firebaseSync.reviewExcuseRequest(requestId, newStatus, reviewerLabel)
                if (revRes.isFailure) {
                    val idx = repository.excuseRequests.indexOfFirst { it.id == requestId }
                    if (idx >= 0) repository.excuseRequests[idx] = previousExcuse
                    _uiState.update {
                        it.copy(
                            excuseRequests = repository.excuseRequests.toList(),
                            bannerMessage = "Cloud save failed (Excuse Review): ${revRes.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, excuseBranchId) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Excuse ${newStatus.label}, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Excuse note ${newStatus.label} saved to Firebase & Audit Log")
                    }
                }
            }
        }
    }

    fun promoteStudentLevel(studentUid: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageStudentDirectory) return
        val previous = repository.demoUsers.firstOrNull { it.uid == studentUid } ?: return
        if (!user.isOwner && previous.allBranches.none { it in user.allBranches }) return
        val actor = "${user.displayName} (${user.rolesSummary})"
        val promoted = repository.promoteStudentLevel(studentUid, actor) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        val newLevelLabel = promoted.academicLevel?.displayName ?: ""

        _uiState.update {
            it.copy(
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving ${promoted.displayName}'s promotion to $newLevelLabel..."
                } else {
                    "Promoted ${promoted.displayName} to $newLevelLabel & logged in Audit History"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val userRes = firebaseSync.syncUserProfile(promoted)
                if (userRes.isFailure) {
                    repository.rollbackUpdatedPerson(previous, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            demoUsers = repository.demoUsers.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not save promotion to Firebase — reverted: ${userRes.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, promoted.primaryBranch.id) } ?: Result.success(Unit)
                _uiState.update {
                    it.copy(
                        bannerMessage = if (auditRes.isFailure) {
                            "Promoted ${promoted.displayName} to $newLevelLabel, but audit log failed to sync."
                        } else {
                            "Promoted ${promoted.displayName} to $newLevelLabel (Saved to Firebase!)"
                        }
                    )
                }
            }
        }
    }

    fun reissueUserBadgeByAdmin(targetUid: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageDirectory) return
        val previous = repository.demoUsers.firstOrNull { it.uid == targetUid } ?: return
        if (!user.canManageTargetRoles(previous.allRoles)) return
        if (!user.isOwner && (previous.canViewAllBranches || previous.allBranches.none { it in user.allBranches })) return
        val actor = "${user.displayName} (${user.rolesSummary})"
        val newToken = repository.reissueBadge(targetUid, actor) ?: return
        val updatedTarget = repository.demoUsers.firstOrNull { it.uid == targetUid } ?: return
        val latestAudit = repository.auditLogs.firstOrNull()

        _uiState.update {
            it.copy(
                currentUser = if (it.currentUser?.uid == targetUid) updatedTarget else it.currentUser,
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving new badge $newToken for ${updatedTarget.displayName}..."
                } else {
                    "Reissued badge for ${updatedTarget.displayName}: $newToken"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val userRes = firebaseSync.syncUserProfile(updatedTarget)
                if (userRes.isFailure) {
                    repository.rollbackUpdatedPerson(previous, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            currentUser = if (it.currentUser?.uid == targetUid) previous else it.currentUser,
                            demoUsers = repository.demoUsers.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not reissue badge in Firebase — reverted: ${userRes.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updatedTarget.primaryBranch.id) } ?: Result.success(Unit)
                _uiState.update {
                    it.copy(
                        bannerMessage = if (auditRes.isFailure) {
                            "Reissued badge $newToken for ${updatedTarget.displayName}, but audit log failed to sync."
                        } else {
                            "Reissued badge for ${updatedTarget.displayName}: $newToken"
                        }
                    )
                }
            }
        }
    }

    fun markClassRollCall(entry: TimetableEntry, studentUid: String, status: AttendanceStatus) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canTakeClassRollCall) return
        val actor = "${user.displayName} (${user.rolesSummary})"
        val previousRecord = repository.studentAttendance.firstOrNull {
            it.id == "cls_${entry.id}_${studentUid}_${WitaClock.todayYmd()}"
        }
        val result = repository.markClassRollCall(entry, studentUid, status, actor) ?: return
        val (record, isUpdate) = result
        val latestAudit = if (isUpdate) repository.auditLogs.firstOrNull() else null

        _uiState.update {
            it.copy(
                studentAttendance = repository.studentAttendance.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving ${record.studentName}: ${status.label} to Firebase..."
                } else {
                    "Marked ${record.studentName} as ${status.label} (${entry.className})"
                }
            )
        }

        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val attRes = if (isUpdate) {
                    firebaseSync.updateStudentAttendanceStatus(record.id, status)
                } else {
                    firebaseSync.syncStudentAttendance(record)
                }
                if (attRes.isFailure) {
                    val idx = repository.studentAttendance.indexOfFirst { it.id == record.id }
                    if (previousRecord != null) {
                        if (idx >= 0) repository.studentAttendance[idx] = previousRecord
                        else repository.studentAttendance.add(0, previousRecord)
                    } else if (idx >= 0) {
                        repository.studentAttendance.removeAt(idx)
                    }
                    _uiState.update {
                        it.copy(
                            studentAttendance = repository.studentAttendance.toList(),
                            bannerMessage = "Cloud save failed (Roll Call): ${attRes.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, entry.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Cloud save failed (Roll Call Audit): ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved ${record.studentName}: ${status.label} to Firebase!")
                    }
                }
            }
        }
    }

    fun updatePerson(
        targetUid: String,
        displayName: String,
        email: String,
        roles: List<UserRole>,
        branches: List<Branch>,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageDirectory) return
        val previous = repository.demoUsers.firstOrNull { it.uid == targetUid } ?: return
        val cleanName = displayName.trim().take(100)
        val cleanEmail = email.trim().lowercase()
        if (cleanName.isEmpty() || !StudentApplication.isValidEmail(cleanEmail)) {
            _uiState.update { it.copy(bannerMessage = "Please enter a valid full name and email address.") }
            return
        }
        if (!user.isOwner && branches.any { it !in user.allBranches }) {
            _uiState.update { it.copy(bannerMessage = "Permission blocked: you can only assign users to your own branch.") }
            return
        }
        if (!user.canManageTargetRoles(previous.allRoles) || !user.canManageTargetRoles(roles)) {
            _uiState.update {
                it.copy(bannerMessage = "Permission blocked: your role cannot modify this account type or assign those roles.")
            }
            return
        }
        val effectiveDiv = if (UserRole.STUDENT in roles) studentDivision else null
        val effectiveAge = if (effectiveDiv != null && effectiveDiv.hasAgeGroups) ageGroup else null
        val effectiveLevel = if (effectiveDiv != null && effectiveDiv.hasAcademicLevels) academicLevel else null
        val actor = "${user.displayName} (${user.rolesSummary})"
        val updated = repository.updatePerson(
            targetUid = targetUid,
            displayName = cleanName,
            email = cleanEmail,
            roles = roles,
            branches = branches,
            studentDivision = effectiveDiv,
            ageGroup = effectiveAge,
            academicLevel = effectiveLevel,
            actorUid = user.uid,
            actorIsOwner = user.isOwner,
            actorName = actor,
            actorAllowedRoles = user.allowedManagedRoles.toSet()
        )
        if (updated == null) {
            _uiState.update {
                it.copy(bannerMessage = "Permission blocked: you cannot edit executives, change your own roles, or cross HR/Student boundaries.")
            }
            return
        }
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                currentUser = if (it.currentUser?.uid == targetUid) updated else it.currentUser,
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving changes for ${updated.displayName} to Firebase..."
                } else {
                    "Updated ${updated.displayName} & logged in Audit History"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val userRes = firebaseSync.syncUserProfile(updated)
                if (userRes.isFailure) {
                    repository.rollbackUpdatedPerson(previous, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            currentUser = if (it.currentUser?.uid == targetUid) previous else it.currentUser,
                            demoUsers = repository.demoUsers.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not save profile changes to Firebase — reverted: ${userRes.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.primaryBranch.id) } ?: Result.success(Unit)
                _uiState.update {
                    it.copy(
                        bannerMessage = if (auditRes.isFailure) {
                            "Saved changes for ${updated.displayName}, but audit log failed to sync."
                        } else {
                            "Saved changes for ${updated.displayName} to Firebase!"
                        }
                    )
                }
            }
        }
    }

    fun setPersonActiveStatus(targetUid: String, active: Boolean) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageDirectory) return
        val previous = repository.demoUsers.firstOrNull { it.uid == targetUid } ?: return
        if (!user.canManageTargetRoles(previous.allRoles)) {
            _uiState.update {
                it.copy(bannerMessage = "Action blocked: your role cannot activate or deactivate this account type.")
            }
            return
        }
        if (!user.isOwner && previous.allBranches.none { it in user.allBranches }) return
        val actor = "${user.displayName} (${user.rolesSummary})"
        val updated = repository.setPersonActiveStatus(
            targetUid = targetUid,
            active = active,
            actorUid = user.uid,
            actorIsOwner = user.isOwner,
            actorName = actor,
            actorAllowedRoles = user.allowedManagedRoles.toSet()
        )
        if (updated == null) {
            _uiState.update {
                it.copy(bannerMessage = "Action blocked: you cannot deactivate your own account or an Executive profile.")
            }
            return
        }
        val latestAudit = repository.auditLogs.firstOrNull()
        val verb = if (active) "Reactivated" else "Deactivated"
        _uiState.update {
            it.copy(
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving $verb status for ${updated.displayName}..."
                } else {
                    "$verb ${updated.displayName} & logged in Audit History"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val userRes = firebaseSync.syncUserProfile(updated)
                if (userRes.isFailure) {
                    repository.rollbackUpdatedPerson(previous, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            demoUsers = repository.demoUsers.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not save $verb status to Firebase — reverted: ${userRes.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.primaryBranch.id) } ?: Result.success(Unit)
                _uiState.update {
                    it.copy(
                        bannerMessage = if (auditRes.isFailure) {
                            "$verb ${updated.displayName}, but audit log failed to sync."
                        } else {
                            "$verb ${updated.displayName} (Saved to Firebase!)"
                        }
                    )
                }
            }
        }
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
        academicLevel: AcademicLevel?
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageClasses) return
        if (!user.isOwner && branch !in user.allBranches) return
        val previous = repository.timetableEntries.firstOrNull { it.id == entryId } ?: return
        val actor = "${user.displayName} (${user.rolesSummary})"
        val updated = repository.updateTimetableEntry(
            entryId = entryId,
            branch = branch,
            division = division,
            className = className,
            room = room,
            instructorName = instructorName,
            dayOfWeek = dayOfWeek,
            startTime = startTime,
            endTime = endTime,
            ageGroup = if (division.hasAgeGroups) ageGroup else null,
            academicLevel = if (division.hasAcademicLevels) academicLevel else null,
            actorName = actor
        ) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving timetable changes for '${updated.className}'..."
                } else {
                    "Updated '${updated.className}' (${updated.dayOfWeek} ${updated.startTime}-${updated.endTime})"
                }
            )
        }
        if (!state.isLiveFirebaseSession) {
            persistOfflineCache()
            return
        }
        viewModelScope.launch {
            val res = firebaseSync.syncTimetableEntry(updated)
            if (res.isFailure) {
                repository.rollbackUpdatedTimetable(previous, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        timetable = repository.timetableEntries.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not save timetable edit to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                    )
                }
                persistOfflineCache()
                return@launch
            }
            persistOfflineCache()
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, branch.id) } ?: Result.success(Unit)
            _uiState.update {
                it.copy(
                    bannerMessage = if (auditRes.isFailure) {
                        "Updated '${updated.className}', but audit log failed to sync."
                    } else {
                        "Updated '${updated.className}' in Firebase!"
                    }
                )
            }
        }
    }

    fun deleteTimetableEntry(entryId: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageClasses) return
        val originalIndex = repository.timetableEntries.indexOfFirst { it.id == entryId }
        if (originalIndex < 0) return
        val existing = repository.timetableEntries[originalIndex]
        if (!user.isOwner && existing.branch !in user.allBranches) return
        val actor = "${user.displayName} (${user.rolesSummary})"
        val removed = repository.deleteTimetableEntry(entryId, actor) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Removing '${removed.className}' from Firebase..."
                } else {
                    "Removed '${removed.className}' from Timetable"
                }
            )
        }
        if (!state.isLiveFirebaseSession) {
            persistOfflineCache()
            return
        }
        viewModelScope.launch {
            val res = firebaseSync.deleteTimetableEntry(entryId)
            if (res.isFailure) {
                repository.rollbackDeletedTimetable(removed, originalIndex, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        timetable = repository.timetableEntries.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not delete timetable in Firebase — restored: ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                    )
                }
                persistOfflineCache()
                return@launch
            }
            persistOfflineCache()
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, removed.branch.id) } ?: Result.success(Unit)
            _uiState.update {
                it.copy(
                    bannerMessage = if (auditRes.isFailure) {
                        "Removed '${removed.className}', but audit log failed to sync."
                    } else {
                        "Removed '${removed.className}' from Firebase & Audit Log"
                    }
                )
            }
        }
    }

    fun postAnnouncement(title: String, body: String, branchId: String, pinned: Boolean) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canPostAnnouncements) return
        val created = repository.postAnnouncement(title, body, branchId, pinned, user)
        if (created == null) {
            _uiState.update {
                it.copy(bannerMessage = "Could not post notice: Front Office can only post to their assigned branch.")
            }
            return
        }
        val latestAudit = repository.auditLogs.firstOrNull()
        val auditBranch = if (branchId == "all") user.primaryBranch.id else branchId
        _uiState.update {
            it.copy(
                announcements = repository.announcements.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Posting '${created.title}' to Firebase..."
                } else {
                    "Posted notice '${created.title}' (${created.branchLabel})"
                }
            )
        }
        persistOfflineCache()
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.createAnnouncement(created)
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, auditBranch) } ?: Result.success(Unit)
                if (res.isFailure || auditRes.isFailure) {
                    val err = res.exceptionOrNull() ?: auditRes.exceptionOrNull()
                    _uiState.update {
                        it.copy(bannerMessage = "Cloud save failed (Notice): ${err?.localizedMessage ?: "rejected by Firebase"}")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Posted '${created.title}' to Firebase!")
                    }
                }
            }
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canPostAnnouncements) return
        val removed = repository.deleteAnnouncement(announcementId, user) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        val auditBranch = if (removed.branchId == "all") user.primaryBranch.id else removed.branchId
        _uiState.update {
            it.copy(
                announcements = repository.announcements.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Removing notice '${removed.title}' from Firebase..."
                } else {
                    "Removed notice '${removed.title}'"
                }
            )
        }
        persistOfflineCache()
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.deleteAnnouncement(announcementId)
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, auditBranch) } ?: Result.success(Unit)
                if (res.isFailure || auditRes.isFailure) {
                    val err = res.exceptionOrNull() ?: auditRes.exceptionOrNull()
                    _uiState.update {
                        it.copy(bannerMessage = "Cloud delete failed (Notice): ${err?.localizedMessage ?: "rejected by Firebase"}")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Removed notice '${removed.title}' from Firebase")
                    }
                }
            }
        }
    }

    fun importRosterRows(rows: List<ParsedRosterRow>) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageDirectory || rows.isEmpty()) return
        val permittedRows = rows.filter { row ->
            user.canManageTargetRoles(row.roles) &&
                (user.isOwner || row.branches.all { it in user.allBranches })
        }
        if (permittedRows.isEmpty()) {
            _uiState.update {
                it.copy(bannerMessage = "Import blocked: none of the rows match your permitted role and branch authority.")
            }
            return
        }
        val actor = "${user.displayName} (${user.rolesSummary})"
        val createdUsers = permittedRows.map { row ->
            repository.addPerson(
                displayName = row.displayName,
                email = row.email,
                roles = row.roles,
                branches = row.branches,
                studentDivision = row.studentDivision,
                ageGroup = row.ageGroup,
                academicLevel = row.academicLevel,
                actorName = actor
            )
        }
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Uploading ${createdUsers.size} imported profiles to Firebase..."
                } else {
                    "Imported ${createdUsers.size} profiles with unique QR badges!"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                _uiState.update { it.copy(isCloudSyncing = true) }
                var savedCount = 0
                var failedCount = 0
                var firstError: String? = null
                for (created in createdUsers) {
                    val res = firebaseSync.syncUserProfile(created)
                    if (res.isSuccess) {
                        savedCount++
                    } else {
                        failedCount++
                        repository.rollbackAddedPerson(created.uid, null)
                        if (firstError == null) firstError = res.exceptionOrNull()?.localizedMessage
                    }
                }
                if (savedCount > 0) {
                    latestAudit?.let { firebaseSync.syncAuditLog(it, user.primaryBranch.id) }
                } else if (latestAudit != null) {
                    repository.auditLogs.removeAll { it.id == latestAudit.id }
                }
                _uiState.update {
                    it.copy(
                        isCloudSyncing = false,
                        demoUsers = repository.demoUsers.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = if (failedCount == 0) {
                            "Imported $savedCount people to Firebase with unique QR badges!"
                        } else {
                            "Imported $savedCount people ($failedCount failed & reverted: ${firstError ?: "rejected by Firebase"})"
                        }
                    )
                }
            }
        }
    }

    fun setStudentIntakeOpen(open: Boolean) {
        if (open) openOverlay(PortalOverlay.STUDENT_INTAKE) else closeAllOverlays()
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
        notes: String
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canSubmitStudentIntake) return
        val created = repository.submitStudentApplication(
            studentName = studentName,
            studentEmail = studentEmail,
            parentName = parentName,
            parentPhone = parentPhone,
            branch = branch,
            division = division,
            ageGroup = ageGroup,
            academicLevel = academicLevel,
            notes = notes,
            author = user
        ) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                studentApplications = repository.studentApplications.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving inquiry for ${created.studentName} to Firebase..."
                } else {
                    "Logged inquiry for ${created.studentName} (${created.branch.displayName})"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.createStudentApplication(created)
                if (res.isFailure) {
                    repository.rollbackCreatedStudentApplication(created.id, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            studentApplications = repository.studentApplications.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not save inquiry to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved inquiry for ${created.studentName}, but audit log failed to sync.")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved inquiry for ${created.studentName} to Firebase!")
                    }
                }
            }
        }
    }

    fun approveStudentApplication(
        applicationId: String,
        division: Division,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        paymentPlan: PaymentPlan,
        createParentProfile: Boolean,
        classBatchId: String? = null
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canApproveStudentIntake) return
        val previousApp = repository.studentApplications.firstOrNull { it.id == applicationId } ?: return
        val previousBatch = classBatchId?.let { id -> repository.timetableEntries.firstOrNull { it.id == id } }
        val priorAuditIds = repository.auditLogs.map { it.id }.toSet()

        val outcome = repository.approveStudentApplication(
            applicationId = applicationId,
            division = division,
            ageGroup = ageGroup,
            academicLevel = academicLevel,
            paymentPlan = paymentPlan,
            createParentProfile = createParentProfile,
            actor = user
        ) ?: return
        val enrolledBatch = if (!classBatchId.isNullOrBlank() && user.canManageClasses) {
            repository.enrollStudentInClass(classBatchId, outcome.enrolledStudent.uid, user)
        } else {
            null
        }
        val newAudits = repository.auditLogs.filter { it.id !in priorAuditIds }
        val latestAudit = newAudits.firstOrNull()
        val batchSuffix = enrolledBatch?.let { " · Added to ${it.className}" }.orEmpty()
        _uiState.update {
            it.copy(
                studentApplications = repository.studentApplications.toList(),
                demoUsers = repository.demoUsers.toList(),
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Enrolling ${outcome.enrolledStudent.displayName} (${outcome.enrolledStudent.badgeToken})$batchSuffix..."
                } else {
                    "Enrolled ${outcome.enrolledStudent.displayName} · Badge: ${outcome.enrolledStudent.badgeToken}$batchSuffix"
                }
            )
        }
        if (enrolledBatch != null && !state.isLiveFirebaseSession) {
            persistOfflineCache()
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val batchCommitRes = firebaseSync.approveStudentApplicationAtomic(
                    application = outcome.application,
                    enrolledStudent = outcome.enrolledStudent,
                    createdParent = outcome.createdParent,
                    enrolledBatch = enrolledBatch
                )
                if (batchCommitRes.isFailure) {
                    repository.rollbackApprovedStudentApplication(
                        previousApp = previousApp,
                        createdStudentUid = outcome.enrolledStudent.uid,
                        createdParentUid = outcome.createdParent?.uid,
                        previousBatch = if (enrolledBatch != null) previousBatch else null,
                        auditIds = newAudits.map { it.id }
                    )
                    _uiState.update {
                        it.copy(
                            studentApplications = repository.studentApplications.toList(),
                            demoUsers = repository.demoUsers.toList(),
                            timetable = repository.timetableEntries.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Enrollment failed in Firebase — nothing was saved: ${batchCommitRes.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                if (enrolledBatch != null) {
                    persistOfflineCache()
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, outcome.application.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(
                            bannerMessage = "Enrolled ${outcome.enrolledStudent.displayName} (${outcome.enrolledStudent.badgeToken})$batchSuffix, but audit log failed to sync."
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            bannerMessage = "Enrolled ${outcome.enrolledStudent.displayName} (${outcome.enrolledStudent.badgeToken})$batchSuffix in Firebase!"
                        )
                    }
                }
            }
        }
    }

    fun archiveStudentApplication(applicationId: String, reason: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val previous = repository.studentApplications.firstOrNull { it.id == applicationId } ?: return
        val archived = repository.archiveStudentApplication(applicationId, reason, user) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                studentApplications = repository.studentApplications.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Archiving inquiry for ${archived.studentName}..."
                } else {
                    "Archived inquiry for ${archived.studentName}"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.updateStudentApplication(archived)
                if (res.isFailure) {
                    repository.rollbackStudentApplicationUpdate(previous, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            studentApplications = repository.studentApplications.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not archive inquiry in Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, archived.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Archived ${archived.studentName}, but audit log failed to sync.")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Archived inquiry for ${archived.studentName}")
                    }
                }
            }
        }
    }

    fun restoreStudentApplication(applicationId: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val previous = repository.studentApplications.firstOrNull { it.id == applicationId } ?: return
        val restored = repository.restoreStudentApplication(applicationId, user) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                studentApplications = repository.studentApplications.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Restoring ${restored.studentName} to Pending review..."
                } else {
                    "Restored ${restored.studentName} to Pending review"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.updateStudentApplication(restored)
                if (res.isFailure) {
                    repository.rollbackStudentApplicationUpdate(previous, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            studentApplications = repository.studentApplications.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not restore inquiry in Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, restored.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Restored ${restored.studentName}, but audit log failed to sync.")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Restored ${restored.studentName} to Pending review")
                    }
                }
            }
        }
    }

    fun setTuitionOpen(open: Boolean) {
        if (open) openOverlay(PortalOverlay.TUITION) else closeAllOverlays()
    }

    fun recordTuitionPayment(
        studentUid: String,
        periodLabel: String,
        paymentPlan: PaymentPlan,
        method: PaymentMethod,
        amountDueIdr: Long,
        amountPaidIdr: Long,
        parentPhone: String,
        note: String
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageTuition) return
        val created = repository.recordTuitionPayment(
            studentUid = studentUid,
            periodLabel = periodLabel,
            paymentPlan = paymentPlan,
            method = method,
            amountDueIdr = amountDueIdr,
            amountPaidIdr = amountPaidIdr,
            parentPhone = parentPhone,
            note = note,
            actor = user
        ) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                tuitionPayments = repository.tuitionPayments.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving receipt ${created.receiptNumber} to Firebase..."
                } else {
                    "Recorded payment ${created.receiptNumber} for ${created.studentName}"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.createTuitionPayment(created)
                if (res.isFailure) {
                    repository.rollbackCreatedTuitionPayment(created.id, latestAudit?.id)
                    _uiState.update {
                        it.copy(
                            tuitionPayments = repository.tuitionPayments.toList(),
                            auditLogs = repository.auditLogs.toList(),
                            bannerMessage = "Could not save receipt to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, created.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved receipt ${created.receiptNumber}, but audit log failed to sync.")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved receipt ${created.receiptNumber} to Firebase!")
                    }
                }
            }
        }
    }

    fun setProgressOpen(open: Boolean) {
        if (open) openOverlay(PortalOverlay.PROGRESS) else closeAllOverlays()
    }

    fun recordProgressReport(
        studentUid: String,
        termLabel: String,
        speakingScore: Int,
        listeningScore: Int,
        readingScore: Int,
        writingScore: Int,
        teacherNote: String
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canRecordProgressReport) return
        val created = repository.recordProgressReport(
            studentUid = studentUid,
            termLabel = termLabel,
            speakingScore = speakingScore,
            listeningScore = listeningScore,
            readingScore = readingScore,
            writingScore = writingScore,
            teacherNote = teacherNote,
            actor = user
        ) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                progressReports = repository.progressReports.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (state.isLiveFirebaseSession) {
                    "Saving progress report for ${created.studentName} to Firebase..."
                } else {
                    "Recorded ${created.studentName}'s progress (${created.overallScore}%)"
                }
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.createProgressReport(created)
                if (res.isFailure) {
                    repository.progressReports.removeAll { it.id == created.id }
                    _uiState.update {
                        it.copy(
                            progressReports = repository.progressReports.toList(),
                            bannerMessage = "Cloud save failed (Progress): ${res.exceptionOrNull()?.localizedMessage ?: "rejected by Firebase"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, created.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Progress report saved, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                    }
                } else {
                    _uiState.update {
                        it.copy(bannerMessage = "Saved progress report for ${created.studentName} to Firebase!")
                    }
                }
            }
        }
    }

    fun deleteProgressReport(reportId: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.isOwner) return
        val removed = repository.deleteProgressReport(reportId, user) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                progressReports = repository.progressReports.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Removed progress report for ${removed.studentName} (${removed.termLabel})"
            )
        }
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.deleteProgressReport(removed.id)
                if (res.isFailure) {
                    if (repository.progressReports.none { it.id == removed.id }) {
                        repository.progressReports.add(0, removed)
                    }
                    _uiState.update {
                        it.copy(
                            progressReports = repository.progressReports.toList(),
                            bannerMessage = "Cloud delete failed (Progress): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, removed.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update {
                        it.copy(bannerMessage = "Report deleted, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                    }
                }
            }
        }
    }

    // Overlay setters consolidated into openOverlay(PortalOverlay) / closeAllOverlays() above.

    fun createClassBatch(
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
        maxCapacity: Int,
        minQuorum: Int,
        status: ClassBatchStatus
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageClasses) return
        if (!user.isOwner && branch !in user.allBranches) return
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
            actorName = "${user.displayName} (${user.rolesSummary})",
            maxCapacity = maxCapacity,
            minQuorum = minQuorum,
            status = status
        )
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Created class batch ${entry.className} (${entry.maxCapacity} seats)"
            )
        }
        persistOfflineCache()
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.syncTimetableEntry(entry)
                if (res.isFailure) {
                    repository.timetableEntries.removeAll { it.id == entry.id }
                    _uiState.update {
                        it.copy(
                            timetable = repository.timetableEntries.toList(),
                            bannerMessage = "Cloud save failed (Class): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    persistOfflineCache()
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, entry.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update { it.copy(bannerMessage = "Class saved, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}") }
                }
            }
        }
    }

    fun updateClassBatch(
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
        maxCapacity: Int,
        minQuorum: Int,
        status: ClassBatchStatus
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageClasses) return
        if (!user.isOwner && branch !in user.allBranches) return
        val previous = repository.timetableEntries.firstOrNull { it.id == entryId } ?: return
        val updated = repository.updateTimetableEntry(
            entryId = entryId,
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
            actorName = "${user.displayName} (${user.rolesSummary})",
            maxCapacity = maxCapacity,
            minQuorum = minQuorum,
            status = status
        ) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Updated class batch ${updated.className}"
            )
        }
        persistOfflineCache()
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.syncTimetableEntry(updated)
                if (res.isFailure) {
                    val idx = repository.timetableEntries.indexOfFirst { it.id == entryId }
                    if (idx >= 0) repository.timetableEntries[idx] = previous
                    _uiState.update {
                        it.copy(
                            timetable = repository.timetableEntries.toList(),
                            bannerMessage = "Cloud update failed (Class): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    persistOfflineCache()
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update { it.copy(bannerMessage = "Class updated, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}") }
                }
            }
        }
    }

    fun deleteClassBatch(entryId: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!user.canManageClasses) return
        val existing = repository.timetableEntries.firstOrNull { it.id == entryId } ?: return
        if (!user.isOwner && existing.branch !in user.allBranches) return
        if (existing.enrolledStudentIds.isNotEmpty()) {
            _uiState.update {
                it.copy(bannerMessage = "Cannot delete ${existing.className}: ${existing.enrolledCount} student(s) are still enrolled. Transfer or remove them first.")
            }
            return
        }
        val removed = repository.deleteTimetableEntry(entryId, "${user.displayName} (${user.rolesSummary})") ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Removed empty class batch ${removed.className}"
            )
        }
        persistOfflineCache()
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.deleteTimetableEntry(removed.id)
                if (res.isFailure) {
                    if (repository.timetableEntries.none { it.id == removed.id }) {
                        repository.timetableEntries.add(0, removed)
                    }
                    _uiState.update {
                        it.copy(
                            timetable = repository.timetableEntries.toList(),
                            bannerMessage = "Cloud delete failed (Class): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    persistOfflineCache()
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, removed.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update { it.copy(bannerMessage = "Class deleted, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}") }
                }
            }
        }
    }

    fun enrollStudentInClass(classId: String, studentUid: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val previous = repository.timetableEntries.firstOrNull { it.id == classId } ?: return
        val updated = repository.enrollStudentInClass(classId, studentUid, user) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Enrolled student in ${updated.className} (${updated.enrolledCount}/${updated.maxCapacity} seats)"
            )
        }
        persistOfflineCache()
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.syncTimetableEntry(updated)
                if (res.isFailure) {
                    val idx = repository.timetableEntries.indexOfFirst { it.id == classId }
                    if (idx >= 0) repository.timetableEntries[idx] = previous
                    _uiState.update {
                        it.copy(
                            timetable = repository.timetableEntries.toList(),
                            bannerMessage = "Cloud enroll failed: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    persistOfflineCache()
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update { it.copy(bannerMessage = "Student enrolled, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}") }
                }
            }
        }
    }

    fun removeStudentFromClass(classId: String, studentUid: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val previous = repository.timetableEntries.firstOrNull { it.id == classId } ?: return
        val updated = repository.removeStudentFromClass(classId, studentUid, user) ?: return
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Removed student from ${updated.className}"
            )
        }
        persistOfflineCache()
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                val res = firebaseSync.syncTimetableEntry(updated)
                if (res.isFailure) {
                    val idx = repository.timetableEntries.indexOfFirst { it.id == classId }
                    if (idx >= 0) repository.timetableEntries[idx] = previous
                    _uiState.update {
                        it.copy(
                            timetable = repository.timetableEntries.toList(),
                            bannerMessage = "Cloud update failed: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    persistOfflineCache()
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update { it.copy(bannerMessage = "Student removed, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}") }
                }
            }
        }
    }

    fun transferStudentBetweenClasses(fromClassId: String, toClassId: String, studentUid: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val previousFrom = repository.timetableEntries.firstOrNull { it.id == fromClassId } ?: return
        val previousTo = repository.timetableEntries.firstOrNull { it.id == toClassId } ?: return
        val pair = repository.transferStudentBetweenClasses(fromClassId, toClassId, studentUid, user) ?: return
        val (updatedFrom, updatedTo) = pair
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                timetable = repository.timetableEntries.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Transferred student: ${updatedFrom.className} → ${updatedTo.className}"
            )
        }
        persistOfflineCache()
        if (state.isLiveFirebaseSession) {
            viewModelScope.launch {
                // Single atomic Firestore WriteBatch guarantees both batches commit together or neither changes!
                val res = firebaseSync.syncTimetableTransferAtomic(updatedFrom, updatedTo)
                if (res.isFailure) {
                    val fromIdx = repository.timetableEntries.indexOfFirst { it.id == fromClassId }
                    val toIdx = repository.timetableEntries.indexOfFirst { it.id == toClassId }
                    if (fromIdx >= 0) repository.timetableEntries[fromIdx] = previousFrom
                    if (toIdx >= 0) repository.timetableEntries[toIdx] = previousTo
                    _uiState.update {
                        it.copy(
                            timetable = repository.timetableEntries.toList(),
                            bannerMessage = "Cloud transfer failed (rolled back): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                        )
                    }
                    persistOfflineCache()
                    return@launch
                }
                val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updatedTo.branch.id) } ?: Result.success(Unit)
                if (auditRes.isFailure) {
                    _uiState.update { it.copy(bannerMessage = "Student transferred, but Audit Log sync failed: ${auditRes.exceptionOrNull()?.localizedMessage ?: "rejected"}") }
                }
            }
        }
    }
}
