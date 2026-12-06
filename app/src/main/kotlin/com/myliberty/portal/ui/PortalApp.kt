package com.myliberty.portal.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myliberty.portal.ui.components.ConnectivityBanner
import com.myliberty.portal.ui.screens.AdminManageScreen
import com.myliberty.portal.ui.screens.AttendanceScreen
import com.myliberty.portal.ui.screens.HomeScreen
import com.myliberty.portal.ui.screens.IdAndKioskScreen
import com.myliberty.portal.ui.screens.InstructorAiScreen
import com.myliberty.portal.ui.screens.LoginScreen
import com.myliberty.portal.ui.screens.TimetableScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalApp(
    viewModel: PortalViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.attachOfflineCache(context)
    }

    if (state.currentUser == null) {
        Scaffold { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                ConnectivityBanner(isLiveFirebaseSession = false)
                Box(modifier = Modifier.weight(1f)) {
                    LoginScreen(
                        demoUsers = state.demoUsers,
                        errorMessage = state.loginError,
                        localSandboxHost = state.localSandboxHost,
                        onConnectLocalSandbox = viewModel::connectToLocalSandbox,
                        onEmailSignIn = viewModel::signInWithEmail,
                        onGoogleWorkspaceSignIn = { viewModel.signInWithGoogleWorkspace(context) },
                        onQuickDemoSignIn = viewModel::signInAs
                    )
                }
            }
        }
        return
    }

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
                        if (state.isLiveFirebaseSession) {
                            IconButton(
                                onClick = viewModel::refreshFromFirebase,
                                enabled = !state.isCloudSyncing
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh from Cloud"
                                )
                            }
                        }
                        IconButton(onClick = viewModel::signOut) {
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
            if (!state.isKioskModeActive) {
                val canManage = state.currentUser?.canManageDirectory == true
                val visibleTabs = if (canManage) {
                    PortalTab.entries
                } else {
                    PortalTab.entries.filter { it != PortalTab.MANAGE }
                }
                NavigationBar {
                    visibleTabs.forEach { tab ->
                        val icon = when (tab) {
                            PortalTab.HOME -> Icons.Filled.Home
                            PortalTab.TIMETABLE -> Icons.Filled.CalendarMonth
                            PortalTab.ID_KIOSK -> Icons.Filled.Badge
                            PortalTab.ATTENDANCE -> Icons.Filled.CheckCircle
                            PortalTab.MANAGE -> Icons.Filled.AdminPanelSettings
                        }
                        NavigationBarItem(
                            selected = state.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(imageVector = icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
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

            state.bannerMessage?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = msg,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (state.isInstructorAiOpen) {
                InstructorAiScreen(
                    state = state,
                    onClose = { viewModel.setInstructorAiOpen(false) },
                    onGenerateWarmup = viewModel::generateClassWarmup,
                    onSummarizeAttendance = viewModel::summarizeAttendanceWithAi,
                    onAskQuestion = viewModel::askInstructorAiQuestion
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
                        onRunCloudSetup = viewModel::runKotaGorontaloCloudSetup,
                        onPromoteStudent = viewModel::promoteStudentLevel,
                        onReissueUserBadge = viewModel::reissueUserBadgeByAdmin
                    )
                }
            }
        }
    }
}
