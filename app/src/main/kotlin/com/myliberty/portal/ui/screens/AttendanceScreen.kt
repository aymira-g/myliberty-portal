package com.myliberty.portal.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.ui.PortalUiState

@Composable
fun AttendanceScreen(
    state: PortalUiState,
    onCycleStudentStatus: (String, AttendanceStatus) -> Unit,
    onResolveMissingClockOut: (String) -> Unit
) {
    val user = state.currentUser ?: return
    val activeRole = state.activeAssignment?.role ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Attendance · ${activeRole.displayName}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        // Section 1: Staff Timecards (shown for employees & ops/executives)
        if (user.isEmployee) {
            val visibleLogs = if (activeRole.canEditOrReviewAttendance) {
                state.staffTimeLogs
            } else {
                state.staffTimeLogs.filter { it.staffUid == user.uid }
            }

            Text(
                text = if (activeRole.canEditOrReviewAttendance) {
                    "Kota Gorontalo Staff Timecards"
                } else {
                    "My Employee Timecard"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            if (visibleLogs.isEmpty()) {
                Text(
                    text = "No timecard punches yet. Scan your badge at the Front Office Kiosk.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                visibleLogs.forEach { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (log.isMissingClockOut) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(log.staffName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(log.date, style = MaterialTheme.typography.labelMedium)
                            }
                            Text(
                                text = "${log.roleLabel} · ${log.branch.displayName}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "In: ${log.clockInTime}  |  Out: ${log.clockOutTime ?: "Not clocked out"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            if (log.isMissingClockOut) {
                                Text(
                                    text = "Incomplete — Missing Clock-Out (Needs Admin Review)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                                if (activeRole.canEditOrReviewAttendance) {
                                    if (log.staffUid == user.uid) {
                                        Text(
                                            text = "Self-approval blocked — another authorized admin must fix your timecard.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else {
                                        Button(onClick = { onResolveMissingClockOut(log.id) }) {
                                            Text("Fix Clock-Out (17:00 WITA)")
                                        }
                                    }
                                }
                            }
                            log.note?.let {
                                Text(
                                    text = "Note: $it",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Student Attendance (for Students, Parents, Instructors, Ops, Executives)
        val visibleStudents = when {
            activeRole.canTakeClassRollCall || activeRole.canEditOrReviewAttendance -> state.studentAttendance
            user.linkedStudentIds.isNotEmpty() -> state.studentAttendance.filter { it.studentUid in user.linkedStudentIds }
            else -> state.studentAttendance.filter { it.studentUid == user.uid }
        }

        if (visibleStudents.isNotEmpty()) {
            HorizontalDivider()
            Text(
                text = if (activeRole.canTakeClassRollCall) {
                    "Student Attendance (Tap status chip for manual backup)"
                } else {
                    "Student Attendance History"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            visibleStudents.forEach { rec ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(rec.className, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${rec.scope.label} · ${rec.timeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AssistChip(
                            onClick = {
                                if (activeRole.canTakeClassRollCall) {
                                    onCycleStudentStatus(rec.id, rec.status)
                                }
                            },
                            label = { Text(rec.status.label) }
                        )
                    }
                }
            }
        }

        // Section 3: Append-Only Audit Log (for Operational & Executive roles)
        if (activeRole.canEditOrReviewAttendance) {
            HorizontalDivider()
            Text(
                text = "Change History (Append-Only Audit Log)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            state.auditLogs.forEach { entry ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(entry.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(entry.timestampLabel, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(entry.detail, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "By ${entry.actorName} · Reason: ${entry.reason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
