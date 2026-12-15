package com.myliberty.portal.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import com.myliberty.portal.model.PaymentPlan
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.myliberty.portal.export.ParsedRosterRow
import com.myliberty.portal.export.RosterCsvImporter
import com.myliberty.portal.export.RosterImportParseResult
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.qr.BadgeCardExporter
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyStatusBadge

/**
 * In-App Admin Management Screen.
 * Strictly restricted to Owner and Operational Admin.
 * Uses clean Material 3 dropdowns, supports "All 6 Gorontalo Branches" for Owner/Executives/Instructor Leader,
 * and shows immediate inline validation & save feedback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminManageScreen(
    state: PortalUiState,
    onAddPerson: (
        displayName: String,
        email: String,
        roles: List<UserRole>,
        branches: List<Branch>,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) -> Unit,
    onImportRoster: (List<ParsedRosterRow>) -> Unit,
    onUpdatePerson: (
        targetUid: String,
        displayName: String,
        email: String,
        roles: List<UserRole>,
        branches: List<Branch>,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) -> Unit,
    onSetPersonActive: (targetUid: String, active: Boolean) -> Unit,
    onLinkGuardian: (parentUid: String, studentUid: String) -> Unit,
    onUnlinkGuardian: (parentUid: String, studentUid: String) -> Unit,
    onAddTimetable: (
        branch: Branch,
        division: Division,
        className: String,
        room: String,
        instructorName: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) -> Unit,
    onUpdateTimetable: (
        entryId: String,
        branch: Branch,
        division: Division,
        className: String,
        room: String,
        instructorName: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) -> Unit,
    onDeleteTimetable: (entryId: String) -> Unit,
    onSubmitApplication: (
        studentName: String,
        studentEmail: String,
        parentName: String,
        parentPhone: String,
        branch: Branch,
        division: Division,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        notes: String
    ) -> Unit,
    onApproveApplication: (
        applicationId: String,
        division: Division,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        paymentPlan: PaymentPlan,
        createParentProfile: Boolean,
        classBatchId: String?
    ) -> Unit,
    onArchiveApplication: (applicationId: String, reason: String) -> Unit,
    onRestoreApplication: (applicationId: String) -> Unit,
    onRunCloudSetup: () -> Unit,
    onPromoteStudent: (studentUid: String) -> Unit,
    onReissueUserBadge: (targetUid: String) -> Unit,
    onLoadMoreUsers: () -> Unit = {}
) {
    val user = state.currentUser ?: return
    if (!user.canManageDirectory) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Text(
                text = "Restricted Area",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = "Only Owner, Operational Admin (HR — Staff & Instructors only), Front Office, and Division Manager (Students & Parents) can manage directory records.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    val isOwner = user.isOwner
    val showGuardiansTab = user.canManageStudentDirectory
    val showTimetablesTab = user.canManageClasses
    val showIntakeTab = user.canAccessStudentIntake
    val showCloudSetup = user.canManageStaffDirectory
    val sections = remember(showGuardiansTab, showTimetablesTab, showIntakeTab) {
        buildList {
            add("People")
            if (showGuardiansTab) add("Guardians")
            if (showTimetablesTab) add("Timetables")
            if (showIntakeTab) add("Intake")
        }
    }
    var selectedSection by remember(sections) { mutableIntStateOf(0) }
    var isCloudSetupExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = when {
                    isOwner || (user.canManageStaffDirectory && user.canManageStudentDirectory) -> "Admin Management"
                    user.canManageStaffDirectory -> "Staff Directory (HR)"
                    else -> "Student & Parent Management"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    isOwner -> "Owner Access · Can manage all 6 Gorontalo branches & all roles"
                    user.canManageStaffDirectory && user.canManageStudentDirectory ->
                        "Branch Directory Access · Scoped to ${user.primaryBranch.displayName} (non-executive staff, students & parents)"
                    user.canManageStaffDirectory ->
                        "Operational Admin (HR) · Scoped to ${user.primaryBranch.displayName} (non-executive staff & instructors only)"
                    else ->
                        "Student & Parent Directory · Scoped to ${user.primaryBranch.displayName} (students, parents & guardian links)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Collapsible 1-Tap Branch Cloud Setup Bar (Owner: all 6 branches & schedules; Operational Admin: branch Kiosk device)
        if (showCloudSetup) {
        val cloudSetupTitle = if (isOwner) {
            "6-Branch Cloud Setup"
        } else {
            "${user.primaryBranch.displayName} Kiosk Setup"
        }
        Card(
            onClick = { isCloudSetupExpanded = !isCloudSetupExpanded },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = cloudSetupTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isCloudSetupExpanded) "Tap to hide" else "Tap to register branch Kiosks & starter schedules",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                    Icon(
                        imageVector = if (isCloudSetupExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isCloudSetupExpanded) "Collapse setup" else "Expand setup",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                AnimatedVisibility(visible = isCloudSetupExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (state.isLiveFirebaseSession) {
                                if (isOwner) {
                                    "Registers approved Front Office Kiosks for all 6 equal Gorontalo branches in Firestore and seeds starter schedules so multiple devices sync live."
                                } else {
                                    "Registers the approved ${user.primaryBranch.displayName} Front Office Kiosk in Firestore so branch devices sync live."
                                }
                            } else {
                                "Sign in with a real Firebase Owner or Operational Admin account to run live cloud setup."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = onRunCloudSetup,
                            enabled = !state.isCloudSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_cloud_setup_button")
                        ) {
                            Text(
                                if (state.isCloudSyncing) {
                                    "Syncing with Firebase..."
                                } else if (isOwner) {
                                    "Initialize All 6 Branches in Cloud"
                                } else {
                                    "Register ${user.primaryBranch.displayName} Kiosk"
                                }
                            )
                        }
                    }
                }
            }
        }
        }

        if (sections.size > 1) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_section_tabs")
        ) {
            sections.forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedSection == idx,
                    onClick = { selectedSection = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = sections.size),
                    icon = {},
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
        }
        }

        val activeLabel = sections.getOrElse(selectedSection) { "People" }
        when (activeLabel) {
            "People" -> ManagePeopleSection(
                state = state,
                currentUser = user,
                onAddPerson = onAddPerson,
                onImportRoster = onImportRoster,
                onUpdatePerson = onUpdatePerson,
                onSetPersonActive = onSetPersonActive,
                onPromoteStudent = onPromoteStudent,
                onReissueUserBadge = onReissueUserBadge,
                onLoadMoreUsers = onLoadMoreUsers
            )
            "Guardians" -> ManageGuardiansSection(
                state = state,
                currentUser = user,
                onLinkGuardian = onLinkGuardian,
                onUnlinkGuardian = onUnlinkGuardian
            )
            "Timetables" -> ManageTimetablesSection(
                state = state,
                isOwner = isOwner,
                allowedBranches = if (isOwner) Branch.entries else user.allBranches,
                onAddTimetable = onAddTimetable,
                onUpdateTimetable = onUpdateTimetable,
                onDeleteTimetable = onDeleteTimetable
            )
            "Intake" -> StudentIntakeCockpit(
                state = state,
                onSubmitApplication = onSubmitApplication,
                onApproveApplication = onApproveApplication,
                onArchiveApplication = onArchiveApplication,
                onRestoreApplication = onRestoreApplication
            )
        }
    }
}

