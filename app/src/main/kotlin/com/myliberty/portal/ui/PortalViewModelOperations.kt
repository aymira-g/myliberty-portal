package com.myliberty.portal.ui

import androidx.lifecycle.viewModelScope
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.ApprovalRequestStatus
import com.myliberty.portal.model.ApprovalRequestType
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchEventAudience
import com.myliberty.portal.model.BranchEventType
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.MaterialAudience
import com.myliberty.portal.model.MaterialType
import com.myliberty.portal.model.StaffLeaveDayPortion
import com.myliberty.portal.model.StaffLeaveType
import com.myliberty.portal.model.StaffTaskAssigneeType
import com.myliberty.portal.model.StaffTaskPriority
import com.myliberty.portal.model.StaffTaskType
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Operational & Academic module actions extracted from PortalViewModel.kt
 * (Staff Tasks, Staff Leave, Daily Cash Close, Teaching Materials, Branch Events, Substitute Instructor)
 * to keep PortalViewModel concise and easy to maintain.
 */

fun PortalViewModel.createStaffTask(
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
) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val created = repository.createStaffTask(
        actor = user,
        branch = branch,
        title = title,
        details = details,
        taskType = taskType,
        priority = priority,
        isPinned = isPinned,
        assigneeType = assigneeType,
        assigneeValue = assigneeValue,
        assigneeName = assigneeName,
        dueDateWita = dueDateWita
    ) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffTasks = repository.staffTasks.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (state.isLiveFirebaseSession) {
                "Posting ${created.taskType.label.lowercase()} to Firebase..."
            } else {
                "Posted ${created.taskType.label.lowercase()}: ${created.title}"
            }
        )
    }
    if (!state.isLiveFirebaseSession) {
        persistOfflineCache()
        return
    }
    viewModelScope.launch {
        val res = firebaseSync.pushStaffTask(created)
        if (res.isFailure) {
            repository.rollbackCreatedStaffTask(created.id, latestAudit?.id)
            _uiState.update {
                it.copy(
                    staffTasks = repository.staffTasks.toList(),
                    auditLogs = repository.auditLogs.toList(),
                    bannerMessage = "Could not save task to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                )
            }
            persistOfflineCache()
            return@launch
        }
        persistOfflineCache()
        val auditBranch = created.branch?.id ?: user.primaryBranch.id
        val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, auditBranch) } ?: Result.success(Unit)
        _uiState.update {
            it.copy(
                bannerMessage = if (auditRes.isFailure) {
                    "Posted ${created.taskType.label.lowercase()}: ${created.title}, but audit log failed to sync."
                } else {
                    "Posted ${created.taskType.label.lowercase()}: ${created.title}"
                }
            )
        }
    }
}

fun PortalViewModel.toggleStaffTaskComplete(taskId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val previous = repository.staffTasks.firstOrNull { it.id == taskId } ?: return
    val updated = repository.toggleStaffTaskComplete(user, taskId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffTasks = repository.staffTasks.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (state.isLiveFirebaseSession) {
                "Updating task status in Firebase..."
            } else {
                if (updated.completed) "Completed: ${updated.title}" else "Reopened: ${updated.title}"
            }
        )
    }
    if (!state.isLiveFirebaseSession) {
        persistOfflineCache()
        return
    }
    viewModelScope.launch {
        val res = firebaseSync.updateStaffTaskCompletion(updated)
        if (res.isFailure) {
            repository.rollbackUpdatedStaffTask(previous, latestAudit?.id)
            _uiState.update {
                it.copy(
                    staffTasks = repository.staffTasks.toList(),
                    auditLogs = repository.auditLogs.toList(),
                    bannerMessage = "Could not update task in Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                )
            }
            persistOfflineCache()
            return@launch
        }
        persistOfflineCache()
        val auditBranch = updated.branch?.id ?: user.primaryBranch.id
        val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, auditBranch) } ?: Result.success(Unit)
        val okLabel = if (updated.completed) "Completed: ${updated.title}" else "Reopened: ${updated.title}"
        _uiState.update {
            it.copy(
                bannerMessage = if (auditRes.isFailure) "$okLabel, but audit log failed to sync." else okLabel
            )
        }
    }
}

