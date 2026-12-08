package com.myliberty.portal.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.StaffTask
import com.myliberty.portal.model.StaffTaskAssigneeType
import com.myliberty.portal.model.StaffTaskPriority
import com.myliberty.portal.model.StaffTaskType
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar

private enum class TaskListFilter(val label: String) {
    ACTIVE("Active"),
    MINE("Assigned to Me"),
    URGENT("Urgent / Due"),
    COMPLETED("Completed"),
    ALL("All")
}

private enum class ExecutiveBranchScopeOption(val label: String, val branch: Branch?, val onlyProvinceWide: Boolean) {
    ALL_SCOPES("All Scopes (6 Branches + Province-Wide)", null, false),
    PROVINCE_WIDE("All 6 Branches Directives Only", null, true),
    KOTA_GORONTALO(Branch.KOTA_GORONTALO.displayName, Branch.KOTA_GORONTALO, false),
    KAB_GORONTALO(Branch.KAB_GORONTALO.displayName, Branch.KAB_GORONTALO, false),
    KAB_BONE_BOLANGO(Branch.KAB_BONE_BOLANGO.displayName, Branch.KAB_BONE_BOLANGO, false),
    KAB_BOALEMO(Branch.KAB_BOALEMO.displayName, Branch.KAB_BOALEMO, false),
    KAB_POHUWATO(Branch.KAB_POHUWATO.displayName, Branch.KAB_POHUWATO, false),
    KAB_GORONTALO_UTARA(Branch.KAB_GORONTALO_UTARA.displayName, Branch.KAB_GORONTALO_UTARA, false)
}

