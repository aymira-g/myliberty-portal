package com.myliberty.portal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myliberty.portal.ui.components.ConnectivityBanner
import com.myliberty.portal.ui.screens.AdminManageScreen
import com.myliberty.portal.ui.screens.AttendanceScreen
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

            BackHandler(
                enabled = !state.isInstructorAiOpen &&
                    !state.isStudentIntakeOpen &&
                    !state.isTuitionOpen &&
                    !state.isProgressOpen &&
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

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideTablet = maxWidth >= 600.dp

                Scaffold(
                    topBar = {
                        if (!state.isKioskModeActive) {
                            TopAppBar(
                                title = {
                                    Column {
                                        Text(
                                            text = "MyLiberty Portal",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${state.currentUser?.rolesSummary ?: ""} · ${state.currentUser?.primaryBranch?.displayName ?: ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                        onClick = viewModel::signOut,
                                        modifier = Modifier.testTag("top_bar_sign_out_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                            contentDescription = "Sign Out"
                                        )
                                    }
                                }
                            )
                        }
                    },
                    bottomBar = {
                        if (!state.isKioskModeActive && !isWideTablet) {
                            NavigationBar {
                                visibleTabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = state.selectedTab == tab,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { Icon(imageVector = tab.icon(), contentDescription = tab.label) },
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
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                visibleTabs.forEach { tab ->
                                    NavigationRailItem(
                                        selected = state.selectedTab == tab,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { Icon(imageVector = tab.icon(), contentDescription = tab.label) },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            ConnectivityBanner(isLiveFirebaseSession = state.isLiveFirebaseSession)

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

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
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

                                Box(modifier = contentModifier) {
                                    if (state.isInstructorAiOpen) {
                                        InstructorAiScreen(
                                            state = state,
                                            onClose = { viewModel.setInstructorAiOpen(false) },
                                            onGenerateWarmup = viewModel::generateClassWarmup,
                                            onSummarizeAttendance = viewModel::summarizeAttendanceWithAi,
                                            onAskQuestion = viewModel::askInstructorAiQuestion
                                        )
                                    } else if (state.isStudentIntakeOpen) {
                                        StudentIntakeScreen(
                                            state = state,
                                            onClose = { viewModel.setStudentIntakeOpen(false) },
                                            onSubmitApplication = viewModel::submitStudentApplication,
                                            onApproveApplication = viewModel::approveStudentApplication,
                                            onArchiveApplication = viewModel::archiveStudentApplication,
                                            onRestoreApplication = viewModel::restoreStudentApplication
                                        )
                                    } else if (state.isTuitionOpen) {
                                        TuitionScreen(
                                            state = state,
                                            onClose = { viewModel.setTuitionOpen(false) },
                                            onRecordPayment = viewModel::recordTuitionPayment
                                        )
                                    } else if (state.isProgressOpen && state.currentUser != null) {
                                        StudentProgressScreen(
                                            currentUser = state.currentUser!!,
                                            allUsers = state.demoUsers,
                                            attendanceRecords = state.studentAttendance,
                                            progressReports = state.progressReports,
                                            onRecordReport = viewModel::recordProgressReport,
                                            onBack = { viewModel.setProgressOpen(false) }
                                        )
                                    } else {
                                        when (state.selectedTab) {
                                            PortalTab.HOME -> HomeScreen(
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
                                                onPostAnnouncement = viewModel::postAnnouncement,
                                                onDeleteAnnouncement = viewModel::deleteAnnouncement
                                            )
                                            PortalTab.TIMETABLE -> TimetableScreen(
                                                state = state,
                                                onSelectDay = viewModel::selectDay,
                                                onMarkClassRollCall = viewModel::markClassRollCall
                                            )
                                            PortalTab.ID_KIOSK -> IdAndKioskScreen(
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
                                            PortalTab.ATTENDANCE -> AttendanceScreen(
                                                state = state,
                                                onCycleStudentStatus = viewModel::cycleStudentAttendance,
                                                onResolveMissingClockOut = viewModel::resolveMissingClockOut,
                                                onSubmitExcuseNote = viewModel::submitExcuseNote,
                                                onReviewExcuseNote = viewModel::reviewExcuseNote
                                            )
                                            PortalTab.MANAGE -> AdminManageScreen(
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