fun PortalViewModel.toggleStaffTaskPin(taskId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val previous = repository.staffTasks.firstOrNull { it.id == taskId } ?: return
    val updated = repository.toggleStaffTaskPin(user, taskId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffTasks = repository.staffTasks.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (state.isLiveFirebaseSession) {
                "Updating pin in Firebase..."
            } else {
                if (updated.isPinned) "Pinned to Corkboard: ${updated.title}" else "Unpinned: ${updated.title}"
            }
        )
    }
    if (!state.isLiveFirebaseSession) {
        persistOfflineCache()
        return
    }
    viewModelScope.launch {
        val res = firebaseSync.updateStaffTaskPin(updated)
        if (res.isFailure) {
            repository.rollbackUpdatedStaffTask(previous, latestAudit?.id)
            _uiState.update {
                it.copy(
                    staffTasks = repository.staffTasks.toList(),
                    auditLogs = repository.auditLogs.toList(),
                    bannerMessage = "Could not update pin in Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                )
            }
            persistOfflineCache()
            return@launch
        }
        persistOfflineCache()
        val auditBranch = updated.branch?.id ?: user.primaryBranch.id
        val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, auditBranch) } ?: Result.success(Unit)
        val okLabel = if (updated.isPinned) "Pinned to Corkboard: ${updated.title}" else "Unpinned: ${updated.title}"
        _uiState.update {
            it.copy(
                bannerMessage = if (auditRes.isFailure) "$okLabel, but audit log failed to sync." else okLabel
            )
        }
    }
}

fun PortalViewModel.deleteStaffTask(taskId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val originalIndex = repository.staffTasks.indexOfFirst { it.id == taskId }
    if (originalIndex < 0) return
    val removed = repository.deleteStaffTask(user, taskId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffTasks = repository.staffTasks.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (state.isLiveFirebaseSession) {
                "Deleting ${removed.taskType.label.lowercase()} in Firebase..."
            } else {
                "Removed ${removed.taskType.label.lowercase()}: ${removed.title}"
            }
        )
    }
    if (!state.isLiveFirebaseSession) {
        persistOfflineCache()
        return
    }
    viewModelScope.launch {
        val res = firebaseSync.deleteStaffTask(removed.id)
        if (res.isFailure) {
            repository.rollbackDeletedStaffTask(removed, originalIndex, latestAudit?.id)
            _uiState.update {
                it.copy(
                    staffTasks = repository.staffTasks.toList(),
                    auditLogs = repository.auditLogs.toList(),
                    bannerMessage = "Could not delete task in Firebase — restored: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                )
            }
            persistOfflineCache()
            return@launch
        }
        persistOfflineCache()
        val auditBranch = removed.branch?.id ?: user.primaryBranch.id
        val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, auditBranch) } ?: Result.success(Unit)
        val okLabel = "Removed ${removed.taskType.label.lowercase()}: ${removed.title}"
        _uiState.update {
            it.copy(
                bannerMessage = if (auditRes.isFailure) "$okLabel, but audit log failed to sync." else okLabel
            )
        }
    }
}

fun PortalViewModel.submitStaffLeaveRequest(
    branch: Branch,
    leaveType: StaffLeaveType,
    startDateWita: String,
    endDateWita: String,
    dayPortion: StaffLeaveDayPortion,
    reason: String
) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val created = repository.submitStaffLeaveRequest(
        actor = user,
        branch = branch,
        leaveType = leaveType,
        startDateWita = startDateWita,
        endDateWita = endDateWita,
        dayPortion = dayPortion,
        reason = reason
    ) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffLeaveRequests = repository.staffLeaveRequests.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (state.isLiveFirebaseSession) {
                "Submitting ${leaveType.label} request to Firebase..."
            } else {
                "Submitted ${leaveType.label} request (${created.dateRangeLabel})"
            }
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.pushStaffLeaveRequest(created)
            if (res.isFailure) {
                repository.rollbackCreatedStaffLeave(created.id, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        staffLeaveRequests = repository.staffLeaveRequests.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not submit leave request to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                return@launch
            }
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, created.branch.id) } ?: Result.success(Unit)
            _uiState.update {
                it.copy(
                    bannerMessage = if (auditRes.isFailure) {
                        "Submitted ${leaveType.label} request (${created.dateRangeLabel}), but audit log failed to sync."
                    } else {
                        "Submitted ${leaveType.label} request (${created.dateRangeLabel})"
                    }
                )
            }
        }
    }
}

