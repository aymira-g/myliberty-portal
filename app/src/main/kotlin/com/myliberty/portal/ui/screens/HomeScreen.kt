package com.myliberty.portal.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.StudentProgressAnalyzer
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.PortalTab
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyHeroBanner
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertyQuickActionTile
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.theme.LibertyDarkWhite

/**
 * Single Unified Multi-Role Dashboard.
 * Combines all capabilities across all of the user's roles simultaneously —
 * no role switcher required.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: PortalUiState,
    onNavigateTab: (PortalTab) -> Unit,
    onLaunchKiosk: () -> Unit,
    onOpenInstructorAi: () -> Unit,
    onOpenStudentIntake: () -> Unit,
    onOpenTuition: () -> Unit,
    onOpenProgress: () -> Unit,
    onPostAnnouncement: (title: String, body: String, branchId: String, pinned: Boolean) -> Unit,
    onDeleteAnnouncement: (announcementId: String) -> Unit
) {
    val user = state.currentUser ?: return
    val primaryBranch = user.primaryBranch
    val missingClockOuts = state.staffTimeLogs.count { it.isMissingClockOut }
    val linkedChildren = state.demoUsers.filter { it.uid in user.linkedStudentIds }
    val userBranchIds = remember(user) { user.allBranches.map { it.id } }
    val visibleAnnouncements = remember(state.announcements, user) {
        state.announcements
            .filter { ann ->
                user.canViewAllBranches || ann.branchId == "all" || ann.branchId in userBranchIds
            }
            .sortedByDescending { it.pinned }
    }
    var showPostNoticeDialog by remember { mutableStateOf(false) }
    var pendingDeleteNotice by remember { mutableStateOf<BranchAnnouncement?>(null) }

    if (showPostNoticeDialog) {
        PostAnnouncementDialog(
            isOwner = user.isOwner,
            assignedBranches = user.allBranches,
            onDismiss = { showPostNoticeDialog = false },
            onPost = { title, body, branchId, pinned ->
                onPostAnnouncement(title, body, branchId, pinned)
                showPostNoticeDialog = false
            }
        )
    }

    pendingDeleteNotice?.let { notice ->
        AlertDialog(
            onDismissRequest = { pendingDeleteNotice = null },
            title = { Text("Remove Notice?") },
            text = { Text("Remove '${notice.title}' from the Home Notice Board?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAnnouncement(notice.id)
                        pendingDeleteNotice = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteNotice = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Unified Hero Banner showing ALL of the user's roles at once
        LibertyHeroBanner(
            badgeText = if (user.canViewAllBranches) {
                "ALL 6 GORONTALO BRANCHES"
            } else {
                "${primaryBranch.displayName.uppercase()} BRANCH"
            },
            title = "Welcome, ${user.displayName}",
            subtitle = if (user.allRoles.size > 1) {
                "Unified Dashboard · All ${user.allRoles.size} roles active at once"
            } else {
                user.rolesSummary
            },
            extraContent = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    user.assignments.map { it.role.displayName }.distinct().forEach { roleName ->
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = roleName,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
                if (user.studentDivision != null) {
                    val studentInfo = buildString {
                        append(user.studentDivision.displayName)
                        user.ageGroup?.let { append(" · ${it.displayName} (${it.ageOrGradeHint})") }
                        user.academicLevel?.let { append(" · Level: ${it.displayName}") }
                    }
                    Text(
                        text = studentInfo,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LibertyDarkWhite
                    )
                }
            }
        )

        // Primary Icon-Led Quick Action Tiles
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LibertyQuickActionTile(
                title = "My Badge QR",
                subtitle = "Show digital ID",
                icon = Icons.Filled.QrCode2,
                highlighted = true,
                onClick = { onNavigateTab(PortalTab.ID_KIOSK) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_badge_qr_tile")
            )
            if (user.canOperateKiosk) {
                LibertyQuickActionTile(
                    title = "Open Kiosk",
                    subtitle = "Scan staff & students",
                    icon = Icons.Filled.QrCodeScanner,
                    onClick = onLaunchKiosk,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_open_kiosk_tile")
                )
            } else {
                LibertyQuickActionTile(
                    title = "Timetable",
                    subtitle = "Mon–Sat classes",
                    icon = Icons.Filled.CalendarMonth,
                    onClick = { onNavigateTab(PortalTab.TIMETABLE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_timetable_tile")
                )
            }
        }

        // Student Intake & Admissions Shortcut Card (for Front Office, Marketing, Ops & Owner)
        if (user.canAccessStudentIntake) {
            val pendingIntakeCount = state.studentApplications.count { app ->
                app.status == ApplicationStatus.PENDING && (user.canViewAllBranches || app.branch in user.allBranches)
            }
            Card(
                onClick = onOpenStudentIntake,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Student Intake & Admissions",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Log walk-in inquiries, message parents on WhatsApp & enroll students.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    LibertyStatusBadge(
                        text = "$pendingIntakeCount Pending",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                }
            }
        }

        // Tuition Payments & Digital Receipts Card (Owner, Executives, Front Office, Parents, Students — Operational Admin excluded!)
        val canSeeTuitionCard = user.canViewTuitionDashboard || user.isParent || (UserRole.STUDENT in user.allRoles)
        if (canSeeTuitionCard) {
            Card(
                onClick = onOpenTuition,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Tuition & Digital Receipts",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (user.canManageTuition) {
                                "Record Cash / Transfer / QRIS payments & send WhatsApp receipts."
                            } else {
                                "View official MyLiberty electronic payment receipts."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LibertyStatusBadge(
                        text = if (user.canManageTuition) "Manage" else "Receipts",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Academic Progress & At-Risk Alerts Card (Instructors, Leaders, Executives, Parents, Students)
        if (user.canOpenProgressReports) {
            val atRiskCount = remember(state.demoUsers, state.studentAttendance, state.progressReports, user) {
                if (!user.canViewAtRiskAlerts) 0
                else {
                    val scopedStudents = state.demoUsers.filter { u ->
                        u.badgeActive && UserRole.STUDENT in u.allRoles &&
                            (user.hasProvinceWideAcademicScope || u.primaryBranch in user.allBranches)
                    }
                    StudentProgressAnalyzer.evaluateAtRiskStudents(
                        users = scopedStudents,
                        attendanceRecords = state.studentAttendance,
                        progressReports = state.progressReports,
                        todayYmd = WitaClock.todayYmd()
                    ).size
                }
            }
            Card(
                onClick = onOpenProgress,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (user.canViewAtRiskAlerts) "Academic Progress & At-Risk Alerts" else "Academic Progress Reports",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = when {
                                user.canRecordProgressReport -> "Log Speaking, Listening, Reading & Writing scores and follow up on At-Risk students."
                                user.canViewAtRiskAlerts -> "Review branch academic scores and automatic At-Risk student alerts."
                                else -> "View Speaking, Listening, Reading & Writing reports and instructor feedback."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LibertyStatusBadge(
                        text = when {
                            user.canViewAtRiskAlerts && atRiskCount > 0 -> "$atRiskCount At-Risk"
                            user.canRecordProgressReport -> "Evaluate"
                            else -> "Reports"
                        },
                        containerColor = if (user.canViewAtRiskAlerts && atRiskCount > 0) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (user.canViewAtRiskAlerts && atRiskCount > 0) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                }
            }
        }

        // Branch Announcements / Notice Board (Owner & Front Office can post/remove)
        if (visibleAnnouncements.isNotEmpty() || user.canPostAnnouncements) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notice Board",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (user.canPostAnnouncements) {
                                    "Owner & Front Office announcements"
                                } else {
                                    "Updates for ${primaryBranch.displayName}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (user.canPostAnnouncements) {
                            OutlinedButton(onClick = { showPostNoticeDialog = true }) {
                                Text("+ Post Notice")
                            }
                        }
                    }

                    if (visibleAnnouncements.isEmpty()) {
                        LibertyEmptyStateCard(
                            icon = Icons.Filled.Campaign,
                            title = "No notices posted yet",
                            subtitle = "Tap '+ Post Notice' above to share an update with your branch."
                        )
                    } else {
                        visibleAnnouncements.forEachIndexed { idx, ann ->
                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            val canDeleteThis = user.isOwner ||
                                (user.canPostAnnouncements && ann.branchId != "all" && ann.branchId in userBranchIds)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (ann.pinned) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = ann.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (ann.pinned) {
                                            LibertyStatusBadge(
                                                text = "Pinned",
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                    Text(
                                        text = ann.body,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${ann.branchLabel} · ${ann.authorName} · ${ann.createdAtLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (canDeleteThis) {
                                            TextButton(onClick = { pendingDeleteNotice = ann }) {
                                                Text("Remove")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Teaching Capability Section (shown whenever any of the user's roles is Instructor / Leader / Executive)
        if (user.canUseInstructorAi) {
            Card(
                onClick = onOpenInstructorAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_instructor_ai_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Instructor AI Helper",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "Generate 5-minute class warmups (Warrior → Epic & Kids) or summarize today's attendance.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Family / Parent Capability Section (shown whenever the user has linked children)
        if (user.isParent && linkedChildren.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "My Children (Parent View)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    linkedChildren.forEach { child ->
                        val childDetail = buildString {
                            append(child.studentDivision?.displayName ?: "Student")
                            child.ageGroup?.let { append(" · ${it.displayName}") }
                            child.academicLevel?.let { append(" · ${it.displayName}") }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(child.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(childDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = { onNavigateTab(PortalTab.ATTENDANCE) }) {
                                Text("Excuse Note")
                            }
                        }
                    }
                }
            }
        }

        // Operations / Academic Metrics Section
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LibertyMetricCard(
                label = "Student Check-ins",
                value = "${state.studentAttendance.size}",
                caption = primaryBranch.displayName,
                icon = Icons.Filled.HowToReg,
                modifier = Modifier.weight(1f)
            )
            LibertyMetricCard(
                label = "Staff Timecards",
                value = "${state.staffTimeLogs.size}",
                caption = if (missingClockOuts > 0) "$missingClockOuts missing out" else "All complete",
                isAlert = missingClockOuts > 0,
                icon = Icons.Filled.Schedule,
                modifier = Modifier.weight(1f)
            )
        }

        // All 6 Equal Gorontalo Branches overview for Owner / Executives
        if (user.canViewAllBranches) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Gorontalo Branch Rollout Status",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Branch.entries.forEach { branch ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(branch.displayName, style = MaterialTheme.typography.bodyMedium)
                            LibertyStatusBadge(
                                text = if (branch.isPilot) "V1 Pilot Live" else "Ready for V2",
                                containerColor = if (branch.isPilot) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (branch.isPilot) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class NoticeBranchOption(
    val branchId: String,
    val label: String
)

@Composable
private fun PostAnnouncementDialog(
    isOwner: Boolean,
    assignedBranches: List<Branch>,
    onDismiss: () -> Unit,
    onPost: (title: String, body: String, branchId: String, pinned: Boolean) -> Unit
) {
    val branchOptions = remember(isOwner, assignedBranches) {
        val list = mutableListOf<NoticeBranchOption>()
        if (isOwner) {
            list.add(NoticeBranchOption("all", "All 6 Gorontalo Branches"))
            Branch.entries.forEach { b -> list.add(NoticeBranchOption(b.id, b.displayName)) }
        } else {
            assignedBranches.forEach { b -> list.add(NoticeBranchOption(b.id, b.displayName)) }
        }
        list
    }
    var selectedBranch by remember(branchOptions) { mutableStateOf(branchOptions.first()) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Branch Notice") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LibertyDropdown(
                    label = "Target Branch",
                    selectedText = selectedBranch.label,
                    options = branchOptions,
                    optionLabel = { it.label },
                    onSelect = { selectedBranch = it }
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = { Text("Notice Title (e.g. Exam Week Schedule)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = {
                        body = it
                        validationError = null
                    },
                    label = { Text("Message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                    Text("Pin this notice to the top", style = MaterialTheme.typography.bodySmall)
                }
                validationError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        title.trim().isEmpty() -> validationError = "Please enter a Notice Title."
                        body.trim().isEmpty() -> validationError = "Please enter a Message."
                        else -> onPost(title.trim(), body.trim(), selectedBranch.branchId, pinned)
                    }
                }
            ) {
                Text("Post Notice")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
