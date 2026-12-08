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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchEvent
import com.myliberty.portal.model.BranchEventAudience
import com.myliberty.portal.model.BranchEventType
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar
import com.myliberty.portal.ui.theme.LibertyNavy
import com.myliberty.portal.ui.theme.LibertyNavyLight
import com.myliberty.portal.ui.theme.StatusError
import com.myliberty.portal.ui.theme.StatusErrorContainer
import com.myliberty.portal.ui.theme.StatusWarning
import com.myliberty.portal.ui.theme.StatusWarningContainer

@Composable
fun BranchEventsScreen(
    user: PortalUser,
    events: List<BranchEvent>,
    onBack: () -> Unit,
    onAddEvent: (
        title: String,
        description: String,
        eventType: BranchEventType,
        branch: Branch?,
        startDateWita: String,
        endDateWita: String,
        classesSuspended: Boolean,
        audience: BranchEventAudience
    ) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    val todayYmd = remember { WitaClock.todayYmd() }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<BranchEventType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<BranchEvent?>(null) }

    val visibleEvents = remember(events, user) {
        events.filter { it.isVisibleTo(user) }
    }
    val filtered = remember(visibleEvents, typeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        visibleEvents
            .filter { typeFilter == null || it.eventType == typeFilter }
            .filter { e ->
                if (q.isBlank()) true
                else e.title.lowercase().contains(q) ||
                    e.description.lowercase().contains(q) ||
                    e.branchDisplayLabel.lowercase().contains(q)
            }
            .sortedByDescending { it.startDateWita }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LibertySubScreenTopBar(
            onBack = onBack,
            backLabel = "Back to Overview",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            trailingContent = {
                if (user.canManageBranchEvents) {
                    Button(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Add Event", style = MaterialTheme.typography.labelLarge)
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
                LibertySearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search holidays, placement tests, or workshops..."
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = typeFilter == null,
                        onClick = { typeFilter = null },
                        label = { Text("All Events") }
                    )
                    BranchEventType.entries.forEach { t ->
                        FilterChip(
                            selected = typeFilter == t,
                            onClick = { typeFilter = t },
                            label = { Text(t.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LibertyEmptyStateCard(
                        icon = Icons.Rounded.Event,
                        title = "No events scheduled",
                        subtitle = if (user.canManageBranchEvents) {
                            "Tap '+ Add Event' to post holidays, placement tests, workshops, or staff meetings."
                        } else {
                            "Upcoming school holidays and branch events will appear here."
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { event ->
                    BranchEventCard(
                        event = event,
                        canDelete = event.canBeDeletedBy(user),
                        onDeleteClick = { pendingDelete = event }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddBranchEventDialog(
            user = user,
            todayYmd = todayYmd,
            onDismiss = { showAddDialog = false },
            onSubmit = { title, desc, type, branch, start, end, suspended, audience ->
                onAddEvent(title, desc, type, branch, start, end, suspended, audience)
                showAddDialog = false
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove Event?") },
            text = { Text("Delete \"${target.title}\"? This will be recorded in the Audit Log.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEvent(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BranchEventCard(
    event: BranchEvent,
    canDelete: Boolean,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LibertyStatusBadge(
                        text = event.eventType.label,
                        containerColor = LibertyNavyLight,
                        contentColor = LibertyNavy
                    )
                    if (event.classesSuspended) {
                        LibertyStatusBadge(
                            text = "No Classes",
                            containerColor = StatusErrorContainer,
                            contentColor = StatusError
                        )
                    }
                    if (event.audience == BranchEventAudience.STAFF_ONLY) {
                        LibertyStatusBadge(
                            text = "Staff Only",
                            containerColor = StatusWarningContainer,
                            contentColor = StatusWarning
                        )
                    }
                }
                if (canDelete) {
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete event",
                            tint = StatusError.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = event.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "${event.dateRangeLabel} · ${event.branchDisplayLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = LibertyNavy,
                fontWeight = FontWeight.SemiBold
            )

            if (event.description.isNotBlank()) {
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "Posted by ${event.createdByName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddBranchEventDialog(
    user: PortalUser,
    todayYmd: String,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        eventType: BranchEventType,
        branch: Branch?,
        startDateWita: String,
        endDateWita: String,
        classesSuspended: Boolean,
        audience: BranchEventAudience
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf(BranchEventType.HOLIDAY) }
    var startDate by remember { mutableStateOf(todayYmd) }
    var endDate by remember { mutableStateOf(todayYmd) }
    var classesSuspended by remember { mutableStateOf(false) }
    var audience by remember { mutableStateOf(BranchEventAudience.ALL_USERS) }

    val branchOptions: List<Branch?> = remember(user) {
        if (user.canViewAllBranches) listOf<Branch?>(null) + Branch.entries
        else user.allBranches
    }
    var selectedBranch by remember { mutableStateOf<Branch?>(branchOptions.firstOrNull()) }

    val dateRegex = remember { Regex("^\\d{4}-\\d{2}-\\d{2}$") }
    val datesValid = startDate.matches(dateRegex) && endDate.matches(dateRegex) && endDate >= startDate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Branch Event / Holiday", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event Title *") },
                    placeholder = { Text("e.g., National Holiday or Placement Test Day") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Details (Optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                LibertyDropdown(
                    label = "Event Category",
                    selectedText = eventType.label,
                    options = BranchEventType.entries,
                    optionLabel = { it.label },
                    onSelect = {
                        eventType = it
                        if (it == BranchEventType.HOLIDAY) classesSuspended = true
                        if (it == BranchEventType.MEETING) audience = BranchEventAudience.STAFF_ONLY
                    }
                )
                LibertyDropdown(
                    label = "Branch Scope",
                    selectedText = selectedBranch?.displayName ?: "All 6 Gorontalo Branches",
                    options = branchOptions,
                    optionLabel = { it?.displayName ?: "All 6 Gorontalo Branches" },
                    onSelect = { selectedBranch = it }
                )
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
                        text = "Use YYYY-MM-DD and ensure End Date is not before Start Date.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Classes Suspended (No Classes)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = classesSuspended, onCheckedChange = { classesSuspended = it })
                }
                LibertyDropdown(
                    label = "Who Can See This",
                    selectedText = audience.label,
                    options = BranchEventAudience.entries,
                    optionLabel = { it.label },
                    onSelect = { audience = it }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().isNotBlank() && datesValid,
                onClick = {
                    onSubmit(
                        title.trim(),
                        description.trim(),
                        eventType,
                        selectedBranch,
                        startDate.trim(),
                        endDate.trim(),
                        classesSuspended,
                        audience
                    )
                }
            ) { Text("Save Event") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
