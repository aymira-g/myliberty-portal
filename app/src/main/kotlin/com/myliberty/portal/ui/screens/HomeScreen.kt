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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.PortalTab
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyHeroBanner
import com.myliberty.portal.ui.components.LibertyLevelTrack
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertyQuickActionTile
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertyToolTile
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
    onOpenClassManagement: () -> Unit,
    onOpenStaffTasks: () -> Unit,
    onOpenApprovalInbox: () -> Unit = {},
    onToggleParentLanguage: () -> Unit = {},
    onPostAnnouncement: (title: String, body: String, branchId: String, pinned: Boolean) -> Unit,
    onDeleteAnnouncement: (announcementId: String) -> Unit
) {
    val user = state.currentUser ?: return
    val primaryBranch = user.primaryBranch
    val missingClockOuts = state.staffTimeLogs.count { it.isMissingClockOut }
    val linkedChildren = state.demoUsers.filter { user.isLinkedToStudent(it) }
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
                "OVERVIEW · ALL 6 GORONTALO BRANCHES"
            } else {
                "OVERVIEW · ${primaryBranch.displayName.uppercase()}"
            },
            title = "Welcome, ${user.displayName}",
            subtitle = if (user.allRoles.size > 1) {
                "Live Overview · Tap ☰ top-left for all modules"
            } else {
                "${user.rolesSummary} · Tap ☰ top-left for all modules"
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

        // Visual 5-Step Course Level Track (Warrior -> Epic) for Course Students
        if (user.studentDivision?.hasAcademicLevels == true && user.academicLevel != null) {
            LibertyLevelTrack(currentLevel = user.academicLevel)
        }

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

        // Today's Overview Pulse (all full modules live cleanly in the ☰ Pop-Out Sidebar)
        val todayDay = remember { WitaClock.todayTimetableDay() }
        val todayClassCount = remember(state.timetable, user, todayDay) {
            state.timetable.count { entry ->
                entry.status.isActiveBatch &&
                    entry.dayOfWeek.equals(todayDay, ignoreCase = true) &&
                    (user.canViewAllBranches || user.hasProvinceWideAcademicScope || entry.branch in user.allBranches)
            }
        }
        val activeBatchCount = remember(state.timetable, user) {
            state.timetable.count { b ->
                b.status.isActiveBatch && (user.canViewAllBranches || user.hasProvinceWideAcademicScope || b.branch in user.allBranches)
            }
        }
        val pendingIntakeCount = remember(state.studentApplications, user) {
            if (!user.canAccessStudentIntake) 0
            else state.studentApplications.count { app ->
                app.status == ApplicationStatus.PENDING && (user.canViewAllBranches || app.branch in user.allBranches)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LibertyMetricCard(
                label = "Classes Today ($todayDay)",
                value = "$todayClassCount",
                caption = "$activeBatchCount active batches",
                icon = Icons.Filled.CalendarMonth,
                onClick = { onNavigateTab(PortalTab.TIMETABLE) },
                modifier = Modifier.weight(1f)
            )
            if (user.canAccessStudentIntake) {
                LibertyMetricCard(
                    label = "Pending Intake",
                    value = "$pendingIntakeCount",
                    caption = if (pendingIntakeCount > 0) "Awaiting review" else "All caught up",
                    isAlert = pendingIntakeCount > 0,
                    icon = Icons.Filled.PersonAdd,
                    onClick = onOpenStudentIntake,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LibertyMetricCard(
                    label = "Notices",
                    value = "${visibleAnnouncements.size}",
                    caption = primaryBranch.displayName,
                    icon = Icons.Filled.Campaign,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Phase 1 Maker-Checker Approval Inbox / Parent Approved Notices quick card on Overview
        val pendingApprovalsForMe = remember(state.approvalRequests, user) {
            state.approvalRequests.filter { it.canBeReviewedBy(user) }
        }
        val fyiApprovalsForMe = remember(state.approvalRequests, user) {
            state.approvalRequests.filter { it.isNotifiedTo(user) }
        }
        val canSubmitAnyApproval = remember(user) {
            com.myliberty.portal.model.ApprovalRequestType.entries.any { type ->
                val branches = if (user.canViewAllBranches) Branch.entries else user.allBranches
                branches.any { b -> type.canBeSubmittedBy(user, b) }
            }
        }
        if (pendingApprovalsForMe.isNotEmpty() || (user.isParent && fyiApprovalsForMe.isNotEmpty()) || (user.isEmployee && canSubmitAnyApproval)) {
            Card(
                onClick = onOpenApprovalInbox,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (pendingApprovalsForMe.isNotEmpty()) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    }
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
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
                        Text(
                            text = when {
                                pendingApprovalsForMe.isNotEmpty() -> "Approval Inbox (${pendingApprovalsForMe.size} Pending)"
                                user.isParent && !user.isEmployee -> "Approved Notices (${fyiApprovalsForMe.size})"
                                else -> "Maker-Checker Approval Inbox"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (pendingApprovalsForMe.isNotEmpty()) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Text(
                            text = when {
                                pendingApprovalsForMe.isNotEmpty() -> "Tap to review waiting requests (Tuition, Staff & Student changes)"
                                user.isParent && !user.isEmployee -> "View approved tuition & enrollment updates for your child"
                                else -> "Submit or track Tuition, Staff & Student approval requests"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pendingApprovalsForMe.isNotEmpty()) {
                                MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    TextButton(onClick = onOpenApprovalInbox) {
                        Text(if (pendingApprovalsForMe.isNotEmpty()) "Review" else "Open")
                    }
                }
            }
        }

        // Active Staff Tasks & Leader Directives preview on Overview (staff-only)
        val openMyTasks = remember(state.staffTasks, user) {
            if (!user.canViewStaffTasks) emptyList()
            else state.staffTasks
                .filter { !it.completed && it.isAssignedTo(user) }
                .sortedWith(compareByDescending<com.myliberty.portal.model.StaffTask> { it.isPinned }.thenByDescending { it.priority.ordinal })
        }
        if (openMyTasks.isNotEmpty()) {
            Card(
                onClick = onOpenStaffTasks,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tasks & Directives (${openMyTasks.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Assigned to you or your branch",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenStaffTasks) {
                            Text("Open All")
                        }
                    }
                    openMyTasks.take(2).forEach { task ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "• ${task.title}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (task.isPinned) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            LibertyStatusBadge(
                                text = if (task.isPinned) "Pinned" else task.priority.label,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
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

        // Family / Parent Capability Section (shown whenever the user has linked children)
        if (user.isParent && linkedChildren.isNotEmpty()) {
            val useId = state.parentIndonesianMode
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (useId) "Anak Saya (Portal Orang Tua)" else "My Children (Parent View)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = onToggleParentLanguage) {
                            Text(
                                text = if (useId) "ID · Switch to EN" else "EN · Bahasa",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    linkedChildren.forEach { child ->
                        val childDetail = buildString {
                            append(child.studentDivision?.displayName ?: if (useId) "Siswa" else "Student")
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
                                Text(if (useId) "Surat Izin" else "Excuse Note")
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onOpenProgress,
                            modifier = Modifier.weight(1f)
                        ) { Text(if (useId) "Perkembangan" else "Progress") }
                        OutlinedButton(
                            onClick = onOpenTuition,
                            modifier = Modifier.weight(1f)
                        ) { Text(if (useId) "SPP & Kwitansi" else "Tuition") }
                    }
                }
            }
        }

        // Role-Tailored Summary Metrics Section
        val todayYmd = WitaClock.todayYmd()
        if (user.isEmployee || user.canViewAllBranches) {
            val todayCheckIns = state.studentAttendance.count {
                it.date == todayYmd && (user.canViewAllBranches || it.branch in user.allBranches)
            }
            val todayStaffLogs = state.staffTimeLogs.count {
                it.date == todayYmd && (user.canViewAllBranches || it.branch in user.allBranches)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibertyMetricCard(
                    label = "Today's Check-ins",
                    value = "$todayCheckIns",
                    caption = "${state.studentAttendance.size} total · ${if (user.canViewAllBranches) "All 6 branches" else primaryBranch.displayName}",
                    icon = Icons.Filled.HowToReg,
                    onClick = { onNavigateTab(PortalTab.ATTENDANCE) },
                    modifier = Modifier.weight(1f)
                )
                LibertyMetricCard(
                    label = "Staff Timecards",
                    value = "$todayStaffLogs",
                    caption = if (missingClockOuts > 0) "$missingClockOuts missing out" else "Today · All complete",
                    isAlert = missingClockOuts > 0,
                    icon = Icons.Filled.Schedule,
                    onClick = { onNavigateTab(PortalTab.ATTENDANCE) },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            val targetUids = remember(user, state.demoUsers) {
                val set = mutableSetOf(user.uid)
                user.claimedFromUid?.let { set.add(it) }
                set.addAll(user.resolvedLinkedStudentUids(state.demoUsers))
                set
            }
            val personalAttendance = state.studentAttendance.filter { it.studentUid in targetUids }
            val presentOrLate = personalAttendance.count {
                it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.LATE
            }
            val personalReports = state.progressReports.filter { it.studentUid in targetUids }
            val latestReport = personalReports.maxByOrNull { it.createdAtMillis } ?: personalReports.firstOrNull()

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibertyMetricCard(
                    label = if (user.isParent) "Family Attendance" else "My Attendance",
                    value = "$presentOrLate/${personalAttendance.size}",
                    caption = if (personalAttendance.isEmpty()) "No logs yet" else "Present / Late sessions",
                    icon = Icons.Filled.HowToReg,
                    onClick = { onNavigateTab(PortalTab.ATTENDANCE) },
                    modifier = Modifier.weight(1f)
                )
                LibertyMetricCard(
                    label = "Latest Score",
                    value = latestReport?.let { "${it.overallScore}%" } ?: "—",
                    caption = latestReport?.termLabel ?: "No reports yet",
                    icon = Icons.Filled.School,
                    onClick = onOpenProgress,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Executive Multi-Branch Performance Cockpit (STRICTLY Owner, Director, Vice Director — Operational Leader excluded)
        if (user.canViewAllBranches) {
            ExecutiveBranchCockpit(
                state = state,
                onNavigateTab = onNavigateTab,
                onOpenStudentIntake = onOpenStudentIntake,
                onOpenTuition = onOpenTuition,
                onOpenProgress = onOpenProgress
            )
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
