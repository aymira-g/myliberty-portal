package com.myliberty.portal.ui

import androidx.lifecycle.ViewModel
import com.myliberty.portal.data.PortalRepository
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.AuditLogEntry
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.KioskPunchMode
import com.myliberty.portal.model.KioskScanConfirmation
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.RoleAssignment
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.TimetableEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PortalTab(val label: String) {
    HOME("Home"),
    TIMETABLE("Timetable"),
    ID_KIOSK("ID / Kiosk"),
    ATTENDANCE("Attendance")
}

data class PortalUiState(
    val currentUser: PortalUser? = null,
    val activeAssignmentIndex: Int = 0,
    val selectedTab: PortalTab = PortalTab.HOME,
    val selectedDay: String = "Mon",
    val isKioskModeActive: Boolean = false,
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
    private val repository: PortalRepository = PortalRepository()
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
        val user = repository.findUserByEmail(email)
        if (user == null) {
            _uiState.update {
                it.copy(loginError = "No pilot account found for '$email'. Try a Quick Pilot Sign-In below!")
            }
            return
        }
        signInAs(user)
    }

    fun signInWithGoogleWorkspaceDemo() {
        // In production Firebase Auth, this launches Android Credential Manager for Google Workspace SSO.
        // For the offline/pilot build, sign into our multi-role Kota Gorontalo staff account.
        signInAs(repository.demoUsers.first())
    }

    fun signInAs(user: PortalUser) {
        _uiState.update {
            it.copy(
                currentUser = user,
                activeAssignmentIndex = 0,
                selectedTab = PortalTab.HOME,
                isKioskModeActive = false,
                loginError = null,
                bannerMessage = "Signed in as ${user.displayName}"
            )
        }
    }

    fun signOut() {
        _uiState.update {
            it.copy(
                currentUser = null,
                activeAssignmentIndex = 0,
                isKioskModeActive = false,
                lastKioskConfirmation = null,
                bannerMessage = null
            )
        }
    }

    fun selectRoleAssignment(index: Int) {
        _uiState.update { it.copy(activeAssignmentIndex = index, bannerMessage = null) }
    }

    fun selectTab(tab: PortalTab) {
        _uiState.update { it.copy(selectedTab = tab, bannerMessage = null) }
    }

    fun selectDay(day: String) {
        _uiState.update { it.copy(selectedDay = day) }
    }

    fun setKioskMode(active: Boolean) {
        _uiState.update {
            it.copy(
                isKioskModeActive = active,
                lastKioskConfirmation = null
            )
        }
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
        _uiState.update {
            it.copy(
                lastKioskConfirmation = result,
                studentAttendance = repository.studentAttendance.toList(),
                staffTimeLogs = repository.staffTimeLogs.toList(),
                auditLogs = repository.auditLogs.toList()
            )
        }
    }

    fun cycleStudentAttendance(recordId: String, current: AttendanceStatus) {
        val order = AttendanceStatus.entries
        val next = order[(order.indexOf(current) + 1) % order.size]
        val actor = _uiState.value.currentUser?.displayName ?: "Staff"
        repository.updateStudentStatus(recordId, next, actor)
        _uiState.update {
            it.copy(
                studentAttendance = repository.studentAttendance.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Updated status to ${next.label} (logged in Audit History)"
            )
        }
    }

    fun resolveMissingClockOut(logId: String) {
        val actor = _uiState.value.currentUser?.displayName ?: "Operational Admin"
        repository.resolveMissingClockOut(logId, "17:00 WITA", actor)
        _uiState.update {
            it.copy(
                staffTimeLogs = repository.staffTimeLogs.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Missing Clock-Out fixed & recorded in Audit Log"
            )
        }
    }

    fun reissueCurrentUserBadge() {
        val user = _uiState.value.currentUser ?: return
        val newToken = repository.reissueBadge(user.uid, user.displayName) ?: return
        val updatedUser = repository.demoUsers.firstOrNull { it.uid == user.uid }
        _uiState.update {
            it.copy(
                currentUser = updatedUser,
                demoUsers = repository.demoUsers.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Old badge disabled. New badge code: $newToken"
            )
        }
    }
}
