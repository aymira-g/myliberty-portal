package com.myliberty.portal.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.AttendanceCsvExporter
import com.myliberty.portal.export.PayrollSummaryCalculator
import com.myliberty.portal.export.PunctualityStatus
import com.myliberty.portal.export.ReportPeriod
import com.myliberty.portal.export.StaffPunctualityCalculator
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.StaffTimeLog
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.theme.StatusError
import com.myliberty.portal.ui.theme.StatusErrorContainer
import com.myliberty.portal.ui.theme.StatusSuccess
import com.myliberty.portal.ui.theme.StatusSuccessContainer
import com.myliberty.portal.ui.theme.StatusWarning
import com.myliberty.portal.ui.theme.StatusWarningContainer

private enum class AttendanceSection(val label: String) {
    SUMMARY("Summary"),
    STUDENTS("Students"),
    STAFF("Staff"),
    EXCUSES("Excuses")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    state: PortalUiState,
    onCycleStudentStatus: (String, AttendanceStatus) -> Unit,
    onResolveMissingClockOut: (logId: String, clockOutTime: String, reason: String) -> Unit,
    onSubmitExcuseNote: (studentUid: String, date: String, reason: String) -> Unit,
    onReviewExcuseNote: (requestId: String, approve: Boolean) -> Unit
) {
    val user = state.currentUser ?: return
    val isParentId = user.isParent && !user.isEmployee && state.parentIndonesianMode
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

    val availableSections = remember(
        user.uid,
        user.canReviewStaffTimecards,
        user.canEditStudentAttendance,
        user.canReviewParentExcuses,
        user.canTakeClassRollCall,
        user.isEmployee,
        user.allRoles,
        user.linkedStudentIds
    ) {
        buildList {
            if (user.canReviewStaffTimecards || user.canEditStudentAttendance || user.canTakeClassRollCall) {
                add(AttendanceSection.SUMMARY)
            }
            if (user.canEditStudentAttendance || user.canTakeClassRollCall ||
                UserRole.STUDENT in user.allRoles || user.linkedStudentIds.isNotEmpty()
            ) {
                add(AttendanceSection.STUDENTS)
            }
            if (user.isEmployee) {
                add(AttendanceSection.STAFF)
            }
            if (user.linkedStudentIds.isNotEmpty() || user.canReviewParentExcuses || user.canEditStudentAttendance) {
                add(AttendanceSection.EXCUSES)
            }
        }
    }

    var selectedSection by remember(user.uid, availableSections) {
        mutableStateOf(availableSections.first())
    }
    if (selectedSection !in availableSections) {
        selectedSection = availableSections.first()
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

    val cardShape = RoundedCornerShape(18.dp)
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (isParentId) "Kehadiran & Surat Izin" else "Attendance & Payroll",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isParentId) {
                    "Pantau kehadiran anak & kirim surat izin (Gorontalo WITA)"
                } else {
                    "${user.rolesSummary} · ${selectedPeriod.label} (Gorontalo WITA)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (availableSections.size > 1) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("attendance_section_tabs")
            ) {
                availableSections.forEachIndexed { index, section ->
                    val tabLabel = if (isParentId) {
                        when (section) {
                            AttendanceSection.STUDENTS -> "Kehadiran"
                            AttendanceSection.EXCUSES -> "Surat Izin"
                            else -> section.label
                        }
                    } else {
                        section.label
                    }
                    SegmentedButton(
                        selected = selectedSection == section,
                        onClick = { selectedSection = section },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = availableSections.size
                        ),
                        label = {
                            Text(
                                text = tabLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }
        }

        when (selectedSection) {
            AttendanceSection.SUMMARY -> {
                // Weekly / Monthly Attendance & Staff Hours Summary (Operational, Academic, and Executive staff)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    border = cardBorder,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Weekly / Monthly Summary & Payroll",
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

                        val punctualitySummary = remember(periodSummary.filteredStaffLogs, state.timetable) {
                            StaffPunctualityCalculator.summarize(periodSummary.filteredStaffLogs, state.timetable)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LibertyMetricCard(
                                label = "Staff Hours",
                                value = PayrollSummaryCalculator.formatHours(periodSummary.totalStaffMinutes),
                                caption = "${periodSummary.filteredStaffLogs.size} shift logs · ${punctualitySummary.onTimeRatePercent}% on time",
                                icon = Icons.Filled.Schedule,
                                modifier = Modifier.weight(1f)
                            )
                            LibertyMetricCard(
                                label = "Missing Out",
                                value = periodSummary.totalMissingClockOuts.toString(),
                                caption = if (periodSummary.totalMissingClockOuts > 0) "Needs admin fix" else "All shifts complete",
                                isAlert = periodSummary.totalMissingClockOuts > 0,
                                icon = Icons.Filled.WarningAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (user.canEditStudentAttendance || user.canTakeClassRollCall) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LibertyMetricCard(
                                    label = "Student Rate",
                                    value = "${periodSummary.studentAttendanceRatePercent}%",
                                    caption = "${periodSummary.studentPresentCount} Present · ${periodSummary.studentLateCount} Late",
                                    icon = Icons.Filled.HowToReg,
                                    modifier = Modifier.weight(1f)
                                )
                                LibertyMetricCard(
                                    label = "Absent / Excused",
                                    value = "${periodSummary.studentAbsentCount} / ${periodSummary.studentExcusedCount}",
                                    caption = "${periodSummary.filteredStudentRecords.size} total check-ins",
                                    icon = Icons.Filled.EventBusy,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (user.canEditOrReviewAttendance && periodSummary.staffPayrollRows.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_payroll_csv_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export ${selectedPeriod.label} Payroll CSV")
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (user.canEditStudentAttendance || user.canTakeClassRollCall) {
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
                            }
                            if (user.canReviewStaffTimecards) {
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

            AttendanceSection.STUDENTS -> {
                var studentSearchQuery by remember { mutableStateOf("") }
                val linkedChildUids = remember(user, state.demoUsers) {
                    user.resolvedLinkedStudentUids(state.demoUsers)
                }
                val instructorStudentUids = remember(user, state.timetable, state.demoUsers) {
                    if (user.canEditStudentAttendance || !user.canTakeClassRollCall) emptySet()
                    else {
                        val myBatches = state.timetable.filter { it.status.isActiveBatch && it.isTaughtBy(user) }
                        state.demoUsers
                            .filter { stu -> myBatches.any { it.includesStudent(stu) } }
                            .flatMap { stu -> listOfNotNull(stu.uid, stu.claimedFromUid) }
                            .toSet()
                    }
                }
                val baseStudents = when {
                    user.canTakeClassRollCall || user.canEditStudentAttendance -> periodSummary.filteredStudentRecords
                    linkedChildUids.isNotEmpty() -> state.studentAttendance.filter { it.studentUid in linkedChildUids }
                    else -> state.studentAttendance.filter { user.matchesUid(it.studentUid) }
                }
                val visibleStudents = remember(baseStudents, studentSearchQuery) {
                    val q = studentSearchQuery.trim().lowercase()
                    if (q.isBlank()) baseStudents
                    else baseStudents.filter { rec ->
                        rec.studentName.lowercase().contains(q) ||
                            rec.className.lowercase().contains(q) ||
                            rec.date.contains(q)
                    }
                }

                Text(
                    text = when {
                        user.canEditStudentAttendance -> "Student Attendance (Tap status chip to update)"
                        user.canTakeClassRollCall -> "Student Attendance (Tap your own class students to update)"
                        isParentId -> "Riwayat Kehadiran Anak"
                        else -> "Student Attendance History"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                if (user.canTakeClassRollCall || user.canEditStudentAttendance) {
                    LibertySearchField(
                        value = studentSearchQuery,
                        onValueChange = { studentSearchQuery = it },
                        placeholder = "Search student name, class, or date..."
                    )
                }

                if (visibleStudents.isEmpty()) {
                    LibertyEmptyStateCard(
                        icon = Icons.Filled.HowToReg,
                        title = if (isParentId) "Belum ada catatan kehadiran" else "No student attendance records yet",
                        subtitle = if (isParentId) {
                            "Hasil scan Kiosk dan absensi kelas akan tampil di sini."
                        } else {
                            "Student Kiosk scans and Classroom Roll Call entries will appear here."
                        }
                    )
                } else {
                    visibleStudents.forEach { rec ->
                        val canEditThisRecord = user.canEditStudentAttendance ||
                            (user.canTakeClassRollCall && rec.studentUid in instructorStudentUids)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = cardShape,
                            border = cardBorder,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(rec.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(rec.className, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "${rec.date} · ${rec.scope.label} · ${rec.timeLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canEditThisRecord) {
                                    AssistChip(
                                        onClick = { onCycleStudentStatus(rec.id, rec.status) },
                                        label = { Text(rec.status.label) }
                                    )
                                } else {
                                    val (badgeBg, badgeFg) = when (rec.status) {
                                        AttendanceStatus.PRESENT -> StatusSuccessContainer to StatusSuccess
                                        AttendanceStatus.LATE -> StatusWarningContainer to StatusWarning
                                        AttendanceStatus.ABSENT -> StatusErrorContainer to StatusError
                                        AttendanceStatus.EXCUSED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                    LibertyStatusBadge(
                                        text = rec.status.label,
                                        containerColor = badgeBg,
                                        contentColor = badgeFg
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AttendanceSection.STAFF -> {
                val visibleLogs = if (user.canEditOrReviewAttendance) {
                    periodSummary.filteredStaffLogs
                } else {
                    state.staffTimeLogs.filter { user.matchesUid(it.staffUid) }
                }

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
                    LibertyEmptyStateCard(
                        icon = Icons.Filled.Schedule,
                        title = "No timecard punches yet",
                        subtitle = "Scan your badge at the Front Office Kiosk to record Clock-In and Clock-Out."
                    )
                } else {
                    visibleLogs.forEach { log ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = cardShape,
                            border = if (log.isMissingClockOut) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                            } else {
                                cardBorder
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (log.isMissingClockOut) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val punctuality = remember(log, state.timetable) {
                                    StaffPunctualityCalculator.evaluateTimeLog(log, state.timetable)
                                }
                                val cardContentColor = if (log.isMissingClockOut) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = log.staffName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cardContentColor
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (punctuality.status != PunctualityStatus.UNKNOWN) {
                                            LibertyStatusBadge(
                                                text = punctuality.badgeLabel,
                                                containerColor = if (punctuality.status == PunctualityStatus.ON_TIME) StatusSuccessContainer else StatusWarningContainer,
                                                contentColor = if (punctuality.status == PunctualityStatus.ON_TIME) StatusSuccess else StatusWarning
                                            )
                                        }
                                        LibertyStatusBadge(
                                            text = if (log.isMissingClockOut) "Missing Out" else log.date,
                                            containerColor = if (log.isMissingClockOut) StatusErrorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = if (log.isMissingClockOut) StatusError else MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                                Text(
                                    text = "${log.roleLabel} · ${log.branch.displayName} · ${log.date}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cardContentColor
                                )
                                Text(
                                    text = "In: ${log.clockInTime}  |  Out: ${log.clockOutTime ?: "Not clocked out"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = cardContentColor
                                )
                                if (log.isMissingClockOut) {
                                    Text(
                                        text = "Incomplete — Missing Clock-Out (Needs Admin Review)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (user.canEditOrReviewAttendance) {
                                        if (user.matchesUid(log.staffUid)) {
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

                // Pure HR Operational Admin does not view Parent Excuses, so surface the Append-Only Audit Log here
                if (user.canReviewStaffTimecards && AttendanceSection.EXCUSES !in availableSections) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Change History (Append-Only Audit Log)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (state.auditLogs.isEmpty()) {
                        LibertyEmptyStateCard(
                            icon = Icons.Filled.History,
                            title = "No audit entries yet",
                            subtitle = "Every HR edit, timecard fix, and approval is permanently logged here."
                        )
                    } else {
                        state.auditLogs.forEach { entry ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                border = cardBorder,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(entry.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(entry.detail, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "${entry.timestampLabel} · ${entry.actorName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AttendanceSection.EXCUSES -> {
                // Parent Digital Excuse Note Submission (for verified linked Parents)
                if (user.linkedStudentIds.isNotEmpty()) {
                    val linkedChildren = state.demoUsers.filter { user.isLinkedToStudent(it) }
                    var selectedChildUid by remember(linkedChildren) {
                        mutableStateOf(linkedChildren.firstOrNull()?.uid ?: user.linkedStudentIds.first())
                    }
                    var excuseDate by remember { mutableStateOf(WitaClock.todayYmd()) }
                    var excuseReason by remember { mutableStateOf("") }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape,
                        border = cardBorder,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isParentId) "Kirim Surat Izin / Tidak Hadir" else "Submit Absence / Excuse Note (Parent)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (linkedChildren.isNotEmpty()) {
                                val selectedChild = linkedChildren.firstOrNull { it.uid == selectedChildUid } ?: linkedChildren.first()
                                LibertyDropdown(
                                    label = if (isParentId) "Anak / Siswa" else "Student / Child",
                                    selectedText = selectedChild.displayName,
                                    options = linkedChildren,
                                    optionLabel = { it.displayName },
                                    onSelect = { selectedChildUid = it.uid }
                                )
                            }
                            val excuseDateValid = WitaClock.isValidYmd(excuseDate)
                            OutlinedTextField(
                                value = excuseDate,
                                onValueChange = { excuseDate = it },
                                label = { Text(if (isParentId) "Tanggal (YYYY-MM-DD, WITA)" else "Date (YYYY-MM-DD, WITA)") },
                                isError = !excuseDateValid,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!excuseDateValid) {
                                Text(
                                    text = if (isParentId) {
                                        "Gunakan tanggal kalender valid (YYYY-MM-DD, mis. 2026-12-08)."
                                    } else {
                                        "Please enter a valid calendar date (YYYY-MM-DD, e.g. 2026-12-08)."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            OutlinedTextField(
                                value = excuseReason,
                                onValueChange = { excuseReason = it },
                                label = {
                                    Text(
                                        if (isParentId) {
                                            "Alasan (mis. Periksa ke dokter / acara keluarga)"
                                        } else {
                                            "Reason (e.g. Clinic visit / family matter)"
                                        }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (excuseDateValid && excuseReason.isNotBlank()) {
                                        onSubmitExcuseNote(selectedChildUid, excuseDate.trim(), excuseReason)
                                        excuseReason = ""
                                    }
                                },
                                enabled = excuseDateValid && excuseReason.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isParentId) "Kirim Surat Izin ke Admin" else "Send Excuse Note for Admin Approval")
                            }
                        }
                    }
                }

                // Digital Excuse Notes Queue (branch-scoped for student-facing staff, own submissions for parents)
                val visibleExcuses = when {
                    user.canReviewParentExcuses || user.canEditStudentAttendance -> state.excuseRequests.filter { req ->
                        (user.canViewAllBranches || req.branch in user.allBranches) &&
                            (selectedBranchFilter == null || req.branch == selectedBranchFilter)
                    }
                    user.linkedStudentIds.isNotEmpty() -> state.excuseRequests.filter { user.matchesUid(it.parentUid) }
                    else -> emptyList()
                }
                Text(
                    text = when {
                        user.canReviewParentExcuses -> "Parent Excuse Notes (Approval Queue)"
                        user.canEditStudentAttendance -> "Parent Excuse Notes (Branch Overview)"
                        isParentId -> "Riwayat Surat Izin Saya"
                        else -> "My Submitted Excuse Notes"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (visibleExcuses.isEmpty()) {
                    LibertyEmptyStateCard(
                        icon = Icons.Filled.MailOutline,
                        title = if (isParentId) "Belum ada surat izin" else "No excuse notes right now",
                        subtitle = if (isParentId) {
                            "Surat izin ketidakhadiran yang Anda kirim akan tampil di sini."
                        } else {
                            "Parent absence notes submitted for review will appear here."
                        }
                    )
                } else {
                    visibleExcuses.forEach { req ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = cardShape,
                            border = cardBorder,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(req.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val (badgeBg, badgeFg) = when (req.status) {
                                        ExcuseStatus.APPROVED -> StatusSuccessContainer to StatusSuccess
                                        ExcuseStatus.REJECTED -> StatusErrorContainer to StatusError
                                        ExcuseStatus.PENDING -> StatusWarningContainer to StatusWarning
                                    }
                                    LibertyStatusBadge(
                                        text = req.status.label,
                                        containerColor = badgeBg,
                                        contentColor = badgeFg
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
                                if (user.canReviewParentExcuses && req.status == ExcuseStatus.PENDING) {
                                    if (user.matchesUid(req.parentUid)) {
                                        Text(
                                            text = "Self-approval blocked — another authorized leader must review your own child's excuse.",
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

                // Append-Only Audit Log (for Operational & Executive roles)
                if (user.canEditOrReviewAttendance) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Change History (Append-Only Audit Log)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (state.auditLogs.isEmpty()) {
                        LibertyEmptyStateCard(
                            icon = Icons.Filled.History,
                            title = "No audit entries yet",
                            subtitle = "Every admin edit, timecard fix, and approval is permanently logged here."
                        )
                    } else {
                        state.auditLogs.forEach { entry ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                border = cardBorder,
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
                        !log.clockInTime.equals("Missing", ignoreCase = true) && previewMinutes <= 0L ->
                            validationError = "Clock-Out time must be after Clock-In (${log.clockInTime})."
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
