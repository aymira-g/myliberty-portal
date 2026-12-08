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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.StaffLeaveDayPortion
import com.myliberty.portal.model.StaffLeaveRequest
import com.myliberty.portal.model.StaffLeaveStatus
import com.myliberty.portal.model.StaffLeaveType
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar
import com.myliberty.portal.ui.theme.LibertyNavy
import com.myliberty.portal.ui.theme.LibertyNavyLight
import com.myliberty.portal.ui.theme.StatusError
import com.myliberty.portal.ui.theme.StatusErrorContainer
import com.myliberty.portal.ui.theme.StatusSuccess
import com.myliberty.portal.ui.theme.StatusSuccessContainer
import com.myliberty.portal.ui.theme.StatusWarning
import com.myliberty.portal.ui.theme.StatusWarningContainer

private enum class LeaveFilter(val label: String) {
    PENDING("Pending"),
    MINE("My Leave"),
    APPROVED("Approved"),
    ALL("All")
}

@Composable
fun StaffLeaveScreen(
    user: PortalUser,
    requests: List<StaffLeaveRequest>,
    onBack: () -> Unit,
    onSubmitLeave: (
        branch: Branch,
        leaveType: StaffLeaveType,
        startDateWita: String,
        endDateWita: String,
        dayPortion: StaffLeaveDayPortion,
        reason: String
    ) -> Unit,
    onReviewLeave: (requestId: String, approve: Boolean, reviewNote: String) -> Unit,
    onCancelLeave: (requestId: String) -> Unit
) {
    val todayYmd = remember { WitaClock.todayYmd() }
    var filter by remember { mutableStateOf(if (user.canReviewStaffLeave) LeaveFilter.PENDING else LeaveFilter.MINE) }
    var searchQuery by remember { mutableStateOf("") }
    var showRequestDialog by remember { mutableStateOf(false) }
    var reviewTarget by remember { mutableStateOf<Pair<StaffLeaveRequest, Boolean>?>(null) }

    val visibleRequests = remember(requests, user) {
        requests.filter { it.isVisibleTo(user) }
    }
    val pendingCount = remember(visibleRequests) {
        visibleRequests.count { it.status == StaffLeaveStatus.PENDING }
    }
    val approvedCount = remember(visibleRequests) {
        visibleRequests.count { it.status == StaffLeaveStatus.APPROVED }
    }
    val myCount = remember(visibleRequests, user) {
        visibleRequests.count { user.matchesUid(it.staffUid) }
    }

    val filtered = remember(visibleRequests, filter, searchQuery, user) {
        val q = searchQuery.trim().lowercase()
        visibleRequests
            .filter { req ->
                when (filter) {
                    LeaveFilter.PENDING -> req.status == StaffLeaveStatus.PENDING
                    LeaveFilter.MINE -> user.matchesUid(req.staffUid)
                    LeaveFilter.APPROVED -> req.status == StaffLeaveStatus.APPROVED
                    LeaveFilter.ALL -> true
                }
            }
            .filter { req ->
                if (q.isBlank()) true
                else req.staffName.lowercase().contains(q) ||
                    req.leaveType.label.lowercase().contains(q) ||
                    req.reason.lowercase().contains(q) ||
                    req.branch.displayName.lowercase().contains(q)
            }
            .sortedWith(
                compareBy<StaffLeaveRequest> { it.status != StaffLeaveStatus.PENDING }
                    .thenByDescending { it.createdAtMillis }
            )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LibertySubScreenTopBar(
            onBack = onBack,
            backLabel = "Back to Overview",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            trailingContent = {
                Button(
                    onClick = { showRequestDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Request Leave", style = MaterialTheme.typography.labelLarge)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibertyMetricCard(
                        label = "Pending",
                        value = pendingCount.toString(),
                        caption = if (pendingCount > 0) "Needs review" else "All caught up",
                        isAlert = pendingCount > 0 && user.canReviewStaffLeave,
                        modifier = Modifier.weight(1f)
                    )
                    LibertyMetricCard(
                        label = "Approved",
                        value = approvedCount.toString(),
                        caption = "Recorded",
                        modifier = Modifier.weight(1f)
                    )
                    LibertyMetricCard(
                        label = "My Leave",
                        value = myCount.toString(),
                        caption = "Submitted",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                LibertySearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search staff, leave type, or branch..."
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LeaveFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LibertyEmptyStateCard(
                        icon = Icons.Rounded.EventBusy,
                        title = "No leave requests here",
                        subtitle = "Tap '+ Request Leave' above to submit Sick Leave, Permitted Absence, Annual Leave, or Official Duty."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { req ->
                    StaffLeaveCard(
                        req = req,
                        user = user,
                        onApprove = { reviewTarget = req to true },
                        onReject = { reviewTarget = req to false },
                        onCancel = { onCancelLeave(req.id) }
                    )
                }
            }
        }
    }

    if (showRequestDialog) {
        RequestStaffLeaveDialog(
            user = user,
            todayYmd = todayYmd,
            onDismiss = { showRequestDialog = false },
            onSubmit = { branch, leaveType, startDate, endDate, portion, reason ->
                onSubmitLeave(branch, leaveType, startDate, endDate, portion, reason)
                showRequestDialog = false
            }
        )
    }

    reviewTarget?.let { (req, approve) ->
        var note by remember(req.id, approve) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            title = {
                Text(
                    if (approve) "Approve Leave Request?" else "Reject Leave Request?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${req.staffName} · ${req.leaveType.label}\n${req.dateRangeLabel} (${req.dayPortion.label})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note for staff (Optional)") },
                        placeholder = { Text(if (approve) "e.g., Approved — take care!" else "e.g., Please coordinate class cover first") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewLeave(req.id, approve, note)
                        reviewTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (approve) StatusSuccess else StatusError
                    )
                ) {
                    Text(if (approve) "Approve" else "Reject")
                }
            },
            dismissButton = {
                TextButton(onClick = { reviewTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StaffLeaveCard(
    req: StaffLeaveRequest,
    user: PortalUser,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onCancel: () -> Unit
) {
    val (statusBg, statusFg) = when (req.status) {
        StaffLeaveStatus.PENDING -> StatusWarningContainer to StatusWarning
        StaffLeaveStatus.APPROVED -> StatusSuccessContainer to StatusSuccess
        StaffLeaveStatus.REJECTED -> StatusErrorContainer to StatusError
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LibertyStatusBadge(text = req.status.label, containerColor = statusBg, contentColor = statusFg)
                LibertyStatusBadge(text = req.leaveType.label, containerColor = LibertyNavyLight, contentColor = LibertyNavy)
                LibertyStatusBadge(
                    text = req.dayPortion.label,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = req.staffName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${req.roleLabel} · ${req.branch.displayName} · ${req.dateRangeLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = req.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (req.status != StaffLeaveStatus.PENDING && !req.reviewedByName.isNullOrBlank()) {
                Text(
                    text = buildString {
                        append("${req.status.label} by ${req.reviewedByName}")
                        if (req.reviewNote.isNotBlank()) append(" — \"${req.reviewNote}\"")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = statusFg,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (req.canBeReviewedBy(user)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Approve")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Reject", color = StatusError)
                    }
                }
            } else if (req.status == StaffLeaveStatus.PENDING && user.matchesUid(req.staffUid)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Maker-Checker: awaiting another leader",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusWarning
                    )
                    TextButton(onClick = onCancel) {
                        Text("Cancel", color = StatusError)
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestStaffLeaveDialog(
    user: PortalUser,
    todayYmd: String,
    onDismiss: () -> Unit,
    onSubmit: (
        branch: Branch,
        leaveType: StaffLeaveType,
        startDateWita: String,
        endDateWita: String,
        dayPortion: StaffLeaveDayPortion,
        reason: String
    ) -> Unit
) {
    var leaveType by remember { mutableStateOf(StaffLeaveType.SAKIT) }
    var dayPortion by remember { mutableStateOf(StaffLeaveDayPortion.FULL_DAY) }
    var startDate by remember { mutableStateOf(todayYmd) }
    var endDate by remember { mutableStateOf(todayYmd) }
    var reason by remember { mutableStateOf("") }

    val branchOptions = remember(user) {
        if (user.canViewAllBranches) Branch.entries else user.allBranches
    }
    var selectedBranch by remember { mutableStateOf(user.primaryBranch) }
    var branchMenuOpen by remember { mutableStateOf(false) }

    val dateRegex = remember { Regex("^\\d{4}-\\d{2}-\\d{2}$") }
    val datesValid = startDate.matches(dateRegex) && endDate.matches(dateRegex) && endDate >= startDate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Staff Leave", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StaffLeaveType.entries.forEach { lt ->
                        FilterChip(
                            selected = leaveType == lt,
                            onClick = { leaveType = lt },
                            label = { Text("${lt.label} — ${lt.hint}") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Text("Day Portion", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StaffLeaveDayPortion.entries.forEach { p ->
                        FilterChip(
                            selected = dayPortion == p,
                            onClick = { dayPortion = p },
                            label = { Text(p.label) }
                        )
                    }
                }

                if (branchOptions.size > 1) {
                    Text("Branch", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = { branchMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedBranch.displayName)
                    }
                    DropdownMenu(expanded = branchMenuOpen, onDismissRequest = { branchMenuOpen = false }) {
                        branchOptions.forEach { b ->
                            DropdownMenuItem(
                                text = { Text(b.displayName) },
                                onClick = {
                                    selectedBranch = b
                                    branchMenuOpen = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Start Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("End Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!datesValid) {
                    Text(
                        text = "Use YYYY-MM-DD format and ensure End Date is not before Start Date.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError
                    )
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason *") },
                    placeholder = { Text("Explain your absence or leave dates briefly...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = datesValid && reason.trim().isNotBlank(),
                onClick = {
                    onSubmit(selectedBranch, leaveType, startDate.trim(), endDate.trim(), dayPortion, reason.trim())
                }
            ) {
                Text("Submit Request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
