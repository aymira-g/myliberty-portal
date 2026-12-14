package com.myliberty.portal.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myliberty.portal.export.ClassScheduleAnalyzer
import com.myliberty.portal.export.StudentTuitionHealth
import com.myliberty.portal.export.TuitionReceiptFormatter
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.ClassBatchStatus
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyHeroBanner
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar
import com.myliberty.portal.ui.theme.StatusError
import com.myliberty.portal.ui.theme.StatusErrorContainer
import com.myliberty.portal.ui.theme.StatusSuccess
import com.myliberty.portal.ui.theme.StatusSuccessContainer
import com.myliberty.portal.ui.theme.StatusWarning
import com.myliberty.portal.ui.theme.StatusWarningContainer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClassManagementScreen(
    state: PortalUiState,
    onClose: () -> Unit,
    onCreateBatch: (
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
    ) -> Unit,
    onUpdateBatch: (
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
    ) -> Unit,
    onDeleteBatch: (entryId: String) -> Unit,
    onEnrollStudent: (classId: String, studentUid: String) -> Unit,
    onRemoveStudent: (classId: String, studentUid: String) -> Unit,
    onTransferStudent: (fromClassId: String, toClassId: String, studentUid: String) -> Unit,
    onSetSubstitute: (classId: String, substituteUid: String?, substituteName: String?) -> Unit = { _, _, _ -> }
) {
    val user = state.currentUser ?: return
    val canEdit = user.canManageClasses
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingBatch by remember { mutableStateOf<TimetableEntry?>(null) }
    var deletingBatch by remember { mutableStateOf<TimetableEntry?>(null) }
    var removingStudentTarget by remember { mutableStateOf<Pair<TimetableEntry, PortalUser>?>(null) }
    var enrollingBatch by remember { mutableStateOf<TimetableEntry?>(null) }
    var substituteBatch by remember { mutableStateOf<TimetableEntry?>(null) }
    var transferTarget by remember { mutableStateOf<Pair<TimetableEntry, PortalUser>?>(null) }

    val branchFilterOptions = remember(user.uid, user.canViewAllBranches, user.hasProvinceWideAcademicScope, user.allBranches) {
        when {
            user.canViewAllBranches || user.hasProvinceWideAcademicScope -> listOf<Branch?>(null) + Branch.entries
            user.allBranches.size > 1 -> listOf<Branch?>(null) + user.allBranches
            else -> emptyList()
        }
    }
    var selectedBranchFilter by remember(user.uid) { mutableStateOf<Branch?>(null) }

    val scopedBatches = remember(state.timetable, user, selectedBranchFilter) {
        val base = if (user.canViewAllBranches || user.hasProvinceWideAcademicScope) {
            state.timetable
        } else {
            state.timetable.filter { it.branch in user.allBranches }
        }
        if (selectedBranchFilter == null) base else base.filter { it.branch == selectedBranchFilter }
    }

    val kpis = remember(scopedBatches, state.demoUsers) {
        ClassScheduleAnalyzer.computeKpis(scopedBatches, state.demoUsers)
    }
    val conflicts = remember(scopedBatches, state.demoUsers) {
        ClassScheduleAnalyzer.findScheduleConflicts(scopedBatches, state.demoUsers)
    }

    val dayOrder = remember { mapOf("Mon" to 1, "Tue" to 2, "Wed" to 3, "Thu" to 4, "Fri" to 5, "Sat" to 6, "Sun" to 7) }
    val filteredBatches = remember(scopedBatches, state.demoUsers, selectedTab, searchQuery) {
        val q = searchQuery.trim().lowercase()
        scopedBatches
            .filter { b ->
                val matchesTab = if (selectedTab == 0) b.status.isActiveBatch else !b.status.isActiveBatch
                val liveInstructor = b.resolvedInstructorName(state.demoUsers)
                val liveSub = b.resolvedSubstituteName(state.demoUsers)
                val matchesQuery = q.isEmpty() ||
                    b.className.lowercase().contains(q) ||
                    b.room.lowercase().contains(q) ||
                    liveInstructor.lowercase().contains(q) ||
                    (liveSub?.lowercase()?.contains(q) == true) ||
                    b.division.displayName.lowercase().contains(q) ||
                    b.branch.displayName.lowercase().contains(q)
                matchesTab && matchesQuery
            }
            .sortedWith(compareBy<TimetableEntry> { dayOrder[it.dayOfWeek] ?: 9 }.thenBy { it.startTime })
    }

    val allowedBranches = remember(user) {
        if (user.isOwner) Branch.entries else user.allBranches
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LibertySubScreenTopBar(
                onBack = onClose,
                trailingContent = if (canEdit) {
                    {
                        Button(
                            onClick = { showCreateDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Batch", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else null
            )
        }

        item {
            LibertyHeroBanner(
                badgeText = if (user.canViewAllBranches) "ALL 6 GORONTALO BRANCHES" else user.primaryBranch.displayName.uppercase(),
                title = "Class Batch Management",
                subtitle = if (canEdit) {
                    "Manage class rosters, seat capacity, transfers, and live room/instructor conflict checks."
                } else {
                    "View live class batches, seat occupancy, and schedule status across your branch."
                }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LibertyMetricCard(
                    label = "Active Batches",
                    value = kpis.activeBatches.toString(),
                    caption = "${kpis.openSeats} open seats",
                    icon = Icons.Rounded.Class,
                    modifier = Modifier.weight(1f)
                )
                LibertyMetricCard(
                    label = "Enrolled",
                    value = "${kpis.totalEnrolled}/${kpis.totalCapacity}",
                    caption = if (kpis.underQuorumCount > 0) "${kpis.underQuorumCount} under quorum" else "All on quorum",
                    isAlert = kpis.underQuorumCount > 0,
                    icon = Icons.Rounded.Groups,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (conflicts.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = StatusErrorContainer),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${conflicts.size} Schedule Conflict(s) Detected",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = StatusError
                            )
                        }
                        conflicts.take(4).forEach { c ->
                            Text(
                                text = "• ${c.type} \"${c.resourceName}\": ${c.firstClassName} overlaps ${c.secondClassName} (${c.timeSummary})",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError
                            )
                        }
                    }
                }
            }
        }

        item {
            val activeCount = scopedBatches.count { it.status.isActiveBatch }
            val archivedCount = scopedBatches.size - activeCount
            val tabs = listOf("Active ($activeCount)", "Closed ($archivedCount)")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        if (branchFilterOptions.size > 1) {
            item {
                LibertyDropdown(
                    label = "Branch Scope",
                    selectedText = selectedBranchFilter?.displayName ?: "All 6 Gorontalo Branches",
                    options = branchFilterOptions,
                    optionLabel = { it?.displayName ?: "All 6 Gorontalo Branches" },
                    onSelect = { selectedBranchFilter = it }
                )
            }
        }

        item {
            LibertySearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Search class, room, instructor, or division..."
            )
        }

        if (filteredBatches.isEmpty()) {
            item {
                LibertyEmptyStateCard(
                    icon = Icons.Rounded.Class,
                    title = if (selectedTab == 0) "No Active Class Batches" else "No Closed Batches",
                    subtitle = if (canEdit) {
                        "Tap '+ New Batch' above to schedule a class and enroll students."
                    } else {
                        "Scheduled class batches will appear here automatically."
                    }
                )
            }
        } else {
            items(filteredBatches, key = { it.id }) { batch ->
                val enrolledStudents = remember(batch.enrolledStudentIds, state.demoUsers) {
                    state.demoUsers.filter { u ->
                        UserRole.STUDENT in u.allRoles && batch.enrolledStudentIds.any { u.matchesUid(it) }
                    }
                }
                ClassBatchCard(
                    batch = batch,
                    users = state.demoUsers,
                    enrolledStudents = enrolledStudents,
                    tuitionPayments = state.tuitionPayments,
                    showTuitionHealth = user.canViewAllBranches || user.canManageTuition,
                    canEdit = canEdit && (user.isOwner || batch.branch in user.allBranches),
                    canAssignSubstitute = user.canAssignSubstituteInstructor &&
                        (user.isOwner || UserRole.INSTRUCTOR_LEADER in user.allRoles || batch.branch in user.allBranches),
                    onEnrollClick = { enrollingBatch = batch },
                    onEditClick = { editingBatch = batch },
                    onDeleteClick = { deletingBatch = batch },
                    onAssignSubstituteClick = { substituteBatch = batch },
                    onTransferStudent = { stu -> transferTarget = batch to stu },
                    onRemoveStudent = { stu -> removingStudentTarget = batch to stu }
                )
            }
        }
    }

    if (showCreateDialog) {
        ClassBatchFormDialog(
            title = "Create Class Batch",
            existing = null,
            allowedBranches = allowedBranches,
            allUsers = state.demoUsers,
            onDismiss = { showCreateDialog = false },
            onSave = { br, div, name, room, instr, day, start, end, age, lvl, cap, quorum, status ->
                onCreateBatch(br, div, name, room, instr, day, start, end, age, lvl, cap, quorum, status)
                showCreateDialog = false
            }
        )
    }

    editingBatch?.let { target ->
        ClassBatchFormDialog(
            title = "Edit Class Batch",
            existing = target,
            allowedBranches = allowedBranches,
            allUsers = state.demoUsers,
            onDismiss = { editingBatch = null },
            onSave = { br, div, name, room, instr, day, start, end, age, lvl, cap, quorum, status ->
                onUpdateBatch(target.id, br, div, name, room, instr, day, start, end, age, lvl, cap, quorum, status)
                editingBatch = null
            }
        )
    }

    deletingBatch?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingBatch = null },
            title = { Text("Delete Empty Batch?") },
            text = { Text("Remove \"${target.className}\" (${target.branch.displayName}) from the timetable? This will be recorded in the Audit Log.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBatch(target.id)
                        deletingBatch = null
                    }
                ) { Text("Delete Batch") }
            },
            dismissButton = {
                TextButton(onClick = { deletingBatch = null }) { Text("Cancel") }
            }
        )
    }

    removingStudentTarget?.let { (batch, stu) ->
        AlertDialog(
            onDismissRequest = { removingStudentTarget = null },
            title = { Text("Remove Student from Batch?") },
            text = { Text("Remove ${stu.displayName} from ${batch.className}? You can re-enroll them anytime.") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveStudent(batch.id, stu.uid)
                        removingStudentTarget = null
                    }
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { removingStudentTarget = null }) { Text("Cancel") }
            }
        )
    }

    substituteBatch?.let { batch ->
        val eligibleSubs = remember(state.demoUsers, batch) {
            state.demoUsers.filter { u ->
                val isPermanent = (batch.instructorUid != null && u.matchesUid(batch.instructorUid)) ||
                    u.displayName.equals(batch.instructorName, ignoreCase = true)
                u.badgeActive &&
                    !isPermanent &&
                    (UserRole.INSTRUCTOR in u.allRoles || UserRole.INSTRUCTOR_LEADER in u.allRoles) &&
                    (batch.branch in u.allBranches || UserRole.INSTRUCTOR_LEADER in u.allRoles)
            }.sortedBy { it.displayName }
        }
        var chosenSub by remember(eligibleSubs, batch) {
            mutableStateOf(eligibleSubs.firstOrNull { it.uid == batch.substituteInstructorUid } ?: eligibleSubs.firstOrNull())
        }
        AlertDialog(
            onDismissRequest = { substituteBatch = null },
            title = { Text("Substitute Instructor") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${batch.className} (${batch.branch.displayName})\nPermanent instructor: ${batch.resolvedInstructorName(state.demoUsers)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (eligibleSubs.isEmpty()) {
                        Text(
                            text = "No active instructors found for ${batch.branch.displayName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError
                        )
                    } else {
                        LibertyDropdown(
                            label = "Temporary Substitute Instructor",
                            selectedText = chosenSub?.displayName ?: "Choose instructor",
                            options = eligibleSubs,
                            optionLabel = { "${it.displayName} (${it.rolesSummary})" },
                            onSelect = { chosenSub = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = chosenSub != null,
                    onClick = {
                        chosenSub?.let { onSetSubstitute(batch.id, it.uid, it.displayName) }
                        substituteBatch = null
                    }
                ) { Text("Assign Sub") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (batch.hasSubstitute) {
                        TextButton(onClick = {
                            onSetSubstitute(batch.id, null, null)
                            substituteBatch = null
                        }) { Text("Clear Sub", color = StatusError) }
                    }
                    TextButton(onClick = { substituteBatch = null }) { Text("Cancel") }
                }
            }
        )
    }

    enrollingBatch?.let { batch ->
        val eligibleStudents = remember(state.demoUsers, batch) {
            state.demoUsers
                .filter { u ->
                    u.badgeActive &&
                        UserRole.STUDENT in u.allRoles &&
                        batch.branch in u.allBranches &&
                        (u.studentDivision == null || u.studentDivision == batch.division) &&
                        batch.enrolledStudentIds.none { u.matchesUid(it) }
                }
                .sortedWith(
                    compareByDescending<PortalUser> {
                        (batch.academicLevel == null || it.academicLevel == batch.academicLevel) &&
                            (batch.ageGroup == null || it.ageGroup == batch.ageGroup)
                    }.thenBy { it.displayName }
                )
        }
        var selectedStudent by remember(eligibleStudents) { mutableStateOf(eligibleStudents.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { enrollingBatch = null },
            title = { Text("Enroll Student in ${batch.className}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val activeEnrolled = batch.activeEnrolledCount(state.demoUsers)
                    val activeOpen = batch.activeOpenSeats(state.demoUsers)
                    Text(
                        text = "$activeEnrolled/${batch.maxCapacity} seats filled ($activeOpen open). Enrolling never overwrites a student's Warrior–Epic level.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (eligibleStudents.isEmpty()) {
                        Text(
                            text = "All active students in ${batch.branch.displayName} are already enrolled in this batch (or add students in Manage → People).",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError
                        )
                    } else {
                        LibertyDropdown(
                            label = "Select Active Student",
                            selectedText = selectedStudent?.let { "${it.displayName} (${it.academicLevel?.displayName ?: it.studentDivision?.displayName ?: "Student"})" } ?: "Choose student",
                            options = eligibleStudents,
                            optionLabel = { "${it.displayName} (${it.academicLevel?.displayName ?: it.studentDivision?.displayName ?: "Student"})" },
                            onSelect = { selectedStudent = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedStudent != null && batch.canEnrollMoreActive(state.demoUsers),
                    onClick = {
                        selectedStudent?.let { onEnrollStudent(batch.id, it.uid) }
                        enrollingBatch = null
                    }
                ) {
                    Text("Enroll")
                }
            },
            dismissButton = {
                TextButton(onClick = { enrollingBatch = null }) { Text("Cancel") }
            }
        )
    }

    transferTarget?.let { (fromBatch, student) ->
        val targetBatches = remember(scopedBatches, state.demoUsers, fromBatch, student) {
            scopedBatches.filter {
                it.id != fromBatch.id &&
                    it.branch == fromBatch.branch &&
                    it.canEnrollMoreActive(state.demoUsers) &&
                    (student.studentDivision == null || it.division == student.studentDivision) &&
                    it.enrolledStudentIds.none { id -> student.matchesUid(id) }
            }
        }
        var chosenTarget by remember(targetBatches) { mutableStateOf(targetBatches.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { transferTarget = null },
            title = { Text("Transfer ${student.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Move from ${fromBatch.className} to another open batch in ${fromBatch.branch.displayName}:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (targetBatches.isEmpty()) {
                        Text(
                            text = "No other open batches with available seats in ${fromBatch.branch.displayName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError
                        )
                    } else {
                        LibertyDropdown(
                            label = "Destination Batch",
                            selectedText = chosenTarget?.let { "${it.className} (${it.activeEnrolledCount(state.demoUsers)}/${it.maxCapacity})" } ?: "Select batch",
                            options = targetBatches,
                            optionLabel = { "${it.className} (${it.dayOfWeek} ${it.startTime} · ${it.activeEnrolledCount(state.demoUsers)}/${it.maxCapacity})" },
                            onSelect = { chosenTarget = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = chosenTarget != null,
                    onClick = {
                        chosenTarget?.let { dest -> onTransferStudent(fromBatch.id, dest.id, student.uid) }
                        transferTarget = null
                    }
                ) {
                    Text("Transfer")
                }
            },
            dismissButton = {
                TextButton(onClick = { transferTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassBatchCard(
    batch: TimetableEntry,
    users: List<PortalUser>,
    enrolledStudents: List<PortalUser>,
    tuitionPayments: List<com.myliberty.portal.model.TuitionPayment>,
    showTuitionHealth: Boolean,
    canEdit: Boolean,
    canAssignSubstitute: Boolean,
    onEnrollClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onAssignSubstituteClick: () -> Unit,
    onTransferStudent: (PortalUser) -> Unit,
    onRemoveStudent: (PortalUser) -> Unit
) {
    val activeEnrolled = batch.activeEnrolledCount(users)
    val activeOpen = batch.activeOpenSeats(users)
    val inactiveOnRoster = (batch.enrolledCount - activeEnrolled).coerceAtLeast(0)
    val isBatchFull = batch.isActiveFull(users)
    val isBatchUnderQuorum = batch.isActiveUnderQuorum(users)
    val liveInstructor = batch.resolvedInstructorName(users)
    val liveSubstitute = batch.resolvedSubstituteName(users)
    val occupancyFraction = (activeEnrolled.toFloat() / batch.maxCapacity.coerceAtLeast(1)).coerceIn(0f, 1f)
    val (pillText, pillBg, pillFg) = when {
        batch.status == ClassBatchStatus.CANCELLED -> Triple("Cancelled", StatusErrorContainer, StatusError)
        batch.status == ClassBatchStatus.COMPLETED -> Triple("Completed", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        isBatchFull -> Triple("Full", StatusErrorContainer, StatusError)
        isBatchUnderQuorum -> Triple("Under Quorum", StatusWarningContainer, StatusWarning)
        else -> Triple(batch.status.label, StatusSuccessContainer, StatusSuccess)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = batch.className,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${batch.division.displayName} · ${batch.branch.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${batch.dayOfWeek} ${batch.startTime}–${batch.endTime} · ${batch.room} · $liveInstructor",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LibertyStatusBadge(text = pillText, containerColor = pillBg, contentColor = pillFg)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = buildString {
                            append("Seats: $activeEnrolled / ${batch.maxCapacity} (min quorum ${batch.minQuorum})")
                            if (inactiveOnRoster > 0) append(" · $inactiveOnRoster inactive")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$activeOpen open",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isBatchFull) StatusError else StatusSuccess
                    )
                }
                LinearProgressIndicator(
                    progress = { occupancyFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = when {
                        isBatchFull -> StatusError
                        isBatchUnderQuorum -> StatusWarning
                        else -> MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            }

            if (enrolledStudents.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    enrolledStudents.forEach { stu ->
                        val tuitionTag = if (showTuitionHealth && stu.badgeActive) {
                            when (TuitionReceiptFormatter.evaluateStudentTuitionHealth(stu, tuitionPayments)) {
                                StudentTuitionHealth.PAID -> " · Paid"
                                StudentTuitionHealth.PARTIAL -> " · Partial"
                                StudentTuitionHealth.DUE -> " · Due"
                                StudentTuitionHealth.NO_RECORD -> ""
                            }
                        } else ""
                        val chipLabel = if (stu.badgeActive) "${stu.displayName}$tuitionTag" else "${stu.displayName} (Inactive)"
                        InputChip(
                            selected = false,
                            onClick = { if (canEdit && stu.badgeActive) onTransferStudent(stu) },
                            label = { Text(chipLabel, style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = if (canEdit && stu.badgeActive) {
                                {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(
                                            Icons.Rounded.SwapHoriz,
                                            contentDescription = "Transfer",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            } else null
                        )
                    }
                }
                if (canEdit) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Tap an active student chip to transfer batches, or remove below:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        enrolledStudents.forEach { stu ->
                            TextButton(
                                onClick = { onRemoveStudent(stu) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Remove ${stu.displayName.substringBefore(" ")}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onEnrollClick,
                        enabled = batch.canEnrollMoreActive(users),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Enroll", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onEditClick,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onDeleteClick,
                        enabled = batch.enrolledCount == 0,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete empty batch", modifier = Modifier.size(15.dp))
                    }
                }
            }

            if (batch.hasSubstitute || canAssignSubstitute) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (batch.hasSubstitute) {
                        LibertyStatusBadge(
                            text = "Sub: ${liveSubstitute ?: batch.substituteInstructorName}",
                            containerColor = StatusWarningContainer,
                            contentColor = StatusWarning
                        )
                    } else {
                        Text(
                            text = "Permanent: $liveInstructor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canAssignSubstitute) {
                        TextButton(
                            onClick = onAssignSubstituteClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (batch.hasSubstitute) "Change / Clear Sub" else "Assign Sub",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassBatchFormDialog(
    title: String,
    existing: TimetableEntry?,
    allowedBranches: List<Branch>,
    allUsers: List<PortalUser>,
    onDismiss: () -> Unit,
    onSave: (
        Branch, Division, String, String, String, String, String, String,
        AgeGroup?, AcademicLevel?, Int, Int, ClassBatchStatus
    ) -> Unit
) {
    var branch by remember { mutableStateOf(existing?.branch ?: allowedBranches.firstOrNull() ?: Branch.KOTA_GORONTALO) }
    var division by remember { mutableStateOf(existing?.division ?: Division.ENGLISH_COURSE) }
    var className by remember { mutableStateOf(existing?.className ?: "") }
    var room by remember { mutableStateOf(existing?.room ?: "") }
    var instructorName by remember { mutableStateOf(existing?.instructorName ?: "") }
    var dayOfWeek by remember { mutableStateOf(existing?.dayOfWeek ?: "Mon") }
    var startTime by remember { mutableStateOf(existing?.startTime ?: "14:00") }
    var endTime by remember { mutableStateOf(existing?.endTime ?: "15:30") }
    var ageGroup by remember { mutableStateOf(existing?.ageGroup) }
    var academicLevel by remember { mutableStateOf(existing?.academicLevel) }
    var maxCapacityText by remember { mutableStateOf((existing?.maxCapacity ?: 15).toString()) }
    var minQuorumText by remember { mutableStateOf((existing?.minQuorum ?: 4).toString()) }
    var status by remember { mutableStateOf(existing?.status ?: ClassBatchStatus.OPEN) }

    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val branchInstructors = remember(allUsers, branch) {
        allUsers.filter { u ->
            u.badgeActive &&
                (UserRole.INSTRUCTOR in u.allRoles || UserRole.INSTRUCTOR_LEADER in u.allRoles) &&
                (branch in u.allBranches || UserRole.INSTRUCTOR_LEADER in u.allRoles)
        }.sortedBy { it.displayName }
    }
    val ageGroupsForDivision = remember(division) {
        when (division) {
            Division.ENGLISH_COURSE -> AgeGroup.entries.filter { !it.isKidsDivision }
            Division.KIDS_DIVISION -> AgeGroup.entries.filter { it.isKidsDivision }
            else -> emptyList()
        }
    }
    val timeRegex = remember { Regex("^([01]\\d|2[0-3]):[0-5]\\d$") }
    val cleanStart = startTime.trim()
    val cleanEnd = endTime.trim()
    val parsedCap = maxCapacityText.toIntOrNull()
    val parsedQuorum = minQuorumText.toIntOrNull()
    val minAllowedCap = (existing?.enrolledCount ?: 0).coerceAtLeast(1)
    val validationError = when {
        !timeRegex.matches(cleanStart) || !timeRegex.matches(cleanEnd) ->
            "Use 24-hour HH:mm format for Start and End times (e.g., 14:00)."
        cleanEnd <= cleanStart ->
            "End time must be after Start time."
        parsedCap == null || parsedCap !in minAllowedCap..50 ->
            "Max Seats must be between $minAllowedCap and 50."
        parsedQuorum == null || parsedQuorum !in 1..parsedCap ->
            "Min Quorum must be between 1 and Max Seats ($parsedCap)."
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (allowedBranches.size > 1) {
                    LibertyDropdown(
                        label = "Branch",
                        selectedText = branch.displayName,
                        options = allowedBranches,
                        optionLabel = { it.displayName },
                        onSelect = { branch = it }
                    )
                }
                LibertyDropdown(
                    label = "Division",
                    selectedText = division.displayName,
                    options = Division.entries,
                    optionLabel = { it.displayName },
                    onSelect = { nextDiv ->
                        division = nextDiv
                        if (!nextDiv.hasAcademicLevels) academicLevel = null
                        val allowedForNext = when (nextDiv) {
                            Division.ENGLISH_COURSE -> AgeGroup.entries.filter { !it.isKidsDivision }
                            Division.KIDS_DIVISION -> AgeGroup.entries.filter { it.isKidsDivision }
                            else -> emptyList()
                        }
                        if (ageGroup != null && ageGroup !in allowedForNext) ageGroup = null
                    }
                )
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it },
                    label = { Text("Class / Batch Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("Room") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    LibertyDropdown(
                        label = "Day",
                        selectedText = dayOfWeek,
                        options = days,
                        optionLabel = { it },
                        onSelect = { dayOfWeek = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Start (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("End (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (branchInstructors.isNotEmpty()) {
                    val instructorOptions: List<PortalUser?> = branchInstructors + null
                    LibertyDropdown(
                        label = "Select Branch Instructor",
                        selectedText = branchInstructors.firstOrNull { it.displayName.equals(instructorName, ignoreCase = true) }?.displayName
                            ?: if (instructorName.isBlank()) "Choose instructor" else "Custom: $instructorName",
                        options = instructorOptions,
                        optionLabel = { it?.let { u -> "${u.displayName} (${u.rolesSummary})" } ?: "Other / Custom Name" },
                        onSelect = { picked ->
                            if (picked != null) instructorName = picked.displayName
                        }
                    )
                }
                OutlinedTextField(
                    value = instructorName,
                    onValueChange = { instructorName = it },
                    label = { Text("Instructor Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxCapacityText,
                        onValueChange = { maxCapacityText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Max Seats (1-50)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minQuorumText,
                        onValueChange = { minQuorumText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Min Quorum") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                LibertyDropdown(
                    label = "Batch Status",
                    selectedText = status.label,
                    options = ClassBatchStatus.entries,
                    optionLabel = { it.label },
                    onSelect = { status = it }
                )
                if (ageGroupsForDivision.isNotEmpty()) {
                    val ageOptions: List<AgeGroup?> = listOf(null) + ageGroupsForDivision
                    LibertyDropdown(
                        label = "Age Group",
                        selectedText = ageGroup?.displayName ?: "Any Age Group",
                        options = ageOptions,
                        optionLabel = { it?.let { ag -> "${ag.displayName} (${ag.ageOrGradeHint})" } ?: "Any Age Group" },
                        onSelect = { ageGroup = it }
                    )
                }
                if (division.hasAcademicLevels) {
                    val levelOptions: List<AcademicLevel?> = listOf(null) + AcademicLevel.entries
                    LibertyDropdown(
                        label = "Academic Level (Course)",
                        selectedText = academicLevel?.displayName ?: "Any Level",
                        options = levelOptions,
                        optionLabel = { it?.displayName ?: "Any Level" },
                        onSelect = { academicLevel = it }
                    )
                }
                validationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = className.isNotBlank() && room.isNotBlank() && instructorName.isNotBlank() && validationError == null,
                onClick = {
                    val cap = (parsedCap ?: 15).coerceIn(minAllowedCap, 50)
                    val quorum = (parsedQuorum ?: 4).coerceIn(1, cap)
                    onSave(branch, division, className.trim(), room.trim(), instructorName.trim(), dayOfWeek, cleanStart, cleanEnd, ageGroup, academicLevel, cap, quorum, status)
                }
            ) {
                Text("Save Batch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
