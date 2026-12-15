package com.myliberty.portal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myliberty.portal.BuildConfig
import com.myliberty.portal.R
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.StudentProgressAnalyzer
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.components.ConnectivityBanner
import com.myliberty.portal.ui.screens.AdminManageScreen
import com.myliberty.portal.ui.screens.ApprovalInboxScreen
import com.myliberty.portal.ui.screens.AttendanceScreen
import com.myliberty.portal.ui.screens.BranchEventsScreen
import com.myliberty.portal.ui.screens.ClassManagementScreen
import com.myliberty.portal.ui.screens.HomeScreen
import com.myliberty.portal.ui.screens.IdAndKioskScreen
import com.myliberty.portal.ui.screens.InstructorAiScreen
import com.myliberty.portal.ui.screens.LoginScreen
import com.myliberty.portal.ui.screens.OpenBatchesOutreachScreen
import com.myliberty.portal.ui.screens.StaffLeaveScreen
import com.myliberty.portal.ui.screens.StaffTasksScreen
import com.myliberty.portal.ui.screens.StudentIntakeScreen
import com.myliberty.portal.ui.screens.StudentProgressScreen
import com.myliberty.portal.ui.screens.TeachingMaterialsScreen
import com.myliberty.portal.ui.screens.TimetableScreen
import com.myliberty.portal.ui.screens.TuitionScreen
import com.myliberty.portal.ui.theme.AppThemeMode
import com.myliberty.portal.ui.theme.LibertyDarkWhite
import com.myliberty.portal.ui.theme.LibertyNavy
import com.myliberty.portal.ui.theme.LibertyNavyDark
import com.myliberty.portal.ui.theme.LibertyNavyMid
import com.myliberty.portal.ui.theme.MyLibertyPortalTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalApp(viewModel: PortalViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(context) {
        viewModel.attachOfflineCache(context)
        viewModel.restoreFirebaseSessionIfSignedIn()
    }

    MyLibertyPortalTheme(themeMode = state.themeMode) {
        val isDarkTheme = when (state.themeMode) {
            AppThemeMode.DARK -> true
            AppThemeMode.LIGHT -> false
            AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            val user = state.currentUser
            if (user == null) {
                if (state.isRestoringSession) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.myliberty_app_bg),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    MaterialTheme.colorScheme.background.copy(
                                        alpha = if (isDarkTheme) 0.72f else 0.55f
                                    )
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            shadowElevation = 6.dp,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.myliberty_seal),
                                    contentDescription = "MyLiberty Seal",
                                    modifier = Modifier.size(64.dp)
                                )
                                Text(
                                    text = "MyLiberty Portal",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 3.dp
                                )
                                Text(
                                    text = "Restoring your session...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isWide = maxWidth >= 600.dp
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = if (isWide) {
                                    Modifier
                                        .fillMaxHeight()
                                        .widthIn(max = 560.dp)
                                        .fillMaxWidth()
                                } else {
                                    Modifier.fillMaxSize()
                                }
                            ) {
                                LoginScreen(
                                    demoUsers = state.demoUsers,
                                    themeMode = state.themeMode,
                                    onCycleThemeMode = viewModel::cycleThemeMode,
                                    isRestoringSession = state.isRestoringSession,
                                    isSigningIn = state.isSigningIn,
                                    errorMessage = state.loginError,
                                    noticeMessage = state.loginNotice,
                                    localSandboxHost = state.localSandboxHost,
                                    onConnectLocalSandbox = viewModel::connectToLocalSandbox,
                                    onEmailSignIn = viewModel::signInWithEmail,
                                    onSendPasswordReset = viewModel::sendPasswordReset,
                                    onGoogleWorkspaceSignIn = { viewModel.signInWithGoogleWorkspace(context) },
                                    onQuickDemoSignIn = viewModel::signInAs
                                )
                            }
                        }
                    }
                }
                return@Box
            }

            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
            val drawerScope = rememberCoroutineScope()
            val haptics = LocalHapticFeedback.current

            fun navigateToTab(tab: PortalTab) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.closeAllOverlays()
                viewModel.selectTab(tab)
                drawerScope.launch { drawerState.close() }
            }

            fun openOverlay(overlay: PortalOverlay) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.openOverlay(overlay)
                drawerScope.launch { drawerState.close() }
            }

            // Close sidebar on Back press before navigating away
            BackHandler(enabled = drawerState.isOpen) {
                drawerScope.launch { drawerState.close() }
            }

            BackHandler(enabled = !drawerState.isOpen && state.activeOverlay != null) {
                viewModel.closeAllOverlays()
            }

            BackHandler(
                enabled = !drawerState.isOpen &&
                    state.activeOverlay == null &&
                    !state.isKioskModeActive &&
                    state.selectedTab != PortalTab.HOME
            ) {
                viewModel.selectTab(PortalTab.HOME)
            }

            val themeIcon = when (state.themeMode) {
                AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                AppThemeMode.LIGHT -> Icons.Filled.LightMode
                AppThemeMode.DARK -> Icons.Filled.DarkMode
            }
            var showSignOutDialog by remember { mutableStateOf(false) }

            // Live sidebar badge counts
            val attendanceBadgeCount = remember(state.staffTimeLogs, state.excuseRequests, user) {
                val missingOuts = if (user.canReviewStaffTimecards) {
                    state.staffTimeLogs.count {
                        it.isMissingClockOut && (user.canViewAllBranches || it.branch in user.allBranches)
                    }
                } else 0
                val pendingExc = if (user.canReviewParentExcuses) {
                    state.excuseRequests.count {
                        it.status == ExcuseStatus.PENDING &&
                            (user.canViewAllBranches || it.branch in user.allBranches) &&
                            !user.matchesUid(it.parentUid)
                    }
                } else 0
                missingOuts + pendingExc
            }
            val pendingIntakeCount = remember(state.studentApplications, user) {
                if (!user.canAccessStudentIntake) 0
                else state.studentApplications.count {
                    it.status == ApplicationStatus.PENDING && (user.canViewAllBranches || it.branch in user.allBranches)
                }
            }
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
            val activeBatchCount = remember(state.timetable, user) {
                state.timetable.count { b ->
                    b.status.isActiveBatch && (user.canViewAllBranches || b.branch in user.allBranches)
                }
            }
            val openMyTasksCount = remember(state.staffTasks, user) {
                if (!user.canViewStaffTasks) 0
                else state.staffTasks.count { !it.completed && it.isAssignedTo(user) }
            }
            val pendingReviewLeaveCount = remember(state.staffLeaveRequests, user) {
                if (!user.canReviewStaffLeave) 0
                else state.staffLeaveRequests.count { it.canBeReviewedBy(user) }
            }
            val pendingApprovalsCount = remember(state.approvalRequests, user) {
                state.approvalRequests.count { it.canBeReviewedBy(user) }
            }
            val hasAnySidebarAlert = attendanceBadgeCount > 0 || pendingIntakeCount > 0 || atRiskCount > 0 ||
                openMyTasksCount > 0 || pendingReviewLeaveCount > 0 || pendingApprovalsCount > 0
            val canSeeTuition = user.canViewTuitionDashboard || user.isParent || (UserRole.STUDENT in user.allRoles)
            val hasWorkspaceItems = true

            if (showSignOutDialog) {
                AlertDialog(
                    onDismissRequest = { showSignOutDialog = false },
                    title = { Text("Sign Out?") },
                    text = {
                        Text("Sign out of ${user.displayName} on this device?")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showSignOutDialog = false
                                drawerScope.launch { drawerState.close() }
                                viewModel.signOut()
                            },
                            modifier = Modifier.testTag("confirm_sign_out_button")
                        ) {
                            Text("Sign Out")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSignOutDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            val anyOverlayOpen = state.activeOverlay != null
            val currentScreenTitle = state.activeOverlay?.title ?: state.selectedTab.label

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = !state.isKioskModeActive,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) {
                            // Branded SPA Royal Blue Sidebar Header
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(LibertyNavyMid, LibertyNavy, LibertyNavyDark)
                                        )
                                    )
                                    .padding(horizontal = 18.dp, vertical = 22.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.2f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = user.initials,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = user.rolesSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LibertyDarkWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (user.canViewAllBranches) "All 6 Gorontalo Branches" else user.primaryBranch.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Section 1: Daily Portal (Everyone)
                            DrawerSectionHeader("DAILY PORTAL")
                            NavigationDrawerItem(
                                label = { Text("Overview") },
                                icon = { Icon(Icons.Filled.Dashboard, contentDescription = null) },
                                selected = !anyOverlayOpen && state.selectedTab == PortalTab.HOME,
                                onClick = { navigateToTab(PortalTab.HOME) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )
                            NavigationDrawerItem(
                                label = { Text("Timetable") },
                                icon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                                selected = !anyOverlayOpen && state.selectedTab == PortalTab.TIMETABLE,
                                onClick = { navigateToTab(PortalTab.TIMETABLE) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )
                            NavigationDrawerItem(
                                label = { Text("Events & Holidays") },
                                icon = { Icon(Icons.Filled.Event, contentDescription = null) },
                                selected = state.activeOverlay == PortalOverlay.BRANCH_EVENTS,
                                onClick = { openOverlay(PortalOverlay.BRANCH_EVENTS) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )
                            NavigationDrawerItem(
                                label = { Text("ID / Kiosk") },
                                icon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                                selected = !anyOverlayOpen && state.selectedTab == PortalTab.ID_KIOSK,
                                onClick = { navigateToTab(PortalTab.ID_KIOSK) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )
                            NavigationDrawerItem(
                                label = { Text("Attendance") },
                                icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
                                badge = if (attendanceBadgeCount > 0) {
                                    { Badge { Text(if (attendanceBadgeCount > 99) "99+" else attendanceBadgeCount.toString()) } }
                                } else null,
                                selected = !anyOverlayOpen && state.selectedTab == PortalTab.ATTENDANCE,
                                onClick = { navigateToTab(PortalTab.ATTENDANCE) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )

                            // Section 2: Academics
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                            DrawerSectionHeader("ACADEMICS")
                            if (user.canManageClasses || user.canAssignSubstituteInstructor || user.canViewAllBranches) {
                                NavigationDrawerItem(
                                    label = { Text("Class Batches") },
                                    icon = { Icon(Icons.Filled.Class, contentDescription = null) },
                                    badge = if (activeBatchCount > 0) {
                                        { Text("$activeBatchCount", style = MaterialTheme.typography.labelMedium) }
                                    } else null,
                                    selected = state.activeOverlay == PortalOverlay.CLASS_MANAGEMENT,
                                    onClick = { openOverlay(PortalOverlay.CLASS_MANAGEMENT) },
                                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                )
                            }
                            if (user.canOpenProgressReports) {
                                NavigationDrawerItem(
                                    label = { Text("Progress & Alerts") },
                                    icon = { Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null) },
                                    badge = if (atRiskCount > 0) {
                                        { Badge { Text(atRiskCount.toString()) } }
                                    } else null,
                                    selected = state.activeOverlay == PortalOverlay.PROGRESS,
                                    onClick = { openOverlay(PortalOverlay.PROGRESS) },
                                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                )
                            }
                            NavigationDrawerItem(
                                label = { Text("Teaching Materials") },
                                icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                                selected = state.activeOverlay == PortalOverlay.TEACHING_MATERIALS,
                                onClick = { openOverlay(PortalOverlay.TEACHING_MATERIALS) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )
                            if (user.canUseInstructorAi) {
                                NavigationDrawerItem(
                                    label = { Text("Instructor AI") },
                                    icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null) },
                                    selected = state.activeOverlay == PortalOverlay.INSTRUCTOR_AI,
                                    onClick = { openOverlay(PortalOverlay.INSTRUCTOR_AI) },
                                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                )
                            }

                            // Section 3: Operations & Finance
                            val hasOpsOrFinanceItems = user.canAccessStudentIntake || user.canViewOpenBatchesOutreach ||
                                canSeeTuition || user.canViewStaffTasks || user.canAccessStaffLeave
                            if (hasOpsOrFinanceItems) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                                DrawerSectionHeader("OPERATIONS & FINANCE")

                                if (user.canAccessStudentIntake) {
                                    NavigationDrawerItem(
                                        label = { Text("Student Intake") },
                                        icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                                        badge = if (pendingIntakeCount > 0) {
                                            { Badge { Text(pendingIntakeCount.toString()) } }
                                        } else null,
                                        selected = state.activeOverlay == PortalOverlay.STUDENT_INTAKE,
                                        onClick = { openOverlay(PortalOverlay.STUDENT_INTAKE) },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (user.canViewOpenBatchesOutreach) {
                                    NavigationDrawerItem(
                                        label = { Text("Open Batches") },
                                        icon = { Icon(Icons.Filled.Campaign, contentDescription = null) },
                                        selected = state.activeOverlay == PortalOverlay.OPEN_BATCHES,
                                        onClick = { openOverlay(PortalOverlay.OPEN_BATCHES) },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (canSeeTuition) {
                                    NavigationDrawerItem(
                                        label = {
                                            Text(
                                                if (user.canReadTuitionReceipts) "Tuition & Receipts" else "Daily Cash Close"
                                            )
                                        },
                                        icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null) },
                                        selected = state.activeOverlay == PortalOverlay.TUITION,
                                        onClick = { openOverlay(PortalOverlay.TUITION) },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (user.canAccessApprovalInbox) {
                                    NavigationDrawerItem(
                                        label = { Text(if (user.isEmployee) "Approval Inbox" else "Approved Notices") },
                                        icon = { Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = null) },
                                        badge = if (pendingApprovalsCount > 0) {
                                            { Badge { Text(pendingApprovalsCount.toString()) } }
                                        } else null,
                                        selected = state.activeOverlay == PortalOverlay.APPROVAL_INBOX,
                                        onClick = { openOverlay(PortalOverlay.APPROVAL_INBOX) },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (user.canViewStaffTasks) {
                                    NavigationDrawerItem(
                                        label = { Text("Tasks & Directives") },
                                        icon = { Icon(Icons.Filled.TaskAlt, contentDescription = null) },
                                        badge = if (openMyTasksCount > 0) {
                                            { Badge { Text(openMyTasksCount.toString()) } }
                                        } else null,
                                        selected = state.activeOverlay == PortalOverlay.STAFF_TASKS,
                                        onClick = { openOverlay(PortalOverlay.STAFF_TASKS) },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (user.canAccessStaffLeave) {
                                    NavigationDrawerItem(
                                        label = { Text("Staff Leave") },
                                        icon = { Icon(Icons.Filled.EventBusy, contentDescription = null) },
                                        badge = if (pendingReviewLeaveCount > 0) {
                                            { Badge { Text(pendingReviewLeaveCount.toString()) } }
                                        } else null,
                                        selected = state.activeOverlay == PortalOverlay.STAFF_LEAVE,
                                        onClick = { openOverlay(PortalOverlay.STAFF_LEAVE) },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                            }

                            // Section 4: Administration (Owner: full; Operational Admin: Staff HR; Front Office & Division Manager: Students & Parents)
                            if (user.canManageDirectory) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                                DrawerSectionHeader("ADMINISTRATION")
                                val manageLabel = when {
                                    user.isOwner || (user.canManageStaffDirectory && user.canManageStudentDirectory) -> "Manage Directory"
                                    user.canManageStaffDirectory -> "Manage Staff (HR)"
                                    else -> "Manage Students & Parents"
                                }
                                NavigationDrawerItem(
                                    label = { Text(manageLabel) },
                                    icon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null) },
                                    selected = !anyOverlayOpen && state.selectedTab == PortalTab.MANAGE,
                                    onClick = { navigateToTab(PortalTab.MANAGE) },
                                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                            NavigationDrawerItem(
                                label = { Text("Sign Out") },
                                icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null) },
                                selected = false,
                                onClick = { showSignOutDialog = true },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )
                            Text(
                                text = "MyLiberty Portal v${BuildConfig.VERSION_NAME}" +
                                    if (BuildConfig.DEBUG) " (Debug)" else " · Gorontalo Pilot",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideTablet = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            if (!state.isKioskModeActive) {
                                Column {
                                    TopAppBar(
                                        navigationIcon = {
                                            IconButton(
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    drawerScope.launch { drawerState.open() }
                                                },
                                                modifier = Modifier.testTag("top_bar_menu_button")
                                            ) {
                                                if (hasAnySidebarAlert) {
                                                    BadgedBox(badge = { Badge() }) {
                                                        Icon(Icons.Filled.Menu, contentDescription = "Open Menu")
                                                    }
                                                } else {
                                                    Icon(Icons.Filled.Menu, contentDescription = "Open Menu")
                                                }
                                            }
                                        },
                                        title = {
                                            Column {
                                                Text(
                                                    text = if (currentScreenTitle == "Overview") "MyLiberty Portal" else currentScreenTitle,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${user.rolesSummary} · " +
                                                        if (user.canViewAllBranches || user.hasProvinceWideAcademicScope) {
                                                            "All 6 Branches"
                                                        } else {
                                                            user.primaryBranch.displayName
                                                        },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        actions = {
                                            IconButton(
                                                onClick = viewModel::cycleThemeMode,
                                                modifier = Modifier.testTag("top_bar_theme_toggle")
                                            ) {
                                                Icon(
                                                    imageVector = themeIcon,
                                                    contentDescription = "Theme: ${state.themeMode.label}"
                                                )
                                            }
                                            if (state.isLiveFirebaseSession) {
                                                IconButton(
                                                    onClick = viewModel::refreshFromFirebase,
                                                    enabled = !state.isCloudSyncing,
                                                    modifier = Modifier.testTag("top_bar_refresh_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Refresh,
                                                        contentDescription = "Refresh from Cloud"
                                                    )
                                                }
                                            }
                                        }
                                    )
                                    AnimatedVisibility(visible = state.isCloudSyncing) {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(2.5.dp)
                                        )
                                    }
                                }
                            }
                        },
                        bottomBar = {
                            if (!state.isKioskModeActive && !anyOverlayOpen) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 3.dp
                                ) {
                                    NavigationBarItem(
                                        selected = state.selectedTab == PortalTab.HOME,
                                        onClick = { navigateToTab(PortalTab.HOME) },
                                        icon = { Icon(Icons.Filled.Dashboard, contentDescription = "Overview") },
                                        label = { Text("Overview", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                    NavigationBarItem(
                                        selected = state.selectedTab == PortalTab.TIMETABLE,
                                        onClick = { navigateToTab(PortalTab.TIMETABLE) },
                                        icon = { Icon(Icons.Filled.CalendarMonth, contentDescription = "Timetable") },
                                        label = { Text("Timetable", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                    NavigationBarItem(
                                        selected = state.selectedTab == PortalTab.ID_KIOSK,
                                        onClick = { navigateToTab(PortalTab.ID_KIOSK) },
                                        icon = { Icon(Icons.Filled.Badge, contentDescription = "ID / Kiosk") },
                                        label = { Text("ID / Kiosk", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                    NavigationBarItem(
                                        selected = state.selectedTab == PortalTab.ATTENDANCE,
                                        onClick = { navigateToTab(PortalTab.ATTENDANCE) },
                                        icon = {
                                            if (attendanceBadgeCount > 0) {
                                                BadgedBox(badge = { Badge { Text(attendanceBadgeCount.toString()) } }) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Attendance")
                                                }
                                            } else {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = "Attendance")
                                            }
                                        },
                                        label = { Text("Attendance", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        val isErrorBanner = remember(state.bannerMessage) {
                            val m = state.bannerMessage?.lowercase().orEmpty()
                            listOf("failed", "error", "could not", "blocked", "denied", "reverted", "unable", "cannot", "invalid")
                                .any { it in m }
                        }
                        LaunchedEffect(state.bannerMessage, isErrorBanner) {
                            if (state.bannerMessage != null && !isErrorBanner) {
                                delay(4000L)
                                viewModel.dismissBanner()
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            ConnectivityBanner(isLiveFirebaseSession = state.isLiveFirebaseSession)

                            AnimatedVisibility(
                                visible = state.bannerMessage != null,
                                enter = fadeIn(tween(180)) + expandVertically(),
                                exit = fadeOut(tween(140)) + shrinkVertically()
                            ) {
                                state.bannerMessage?.let { msg ->
                                    val bannerBg = if (isErrorBanner) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }
                                    val bannerFg = if (isErrorBanner) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = bannerBg
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = msg,
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = bannerFg
                                            )
                                            IconButton(
                                                onClick = viewModel::dismissBanner,
                                                modifier = Modifier.testTag("dismiss_banner_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Dismiss message",
                                                    tint = bannerFg
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val bodyHost: @Composable () -> Unit = {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    val contentModifier = if (isWideTablet && !state.isKioskModeActive) {
                                        Modifier
                                            .fillMaxHeight()
                                            .widthIn(max = 820.dp)
                                            .fillMaxWidth()
                                    } else {
                                        Modifier.fillMaxSize()
                                    }

                                    val activeDestinationKey = state.activeOverlay?.let { "overlay_${it.name}" }
                                        ?: "tab_${state.selectedTab.name}"

                                    AnimatedContent(
                                        targetState = activeDestinationKey,
                                        transitionSpec = {
                                            fadeIn(animationSpec = tween(180)) togetherWith
                                                fadeOut(animationSpec = tween(130))
                                        },
                                        label = "portal_screen_transition",
                                        modifier = contentModifier
                                    ) { destinationKey ->
                                        when (destinationKey) {
                                            "overlay_${PortalOverlay.INSTRUCTOR_AI.name}" -> InstructorAiScreen(
                                                state = state,
                                                onClose = viewModel::closeAllOverlays,
                                                onGenerateWarmup = viewModel::generateClassWarmup,
                                                onSummarizeAttendance = viewModel::summarizeAttendanceWithAi,
                                                onAskQuestion = viewModel::askInstructorAiQuestion,
                                                onClearResponse = viewModel::clearAiResponse
                                            )
                                            "overlay_${PortalOverlay.STUDENT_INTAKE.name}" -> StudentIntakeScreen(
                                                state = state,
                                                onClose = viewModel::closeAllOverlays,
                                                onSubmitApplication = viewModel::submitStudentApplication,
                                                onApproveApplication = viewModel::approveStudentApplication,
                                                onArchiveApplication = viewModel::archiveStudentApplication,
                                                onRestoreApplication = viewModel::restoreStudentApplication
                                            )
                                            "overlay_${PortalOverlay.TUITION.name}" -> TuitionScreen(
                                                state = state,
                                                onClose = viewModel::closeAllOverlays,
                                                onRecordPayment = viewModel::recordTuitionPayment,
                                                onSubmitCashClose = viewModel::submitDailyCashClose,
                                                onVerifyCashClose = viewModel::verifyDailyCashClose
                                            )
                                            "overlay_${PortalOverlay.PROGRESS.name}" -> StudentProgressScreen(
                                                currentUser = user,
                                                allUsers = state.demoUsers,
                                                attendanceRecords = state.studentAttendance,
                                                progressReports = state.progressReports,
                                                parentIndonesianMode = state.parentIndonesianMode,
                                                onRecordReport = viewModel::recordProgressReport,
                                                onDeleteReport = viewModel::deleteProgressReport,
                                                onBack = viewModel::closeAllOverlays
                                            )
                                            "overlay_${PortalOverlay.CLASS_MANAGEMENT.name}" -> ClassManagementScreen(
                                                state = state,
                                                onClose = viewModel::closeAllOverlays,
                                                onCreateBatch = viewModel::createClassBatch,
                                                onUpdateBatch = viewModel::updateClassBatch,
                                                onDeleteBatch = viewModel::deleteClassBatch,
                                                onEnrollStudent = viewModel::enrollStudentInClass,
                                                onRemoveStudent = viewModel::removeStudentFromClass,
                                                onTransferStudent = viewModel::transferStudentBetweenClasses,
                                                onSetSubstitute = viewModel::setSubstituteInstructor
                                            )
                                            "overlay_${PortalOverlay.APPROVAL_INBOX.name}" -> ApprovalInboxScreen(
                                                user = user,
                                                users = state.demoUsers,
                                                requests = state.approvalRequests,
                                                isLiveFirebaseSession = state.isLiveFirebaseSession,
                                                onBack = viewModel::closeAllOverlays,
                                                onSubmitRequest = viewModel::submitApprovalRequest,
                                                onReviewRequest = viewModel::reviewApprovalRequest,
                                                onWithdrawRequest = viewModel::withdrawApprovalRequest
                                            )
                                            "overlay_${PortalOverlay.STAFF_TASKS.name}" -> StaffTasksScreen(
                                                user = user,
                                                allUsers = state.demoUsers,
                                                tasks = state.staffTasks,
                                                onBack = viewModel::closeAllOverlays,
                                                onCreateTask = viewModel::createStaffTask,
                                                onToggleComplete = viewModel::toggleStaffTaskComplete,
                                                onTogglePin = viewModel::toggleStaffTaskPin,
                                                onDeleteTask = viewModel::deleteStaffTask
                                            )
                                            "overlay_${PortalOverlay.STAFF_LEAVE.name}" -> StaffLeaveScreen(
                                                user = user,
                                                requests = state.staffLeaveRequests,
                                                timetables = state.timetable,
                                                users = state.demoUsers,
                                                onBack = viewModel::closeAllOverlays,
                                                onSubmitLeave = viewModel::submitStaffLeaveRequest,
                                                onReviewLeave = viewModel::reviewStaffLeaveRequest,
                                                onCancelLeave = viewModel::cancelStaffLeaveRequest
                                            )
                                            "overlay_${PortalOverlay.TEACHING_MATERIALS.name}" -> TeachingMaterialsScreen(
                                                user = user,
                                                materials = state.teachingMaterials,
                                                parentIndonesianMode = state.parentIndonesianMode,
                                                onBack = viewModel::closeAllOverlays,
                                                onAddMaterial = viewModel::addTeachingMaterial,
                                                onDeleteMaterial = viewModel::deleteTeachingMaterial
                                            )
                                            "overlay_${PortalOverlay.OPEN_BATCHES.name}" -> OpenBatchesOutreachScreen(
                                                user = user,
                                                timetables = state.timetable,
                                                users = state.demoUsers,
                                                onBack = viewModel::closeAllOverlays,
                                                isLiveFirebaseSession = state.isLiveFirebaseSession
                                            )
                                            "overlay_${PortalOverlay.BRANCH_EVENTS.name}" -> BranchEventsScreen(
                                                user = user,
                                                events = state.branchEvents,
                                                onBack = viewModel::closeAllOverlays,
                                                onAddEvent = viewModel::addBranchEvent,
                                                onDeleteEvent = viewModel::deleteBranchEvent
                                            )
                                            "tab_${PortalTab.HOME.name}" -> HomeScreen(
                                                state = state,
                                                onNavigateTab = viewModel::selectTab,
                                                onLaunchKiosk = {
                                                    viewModel.selectTab(PortalTab.ID_KIOSK)
                                                    viewModel.setKioskMode(true)
                                                },
                                                onOpenInstructorAi = { viewModel.openOverlay(PortalOverlay.INSTRUCTOR_AI) },
                                                onOpenStudentIntake = { viewModel.openOverlay(PortalOverlay.STUDENT_INTAKE) },
                                                onOpenTuition = { viewModel.openOverlay(PortalOverlay.TUITION) },
                                                onOpenProgress = { viewModel.openOverlay(PortalOverlay.PROGRESS) },
                                                onOpenClassManagement = { viewModel.openOverlay(PortalOverlay.CLASS_MANAGEMENT) },
                                                onOpenStaffTasks = { viewModel.openOverlay(PortalOverlay.STAFF_TASKS) },
                                                onOpenApprovalInbox = { viewModel.openOverlay(PortalOverlay.APPROVAL_INBOX) },
                                                onToggleParentLanguage = viewModel::toggleParentLanguage,
                                                onPostAnnouncement = viewModel::postAnnouncement,
                                                onDeleteAnnouncement = viewModel::deleteAnnouncement
                                            )
                                            "tab_${PortalTab.TIMETABLE.name}" -> TimetableScreen(
                                                state = state,
                                                onSelectDay = viewModel::selectDay,
                                                onMarkClassRollCall = viewModel::markClassRollCall
                                            )
                                            "tab_${PortalTab.ID_KIOSK.name}" -> IdAndKioskScreen(
                                                state = state,
                                                onToggleKioskMode = viewModel::setKioskMode,
                                                onSetKioskBranch = viewModel::setKioskBranch,
                                                onUpdateKioskPin = viewModel::updateKioskExitPin,
                                                onClearKioskPinError = viewModel::clearKioskPinError,
                                                onSetKioskSoundEnabled = viewModel::setKioskSoundEnabled,
                                                onTryExitKioskWithPin = viewModel::tryExitKioskWithPin,
                                                onClearKioskConfirmation = viewModel::clearKioskConfirmation,
                                                onSetPunchMode = viewModel::setKioskPunchMode,
                                                onSetStudentScope = viewModel::setKioskStudentScope,
                                                onSetKioskSelectedClassId = viewModel::setKioskSelectedClassId,
                                                onScanBadge = viewModel::scanBadgeAtKiosk,
                                                onReissueBadge = viewModel::reissueCurrentUserBadge
                                            )
                                            "tab_${PortalTab.ATTENDANCE.name}" -> AttendanceScreen(
                                                state = state,
                                                onCycleStudentStatus = viewModel::cycleStudentAttendance,
                                                onResolveMissingClockOut = viewModel::resolveMissingClockOut,
                                                onSubmitExcuseNote = viewModel::submitExcuseNote,
                                                onReviewExcuseNote = viewModel::reviewExcuseNote
                                            )
                                            else -> AdminManageScreen(
                                                state = state,
                                                onAddPerson = viewModel::addPerson,
                                                onImportRoster = viewModel::importRosterRows,
                                                onUpdatePerson = viewModel::updatePerson,
                                                onSetPersonActive = viewModel::setPersonActiveStatus,
                                                onLinkGuardian = viewModel::linkGuardian,
                                                onUnlinkGuardian = viewModel::unlinkGuardian,
                                                onAddTimetable = viewModel::addTimetableEntry,
                                                onUpdateTimetable = viewModel::updateTimetableEntry,
                                                onDeleteTimetable = viewModel::deleteTimetableEntry,
                                                onSubmitApplication = viewModel::submitStudentApplication,
                                                onApproveApplication = viewModel::approveStudentApplication,
                                                onArchiveApplication = viewModel::archiveStudentApplication,
                                                onRestoreApplication = viewModel::restoreStudentApplication,
                                                onRunCloudSetup = viewModel::runKotaGorontaloCloudSetup,
                                                onPromoteStudent = viewModel::promoteStudentLevel,
                                                onReissueUserBadge = viewModel::reissueUserBadgeByAdmin,
                                                onLoadMoreUsers = viewModel::loadMoreDirectoryUsers
                                            )
                                        }
                                    }
                                }
                            }

                            if (state.isLiveFirebaseSession && !state.isKioskModeActive) {
                                PullToRefreshBox(
                                    isRefreshing = state.isCloudSyncing,
                                    onRefresh = viewModel::refreshFromFirebase,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    bodyHost()
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    bodyHost()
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

@Composable
private fun DrawerSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
    )
}
