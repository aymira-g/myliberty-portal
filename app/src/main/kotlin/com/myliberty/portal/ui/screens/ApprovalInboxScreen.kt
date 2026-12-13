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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myliberty.portal.model.ApprovalRequest
import com.myliberty.portal.model.ApprovalRequestStatus
import com.myliberty.portal.model.ApprovalRequestType
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar
import java.text.NumberFormat
import java.util.Locale

private enum class ApprovalInboxFilter(val label: String) {
    PENDING_REVIEW("Needs Review"),
    MY_REQUESTS("My Requests"),
    FYI_NOTIFIED("FYI / Notices"),
    HISTORY("All History")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApprovalInboxScreen(
    user: PortalUser,
    users: List<PortalUser>,
    requests: List<ApprovalRequest>,
    isLiveFirebaseSession: Boolean = false,
    onBack: () -> Unit,
    onSubmitRequest: (
        type: ApprovalRequestType,
        branch: Branch,
        targetEntityId: String?,
        targetLabel: String,
        studentUid: String?,
        amountIdr: Long?,
        reason: String
    ) -> Unit,
    onReviewRequest: (requestId: String, approve: Boolean, decisionNote: String) -> Unit,
    onWithdrawRequest: (requestId: String) -> Unit
) {
    val submittableTypes = remember(user) {
        ApprovalRequestType.entries.filter { type ->
            val allowedBranches = if (user.canViewAllBranches) Branch.entries else user.allBranches
            allowedBranches.any { b -> type.canBeSubmittedBy(user, b) }
        }
    }
    val defaultFilter = remember(user, requests) {
        when {
            !user.isEmployee -> ApprovalInboxFilter.FYI_NOTIFIED
            requests.any { it.canBeReviewedBy(user) } -> ApprovalInboxFilter.PENDING_REVIEW
            else -> ApprovalInboxFilter.MY_REQUESTS
        }
    }
    var filter by remember(user.uid) { mutableStateOf(defaultFilter) }
    var selectedBranchFilter by remember(user.uid) { mutableStateOf<Branch?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var reviewTarget by remember { mutableStateOf<Pair<ApprovalRequest, Boolean>?>(null) }
    var withdrawTarget by remember { mutableStateOf<ApprovalRequest?>(null) }

    val nowMillis = remember { System.currentTimeMillis() }
    val idrFormatter = remember { NumberFormat.getNumberInstance(Locale("in", "ID")) }

    val visibleRequests = remember(requests, user, selectedBranchFilter) {
        requests
            .filter { it.isVisibleTo(user) }
            .filter { selectedBranchFilter == null || it.branch == selectedBranchFilter }
    }
    val pendingReviewCount = remember(visibleRequests, user) {
        visibleRequests.count { it.canBeReviewedBy(user) }
    }
    val overdueCount = remember(visibleRequests, user, nowMillis) {
        visibleRequests.count { it.canBeReviewedBy(user) && it.isOverdue(nowMillis) }
    }
    val fyiCount = remember(visibleRequests, user) {
        visibleRequests.count { it.isNotifiedTo(user) }
    }

    val filtered = remember(visibleRequests, filter, searchQuery, user) {
        val q = searchQuery.trim().lowercase()
        visibleRequests
            .filter { req ->
                when (filter) {
                    ApprovalInboxFilter.PENDING_REVIEW -> req.canBeReviewedBy(user)
                    ApprovalInboxFilter.MY_REQUESTS -> req.isMaker(user)
                    ApprovalInboxFilter.FYI_NOTIFIED -> req.isNotifiedTo(user)
                    ApprovalInboxFilter.HISTORY -> true
                }
            }
            .filter { req ->
                q.isBlank() ||
                    req.type.label.lowercase().contains(q) ||
                    req.targetLabel.lowercase().contains(q) ||
                    req.makerName.lowercase().contains(q) ||
                    req.reason.lowercase().contains(q) ||
                    req.branch.displayName.lowercase().contains(q)
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LibertySubScreenTopBar(
            onBack = onBack,
            backLabel = "Back to Overview",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            trailingContent = {
                if (submittableTypes.isNotEmpty()) {
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Request", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Maker-Checker Approval Inbox",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (user.isEmployee) {
                            "Phase 1 approvals for Tuition Void/Refund/Discount, Staff Activation/Deactivation & Student Withdrawal/Freeze — strict No Self-Approval."
                        } else {
                            "Approved tuition & enrollment notices for your linked child(ren)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (user.canViewAllBranches || user.hasProvinceWideAcademicScope) {
                item {
                    val branchOptions: List<Branch?> = listOf(null) + Branch.entries
                    LibertyDropdown(
                        label = "Branch Scope",
                        selectedText = selectedBranchFilter?.displayName ?: "All 6 Gorontalo Branches",
                        options = branchOptions,
                        optionLabel = { it?.displayName ?: "All 6 Gorontalo Branches" },
                        onSelect = { selectedBranchFilter = it }
                    )
                }
            }

            if (user.isEmployee) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LibertyMetricCard(
                            label = "Needs Review",
                            value = pendingReviewCount.toString(),
                            caption = if (overdueCount > 0) "$overdueCount overdue (>48h)" else "Tap to review",
                            isAlert = pendingReviewCount > 0,
                            onClick = { filter = ApprovalInboxFilter.PENDING_REVIEW },
                            modifier = Modifier.weight(1f)
                        )
                        LibertyMetricCard(
                            label = "FYI / Notices",
                            value = fyiCount.toString(),
                            caption = "CC visibility",
                            onClick = { filter = ApprovalInboxFilter.FYI_NOTIFIED },
                            modifier = Modifier.weight(1f)
                        )
                        LibertyMetricCard(
                            label = "Total Shown",
                            value = visibleRequests.size.toString(),
                            caption = "All statuses",
                            onClick = { filter = ApprovalInboxFilter.HISTORY },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                LibertySearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search rule, person, receipt, or reason..."
                )
            }

            if (user.isEmployee) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ApprovalInboxFilter.entries.forEach { tab ->
                            FilterChip(
                                selected = filter == tab,
                                onClick = { filter = tab },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LibertyEmptyStateCard(
                        icon = if (filter == ApprovalInboxFilter.FYI_NOTIFIED) Icons.Rounded.NotificationsActive else Icons.Rounded.FactCheck,
                        title = when (filter) {
                            ApprovalInboxFilter.PENDING_REVIEW -> "No Pending Approvals"
                            ApprovalInboxFilter.MY_REQUESTS -> "No Requests Submitted Yet"
                            ApprovalInboxFilter.FYI_NOTIFIED -> "No FYI Notices Yet"
                            ApprovalInboxFilter.HISTORY -> "No Approval History"
                        },
                        subtitle = if (submittableTypes.isNotEmpty()) {
                            "Tap '+ New Request' above to submit a Maker-Checker approval request."
                        } else {
                            "Matching requests and approved notices will appear here automatically."
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { req ->
                    ApprovalRequestCard(
                        req = req,
                        user = user,
                        isOverdue = req.isOverdue(nowMillis),
                        idrFormatter = idrFormatter,
                        onApprove = { reviewTarget = req to true },
                        onReject = { reviewTarget = req to false },
                        onWithdraw = { withdrawTarget = req }
                    )
                }
            }

            if (isLiveFirebaseSession) {
                item {
                    Text(
                        text = "Spark \$0 sync loads 100% of pending requests plus the newest 120 history records.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                }
            }
        }
    }

    if (showCreateDialog && submittableTypes.isNotEmpty()) {
        CreateApprovalRequestDialog(
            user = user,
            users = users,
            submittableTypes = submittableTypes,
            onDismiss = { showCreateDialog = false },
            onSubmit = { type, branch, targetEntityId, targetLabel, studentUid, amountIdr, reason ->
                onSubmitRequest(type, branch, targetEntityId, targetLabel, studentUid, amountIdr, reason)
                showCreateDialog = false
            }
        )
    }

    reviewTarget?.let { (req, approve) ->
        var note by remember(req.id, approve) { mutableStateOf("") }
        val noteValid = approve || note.trim().length >= 2
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            title = {
                Text(
                    if (approve) "Approve ${req.type.label}?" else "Reject ${req.type.label}?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${req.branch.displayName} · ${req.targetLabel}\nSubmitted by ${req.makerName}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    req.amountIdr?.let { amt ->
                        Text(
                            text = "Amount: Rp ${idrFormatter.format(amt)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Reason: ${req.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(300) },
                        label = { Text(if (approve) "Decision Note (Optional)" else "Rejection Reason (Required)") },
                        placeholder = {
                            Text(if (approve) "e.g., Verified with receipt copy" else "Explain why this request is rejected")
                        },
                        supportingText = { Text("${note.length}/300") },
                        isError = !noteValid,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = noteValid,
                    onClick = {
                        onReviewRequest(req.id, approve, note.trim())
                        reviewTarget = null
                    },
                    colors = if (approve) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    }
                ) {
                    Text(if (approve) "Approve" else "Reject")
                }
            },
            dismissButton = {
                TextButton(onClick = { reviewTarget = null }) { Text("Cancel") }
            }
        )
    }

    withdrawTarget?.let { req ->
        AlertDialog(
            onDismissRequest = { withdrawTarget = null },
            title = { Text("Withdraw Request?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Withdraw your pending ${req.type.label} request for \"${req.targetLabel}\"? This permanently closes the request.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onWithdrawRequest(req.id)
                        withdrawTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Withdraw")
                }
            },
            dismissButton = {
                TextButton(onClick = { withdrawTarget = null }) { Text("Keep Pending") }
            }
        )
    }
}

@Composable
private fun ApprovalRequestCard(
    req: ApprovalRequest,
    user: PortalUser,
    isOverdue: Boolean,
    idrFormatter: NumberFormat,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onWithdraw: () -> Unit
) {
    val (statusBg, statusFg) = when (req.status) {
        ApprovalRequestStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ApprovalRequestStatus.APPROVED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ApprovalRequestStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        ApprovalRequestStatus.WITHDRAWN -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        ApprovalRequestStatus.LOGGED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    LibertyStatusBadge(
                        text = req.status.label,
                        containerColor = statusBg,
                        contentColor = statusFg
                    )
                    if (isOverdue) {
                        LibertyStatusBadge(
                            text = "Overdue >48h",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    if (req.isNotifiedTo(user)) {
                        LibertyStatusBadge(
                            text = "FYI",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Text(
                    text = req.branch.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "${req.type.label} · ${req.targetLabel}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            req.amountIdr?.let { amt ->
                Text(
                    text = "Amount: Rp ${idrFormatter.format(amt)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = req.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Maker: ${req.makerName} (${req.makerRoleLabel}) · ${req.createdAtLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!req.checkerName.isNullOrBlank()) {
                Text(
                    text = "Checker: ${req.checkerName}${req.decidedAtLabel?.let { " · $it" } ?: ""}" +
                        if (req.decisionNote.isNotBlank()) "\nNote: \"${req.decisionNote}\"" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (req.canBeReviewedBy(user)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Approve")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reject")
                    }
                }
            } else if (req.canBeWithdrawnBy(user)) {
                OutlinedButton(
                    onClick = onWithdraw,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Withdraw Pending Request")
                }
            }
        }
    }
}

@Composable
private fun CreateApprovalRequestDialog(
    user: PortalUser,
    users: List<PortalUser>,
    submittableTypes: List<ApprovalRequestType>,
    onDismiss: () -> Unit,
    onSubmit: (
        type: ApprovalRequestType,
        branch: Branch,
        targetEntityId: String?,
        targetLabel: String,
        studentUid: String?,
        amountIdr: Long?,
        reason: String
    ) -> Unit
) {
    val allowedBranches = remember(user) {
        if (user.canViewAllBranches) Branch.entries else user.allBranches
    }
    var selectedType by remember { mutableStateOf(submittableTypes.first()) }
    var selectedBranch by remember { mutableStateOf(allowedBranches.first()) }
    var targetLabel by remember { mutableStateOf("") }
    var selectedPerson by remember { mutableStateOf<PortalUser?>(null) }
    var amountText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    val matchingPeople = remember(users, selectedBranch, selectedType) {
        users.filter { u ->
            selectedBranch in u.allBranches && when (selectedType) {
                ApprovalRequestType.STAFF_ACCOUNT_DEACTIVATION,
                ApprovalRequestType.NEW_STAFF_ACCOUNT_ACTIVATION -> u.isEmployee
                else -> UserRole.STUDENT in u.allRoles
            }
        }.sortedBy { it.displayName }
    }

    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull()
    val effectiveTarget = targetLabel.trim().ifBlank { selectedPerson?.displayName.orEmpty() }
    val amountOk = !selectedType.requiresAmountIdr || (parsedAmount != null && parsedAmount in 1L..100_000_000L)
    val canSubmit = effectiveTarget.isNotBlank() && reason.trim().length >= 3 && amountOk

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Maker-Checker Request", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LibertyDropdown(
                    label = "Request Type",
                    selectedText = selectedType.label,
                    options = submittableTypes,
                    optionLabel = { "${it.label} (${it.domainLabel})" },
                    onSelect = {
                        selectedType = it
                        selectedPerson = null
                    }
                )
                if (allowedBranches.size > 1) {
                    LibertyDropdown(
                        label = "Branch",
                        selectedText = selectedBranch.displayName,
                        options = allowedBranches,
                        optionLabel = { it.displayName },
                        onSelect = {
                            selectedBranch = it
                            selectedPerson = null
                        }
                    )
                }
                if (matchingPeople.isNotEmpty()) {
                    val personOptions: List<PortalUser?> = listOf(null) + matchingPeople
                    LibertyDropdown(
                        label = if (selectedType == ApprovalRequestType.STAFF_ACCOUNT_DEACTIVATION ||
                            selectedType == ApprovalRequestType.NEW_STAFF_ACCOUNT_ACTIVATION
                        ) "Select Staff Member (Optional)" else "Link Student (for Parent Notify)",
                        selectedText = selectedPerson?.displayName ?: "Choose person...",
                        options = personOptions,
                        optionLabel = { it?.let { p -> "${p.displayName} (${p.rolesSummary})" } ?: "None" },
                        onSelect = {
                            selectedPerson = it
                            if (it != null && targetLabel.isBlank()) {
                                targetLabel = it.displayName
                            }
                        }
                    )
                }
                OutlinedTextField(
                    value = targetLabel,
                    onValueChange = { targetLabel = it.take(160) },
                    label = {
                        Text(
                            if (selectedType.requiresAmountIdr) "Receipt # / Student Name"
                            else "Target Person / Account"
                        )
                    },
                    placeholder = {
                        Text(if (selectedType.requiresAmountIdr) "e.g., Receipt #ML-2026-014 · Andi" else "e.g., Student or Staff Name")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedType.requiresAmountIdr) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(9) },
                        label = { Text("Amount (Rp IDR)") },
                        placeholder = { Text("e.g., 350000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(400) },
                    label = { Text("Reason / Details (Required)") },
                    placeholder = { Text("Explain clearly for the Checker...") },
                    supportingText = { Text("${reason.length}/400") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedType.isLoggedMode) {
                    Text(
                        text = "Logged Mode: Recorded immediately and leadership is notified automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit,
                onClick = {
                    val linkedStudentUid = if (selectedPerson != null && UserRole.STUDENT in selectedPerson!!.allRoles) {
                        selectedPerson!!.uid
                    } else null
                    onSubmit(
                        selectedType,
                        selectedBranch,
                        selectedPerson?.uid,
                        effectiveTarget,
                        linkedStudentUid,
                        if (selectedType.requiresAmountIdr) parsedAmount else null,
                        reason.trim()
                    )
                }
            ) {
                Text(if (selectedType.isLoggedMode) "Log & Notify" else "Submit Request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
