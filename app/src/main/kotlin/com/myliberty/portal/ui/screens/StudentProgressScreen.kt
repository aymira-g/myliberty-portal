package com.myliberty.portal.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.StudentProgressAnalyzer
import com.myliberty.portal.model.AtRiskStudentAlert
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.StudentAttendanceRecord
import com.myliberty.portal.model.StudentProgressReport
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyHeroBanner
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar
import com.myliberty.portal.ui.theme.StatusError
import com.myliberty.portal.ui.theme.StatusErrorContainer
import com.myliberty.portal.ui.theme.StatusSuccess
import com.myliberty.portal.ui.theme.StatusSuccessContainer
import com.myliberty.portal.ui.theme.StatusWarning
import com.myliberty.portal.ui.theme.StatusWarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentProgressScreen(
    currentUser: PortalUser,
    allUsers: List<PortalUser>,
    attendanceRecords: List<StudentAttendanceRecord>,
    progressReports: List<StudentProgressReport>,
    parentIndonesianMode: Boolean = false,
    onRecordReport: (
        studentUid: String,
        termLabel: String,
        speaking: Int,
        listening: Int,
        reading: Int,
        writing: Int,
        teacherNote: String
    ) -> Unit,
    onDeleteReport: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val isParentId = currentUser.isParent && !currentUser.isEmployee && parentIndonesianMode
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showRecordDialog by remember { mutableStateOf(false) }
    var deletingReport by remember { mutableStateOf<StudentProgressReport?>(null) }

    val branchFilterOptions = remember(currentUser.uid, currentUser.hasProvinceWideAcademicScope, currentUser.allBranches) {
        when {
            currentUser.hasProvinceWideAcademicScope -> listOf<Branch?>(null) + Branch.entries
            currentUser.canViewAtRiskAlerts && currentUser.allBranches.size > 1 -> listOf<Branch?>(null) + currentUser.allBranches
            else -> emptyList()
        }
    }
    var selectedBranchFilter by remember(currentUser.uid) { mutableStateOf<Branch?>(null) }

    val linkedChildUids = remember(currentUser, allUsers) {
        currentUser.resolvedLinkedStudentUids(allUsers)
    }

    val visibleStudents = remember(allUsers, currentUser, selectedBranchFilter) {
        allUsers.filter { u ->
            u.badgeActive && UserRole.STUDENT in u.allRoles &&
                (selectedBranchFilter == null || u.primaryBranch == selectedBranchFilter) &&
                when {
                    currentUser.hasProvinceWideAcademicScope -> true
                    currentUser.canViewAtRiskAlerts -> u.primaryBranch in currentUser.allBranches
                    currentUser.isParent -> currentUser.isLinkedToStudent(u)
                    else -> currentUser.matchesUid(u.uid)
                }
        }
    }

    val visibleReports = remember(progressReports, currentUser, linkedChildUids, selectedBranchFilter) {
        progressReports.filter { r ->
            (selectedBranchFilter == null || r.branch == selectedBranchFilter) &&
                when {
                    currentUser.hasProvinceWideAcademicScope -> true
                    currentUser.canViewAtRiskAlerts -> r.branch in currentUser.allBranches
                    currentUser.isParent && UserRole.STUDENT in currentUser.allRoles ->
                        currentUser.matchesUid(r.studentUid) || r.studentUid in linkedChildUids
                    currentUser.isParent -> r.studentUid in linkedChildUids
                    else -> currentUser.matchesUid(r.studentUid)
                }
        }
    }

    val atRiskAlerts = remember(visibleStudents, attendanceRecords, visibleReports) {
        if (!currentUser.canViewAtRiskAlerts) emptyList()
        else StudentProgressAnalyzer.evaluateAtRiskStudents(
            users = visibleStudents,
            attendanceRecords = attendanceRecords,
            progressReports = visibleReports,
            todayYmd = WitaClock.todayYmd()
        )
    }

    val filteredReports = remember(visibleReports, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) visibleReports
        else visibleReports.filter {
            it.studentName.lowercase().contains(q) ||
                it.termLabel.lowercase().contains(q) ||
                it.division.displayName.lowercase().contains(q) ||
                it.branch.displayName.lowercase().contains(q)
        }
    }

    val promotionReadyCount = remember(visibleReports) {
        StudentProgressAnalyzer.countPromotionReadyStudents(visibleReports)
    }
    val hitSparkQueryWindow = progressReports.size >= 150 || attendanceRecords.size >= 200

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LibertySubScreenTopBar(
                onBack = onBack,
                backButtonTestTag = "progress_back_button",
                trailingContent = if (currentUser.canRecordProgressReport) {
                    {
                        Button(
                            onClick = { showRecordDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Record Report", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    null
                }
            )
        }

        item {
            LibertyHeroBanner(
                badgeText = selectedBranchFilter?.displayName
                    ?: if (currentUser.hasProvinceWideAcademicScope) "All 6 Gorontalo Branches" else currentUser.primaryBranch.displayName,
                title = if (isParentId) "Rapor & Perkembangan Anak" else "Academic Progress & Alerts",
                subtitle = when {
                    currentUser.canViewAtRiskAlerts -> "4-skill English evaluations (Speaking, Listening, Reading, Writing) and automatic At-Risk student alerts."
                    isParentId -> "Pantau nilai Speaking, Listening, Reading, Writing, catatan guru, dan kesiapan naik level."
                    else -> "Track Speaking, Listening, Reading & Writing scores, teacher feedback, and level promotion readiness."
                }
            )
        }

        if (branchFilterOptions.size > 1) {
            item {
                LibertyDropdown(
                    label = "Branch Scope",
                    selectedText = selectedBranchFilter?.displayName ?: "All 6 Gorontalo Branches",
                    options = branchFilterOptions,
                    optionLabel = { it?.displayName ?: "All 6 Gorontalo Branches" },
                    onSelect = { selectedBranchFilter = it }
                )
            }
        }

        if (hitSparkQueryWindow && currentUser.canViewAtRiskAlerts) {
            item {
                Text(
                    text = "Showing the latest 150 progress reports & 200 attendance check-ins (Spark \$0 quota window).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LibertyMetricCard(
                        label = if (isParentId) "Rapor" else "Reports",
                        value = visibleReports.size.toString(),
                        caption = if (isParentId) "Evaluasi tercatat" else "Logged evaluations",
                        icon = Icons.Rounded.Assessment,
                        onClick = if (currentUser.canViewAtRiskAlerts) { { selectedTab = 0 } } else null,
                        modifier = Modifier.weight(1f)
                    )
                    LibertyMetricCard(
                        label = if (isParentId) "Siap Naik" else "Promo Ready",
                        value = promotionReadyCount.toString(),
                        caption = if (isParentId) "Rata-rata 70%+" else "Latest 70%+ avg",
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (currentUser.canViewAtRiskAlerts) {
                    LibertyMetricCard(
                        label = "At-Risk Students",
                        value = atRiskAlerts.size.toString(),
                        caption = if (atRiskAlerts.isNotEmpty()) {
                            "Tap to review students needing follow-up"
                        } else {
                            "All monitored students on track"
                        },
                        isAlert = atRiskAlerts.isNotEmpty(),
                        icon = Icons.Rounded.WarningAmber,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (currentUser.canViewAtRiskAlerts) {
            item {
                val tabs = listOf(
                    "Reports (${visibleReports.size})",
                    "At-Risk (${atRiskAlerts.size})"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }
        }

        if (selectedTab == 0 || !currentUser.canViewAtRiskAlerts) {
            item {
                LibertySearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search student, term, or division..."
                )
            }

            if (filteredReports.isEmpty()) {
                item {
                    LibertyEmptyStateCard(
                        icon = Icons.Rounded.School,
                        title = if (isParentId) "Belum Ada Rapor" else "No Progress Reports Yet",
                        subtitle = when {
                            currentUser.canRecordProgressReport -> "Tap 'Record Report' above to log Speaking, Listening, Reading & Writing scores."
                            isParentId -> "Rapor perkembangan dari guru akan tampil di sini secara otomatis."
                            else -> "Progress reports recorded by instructors will appear here automatically."
                        }
                    )
                }
            } else {
                items(filteredReports, key = { it.id }) { report ->
                    ProgressReportCard(
                        report = report,
                        isParentId = isParentId,
                        canDelete = currentUser.isOwner,
                        onDelete = { deletingReport = report },
                        onShare = {
                            val text = StudentProgressAnalyzer.buildParentShareMessage(report)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "MyLiberty Progress Report - ${report.studentName}")
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Progress Report"))
                        }
                    )
                }
            }
        } else {
            if (atRiskAlerts.isEmpty()) {
                item {
                    LibertyEmptyStateCard(
                        icon = Icons.Rounded.CheckCircle,
                        title = "No At-Risk Students Flagged",
                        subtitle = "All active students in your scope have healthy attendance (>= 75%) and academic scores (>= 65%)."
                    )
                }
            } else {
                items(atRiskAlerts, key = { it.student.uid }) { alert ->
                    AtRiskAlertCard(alert = alert)
                }
            }
        }
    }

    if (showRecordDialog) {
        RecordProgressReportDialog(
            students = visibleStudents,
            onDismiss = { showRecordDialog = false },
            onSave = { studentUid, term, spk, lis, rdg, wrt, note ->
                onRecordReport(studentUid, term, spk, lis, rdg, wrt, note)
                showRecordDialog = false
            }
        )
    }

    deletingReport?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingReport = null },
            title = { Text("Delete Progress Report?") },
            text = { Text("Remove ${target.studentName}'s ${target.termLabel} report (${target.overallScore}%)? Owner-only deletion will be recorded in the Audit Log.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReport(target.id)
                        deletingReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingReport = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProgressReportCard(
    report: StudentProgressReport,
    isParentId: Boolean = false,
    canDelete: Boolean = false,
    onDelete: () -> Unit = {},
    onShare: () -> Unit
) {
    val isLowScore = report.overallScore < StudentProgressAnalyzer.AT_RISK_SCORE_THRESHOLD
    val (statusLabel, statusBg, statusFg) = when {
        report.promotionReady -> Triple("Promotion Ready", StatusSuccessContainer, StatusSuccess)
        isLowScore -> Triple("Needs Support", StatusErrorContainer, StatusError)
        else -> Triple("Steady Progress", StatusWarningContainer, StatusWarning)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        report.studentName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        buildString {
                            append(report.division.displayName)
                            if (report.academicLevel != null) append(" · ${report.academicLevel.displayName}")
                            append(" · ${report.branch.displayName}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "${report.termLabel} · ${report.createdAtLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${report.overallScore}%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isLowScore) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    LibertyStatusBadge(
                        text = statusLabel,
                        containerColor = statusBg,
                        contentColor = statusFg
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SkillScoreChip("Speaking", report.speakingScore, Modifier.weight(1f))
                SkillScoreChip("Listening", report.listeningScore, Modifier.weight(1f))
                SkillScoreChip("Reading", report.readingScore, Modifier.weight(1f))
                SkillScoreChip("Writing", report.writingScore, Modifier.weight(1f))
            }

            if (report.teacherNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Instructor Note: ${report.teacherNote}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "By ${report.instructorName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete report",
                                tint = StatusError.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onShare,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isParentId) "Bagikan Rapor" else "Share Report", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillScoreChip(label: String, score: Int, modifier: Modifier = Modifier) {
    val barColor = when {
        score >= StudentProgressAnalyzer.PROMOTION_SCORE_THRESHOLD -> StatusSuccess
        score >= StudentProgressAnalyzer.AT_RISK_SCORE_THRESHOLD -> StatusWarning
        else -> StatusError
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "$score",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (score < StudentProgressAnalyzer.AT_RISK_SCORE_THRESHOLD) StatusError else MaterialTheme.colorScheme.onSurface
            )
            LinearProgressIndicator(
                progress = { (score / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
private fun AtRiskAlertCard(alert: AtRiskStudentAlert) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (alert.isHighPriority) StatusError.copy(alpha = 0.65f) else StatusWarning.copy(alpha = 0.55f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        alert.student.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        buildString {
                            append(alert.student.studentDivision?.displayName ?: "Student")
                            if (alert.student.academicLevel != null) append(" · ${alert.student.academicLevel.displayName}")
                            append(" · ${alert.student.primaryBranch.displayName}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LibertyStatusBadge(
                    text = if (alert.isHighPriority) "High Priority" else "Needs Follow-Up",
                    containerColor = if (alert.isHighPriority) StatusErrorContainer else StatusWarningContainer,
                    contentColor = if (alert.isHighPriority) StatusError else StatusWarning
                )
            }

            alert.reasons.forEach { reason ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = StatusError,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(reason, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun RecordProgressReportDialog(
    students: List<PortalUser>,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Int, Int, Int, String) -> Unit
) {
    var selectedStudent by remember { mutableStateOf(students.firstOrNull()) }
    var termLabel by remember { mutableStateOf("Term · ${WitaClock.todayYmd().take(7)}") }
    var speakingText by remember { mutableStateOf("80") }
    var listeningText by remember { mutableStateOf("80") }
    var readingText by remember { mutableStateOf("80") }
    var writingText by remember { mutableStateOf("80") }
    var teacherNote by remember { mutableStateOf("") }

    val spk = speakingText.toIntOrNull()
    val lis = listeningText.toIntOrNull()
    val rdg = readingText.toIntOrNull()
    val wrt = writingText.toIntOrNull()
    val validScores = listOf(spk, lis, rdg, wrt).all { it != null && it in 0..100 }
    val previewOverall = if (validScores) {
        StudentProgressAnalyzer.calculateOverallScore(spk!!, lis!!, rdg!!, wrt!!)
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Student Progress Report", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (students.isEmpty()) {
                    Text(
                        "No active students found in your assigned branch.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusError
                    )
                } else {
                    LibertyDropdown(
                        label = "Student",
                        selectedText = selectedStudent?.let { "${it.displayName} (${it.primaryBranch.displayName})" } ?: "Select student",
                        options = students,
                        optionLabel = { "${it.displayName} (${it.studentDivision?.displayName ?: "Student"})" },
                        onSelect = { selectedStudent = it }
                    )
                }

                OutlinedTextField(
                    value = termLabel,
                    onValueChange = { termLabel = it },
                    label = { Text("Term / Period Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = speakingText,
                        onValueChange = { speakingText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Speaking") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = listeningText,
                        onValueChange = { listeningText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Listening") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = readingText,
                        onValueChange = { readingText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Reading") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = writingText,
                        onValueChange = { writingText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Writing") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!validScores) {
                    Text(
                        text = "All 4 skill scores must be whole numbers between 0 and 100.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError
                    )
                }

                if (previewOverall != null) {
                    val ready = selectedStudent?.studentDivision?.hasAcademicLevels == true &&
                        previewOverall >= StudentProgressAnalyzer.PROMOTION_SCORE_THRESHOLD
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (previewOverall < StudentProgressAnalyzer.AT_RISK_SCORE_THRESHOLD) StatusErrorContainer else StatusSuccessContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = buildString {
                                append("Overall Average: $previewOverall%")
                                if (ready) append(" · Ready for Next Level!")
                                else if (previewOverall < StudentProgressAnalyzer.AT_RISK_SCORE_THRESHOLD) append(" · Flags At-Risk Alert")
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (previewOverall < StudentProgressAnalyzer.AT_RISK_SCORE_THRESHOLD) StatusError else StatusSuccess,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = teacherNote,
                    onValueChange = { teacherNote = it },
                    label = { Text("Instructor Note (visible to Parents)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selectedStudent != null && validScores,
                onClick = {
                    selectedStudent?.let { stu ->
                        onSave(stu.uid, termLabel, spk!!, lis!!, rdg!!, wrt!!, teacherNote)
                    }
                }
            ) {
                Text("Save Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
