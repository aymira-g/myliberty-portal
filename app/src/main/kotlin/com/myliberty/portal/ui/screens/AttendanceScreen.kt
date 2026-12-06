package com.myliberty.portal.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import com.myliberty.portal.export.PayrollSummaryCalculator
import com.myliberty.portal.export.ReportPeriod
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyMetricCard

@Composable
fun AttendanceScreen(
    state: PortalUiState,
    onCycleStudentStatus: (String, AttendanceStatus) -> Unit,
    onResolveMissingClockOut: (logId: String, clockOutTime: String, reason: String) -> Unit,
    onSubmitExcuseNote: (studentUid: String, date: String, reason: String) -> Unit,
    onReviewExcuseNote: (requestId: String, approve: Boolean) -> Unit
) {
    val user = state.currentUser ?: return
    val context = LocalContext.current
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.THIS_MONTH) }
    var pendingClockOutLog by remember { mutableStateOf<StaffTimeLog?>(null) }

    pendingClockOutLog?.let { log ->
        FixClockOutDialog(
            log = log,
            onDismiss = { pendingClockOutLog = null },
            onConfirm = { timeInput, reason ->
                onResolveMissingClockOut(log.id, timeInput, reason)
                pendingClockOutLog = null
            }
        )
    }
    var selectedBranchFilter by remember(user.uid) {
        mutableStateOf<Branch?>(if (user.canViewAllBranches) null else user.primaryBranch)
    }

    val branchFilterOptions = remember(user.uid, user.canViewAllBranches) {
        if (user.canViewAllBranches) {
            listOf<Branch?>(null) + Branch.entries
        } else {
            user.allBranches.map { it as Branch? }
        }
    }

    val periodSummary = remember(
        selectedPeriod,
        selectedBranchFilter,
        state.studentAttendance,
        state.staffTimeLogs
    ) {
        PayrollSummaryCalculator.summarize(
            period = selectedPeriod,
            branchFilter = selectedBranchFilter,
            studentRecords = state.studentAttendance,
            staffLogs = state.staffTimeLogs
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Attendance · ${user.rolesSummary}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        // Weekly / Monthly Attendance & Staff Hours Summary (for Operational, Academic, and Executive staff)
        if (user.canEditOrReviewAttendance || user.canTakeClassRollCall) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Weekly / Monthly Summary & Payroll Report",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Range: ${periodSummary.dateRangeLabel} (Gorontalo WITA · \$0 on-device calculation)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LibertyDropdown(
                        label = "Report Period",
                        selectedText = selectedPeriod.label,
                        options = ReportPeriod.entries,
                        optionLabel = { it.label },
                        onSelect = { selectedPeriod = it }
                    )

                    if (branchFilterOptions.size > 1) {
                        LibertyDropdown(
                            label = "Branch Scope",
                            selectedText = selectedBranchFilter?.displayName ?: "All 6 Gorontalo Branches",
                            options = branchFilterOptions,
                            optionLabel = { it?.displayName ?: "All 6 Gorontalo Branches" },
                            onSelect = { selectedBranchFilter = it }
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LibertyMetricCard(
                            label = "Staff Hours",
                            value = PayrollSummaryCalculator.formatHours(periodSummary.totalStaffMinutes),
                            caption = "${periodSummary.filteredStaffLogs.size} shift logs",
                            modifier = Modifier.weight(1f)
                        )
                        LibertyMetricCard(
                            label = "Missing Clock-Outs",
                            value = periodSummary.totalMissingClockOuts.toString(),
                            caption = if (periodSummary.totalMissingClockOuts > 0) "Needs admin fix" else "All shifts complete",
                            isAlert = periodSummary.totalMissingClockOuts > 0,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LibertyMetricCard(
                            label = "Student Rate",
                            value = "${periodSummary.studentAttendanceRatePercent}%",
                            caption = "${periodSummary.studentPresentCount} Present · ${periodSummary.studentLateCount} Late",
                            modifier = Modifier.weight(1f)
                        )
                        LibertyMetricCard(
                            label = "Absent / Excused",
                            value = "${periodSummary.studentAbsentCount} / ${periodSummary.studentExcusedCount}",
                            caption = "${periodSummary.filteredStudentRecords.size} total check-ins",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (user.canEditOrReviewAttendance && periodSummary.staffPayrollRows.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Staff Hours Breakdown (${periodSummary.staffPayrollRows.size} staff)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        periodSummary.staffPayrollRows.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(row.staffName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${row.branch.displayName} · ${row.daysWorked} day(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = PayrollSummaryCalculator.formatHours(row.totalMinutes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (row.missingClockOuts > 0) {
                                        Text(
                                            text = "${row.missingClockOuts} missing out",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectedBranchFilter == null && periodSummary.branchSummaries.size > 1) {
                        HorizontalDivider()
                        Text(
                            text = "Per-Branch Breakdown",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        periodSummary.branchSummaries.forEach { b ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(b.branch.displayName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${b.attendanceRatePercent}% students · ${PayrollSummaryCalculator.formatHours(b.staffTotalMinutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    HorizontalDivider()
                    Text(
                        text = "Export to Excel / Google Sheets (.csv)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    if (user.canEditOrReviewAttendance) {
                        Button(
                            onClick = {
                                val csv = AttendanceCsvExporter.buildPayrollSummaryCsv(periodSummary)
                                val res = AttendanceCsvExporter.shareCsvFile(
                                    context,
                                    "myliberty_payroll_summary_${selectedPeriod.fileTag}",
                                    csv,
                                    "Share Payroll & Attendance Summary CSV"
                                )
                                exportStatus = if (res.isSuccess) {
                                    "Opened share sheet for ${selectedPeriod.label} Payroll Summary CSV."
                                } else {
                                    "Export failed: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Export ${selectedPeriod.label} Payroll Summary CSV")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val csv = AttendanceCsvExporter.buildStudentAttendanceCsv(periodSummary.filteredStudentRecords)
                                val res = AttendanceCsvExporter.shareCsvFile(
                                    context,
                                    "myliberty_student_attendance_${selectedPeriod.fileTag}",
                                    csv,
                                    "Share Student Attendance CSV"
                                )
                                exportStatus = if (res.isSuccess) {
                                    "Opened share sheet for Student Attendance CSV (${periodSummary.filteredStudentRecords.size} rows)."
                                } else {
                                    "Export failed: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Students CSV")
                        }
                        if (user.canEditOrReviewAttendance) {
                            OutlinedButton(
                                onClick = {
                                    val csv = AttendanceCsvExporter.buildStaffTimecardsCsv(periodSummary.filteredStaffLogs)
                                    val res = AttendanceCsvExporter.shareCsvFile(
                                        context,
                                        "myliberty_staff_timecards_${selectedPeriod.fileTag}",
                                        csv,
                                        "Share Staff Timecards CSV"
                                    )
                                    exportStatus = if (res.isSuccess) {
                                        "Opened share sheet for Staff Timecards CSV (${periodSummary.filteredStaffLogs.size} rows)."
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
                        val selectedChild = linkedChildren.firstOrNull { it.uid == selectedChildUid } ?: linkedChildren.first()
                        LibertyDropdown(
                            label = "Student / Child",
                            selectedText = selectedChild.displayName,
                            options = linkedChildren,
                            optionLabel = { it.displayName },
                            onSelect = { selectedChildUid = it.uid }
                        )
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
            user.canManageDirectory || user.canEditOrReviewAttendance -> state.excuseRequests
            user.linkedStudentIds.isNotEmpty() -> state.excuseRequests.filter { it.parentUid == user.uid }
            else -> emptyList()
        }
        if (visibleExcuses.isNotEmpty()) {
            Text(
                text = if (user.canManageDirectory) "Parent Excuse Notes (Approval Queue)" else "My Submitted Excuse Notes",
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
                        if (user.canManageDirectory && req.status == ExcuseStatus.PENDING) {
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
            val visibleLogs = if (user.canEditOrReviewAttendance) {
                periodSummary.filteredStaffLogs
            } else {
                state.staffTimeLogs.filter { it.staffUid == user.uid }
            }

            HorizontalDivider()
            Text(
                text = if (user.canEditOrReviewAttendance) {
                    "Staff Timecards (${selectedPeriod.label})"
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
                                if (user.canEditOrReviewAttendance) {
                                    if (log.staffUid == user.uid) {
                                        Text(
                                            text = "Self-approval blocked — another authorized admin must fix your timecard.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else {
                                        Button(onClick = { pendingClockOutLog = log }) {
                                            Text("Fix Clock-Out...")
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
            user.canTakeClassRollCall || user.canEditOrReviewAttendance -> periodSummary.filteredStudentRecords
            user.linkedStudentIds.isNotEmpty() -> state.studentAttendance.filter { it.studentUid in user.linkedStudentIds }
            else -> state.studentAttendance.filter { it.studentUid == user.uid }
        }

        if (visibleStudents.isNotEmpty()) {
            HorizontalDivider()
            Text(
                text = if (user.canTakeClassRollCall) {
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
                                if (user.canTakeClassRollCall) {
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
        if (user.canEditOrReviewAttendance) {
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

@Composable
private fun FixClockOutDialog(
    log: StaffTimeLog,
    onDismiss: () -> Unit,
    onConfirm: (clockOutTime: String, reason: String) -> Unit
) {
    var timeInput by remember(log.id) { mutableStateOf("17:00") }
    var reason by remember(log.id) { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val previewMinutes = PayrollSummaryCalculator.parseWorkedMinutes(log.clockInTime, timeInput)
    val presets = listOf("15:30", "17:00", "18:00", "20:00")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fix Missing Clock-Out") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${log.staffName} · ${log.date}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Clock-In: ${log.clockInTime}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Quick presets (WITA):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = timeInput.trim() == preset,
                            onClick = {
                                timeInput = preset
                                validationError = null
                            },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = timeInput,
                    onValueChange = {
                        timeInput = it
                        validationError = null
                    },
                    label = { Text("Actual Clock-Out Time (24h HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (previewMinutes > 0L) {
                    Text(
                        text = "Calculated Shift for Payroll: ${PayrollSummaryCalculator.formatHours(previewMinutes)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        validationError = null
                    },
                    label = { Text("Reason (e.g. Forgot to scan badge at closing)") },
                    modifier = Modifier.fillMaxWidth()
                )
                validationError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTime = timeInput.trim()
                    val timeRegex = Regex("""^\d{1,2}:\d{2}$""")
                    val parts = cleanTime.split(":")
                    val h = parts.getOrNull(0)?.toIntOrNull()
                    val m = parts.getOrNull(1)?.toIntOrNull()
                    when {
                        !timeRegex.matches(cleanTime) || h == null || m == null || h !in 0..23 || m !in 0..59 ->
                            validationError = "Please enter a valid 24-hour time like 15:30 or 19:00."
                        reason.trim().isEmpty() ->
                            validationError = "Please enter a short reason for the Audit Log."
                        else -> onConfirm(cleanTime, reason.trim())
                    }
                }
            ) {
                Text("Save Clock-Out")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