fun PortalViewModel.reviewStaffLeaveRequest(requestId: String, approve: Boolean, reviewNote: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val previous = repository.staffLeaveRequests.firstOrNull { it.id == requestId } ?: return
    val updated = repository.reviewStaffLeaveRequest(user, requestId, approve, reviewNote) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    val okLabel = if (approve) "Approved leave for ${updated.staffName}" else "Rejected leave for ${updated.staffName}"
    _uiState.update {
        it.copy(
            staffLeaveRequests = repository.staffLeaveRequests.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (state.isLiveFirebaseSession) "Saving leave review to Firebase..." else okLabel
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.reviewStaffLeaveRequest(updated)
            if (res.isFailure) {
                repository.rollbackReviewedStaffLeave(previous, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        staffLeaveRequests = repository.staffLeaveRequests.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not save leave review in Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                return@launch
            }
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.branch.id) } ?: Result.success(Unit)
            _uiState.update {
                it.copy(
                    bannerMessage = if (auditRes.isFailure) "$okLabel, but audit log failed to sync." else okLabel
                )
            }
        }
    }
}

fun PortalViewModel.cancelStaffLeaveRequest(requestId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val originalIndex = repository.staffLeaveRequests.indexOfFirst { it.id == requestId }
    if (originalIndex < 0) return
    val removed = repository.cancelStaffLeaveRequest(user, requestId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    val okLabel = "Cancelled leave request (${removed.dateRangeLabel})"
    _uiState.update {
        it.copy(
            staffLeaveRequests = repository.staffLeaveRequests.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (state.isLiveFirebaseSession) "Cancelling leave request in Firebase..." else okLabel
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.deleteStaffLeaveRequest(removed.id)
            if (res.isFailure) {
                repository.rollbackCancelledStaffLeave(removed, originalIndex, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        staffLeaveRequests = repository.staffLeaveRequests.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not cancel leave request in Firebase — restored: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                return@launch
            }
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, removed.branch.id) } ?: Result.success(Unit)
            _uiState.update {
                it.copy(
                    bannerMessage = if (auditRes.isFailure) "$okLabel, but audit log failed to sync." else okLabel
                )
            }
        }
    }
}

