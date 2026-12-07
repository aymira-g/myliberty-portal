package com.myliberty.portal.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import com.myliberty.portal.model.PaymentPlan
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myliberty.portal.export.ParsedRosterRow
import com.myliberty.portal.export.RosterCsvImporter
import com.myliberty.portal.export.RosterImportParseResult
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.qr.BadgeCardExporter
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyStatusBadge


@Composable
internal fun ManageGuardiansSection(
    state: PortalUiState,
    onLinkGuardian: (String, String) -> Unit,
    onUnlinkGuardian: (String, String) -> Unit
) {
    val parents = state.demoUsers.filter { u -> u.assignments.any { it.role == UserRole.PARENT } }
    val students = state.demoUsers.filter { u -> u.assignments.any { it.role == UserRole.STUDENT } }
    val studentsByUid = remember(state.demoUsers) { state.demoUsers.associateBy { it.uid } }

    var selectedParent by remember(parents) { mutableStateOf(parents.firstOrNull()) }
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    var linkFeedback by remember { mutableStateOf<String?>(null) }
    var pendingUnlink by remember { mutableStateOf<Pair<PortalUser, PortalUser>?>(null) }

    pendingUnlink?.let { (parent, child) ->
        AlertDialog(
            onDismissRequest = { pendingUnlink = null },
            title = { Text("Remove Guardian Link?") },
            text = {
                Text(
                    "Unlink ${parent.displayName} from ${child.displayName}? " +
                        "${parent.displayName} will no longer see ${child.displayName}'s attendance or submit excuse notes for them."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUnlinkGuardian(parent.uid, child.uid)
                        linkFeedback = "Removed link: ${parent.displayName} -/- ${child.displayName}."
                        pendingUnlink = null
                    }
                ) {
                    Text("Unlink")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnlink = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Verify & Link Parent to Child", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Child safety rule: Parents can never self-link. Only Owner or Operational Admin can verify and connect a parent to a student.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (parents.isEmpty() || students.isEmpty()) {
                Text(
                    text = "Add at least one Parent and one Student in the People tab first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                LibertyDropdown(
                    label = "Select Parent / Guardian",
                    selectedText = selectedParent?.displayName ?: "Choose Parent",
                    options = parents,
                    optionLabel = { "${it.displayName} (${it.email})" },
                    onSelect = { selectedParent = it }
                )

                LibertyDropdown(
                    label = "Select Student",
                    selectedText = selectedStudent?.displayName ?: "Choose Student",
                    options = students,
                    optionLabel = { "${it.displayName} (${it.studentDivision?.displayName ?: "Student"})" },
                    onSelect = { selectedStudent = it }
                )

                linkFeedback?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Button(
                    onClick = {
                        val p = selectedParent
                        val s = selectedStudent
                        if (p != null && s != null) {
                            onLinkGuardian(p.uid, s.uid)
                            linkFeedback = "Linked ${p.displayName} -> ${s.displayName}!"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Verify & Save Guardian Link")
                }
            }
        }
    }

    val existingLinks = remember(state.demoUsers, studentsByUid) {
        val studentsByClaimedUid = state.demoUsers
            .filter { it.claimedFromUid != null }
            .associateBy { it.claimedFromUid!! }
        state.demoUsers.flatMap { parent ->
            parent.linkedStudentIds.mapNotNull { stuUid ->
                val child = studentsByUid[stuUid] ?: studentsByClaimedUid[stuUid]
                child?.let { parent to it }
            }
        }
    }

    HorizontalDivider()
    Text(
        text = "Verified Parent–Child Links (${existingLinks.size})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
    if (existingLinks.isEmpty()) {
        Text(
            text = "No verified guardian links yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    existingLinks.forEach { (parent, child) ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${parent.displayName} â†’ ${child.displayName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${child.studentDivision?.displayName ?: "Student"} Â· ${child.primaryBranch.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { pendingUnlink = parent to child }) {
                    Text("Unlink")
                }
            }
        }
    }
}