@Composable
fun StaffTasksScreen(
    user: PortalUser,
    allUsers: List<PortalUser>,
    tasks: List<StaffTask>,
    onBack: () -> Unit,
    onCreateTask: (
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
    ) -> Unit,
    onToggleComplete: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteTask: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val todayYmd = remember { WitaClock.todayYmd() }
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(TaskListFilter.ACTIVE) }
    var execBranchScope by remember(user.uid) { mutableStateOf(ExecutiveBranchScopeOption.ALL_SCOPES) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDeleteTask by remember { mutableStateOf<StaffTask?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        LibertySubScreenTopBar(
            onBack = onBack,
            backLabel = "Back to Overview",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            trailingContent = {
                if (user.canCreateStaffTasks) {
                    Button(
                        onClick = { showCreateDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("New", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        )

        if (!user.isEmployee) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                LibertyEmptyStateCard(
                    icon = Icons.Rounded.Lock,
                    title = "Staff Access Only",
                    subtitle = "Tasks & Directives are visible to active MyLiberty employees only."
                )
            }
            return
        }

        val visibleTasks = remember(tasks, user, execBranchScope) {
            val base = tasks.filter { it.isVisibleTo(user) }
            if (!user.canViewAllBranches) {
                base
            } else {
                when {
                    execBranchScope.onlyProvinceWide -> base.filter { it.branch == null }
                    execBranchScope.branch != null -> base.filter { it.branch == execBranchScope.branch || it.branch == null }
                    else -> base
                }
            }
        }
        val activeMineCount = remember(visibleTasks, user) {
            visibleTasks.count { !it.completed && it.isAssignedTo(user) }
        }
        val urgentCount = remember(visibleTasks, todayYmd) {
            visibleTasks.count {
                !it.completed && (
                    it.priority == StaffTaskPriority.URGENT ||
                        (it.dueDateWita != null && it.dueDateWita <= todayYmd)
                    )
            }
        }
        val completedCount = remember(visibleTasks) {
            visibleTasks.count { it.completed }
        }
        val pinnedActiveDirectives = remember(visibleTasks) {
            visibleTasks.filter { !it.completed && it.isPinned }
        }

        val filteredTasks = remember(visibleTasks, filter, searchQuery, user, todayYmd) {
            val q = searchQuery.trim().lowercase()
            visibleTasks
                .filter { task ->
                    when (filter) {
                        TaskListFilter.ACTIVE -> !task.completed
                        TaskListFilter.MINE -> !task.completed && task.isAssignedTo(user)
                        TaskListFilter.URGENT -> !task.completed && (
                            task.priority == StaffTaskPriority.URGENT ||
                                (task.dueDateWita != null && task.dueDateWita <= todayYmd)
                            )
                        TaskListFilter.COMPLETED -> task.completed
                        TaskListFilter.ALL -> true
                    }
                }
                .filter { task ->
                    if (q.isBlank()) true
                    else task.title.lowercase().contains(q) ||
                        task.details.lowercase().contains(q) ||
                        task.assigneeName.lowercase().contains(q) ||
                        task.branchDisplayLabel.lowercase().contains(q)
                }
                .sortedWith(
                    compareBy<StaffTask> { it.completed }
                        .thenByDescending { it.isPinned }
                        .thenByDescending { it.priority.ordinal }
                        .thenByDescending { it.createdAtMillis }
                )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (user.canViewAllBranches) {
                item {
                    LibertyDropdown(
                        label = "Branch Scope",
                        selectedText = execBranchScope.label,
                        options = ExecutiveBranchScopeOption.entries,
                        optionLabel = { it.label },
                        onSelect = { execBranchScope = it }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibertyMetricCard(
                        label = "For Me",
                        value = activeMineCount.toString(),
                        caption = "Tap to filter",
                        onClick = { filter = TaskListFilter.MINE },
                        modifier = Modifier.weight(1f)
                    )
                    LibertyMetricCard(
                        label = "Urgent / Due",
                        value = urgentCount.toString(),
                        caption = if (urgentCount > 0) "Tap to filter" else "On track",
                        isAlert = urgentCount > 0,
                        onClick = { filter = TaskListFilter.URGENT },
                        modifier = Modifier.weight(1f)
                    )
                    LibertyMetricCard(
                        label = "Done",
                        value = completedCount.toString(),
                        caption = "Tap to view",
                        onClick = { filter = TaskListFilter.COMPLETED },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (pinnedActiveDirectives.isNotEmpty()) {
                item {
                    Text(
                        "Pinned Corkboard Directives",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                items(pinnedActiveDirectives, key = { "pin_${it.id}" }) { task ->
                    CorkboardDirectiveCard(
                        task = task,
                        todayYmd = todayYmd,
                        canManage = task.canBeManagedBy(user),
                        canComplete = task.canBeCompletedBy(user),
                        onToggleComplete = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleComplete(task.id)
                        },
                        onTogglePin = { onTogglePin(task.id) }
                    )
                }
            }

            item {
                LibertySearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search tasks, assignees, or branches..."
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskListFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) }
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "All clear!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (user.canCreateStaffTasks) "No tasks match this filter. Tap '+ New' above to assign a task or directive."
                                else "No tasks match this filter right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    StaffTaskCard(
                        task = task,
                        todayYmd = todayYmd,
                        canManage = task.canBeManagedBy(user),
                        canComplete = task.canBeCompletedBy(user),
                        onToggleComplete = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleComplete(task.id)
                        },
                        onTogglePin = { onTogglePin(task.id) },
                        onRequestDelete = { pendingDeleteTask = task }
                    )
                }
            }

            item {
                Text(
                    text = "Spark \$0 sync loads up to the latest 120 tasks/directives (newest first). Only assigned staff and branch/executive leaders can mark a task complete.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateStaffTaskDialog(
            user = user,
            allUsers = allUsers,
            todayYmd = todayYmd,
            onDismiss = { showCreateDialog = false },
            onSubmit = { branch, title, details, taskType, priority, isPinned, assigneeType, assigneeValue, assigneeName, dueDate ->
                onCreateTask(branch, title, details, taskType, priority, isPinned, assigneeType, assigneeValue, assigneeName, dueDate)
                showCreateDialog = false
            }
        )
    }

    pendingDeleteTask?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTask = null },
            title = { Text("Delete ${target.taskType.label}?") },
            text = { Text("Remove \"${target.title}\"? This will be recorded in the Audit Log.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTask(target.id)
                        pendingDeleteTask = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTask = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CorkboardDirectiveCard(
    task: StaffTask,
    todayYmd: String,
    canManage: Boolean,
    canComplete: Boolean,
    onToggleComplete: () -> Unit,
    onTogglePin: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    LibertyStatusBadge(
                        text = "PINNED ${task.taskType.label.uppercase()}",
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                    if (task.priority != StaffTaskPriority.NORMAL) {
                        PriorityBadge(task.priority)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canManage) {
                        IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Unpin",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (canComplete) {
                        IconButton(onClick = onToggleComplete, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = "Mark complete",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            if (task.details.isNotBlank()) {
                Text(
                    text = task.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${task.assigneeName} · ${task.branchDisplayLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
                task.dueDateWita?.let { due ->
                    DueBadge(due, todayYmd, completed = false)
                }
            }
        }
    }
}

@Composable
private fun StaffTaskCard(
    task: StaffTask,
    todayYmd: String,
    canManage: Boolean,
    canComplete: Boolean,
    onToggleComplete: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (task.completed) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(
                onClick = onToggleComplete,
                enabled = canComplete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = when {
                        !canComplete -> "Assigned to ${task.assigneeName}"
                        task.completed -> "Reopen task"
                        else -> "Complete task"
                    },
                    tint = when {
                        !canComplete -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        task.completed -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LibertyStatusBadge(
                        text = task.taskType.label,
                        containerColor = if (task.taskType == StaffTaskType.DIRECTIVE) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (task.taskType == StaffTaskType.DIRECTIVE) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (task.priority != StaffTaskPriority.NORMAL) {
                        PriorityBadge(task.priority)
                    }
                    LibertyStatusBadge(
                        text = task.assigneeName,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    task.dueDateWita?.let { due ->
                        DueBadge(due, todayYmd, completed = task.completed)
                    }
                }

                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )

                if (task.details.isNotBlank()) {
                    Text(
                        text = task.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = buildString {
                        append(task.branchDisplayLabel)
                        append(" · By ")
                        append(task.createdByName)
                        if (task.completed && !task.completedByName.isNullOrBlank()) {
                            append(" · Done by ")
                            append(task.completedByName)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (canManage) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = if (task.isPinned) "Unpin" else "Pin to Corkboard",
                            tint = if (task.isPinned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onRequestDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityBadge(priority: StaffTaskPriority) {
    val (bg, fg) = when (priority) {
        StaffTaskPriority.URGENT -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        StaffTaskPriority.HIGH -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        StaffTaskPriority.NORMAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    LibertyStatusBadge(text = priority.label.uppercase(), containerColor = bg, contentColor = fg)
}

@Composable
private fun DueBadge(dueDateWita: String, todayYmd: String, completed: Boolean) {
    val label = when {
        completed -> "Due $dueDateWita"
        dueDateWita < todayYmd -> "Overdue · $dueDateWita"
        dueDateWita == todayYmd -> "Due Today"
        else -> "Due $dueDateWita"
    }
    val (bg, fg) = when {
        completed -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        dueDateWita < todayYmd -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        dueDateWita == todayYmd -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    LibertyStatusBadge(text = label, containerColor = bg, contentColor = fg)
}

@Composable
private fun CreateStaffTaskDialog(
    user: PortalUser,
    allUsers: List<PortalUser>,
    todayYmd: String,
    onDismiss: () -> Unit,
    onSubmit: (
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
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var taskType by remember { mutableStateOf(StaffTaskType.DIRECTIVE) }
    var priority by remember { mutableStateOf(StaffTaskPriority.NORMAL) }
    var isPinned by remember { mutableStateOf(false) }
    var dueDate by remember { mutableStateOf(todayYmd) }
    var error by remember { mutableStateOf<String?>(null) }

    // Branch selection: Executives can choose All 6 Branches (null) or any branch; Branch leaders pick from their branches.
    val branchOptions: List<Branch?> = remember(user) {
        if (user.canViewAllBranches) listOf<Branch?>(null) + Branch.entries
        else user.allBranches
    }
    var selectedBranch by remember { mutableStateOf<Branch?>(branchOptions.firstOrNull()) }
    var branchMenuOpen by remember { mutableStateOf(false) }

    var assigneeType by remember { mutableStateOf(StaffTaskAssigneeType.ALL_STAFF) }
    val employeeRoles = remember { UserRole.entries.filter { it.isEmployee && it != UserRole.OWNER } }
    var selectedRole by remember { mutableStateOf(UserRole.FRONT_OFFICE) }
    var roleMenuOpen by remember { mutableStateOf(false) }

    // Downward delegation: Executives can assign to any active employee; branch leaders cannot assign upward to Executives.
    val assignableStaff = remember(allUsers, selectedBranch, user) {
        allUsers.filter { candidate ->
            candidate.badgeActive &&
                candidate.isEmployee &&
                (selectedBranch == null || selectedBranch in candidate.allBranches) &&
                (user.canViewAllBranches || !candidate.canViewAllBranches)
        }.sortedBy { it.displayName }
    }
    var selectedPerson by remember(assignableStaff) { mutableStateOf(assignableStaff.firstOrNull()) }
    var personMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Task / Directive", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StaffTaskType.entries.forEach { t ->
                        FilterChip(
                            selected = taskType == t,
                            onClick = { taskType = t },
                            label = { Text(t.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160); error = null },
                    label = { Text("Headline *") },
                    placeholder = { Text("e.g., Prepare placement test room before 14:00") },
                    supportingText = { Text("${title.length}/160") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(600) },
                    label = { Text("Instructions (Optional)") },
                    supportingText = { Text("${details.length}/600") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StaffTaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }

                Text("Branch Scope", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = { branchMenuOpen = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(selectedBranch?.displayName ?: "All 6 Gorontalo Branches")
                }
                DropdownMenu(expanded = branchMenuOpen, onDismissRequest = { branchMenuOpen = false }) {
                    branchOptions.forEach { b ->
                        DropdownMenuItem(
                            text = { Text(b?.displayName ?: "All 6 Gorontalo Branches") },
                            onClick = {
                                selectedBranch = b
                                branchMenuOpen = false
                            }
                        )
                    }
                }

                Text("Assign To", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StaffTaskAssigneeType.entries.forEach { at ->
                        FilterChip(
                            selected = assigneeType == at,
                            onClick = { assigneeType = at },
                            label = { Text(at.label) }
                        )
                    }
                }

                if (assigneeType == StaffTaskAssigneeType.ROLE) {
                    OutlinedButton(onClick = { roleMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedRole.displayName)
                    }
                    DropdownMenu(expanded = roleMenuOpen, onDismissRequest = { roleMenuOpen = false }) {
                        employeeRoles.forEach { r ->
                            DropdownMenuItem(
                                text = { Text(r.displayName) },
                                onClick = {
                                    selectedRole = r
                                    roleMenuOpen = false
                                }
                            )
                        }
                    }
                } else if (assigneeType == StaffTaskAssigneeType.INDIVIDUAL) {
                    OutlinedButton(
                        onClick = { personMenuOpen = true },
                        enabled = assignableStaff.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedPerson?.displayName ?: "No eligible staff in branch")
                    }
                    DropdownMenu(expanded = personMenuOpen, onDismissRequest = { personMenuOpen = false }) {
                        assignableStaff.forEach { person ->
                            DropdownMenuItem(
                                text = { Text("${person.displayName} (${person.rolesSummary})") },
                                onClick = {
                                    selectedPerson = person
                                    personMenuOpen = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it.take(10); error = null },
                    label = { Text("Due Date (YYYY-MM-DD, optional)") },
                    placeholder = { Text(todayYmd) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = dueDate == todayYmd,
                        onClick = { dueDate = todayYmd; error = null },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        selected = dueDate.isBlank(),
                        onClick = { dueDate = ""; error = null },
                        label = { Text("No Due Date") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pin to top Corkboard", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                }

                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            val canSubmit = title.trim().isNotBlank() &&
                (assigneeType != StaffTaskAssigneeType.INDIVIDUAL || selectedPerson != null)
            Button(
                enabled = canSubmit,
                onClick = {
                    val cleanDue = dueDate.trim()
                    if (cleanDue.isNotEmpty() && !WitaClock.isValidYmd(cleanDue)) {
                        error = "Please enter a real calendar date in YYYY-MM-DD format (e.g. $todayYmd), or leave blank."
                        return@Button
                    }
                    val (valStr, nameStr) = when (assigneeType) {
                        StaffTaskAssigneeType.ALL_STAFF -> "all" to (selectedBranch?.let { "All ${it.displayName} Staff" } ?: "All 6 Branches Staff")
                        StaffTaskAssigneeType.ROLE -> selectedRole.id to selectedRole.displayName
                        StaffTaskAssigneeType.INDIVIDUAL -> (selectedPerson?.uid ?: "all") to (selectedPerson?.displayName ?: "Staff")
                    }
                    onSubmit(
                        selectedBranch,
                        title.trim(),
                        details.trim(),
                        taskType,
                        priority,
                        isPinned,
                        assigneeType,
                        valStr,
                        nameStr,
                        cleanDue.takeIf { it.isNotEmpty() }
                    )
                }
            ) { Text("Post") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