fun PortalViewModel.submitDailyCashClose(branch: Branch, countedCashIdr: Long, note: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    if (!user.canManageTuition) return
    if (!user.isOwner && branch !in user.allBranches) return

    if (!state.isLiveFirebaseSession) {
        val created = repository.submitDailyCashClose(user, branch, countedCashIdr, note) ?: return
        _uiState.update {
            it.copy(
                dailyCashCloses = repository.dailyCashCloses.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = if (created.hasDiscrepancy) {
                    "Daily Cash Close submitted with discrepancy (flagged for Executive review)"
                } else {
                    "Daily Cash Close matched & submitted for ${branch.displayName}!"
                }
            )
        }
        return
    }

    _uiState.update {
        it.copy(bannerMessage = "Checking all of today's ${branch.displayName} cash receipts in Firebase...")
    }
    viewModelScope.launch {
        val liveTodayRes = firebaseSync.fetchBranchTodayCashSummary(
            branchId = branch.id,
            startOfTodayWita = com.myliberty.portal.core.WitaClock.startOfTodayWitaDate()
        )
        if (liveTodayRes.isFailure) {
            _uiState.update {
                it.copy(
                    bannerMessage = "Could not verify today's cash receipts from Firebase — cash close not submitted: ${liveTodayRes.exceptionOrNull()?.localizedMessage ?: "network error"}"
                )
            }
            return@launch
        }
        val liveSummary = liveTodayRes.getOrThrow()
        val created = repository.submitDailyCashClose(
            actor = user,
            branch = branch,
            countedCashIdr = countedCashIdr,
            note = note,
            overrideTodayCashSummary = liveSummary
        )
        if (created == null) {
            val expectedLive = liveSummary.first
            val needsNote = countedCashIdr != expectedLive && note.trim().isBlank()
            _uiState.update {
                it.copy(
                    bannerMessage = if (needsNote) {
                        "Live expected cash is Rp $expectedLive (${liveSummary.second} cash receipt(s)) — please add an explanation note for the discrepancy."
                    } else {
                        "Daily Cash Close could not be submitted (already closed today or invalid amount)."
                    }
                )
            }
            return@launch
        }
        val latestAudit = repository.auditLogs.firstOrNull()
        _uiState.update {
            it.copy(
                dailyCashCloses = repository.dailyCashCloses.toList(),
                auditLogs = repository.auditLogs.toList(),
                bannerMessage = "Saving Daily Cash Close for ${branch.displayName} to Firebase..."
            )
        }
        val res = firebaseSync.pushDailyCashClose(created)
        if (res.isFailure) {
            repository.rollbackCreatedDailyCashClose(created.id, latestAudit?.id)
            _uiState.update {
                it.copy(
                    dailyCashCloses = repository.dailyCashCloses.toList(),
                    auditLogs = repository.auditLogs.toList(),
                    bannerMessage = "Could not save Daily Cash Close to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                )
            }
            return@launch
        }
        val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, created.branch.id) } ?: Result.success(Unit)
        _uiState.update {
            it.copy(
                bannerMessage = when {
                    auditRes.isFailure -> "Daily Cash Close saved for ${branch.displayName}, but audit log failed to sync."
                    created.hasDiscrepancy -> "Daily Cash Close submitted with discrepancy (flagged for Executive review)"
                    else -> "Daily Cash Close matched & submitted for ${branch.displayName}!"
                }
            )
        }
    }
}

fun PortalViewModel.verifyDailyCashClose(closeId: String, verifyNote: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val previous = repository.dailyCashCloses.firstOrNull { it.id == closeId } ?: return
    val updated = repository.verifyDailyCashClose(user, closeId, verifyNote) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            dailyCashCloses = repository.dailyCashCloses.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (state.isLiveFirebaseSession) {
                "Verifying Daily Cash Close for ${updated.branch.displayName}..."
            } else {
                "Verified Daily Cash Close for ${updated.branch.displayName} (${updated.dateWita})"
            }
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.verifyDailyCashClose(updated)
            if (res.isFailure) {
                repository.rollbackVerifiedDailyCashClose(previous, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        dailyCashCloses = repository.dailyCashCloses.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not verify Daily Cash Close in Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                return@launch
            }
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.branch.id) } ?: Result.success(Unit)
            _uiState.update {
                it.copy(
                    bannerMessage = if (auditRes.isFailure) {
                        "Verified Daily Cash Close for ${updated.branch.displayName}, but audit log failed to sync."
                    } else {
                        "Verified Daily Cash Close for ${updated.branch.displayName} (${updated.dateWita})"
                    }
                )
            }
        }
    }
}

fun PortalViewModel.addTeachingMaterial(
    title: String,
    description: String,
    url: String,
    materialType: MaterialType,
    division: Division,
    academicLevel: AcademicLevel?,
    branch: Branch?,
    audience: MaterialAudience
) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val created = repository.addTeachingMaterial(
        actor = user,
        title = title,
        description = description,
        url = url,
        materialType = materialType,
        division = division,
        academicLevel = academicLevel,
        branch = branch,
        audience = audience
    ) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            teachingMaterials = repository.teachingMaterials.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = "Added material link: ${created.title}"
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.pushTeachingMaterial(created)
            val auditBranch = created.branch?.id ?: user.primaryBranch.id
            if (res.isFailure) {
                repository.teachingMaterials.removeAll { it.id == created.id }
                _uiState.update {
                    it.copy(
                        teachingMaterials = repository.teachingMaterials.toList(),
                        bannerMessage = "Cloud save failed (Material): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
            } else {
                latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, auditBranch) } }
            }
        }
    }
}

