package com.myliberty.portal.ui

import androidx.lifecycle.viewModelScope
import com.myliberty.portal.model.AcademicLevel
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
            bannerMessage = "Posted ${created.taskType.label.lowercase()}: ${created.title}"
        )
    }
    persistOfflineCache()
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.pushStaffTask(created)
            val auditBranch = created.branch?.id ?: user.primaryBranch.id
            latestAudit?.let { firebaseSync.syncAuditLog(it, auditBranch) }
            if (res.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Cloud save failed (Task): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                }
            }
        }
    }
}

fun PortalViewModel.toggleStaffTaskComplete(taskId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val updated = repository.toggleStaffTaskComplete(user, taskId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffTasks = repository.staffTasks.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (updated.completed) "Completed: ${updated.title}" else "Reopened: ${updated.title}"
        )
    }
    persistOfflineCache()
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.updateStaffTaskCompletion(updated)
            val auditBranch = updated.branch?.id ?: user.primaryBranch.id
            latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, auditBranch) } }
            if (res.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Cloud update failed (Task): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                }
            }
        }
    }
}

fun PortalViewModel.toggleStaffTaskPin(taskId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val updated = repository.toggleStaffTaskPin(user, taskId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffTasks = repository.staffTasks.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (updated.isPinned) "Pinned to Corkboard: ${updated.title}" else "Unpinned: ${updated.title}"
        )
    }
    persistOfflineCache()
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.updateStaffTaskPin(updated)
            val auditBranch = updated.branch?.id ?: user.primaryBranch.id
            latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, auditBranch) } }
            if (res.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Cloud pin failed: ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                }
            }
        }
    }
}

fun PortalViewModel.deleteStaffTask(taskId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val removed = repository.deleteStaffTask(user, taskId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffTasks = repository.staffTasks.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = "Removed ${removed.taskType.label.lowercase()}: ${removed.title}"
        )
    }
    persistOfflineCache()
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.deleteStaffTask(removed.id)
            val auditBranch = removed.branch?.id ?: user.primaryBranch.id
            latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, auditBranch) } }
            if (res.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Cloud delete failed (Task): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                }
            }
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
            bannerMessage = "Submitted ${leaveType.label} request (${created.dateRangeLabel})"
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.pushStaffLeaveRequest(created)
            latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, created.branch.id) } }
            if (res.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Cloud save failed (Leave): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                }
            }
        }
    }
}

fun PortalViewModel.reviewStaffLeaveRequest(requestId: String, approve: Boolean, reviewNote: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val updated = repository.reviewStaffLeaveRequest(user, requestId, approve, reviewNote) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffLeaveRequests = repository.staffLeaveRequests.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = if (approve) "Approved leave for ${updated.staffName}" else "Rejected leave for ${updated.staffName}"
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.reviewStaffLeaveRequest(updated)
            latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, updated.branch.id) } }
            if (res.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Cloud review failed (Leave): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                }
            }
        }
    }
}

fun PortalViewModel.cancelStaffLeaveRequest(requestId: String) {
    val state = _uiState.value
    val user = state.currentUser ?: return
    val removed = repository.cancelStaffLeaveRequest(user, requestId) ?: return
    val latestAudit = repository.auditLogs.firstOrNull()
    _uiState.update {
        it.copy(
            staffLeaveRequests = repository.staffLeaveRequests.toList(),
            auditLogs = repository.auditLogs.toList(),
            bannerMessage = "Cancelled leave request (${removed.dateRangeLabel})"
        )
    }
    if (state.isLiveFirebaseSession) {
        viewModelScope.launch {
            val res = firebaseSync.deleteStaffLeaveRequest(removed.id)
            latestAudit?.let { runCatching { firebaseSync.syncAuditLog(it, removed.branch.id) } }
            if (res.isFailure) {
                _uiState.update {
                    it.copy(bannerMessage = "Cloud cancel failed (Leave): ${res.exceptionOrNull()?.localizedMessage ?: "rejected"}")
                }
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
