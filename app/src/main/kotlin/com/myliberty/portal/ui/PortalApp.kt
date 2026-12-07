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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.ExcuseStatus
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myliberty.portal.ui.components.ConnectivityBanner
import com.myliberty.portal.ui.screens.AdminManageScreen
import com.myliberty.portal.ui.screens.AttendanceScreen
import com.myliberty.portal.ui.screens.ClassManagementScreen
import com.myliberty.portal.ui.screens.HomeScreen
import com.myliberty.portal.ui.screens.IdAndKioskScreen
import com.myliberty.portal.ui.screens.InstructorAiScreen
import com.myliberty.portal.ui.screens.StudentProgressScreen
import com.myliberty.portal.ui.screens.LoginScreen
import com.myliberty.portal.ui.screens.StudentIntakeScreen
import com.myliberty.portal.ui.screens.TimetableScreen
import com.myliberty.portal.ui.screens.TuitionScreen
import com.myliberty.portal.ui.theme.AppThemeMode
import com.myliberty.portal.ui.theme.MyLibertyPortalTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalApp(
    viewModel: PortalViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.attachOfflineCache(context)
        viewModel.restoreFirebaseSessionIfSignedIn()
    }

    MyLibertyPortalTheme(themeMode = state.themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            if (state.currentUser == null) {
                Scaffold { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        ConnectivityBanner(isLiveFirebaseSession = false)
                        Box(modifier = Modifier.weight(1f)) {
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
                return@Surface
            }

            BackHandler(enabled = state.isInstructorAiOpen) {
                viewModel.setInstructorAiOpen(false)
            }

            BackHandler(enabled = state.isStudentIntakeOpen) {
                viewModel.setStudentIntakeOpen(false)
            }

            BackHandler(enabled = state.isTuitionOpen) {
                viewModel.setTuitionOpen(false)
            }

            BackHandler(enabled = state.isProgressOpen) {
                viewModel.setProgressOpen(false)
            }

            BackHandler(enabled = state.isClassManagementOpen) {
                viewModel.setClassManagementOpen(false)
            }

            BackHandler(
                enabled = !state.isInstructorAiOpen &&
                    !state.isStudentIntakeOpen &&
                    !state.isTuitionOpen &&
                    !state.isProgressOpen &&
                    !state.isClassManagementOpen &&
                    !state.isKioskModeActive &&
                    state.selectedTab != PortalTab.HOME
            ) {
                viewModel.selectTab(PortalTab.HOME)
            }

            val canManage = state.currentUser?.canManageDirectory == true
            val visibleTabs = if (canManage) {
                PortalTab.entries
            } else {
                PortalTab.entries.filter { it != PortalTab.MANAGE }
            }

            val themeIcon = when (state.themeMode) {
                AppThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                AppThemeMode.LIGHT -> Icons.Filled.LightMode
                AppThemeMode.DARK -> Icons.Filled.DarkMode
            }
            var showSignOutDialog by remember { mutableStateOf(false) }

            if (showSignOutDialog) {
                AlertDialog(
                    onDismissRequest = { showSignOutDialog = false },
                    title = { Text("Sign Out?") },
                    text = {
                        Text(
                            "Sign out of ${state.currentUser?.displayName ?: "your account"} on this device?"
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showSignOutDialog = false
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

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideTablet = maxWidth >= 600.dp

                Scaffold(
                    topBar = {
                        if (!state.isKioskModeActive) {
                            Column {
                                TopAppBar(
                                    title = {
                                        Column {
                                            Text(
                                                text = "MyLiberty Portal",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${state.currentUser?.rolesSummary ?: ""} · ${state.currentUser?.primaryBranch?.displayName ?: ""}",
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
                                        IconButton(
                                            onClick = { showSignOutDialog = true },
                                            modifier = Modifier.testTag("top_bar_sign_out_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                                contentDescription = "Sign Out"
                                            )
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
                        if (!state.isKioskModeActive && !isWideTablet) {
                            val haptics = LocalHapticFeedback.current
                            val currentUser = state.currentUser
                            val attendanceBadgeCount = remember(state.staffTimeLogs, state.excuseRequests, currentUser) {
                                if (currentUser?.canEditOrReviewAttendance != true) 0
                                else {
                                    val missingOuts = state.staffTimeLogs.count {
                                        it.isMissingClockOut && (currentUser.canViewAllBranches || it.branch in currentUser.allBranches)
                                    }
                                    val pendingExc = state.excuseRequests.count {
                                        it.status == ExcuseStatus.PENDING && (currentUser.canViewAllBranches || it.branch in currentUser.allBranches)
                                    }
                                    missingOuts + pendingExc
                                }
                            }
                            val manageBadgeCount = remember(state.studentApplications, currentUser) {
                                if (currentUser?.canManageDirectory != true) 0
                                else state.studentApplications.count {
                                    it.status == ApplicationStatus.PENDING && (currentUser.canViewAllBranches || it.branch in currentUser.allBranches)
                                }
                            }
                            NavigationBar {
                                visibleTabs.forEach { tab ->
                                    val count = when (tab) {
                                        PortalTab.ATTENDANCE -> attendanceBadgeCount
                                        PortalTab.MANAGE -> manageBadgeCount
                                        else -> 0
                                    }
                                    NavigationBarItem(
                                        selected = state.selectedTab == tab,
                                        onClick = {
                                            if (state.selectedTab != tab) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            viewModel.selectTab(tab)
                                        },
                                        icon = {
                                            if (count > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge { Text(if (count > 99) "99+" else count.toString()) }
                                                    }
                                                ) {
                                                    Icon(imageVector = tab.icon(), contentDescription = tab.label)
                                                }
                                            } else {
                                                Icon(imageVector = tab.icon(), contentDescription = tab.label)
                                            }
                                        },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isWideTablet && !state.isKioskModeActive) {
                            val haptics = LocalHapticFeedback.current
                            val currentUser = state.currentUser
                            val attendanceBadgeCount = remember(state.staffTimeLogs, state.excuseRequests, currentUser) {
                                if (currentUser?.canEditOrReviewAttendance != true) 0
                                else {
                                    val missingOuts = state.staffTimeLogs.count {
                                        it.isMissingClockOut && (currentUser.canViewAllBranches || it.branch in currentUser.allBranches)
                                    }
                                    val pendingExc = state.excuseRequests.count {
                                        it.status == ExcuseStatus.PENDING && (currentUser.canViewAllBranches || it.branch in currentUser.allBranches)
                                    }
                                    missingOuts + pendingExc
                                }
                            }
                            val manageBadgeCount = remember(state.studentApplications, currentUser) {
                                if (currentUser?.canManageDirectory != true) 0
                                else state.studentApplications.count {
                                    it.status == ApplicationStatus.PENDING && (currentUser.canViewAllBranches || it.branch in currentUser.allBranches)
                                }
                            }
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                visibleTabs.forEach { tab ->
                                    val count = when (tab) {
                                        PortalTab.ATTENDANCE -> attendanceBadgeCount
                                        PortalTab.MANAGE -> manageBadgeCount
                                        else -> 0
                                    }
                                    NavigationRailItem(
                                        selected = state.selectedTab == tab,
                                        onClick = {
                                            if (state.selectedTab != tab) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            viewModel.selectTab(tab)
                                        },
                                        icon = {
                                            if (count > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge { Text(if (count > 99) "99+" else count.toString()) }
                                                    }
                                                ) {
                                                    Icon(imageVector = tab.icon(), contentDescription = tab.label)
                                                }
                                            } else {
                                                Icon(imageVector = tab.icon(), contentDescription = tab.label)
                                            }
                                        },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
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
                                            .widthIn(max = 760.dp)
                                            .fillMaxWidth()
                                    } else {
                                        Modifier.fillMaxSize()
                                    }

                                    val activeDestinationKey = when {
                                        state.isInstructorAiOpen -> "overlay_ai"
                                        state.isStudentIntakeOpen -> "overlay_intake"
                                        state.isTuitionOpen -> "overlay_tuition"
                                        state.isProgressOpen && state.currentUser != null -> "overlay_progress"
                                        state.isClassManagementOpen -> "overlay_classes"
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
                                            onRecordPayment = viewModel::recordTuitionPayment
                                        )
                                        "overlay_progress" -> {
                                            val current = state.currentUser
                                            if (current != null) {
                                                StudentProgressScreen(
                                                    currentUser = current,
                                                    allUsers = state.demoUsers,
                                                    attendanceRecords = state.studentAttendance,
                                                    progressReports = state.progressReports,
                                                    onRecordReport = viewModel::recordProgressReport,
                                                    onBack = { viewModel.setProgressOpen(false) }
                                                )
                                            }
                                        }
                                        "overlay_classes" -> ClassManagementScreen(
                                            state = state,
                                            onClose = { viewModel.setClassManagementOpen(false) },
                                            onCreateBatch = viewModel::createClassBatch,
                                            onUpdateBatch = viewModel::updateClassBatch,
                                            onDeleteBatch = viewModel::deleteClassBatch,
                                            onEnrollStudent = viewModel::enrollStudentInClass,
                                            onRemoveStudent = viewModel::removeStudentFromClass,
                                            onTransferStudent = viewModel::transferStudentBetweenClasses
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

private fun PortalTab.icon() = when (this) {
    PortalTab.HOME -> Icons.Filled.Home
    PortalTab.TIMETABLE -> Icons.Filled.CalendarMonth
    PortalTab.ID_KIOSK -> Icons.Filled.Badge
    PortalTab.ATTENDANCE -> Icons.Filled.CheckCircle
    PortalTab.MANAGE -> Icons.Filled.AdminPanelSettings
}
