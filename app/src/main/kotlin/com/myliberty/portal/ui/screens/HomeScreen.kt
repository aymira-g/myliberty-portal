package com.myliberty.portal.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.model.Branch
import com.myliberty.portal.ui.PortalTab
import com.myliberty.portal.ui.PortalUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: PortalUiState,
    onSelectRoleIndex: (Int) -> Unit,
    onNavigateTab: (PortalTab) -> Unit,
    onLaunchKiosk: () -> Unit,
    onOpenInstructorAi: () -> Unit
) {
    val user = state.currentUser ?: return
    val activeRole = state.activeAssignment?.role ?: return
    val activeBranch = state.activeAssignment?.branch ?: Branch.KOTA_GORONTALO
    val missingClockOuts = state.staffTimeLogs.count { it.isMissingClockOut }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Multi-role switcher (shown automatically if user holds > 1 role)
        if (user.assignments.size > 1) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Switch Active Role (1 Login, Multiple Roles)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        user.assignments.forEachIndexed { idx, assignment ->
                            FilterChip(
                                selected = idx == state.activeAssignmentIndex,
                                onClick = { onSelectRoleIndex(idx) },
                                label = { Text(assignment.role.displayName) }
                            )
                        }
                    }
                }
            }
        }

        // Welcome & Branch Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (activeRole.canViewAllBranches) {
                        "All 6 Gorontalo Branches · Pilot Active"
                    } else {
                        "${activeBranch.displayName} Branch"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Welcome, ${user.displayName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Active Role: ${activeRole.displayName} (${activeRole.orgGroup})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (user.studentDivision != null) {
                    val studentInfo = buildString {
                        append(user.studentDivision.displayName)
                        user.ageGroup?.let { append(" · ${it.displayName} (${it.ageOrGradeHint})") }
                        user.academicLevel?.let { append(" · Level: ${it.displayName}") }
                    }
                    Text(
                        text = studentInfo,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Quick Actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onNavigateTab(PortalTab.ID_KIOSK) },
                modifier = Modifier.weight(1f)
            ) {
                Text("My Badge QR")
            }
            if (activeRole.canOperateKiosk) {
                OutlinedButton(
                    onClick = onLaunchKiosk,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Open Kiosk")
                }
            } else {
                OutlinedButton(
                    onClick = { onNavigateTab(PortalTab.TIMETABLE) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Timetable")
                }
            }
        }

        // Instructor Class Helper (Gemini AI) button for Instructors & Executives
        if (activeRole.canUseInstructorAi) {
            Card(
                onClick = onOpenInstructorAi,
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "✨ Instructor AI Helper (Gemini)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "Generate 5-minute class warmups (Warrior → Epic & Kids) or summarize today's attendance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Pilot Overview Metrics
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Student Check-ins", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${state.studentAttendance.size}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Kota Gorontalo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Staff Timecards", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${state.staffTimeLogs.size}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (missingClockOuts > 0) "$missingClockOuts missing out" else "All complete",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (missingClockOuts > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // All 6 Gorontalo Branches overview for Owner / Executives
        if (activeRole.canViewAllBranches) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Gorontalo Branch Rollout Status",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Branch.entries.forEach { branch ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(branch.displayName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = if (branch.isPilot) "V1 Pilot Live" else "Ready for V2",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (branch.isPilot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
