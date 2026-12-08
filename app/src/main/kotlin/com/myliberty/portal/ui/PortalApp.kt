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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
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
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myliberty.portal.BuildConfig
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.StudentProgressAnalyzer
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.components.ConnectivityBanner
import com.myliberty.portal.ui.screens.AdminManageScreen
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
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val user = state.currentUser
            if (user == null) {
                if (state.isRestoringSession) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "MyLiberty Portal",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Restoring your session...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                return@Surface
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

            fun openOverlay(action: () -> Unit) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.closeAllOverlays()
                action()
                drawerScope.launch { drawerState.close() }
            }

            // Close sidebar on Back press before navigating away
            BackHandler(enabled = drawerState.isOpen) {
                drawerScope.launch { drawerState.close() }
            }

            BackHandler(enabled = !drawerState.isOpen && state.isInstructorAiOpen) {
                viewModel.setInstructorAiOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isStudentIntakeOpen) {
                viewModel.setStudentIntakeOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isTuitionOpen) {
                viewModel.setTuitionOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isProgressOpen) {
                viewModel.setProgressOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isClassManagementOpen) {
                viewModel.setClassManagementOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isStaffTasksOpen) {
                viewModel.setStaffTasksOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isStaffLeaveOpen) {
                viewModel.setStaffLeaveOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isTeachingMaterialsOpen) {
                viewModel.setTeachingMaterialsOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isOpenBatchesOpen) {
                viewModel.setOpenBatchesOpen(false)
            }

            BackHandler(enabled = !drawerState.isOpen && state.isBranchEventsOpen) {
                viewModel.setBranchEventsOpen(false)
            }

            BackHandler(
                enabled = !drawerState.isOpen &&
                    !state.isInstructorAiOpen &&
                    !state.isStudentIntakeOpen &&
                    !state.isTuitionOpen &&
                    !state.isProgressOpen &&
                    !state.isClassManagementOpen &&
                    !state.isStaffTasksOpen &&
                    !state.isStaffLeaveOpen &&
                    !state.isTeachingMaterialsOpen &&
                    !state.isOpenBatchesOpen &&
                    !state.isBranchEventsOpen &&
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
                if (!user.canEditOrReviewAttendance) 0
                else {
                    val missingOuts = state.staffTimeLogs.count {
                        it.isMissingClockOut && (user.canViewAllBranches || it.branch in user.allBranches)
                    }
                    val pendingExc = state.excuseRequests.count {
                        it.status == ExcuseStatus.PENDING && (user.canViewAllBranches || it.branch in user.allBranches)
                    }
                    missingOuts + pendingExc
                }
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
            val hasAnySidebarAlert = attendanceBadgeCount > 0 || pendingIntakeCount > 0 || atRiskCount > 0 ||
                openMyTasksCount > 0 || pendingReviewLeaveCount > 0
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

            val anyOverlayOpen = state.isInstructorAiOpen || state.isStudentIntakeOpen ||
                state.isTuitionOpen || state.isProgressOpen || state.isClassManagementOpen ||
                state.isStaffTasksOpen || state.isStaffLeaveOpen || state.isTeachingMaterialsOpen ||
                state.isOpenBatchesOpen || state.isBranchEventsOpen

            val currentScreenTitle = when {
                state.isStaffTasksOpen -> "Tasks & Directives"
                state.isStaffLeaveOpen -> "Staff Leave"
                state.isTeachingMaterialsOpen -> "Teaching Materials"
                state.isOpenBatchesOpen -> "Open Batches"
                state.isBranchEventsOpen -> "Events & Holidays"
                state.isClassManagementOpen -> "Class Batches"
                state.isStudentIntakeOpen -> "Student Intake"
                state.isTuitionOpen -> "Tuition & Receipts"
                state.isProgressOpen -> "Progress & Alerts"
                state.isInstructorAiOpen -> "Instructor AI"
                else -> state.selectedTab.label
            }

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

                            // Section 1: Main Navigation
                            DrawerSectionHeader("PORTAL")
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

                            // Section 2: Role-Authorized Workspace Modules
                            if (hasWorkspaceItems) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                                DrawerSectionHeader("WORKSPACE")

                                if (user.canViewStaffTasks) {
                                    NavigationDrawerItem(
                                        label = { Text("Tasks & Directives") },
                                        icon = { Icon(Icons.Filled.TaskAlt, contentDescription = null) },
                                        badge = if (openMyTasksCount > 0) {
                                            { Badge { Text(openMyTasksCount.toString()) } }
                                        } else null,
                                        selected = state.isStaffTasksOpen,
                                        onClick = { openOverlay { viewModel.setStaffTasksOpen(true) } },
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
                                        selected = state.isStaffLeaveOpen,
                                        onClick = { openOverlay { viewModel.setStaffLeaveOpen(true) } },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (user.canManageClasses || user.canAssignSubstituteInstructor || user.canViewAllBranches) {
                                    NavigationDrawerItem(
                                        label = { Text("Class Batches") },
                                        icon = { Icon(Icons.Filled.Class, contentDescription = null) },
                                        badge = if (activeBatchCount > 0) {
                                            { Text("$activeBatchCount", style = MaterialTheme.typography.labelMedium) }
                                        } else null,
                                        selected = state.isClassManagementOpen,
                                        onClick = { openOverlay { viewModel.setClassManagementOpen(true) } },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (user.canViewOpenBatchesOutreach) {
                                    NavigationDrawerItem(
                                        label = { Text("Open Batches") },
                                        icon = { Icon(Icons.Filled.Campaign, contentDescription = null) },
                                        selected = state.isOpenBatchesOpen,
                                        onClick = { openOverlay { viewModel.setOpenBatchesOpen(true) } },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (user.canAccessStudentIntake) {
                                    NavigationDrawerItem(
                                        label = { Text("Student Intake") },
                                        icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                                        badge = if (pendingIntakeCount > 0) {
                                            { Badge { Text(pendingIntakeCount.toString()) } }
                                        } else null,
                                        selected = state.isStudentIntakeOpen,
                                        onClick = { openOverlay { viewModel.setStudentIntakeOpen(true) } },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (canSeeTuition) {
                                    NavigationDrawerItem(
                                        label = { Text("Tuition & Receipts") },
                                        icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null) },
                                        selected = state.isTuitionOpen,
                                        onClick = { openOverlay { viewModel.setTuitionOpen(true) } },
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
                                        selected = state.isProgressOpen,
                                        onClick = { openOverlay { viewModel.setProgressOpen(true) } },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                if (user.canUseInstructorAi) {
                                    NavigationDrawerItem(
                                        label = { Text("Instructor AI") },
                                        icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null) },
                                        selected = state.isInstructorAiOpen,
                                        onClick = { openOverlay { viewModel.setInstructorAiOpen(true) } },
                                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                    )
                                }
                                NavigationDrawerItem(
                                    label = { Text("Teaching Materials") },
                                    icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                                    selected = state.isTeachingMaterialsOpen,
                                    onClick = { openOverlay { viewModel.setTeachingMaterialsOpen(true) } },
                                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                )
                                NavigationDrawerItem(
                                    label = { Text("Events & Holidays") },
                                    icon = { Icon(Icons.Filled.Event, contentDescription = null) },
                                    selected = state.isBranchEventsOpen,
                                    onClick = { openOverlay { viewModel.setBranchEventsOpen(true) } },
                                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                )
                            }

                            // Section 3: Administration (Strictly Owner & Operational Admin)
                            if (user.canManageDirectory) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                                DrawerSectionHeader("ADMINISTRATION")
                                NavigationDrawerItem(
                                    label = { Text("Manage Directory") },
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
                                                    text = "${user.rolesSummary} · ${user.primaryBranch.displayName}",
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
                        }
                    ) { innerPadding ->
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
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = MaterialTheme.colorScheme.secondaryContainer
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
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            IconButton(
                                                onClick = viewModel::dismissBanner,
                                                modifier = Modifier.testTag("dismiss_banner_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Dismiss message",
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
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

                                    val activeDestinationKey = when {
                                        state.isInstructorAiOpen -> "overlay_ai"
                                        state.isStudentIntakeOpen -> "overlay_intake"
                                        state.isTuitionOpen -> "overlay_tuition"
                                        state.isProgressOpen -> "overlay_progress"
                                        state.isClassManagementOpen -> "overlay_classes"
                                        state.isStaffTasksOpen -> "overlay_tasks"
                                        state.isStaffLeaveOpen -> "overlay_leave"
                                        state.isTeachingMaterialsOpen -> "overlay_materials"
                                        state.isOpenBatchesOpen -> "overlay_open_batches"
                                        state.isBranchEventsOpen -> "overlay_events"
                                        else -> "tab_${state.selectedTab.name}"
                                    }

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
                                            "overlay_ai" -> InstructorAiScreen(
                                                state = state,
                                                onClose = { viewModel.setInstructorAiOpen(false) },
                                                onGenerateWarmup = viewModel::generateClassWarmup,
                                                onSummarizeAttendance = viewModel::summarizeAttendanceWithAi,
                                                onAskQuestion = viewModel::askInstructorAiQuestion
                                            )
                                            "overlay_intake" -> StudentIntakeScreen(
                                                state = state,
                                                onClose = { viewModel.setStudentIntakeOpen(false) },
                                                onSubmitApplication = viewModel::submitStudentApplication,
                                                onApproveApplication = viewModel::approveStudentApplication,
                                                onArchiveApplication = viewModel::archiveStudentApplication,
                                                onRestoreApplication = viewModel::restoreStudentApplication
                                            )
                                            "overlay_tuition" -> TuitionScreen(
                                                state = state,
                                                onClose = { viewModel.setTuitionOpen(false) },
                                                onRecordPayment = viewModel::recordTuitionPayment,
                                                onSubmitCashClose = viewModel::submitDailyCashClose,
                                                onVerifyCashClose = viewModel::verifyDailyCashClose
                                            )
                                            "overlay_progress" -> StudentProgressScreen(
                                                currentUser = user,
                                                allUsers = state.demoUsers,
                                                attendanceRecords = state.studentAttendance,
                                                progressReports = state.progressReports,
                                                onRecordReport = viewModel::recordProgressReport,
                                                onBack = { viewModel.setProgressOpen(false) }
                                            )
                                            "overlay_classes" -> ClassManagementScreen(
                                                state = state,
                                                onClose = { viewModel.setClassManagementOpen(false) },
                                                onCreateBatch = viewModel::createClassBatch,
                                                onUpdateBatch = viewModel::updateClassBatch,
                                                onDeleteBatch = viewModel::deleteClassBatch,
                                                onEnrollStudent = viewModel::enrollStudentInClass,
                                                onRemoveStudent = viewModel::removeStudentFromClass,
                                                onTransferStudent = viewModel::transferStudentBetweenClasses,
                                                onSetSubstitute = viewModel::setSubstituteInstructor
                                            )
                                            "overlay_tasks" -> StaffTasksScreen(
                                                user = user,
                                                allUsers = state.demoUsers,
                                                tasks = state.staffTasks,
                                                onBack = { viewModel.setStaffTasksOpen(false) },
                                                onCreateTask = viewModel::createStaffTask,
                                                onToggleComplete = viewModel::toggleStaffTaskComplete,
                                                onTogglePin = viewModel::toggleStaffTaskPin,
                                                onDeleteTask = viewModel::deleteStaffTask
                                            )
                                            "overlay_leave" -> StaffLeaveScreen(
                                                user = user,
                                                requests = state.staffLeaveRequests,
                                                onBack = { viewModel.setStaffLeaveOpen(false) },
                                                onSubmitLeave = viewModel::submitStaffLeaveRequest,
                                                onReviewLeave = viewModel::reviewStaffLeaveRequest,
                                                onCancelLeave = viewModel::cancelStaffLeaveRequest
                                            )
                                            "overlay_materials" -> TeachingMaterialsScreen(
                                                user = user,
                                                materials = state.teachingMaterials,
                                                onBack = { viewModel.setTeachingMaterialsOpen(false) },
                                                onAddMaterial = viewModel::addTeachingMaterial,
                                                onDeleteMaterial = viewModel::deleteTeachingMaterial
                                            )
                                            "overlay_open_batches" -> OpenBatchesOutreachScreen(
                                                user = user,
                                                timetables = state.timetable,
                                                onBack = { viewModel.setOpenBatchesOpen(false) }
                                            )
                                            "overlay_events" -> BranchEventsScreen(
                                                user = user,
                                                events = state.branchEvents,
                                                onBack = { viewModel.setBranchEventsOpen(false) },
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
                                                onOpenInstructorAi = { viewModel.setInstructorAiOpen(true) },
                                                onOpenStudentIntake = { viewModel.setStudentIntakeOpen(true) },
                                                onOpenTuition = { viewModel.setTuitionOpen(true) },
                                                onOpenProgress = { viewModel.setProgressOpen(true) },
                                                onOpenClassManagement = { viewModel.setClassManagementOpen(true) },
                                                onOpenStaffTasks = { viewModel.setStaffTasksOpen(true) },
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
                                                onSetKioskSoundEnabled = viewModel::setKioskSoundEnabled,
                                                onTryExitKioskWithPin = viewModel::tryExitKioskWithPin,
                                                onClearKioskConfirmation = viewModel::clearKioskConfirmation,
                                                onSetPunchMode = viewModel::setKioskPunchMode,
                                                onSetStudentScope = viewModel::setKioskStudentScope,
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
                                                onReissueUserBadge = viewModel::reissueUserBadgeByAdmin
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