fun PortalViewModel.deleteTeachingMaterial(materialId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val removed = repository.deleteTeachingMaterial(user, materialId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            teachingMaterials = repository.teachingMaterials.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = "Removed material: ${removed.title}"
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.deleteTeachingMaterial(removed.id)
            val auditBranch = removed.branch?.id ?: user.primaryBranch.id
            if (res.isFailure) {
                if (repository.teachingMaterials.none { it.id == removed.id }) {
                    repository.teachingMaterials.add(0, removed)
                }
                _uiState.update {
                    it.copy(
                        teachingMaterials = repository.teachingMaterials.toList(),
                        bannerMessage = "Cloud delete failed (Material): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
            } else {
                latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, auditBranch) } }
            }
        }
    }
}

fun PortalViewModel.addBranchEvent(
    title: String,
    description: String,
    eventType: BranchEventType,
    branch: Branch?,
    startDateWita: String,
    endDateWita: String,
    classesSuspended: Boolean,
    audience: BranchEventAudience
) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val created = repository.addBranchEvent(
        actor = user,
        title = title,
        description = description,
        eventType = eventType,
        branch = branch,
        startDateWita = startDateWita,
        endDateWita = endDateWita,
        classesSuspended = classesSuspended,
        audience = audience
    ) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            branchEvents = repository.branchEvents.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = "Posted event: ${created.title}"
        )
    }
    persistOfflineCache()
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.pushBranchEvent(created)
            val auditBranch = created.branch?.id ?: user.primaryBranch.id
            if (res.isFailure) {
                repository.branchEvents.removeAll { it.id == created.id }
                _uiState.update {
                    it.copy(
                        branchEvents = repository.branchEvents.toList(),
                        bannerMessage = "Cloud save failed (Event): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                persistOfflineCache()
            } else {
                latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, auditBranch) } }
            }
        }
    }
}

fun PortalViewModel.deleteBranchEvent(eventId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val removed = repository.deleteBranchEvent(user, eventId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            branchEvents = repository.branchEvents.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = "Removed event: ${removed.title}"
        )
    }
    persistOfflineCache()
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.deleteBranchEvent(removed.id)
            val auditBranch = removed.branch?.id ?: user.primaryBranch.id
            if (res.isFailure) {
                if (repository.branchEvents.none { it.id == removed.id }) {
                    repository.branchEvents.add(0, removed)
                }
                _uiState.update {
                    it.copy(
                        branchEvents = repository.branchEvents.toList(),
                        bannerMessage = "Cloud delete failed (Event): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                persistOfflineCache()
            } else {
                latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, auditBranch) } }
            }
        }
    }
}

fun PortalViewModel.setSubstituteInstructor(classId: String, substituteUid: String?, substituteName: String?) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val previous = repository.timetableEntries.firstOrNull { it.id == classId } ?: return
    val updated = repository.setSubstituteInstructor(classId, substituteUid, substituteName, user) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            timetable = repository.timetableEntries.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (updated.hasSubstitute) {
                "Assigned substitute ${updated.substituteInstructorName} for ${updated.className}"
            } else {
                "Cleared substitute for ${updated.className} (restored ${updated.instructorName})"
            }
        )
    }
    persistOfflineCache()
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.updateTimetableSubstitute(
                classId = updated.id,
                substituteUid = updated.substituteInstructorUid,
                substituteName = updated.substituteInstructorName
            )
            if (res.isFailure) {
                val idx = repository.timetableEntries.indexOfFirst { it.id == classId }
                if (idx >= 0) repository.timetableEntries[idx] = previous
                _uiState.update {
                    it.copy(
                        timetable = repository.timetableEntries.toList(),
                        bannerMessage = "Cloud update failed (Substitute): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                persistOfflineCache()
            } else {
                latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, updated.branch.id) } }
            }
        }
    }
}

