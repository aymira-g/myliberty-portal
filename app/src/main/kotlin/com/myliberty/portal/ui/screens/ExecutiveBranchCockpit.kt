package com.myliberty.portal.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.myliberty.portal.export.BranchHealthSnapshot
import com.myliberty.portal.export.ExecutiveBranchMetricsCalculator
import com.myliberty.portal.export.StorageHealthCalculator
import com.myliberty.portal.export.TuitionReceiptFormatter
import com.myliberty.portal.ui.PortalTab
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.theme.StatusError
import com.myliberty.portal.ui.theme.StatusErrorContainer
import com.myliberty.portal.ui.theme.StatusSuccess
import com.myliberty.portal.ui.theme.StatusSuccessContainer
import com.myliberty.portal.ui.theme.StatusWarning
import com.myliberty.portal.ui.theme.StatusWarningContainer

/**
 * Executive Multi-Branch Performance Cockpit.
 * STRICTLY for Owner, Director, and Vice Director (canViewAllBranches) —
 * Operational Leader is explicitly excluded.
 * Shows live side-by-side metrics & 5-second bottleneck radar across all 6 equal Gorontalo branches.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExecutiveBranchCockpit(
    state: PortalUiState,
    onNavigateTab: (PortalTab) -> Unit,
    onOpenStudentIntake: () -> Unit,
    onOpenTuition: () -> Unit,
    onOpenProgress: () -> Unit
) {
    val summary = remember(
        state.demoUsers,
        state.studentAttendance,
        state.staffTimeLogs,
        state.studentApplications,
        state.excuseRequests,
        state.tuitionPayments,
        state.progressReports
    ) {
        ExecutiveBranchMetricsCalculator.calculate(
            users = state.demoUsers,
            studentAttendance = state.studentAttendance,
            staffTimeLogs = state.staffTimeLogs,
            studentApplications = state.studentApplications,
            excuseRequests = state.excuseRequests,
            tuitionPayments = state.tuitionPayments,
            progressReports = state.progressReports,
            todayYmd = WitaClock.todayYmd()
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Executive 6-Branch Cockpit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${summary.totalActiveStudents} active students · ${TuitionReceiptFormatter.formatIdr(summary.totalTuitionCollectedIdr)} collected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LibertyStatusBadge(
                    text = if (summary.totalAlerts == 0) "All Clear" else "${summary.totalAlerts} Alerts",
                    containerColor = if (summary.totalAlerts == 0) StatusSuccessContainer else StatusErrorContainer,
                    contentColor = if (summary.totalAlerts == 0) StatusSuccess else StatusError
                )
            }

            // 5-Second Bottleneck Radar (1-tap jump to resolve)
            if (summary.totalAlerts == 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusSuccessContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "All 6 Gorontalo branches have zero open bottlenecks.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusSuccess
                        )
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (summary.totalMissingClockOuts > 0) {
                        BottleneckChip(
                            label = "${summary.totalMissingClockOuts} Missing Clock-Out",
                            isError = true,
                            onClick = { onNavigateTab(PortalTab.ATTENDANCE) }
                        )
                    }
                    if (summary.totalAtRiskStudents > 0) {
                        BottleneckChip(
                            label = "${summary.totalAtRiskStudents} At-Risk Student",
                            isError = true,
                            onClick = onOpenProgress
                        )
                    }
                    if (summary.totalPendingIntake > 0) {
                        BottleneckChip(
                            label = "${summary.totalPendingIntake} Pending Intake",
                            isError = false,
                            onClick = onOpenStudentIntake
                        )
                    }
                    if (summary.totalTuitionPending > 0) {
                        BottleneckChip(
                            label = "${summary.totalTuitionPending} Partial / Due Tuition",
                            isError = false,
                            onClick = onOpenTuition
                        )
                    }
                    if (summary.totalPendingExcuses > 0) {
                        BottleneckChip(
                            label = "${summary.totalPendingExcuses} Pending Excuse",
                            isError = false,
                            onClick = { onNavigateTab(PortalTab.ATTENDANCE) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Side-by-Side 2-Column Grid for all 6 Equal Gorontalo Branches
            summary.branchSnapshots.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { snap ->
                        ExecutiveBranchCard(
                            snapshot = snap,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Collapsible Spark $0 Storage Health & Year-End Log Archive Card
            val context = LocalContext.current
            var showStorageHealth by remember { mutableStateOf(false) }
            var archiveExportNotice by remember { mutableStateOf<String?>(null) }
            val storageHealth = remember(state) { StorageHealthCalculator.evaluate(state) }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Spark \$0 Storage Health (${storageHealth.totalDocuments} records)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "~${storageHealth.estimatedKb} KB · ${storageHealth.sparkFreeQuotaPercentLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusSuccess
                    )
                }
                TextButton(onClick = { showStorageHealth = !showStorageHealth }) {
                    Text(if (showStorageHealth) "Hide" else "Details")
                }
            }

            if (showStorageHealth) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = storageHealth.breakdownLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = storageHealth.hygieneSummaryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (storageHealth.totalHygieneFlags > 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (storageHealth.totalHygieneFlags > 0) StatusWarning else StatusSuccess
                    )
                    val totalArchivable = storageHealth.archiveEligibleAttendanceCount + storageHealth.archiveEligibleTimecardCount
                    Text(
                        text = if (totalArchivable > 0) {
                            "$totalArchivable log(s) older than 1 year ready for CSV backup (Audit Logs stay permanently protected)."
                        } else {
                            "All loaded logs are within the active 1-year retention window. Audit Logs (${storageHealth.auditLogCount}) are append-only."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val csv = AttendanceCsvExporter.buildStudentAttendanceCsv(state.studentAttendance)
                                val res = AttendanceCsvExporter.shareCsvFile(
                                    context = context,
                                    filePrefix = "myliberty_archive_attendance",
                                    csvContent = csv,
                                    title = "Export Attendance Archive CSV"
                                )
                                archiveExportNotice = if (res.isSuccess) {
                                    "Opened share sheet for Attendance Archive CSV (${state.studentAttendance.size} rows)."
                                } else {
                                    "Export failed: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Backup Attendance", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = {
                                val csv = AttendanceCsvExporter.buildStaffTimecardsCsv(state.staffTimeLogs)
                                val res = AttendanceCsvExporter.shareCsvFile(
                                    context = context,
                                    filePrefix = "myliberty_archive_timecards",
                                    csvContent = csv,
                                    title = "Export Staff Timecards Archive CSV"
                                )
                                archiveExportNotice = if (res.isSuccess) {
                                    "Opened share sheet for Timecards Archive CSV (${state.staffTimeLogs.size} rows)."
                                } else {
                                    "Export failed: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Backup Timecards", style = MaterialTheme.typography.labelSmall) }
                    }
                    archiveExportNotice?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun BottleneckChip(
    label: String,
    isError: Boolean,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (isError) StatusErrorContainer else StatusWarningContainer,
            labelColor = if (isError) StatusError else StatusWarning,
            leadingIconContentColor = if (isError) StatusError else StatusWarning
        ),
        border = null
    )
}

@Composable
private fun ExecutiveBranchCard(
    snapshot: BranchHealthSnapshot,
    modifier: Modifier = Modifier
) {
    val (statusText, statusBg, statusFg) = when {
        snapshot.totalBottlenecks > 0 -> Triple("${snapshot.totalBottlenecks} Action", StatusErrorContainer, StatusError)
        snapshot.hasActivity -> Triple("Healthy", StatusSuccessContainer, StatusSuccess)
        else -> Triple("Ready", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (snapshot.totalBottlenecks > 0) StatusError.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = snapshot.branch.displayName.replace("Kabupaten ", "Kab. "),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
            LibertyStatusBadge(
                text = statusText,
                containerColor = statusBg,
                contentColor = statusFg
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Students: ${snapshot.activeStudents} · Staff: ${snapshot.activeStaff}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Attendance: ${snapshot.attendanceRatePercent?.let { "$it%" } ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (snapshot.tuitionCollectedIdr > 0L) {
                    Text(
                        text = TuitionReceiptFormatter.formatIdr(snapshot.tuitionCollectedIdr),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusSuccess
                    )
                }
                if (snapshot.totalBottlenecks > 0) {
                    val details = buildList {
                        if (snapshot.missingClockOutsCount > 0) add("${snapshot.missingClockOutsCount} clock-out")
                        if (snapshot.pendingIntakeCount > 0) add("${snapshot.pendingIntakeCount} intake")
                        if (snapshot.atRiskStudentsCount > 0) add("${snapshot.atRiskStudentsCount} at-risk")
                        if (snapshot.tuitionPendingCount > 0) add("${snapshot.tuitionPendingCount} due")
                    }.joinToString(" · ")
                    Text(
                        text = details,
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
