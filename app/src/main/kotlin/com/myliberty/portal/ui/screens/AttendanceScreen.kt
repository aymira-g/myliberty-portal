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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.AttendanceCsvExporter
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.ui.PortalUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceScreen(
    state: PortalUiState,
    onCycleStudentStatus: (String, AttendanceStatus) -> Unit,
    onResolveMissingClockOut: (String) -> Unit,
    onSubmitExcuseNote: (studentUid: String, date: String, reason: String) -> Unit,
    onReviewExcuseNote: (requestId: String, approve: Boolean) -> Unit
) {
    val user = state.currentUser ?: return
    val activeRole = state.activeAssignment?.role ?: return
    val context = LocalContext.current
    var exportStatus by remember { mutableStateOf<String?>(null) }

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

        // 1-Tap CSV Spreadsheet Export (for Operational, Academic, and Executive staff)
        if (activeRole.canEditOrReviewAttendance || activeRole.canTakeClassRollCall) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Spreadsheet Export (.csv for Excel / Google Sheets)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val csv = AttendanceCsvExporter.buildStudentAttendanceCsv(state.studentAttendance)
                                val res = AttendanceCsvExporter.shareCsvFile(
                                    context,
                                    "myliberty_student_attendance",
                                    csv,
                                    "Share Student Attendance CSV"
                                )
                                exportStatus = if (res.isSuccess) {
                                    "Opened share sheet for Student Attendance CSV (${state.studentAttendance.size} rows)."
                                } else {
                                    "Export failed: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Students CSV")
                        }
                        if (activeRole.canEditOrReviewAttendance) {
                            OutlinedButton(
                                onClick = {
                                    val csv = AttendanceCsvExporter.buildStaffTimecardsCsv(state.staffTimeLogs)
                                    val res = AttendanceCsvExporter.shareCsvFile(
                                        context,
                                        "myliberty_staff_timecards",
                                        csv,
                                        "Share Staff Timecards CSV"
                                    )
                                    exportStatus = if (res.isSuccess) {
                                        "Opened share sheet for Staff Timecards CSV (${state.staffTimeLogs.size} rows)."
                                    } else {
                                        "Export failed: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Timecards CSV")
                            }
                        }
                    }
                    exportStatus?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Parent Digital Excuse Note Submission (for verified linked Parents)
        if (user.linkedStudentIds.isNotEmpty()) {
            val linkedChildren = state.demoUsers.filter { it.uid in user.linkedStudentIds }
            var selectedChildUid by remember(linkedChildren) {
                mutableStateOf(linkedChildren.firstOrNull()?.uid ?: user.linkedStudentIds.first())
            }
            var excuseDate by remember { mutableStateOf(WitaClock.todayYmd()) }
            var excuseReason by remember { mutableStateOf("") }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Submit Absence / Excuse Note (Parent)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (linkedChildren.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            linkedChildren.forEach { child ->
                                FilterChip(
                                    selected = selectedChildUid == child.uid,
                                    onClick = { selectedChildUid = child.uid },
                                    label = { Text(child.displayName) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = excuseDate,
                        onValueChange = { excuseDate = it },
                        label = { Text("Date (YYYY-MM-DD, WITA)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = excuseReason,
                        onValueChange = { excuseReason = it },
                        label = { Text("Reason (e.g. Clinic visit / family matter)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (excuseReason.isNotBlank()) {
                                onSubmitExcuseNote(selectedChildUid, excuseDate, excuseReason)
                                excuseReason = ""
                            }
                        },
                        enabled = excuseReason.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send Excuse Note for Admin Approval")
                    }
                }
            }
        }

        // Digital Excuse Notes Queue (visible to Parents for their own notes, and Owner / Operational Admin for approvals)
        val visibleExcuses = when {
            activeRole.canManageDirectory || activeRole.canEditOrReviewAttendance -> state.excuseRequests
            user.linkedStudentIds.isNotEmpty() -> state.excuseRequests.filter { it.parentUid == user.uid }
            else -> emptyList()
        }
        if (visibleExcuses.isNotEmpty()) {
            Text(
                text = if (activeRole.canManageDirectory) "Parent Excuse Notes (Approval Queue)" else "My Submitted Excuse Notes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            visibleExcuses.forEach { req ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(req.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = req.status.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when (req.status) {
                                    ExcuseStatus.APPROVED -> MaterialTheme.colorScheme.primary
                                    ExcuseStatus.REJECTED -> MaterialTheme.colorScheme.error
                                    ExcuseStatus.PENDING -> MaterialTheme.colorScheme.secondary
                                }
                            )
                        }
                        Text("${req.date} · By ${req.parentName}", style = MaterialTheme.typography.bodySmall)
                        Text("\"${req.reason}\"", style = MaterialTheme.typography.bodyMedium)
                        req.reviewedByName?.let {
                            Text(
                                text = "Reviewed by $it",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeRole.canManageDirectory && req.status == ExcuseStatus.PENDING) {
                            if (req.parentUid == user.uid) {
                                Text(
                                    text = "Self-approval blocked — another admin must review your own child's excuse.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onReviewExcuseNote(req.id, true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Approve")
                                    }
                                    OutlinedButton(
                                        onClick = { onReviewExcuseNote(req.id, false) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Reject")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 1: Staff Timecards (shown for employees & ops/executives)
        if (user.isEmployee) {
            val visibleLogs = if (activeRole.canEditOrReviewAttendance) {
                state.staffTimeLogs
            } else {
                state.staffTimeLogs.filter { it.staffUid == user.uid }
            }

            HorizontalDivider()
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