fun PortalViewModel.submitApprovalRequest(
    type: ApprovalRequestType,
    branch: Branch,
    targetEntityId: String?,
    targetLabel: String,
    studentUid: String?,
    amountIdr: Long?,
    reason: String
) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val created = repository.submitApprovalRequest(
        actor = user,
        type = type,
        branch = branch,
        targetEntityId = targetEntityId,
        targetLabel = targetLabel,
        studentUid = studentUid,
        amountIdr = amountIdr,
        reason = reason
    )
    if (created == null) {
        _uiState.update {
            it.copy(bannerMessage = "Could not submit ${type.label}. Check permissions, target, amount, and reason (min 3 chars).")
        }
        return
    }
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            approvalRequests = repository.approvalRequests.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (created.status == ApprovalRequestStatus.LOGGED) {
                "${type.label} logged for ${branch.displayName} (leadership notified)."
            } else {
                "${type.label} submitted for Maker-Checker review!"
            }
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.createApprovalRequest(created)
            if (res.isFailure) {
                repository.rollbackCreatedApprovalRequest(created.id, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        approvalRequests = repository.approvalRequests.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not save ${type.label} to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                return@launch
            }
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, created.branch.id) } ?: Result.success(Unit)
            if (auditRes.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "${type.label} saved, but audit log failed to sync.")
                }
            }
        }
    }
}

fun PortalViewModel.reviewApprovalRequest(
    requestId: String,
    approve: Boolean,
    decisionNote: String
) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val previous = repository.approvalRequests.firstOrNull { it.id == requestId } ?: return
    val updated = repository.reviewApprovalRequest(user, requestId, approve, decisionNote)
    if (updated == null) {
        _uiState.update {
            it.copy(
                bannerMessage = if (!approve && decisionNote.trim().length < 2) {
                    "Please enter a short rejection reason (at least 2 characters)."
                } else {
                    "You are not allowed to review this request (check Checker role, branch, and No Self-Approval)."
                }
            )
        }
        return
    }
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            approvalRequests = repository.approvalRequests.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (approve) {
                "Approved: ${updated.type.label} (${updated.targetLabel})"
            } else {
                "Rejected: ${updated.type.label} (${updated.targetLabel})"
            }
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.reviewApprovalRequest(
                requestId = updated.id,
                approve = approve,
                checkerName = user.displayName,
                decisionNote = updated.decisionNote
            )
            if (res.isFailure) {
                repository.rollbackUpdatedApprovalRequest(previous, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        approvalRequests = repository.approvalRequests.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not save review to Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                return@launch
            }
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.branch.id) } ?: Result.success(Unit)
            if (auditRes.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Decision saved, but audit log failed to sync.")
                }
            }
        }
    }
}

fun PortalViewModel.withdrawApprovalRequest(requestId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val previous = repository.approvalRequests.firstOrNull { it.id == requestId } ?: return
    val updated = repository.withdrawApprovalRequest(user, requestId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            approvalRequests = repository.approvalRequests.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = "Withdrew ${updated.type.label} (${updated.targetLabel})."
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.withdrawApprovalRequest(updated.id)
            if (res.isFailure) {
                repository.rollbackUpdatedApprovalRequest(previous, latestAudit?.id)
                _uiState.update {
                    it.copy(
                        approvalRequests = repository.approvalRequests.toList(),
                        auditLogs = repository.auditLogs.toList(),
                        bannerMessage = "Could not withdraw request in Firebase — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}"
                    )
                }
                return@launch
            }
            val auditRes = latestAudit?.let { firebaseSync.syncAuditLog(it, updated.branch.id) } ?: Result.success(Unit)
            if (auditRes.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Request withdrawn, but audit log failed to sync.")
                }
            }
        }
    }
}
