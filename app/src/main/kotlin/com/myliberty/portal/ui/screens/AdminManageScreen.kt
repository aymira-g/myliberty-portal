package com.myliberty.portal.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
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
        createParentProfile: Boolean
    ) -> Unit,
    onArchiveApplication: (applicationId: String, reason: String) -> Unit,
    onRestoreApplication: (applicationId: String) -> Unit,
    onRunCloudSetup: () -> Unit,
    onPromoteStudent: (studentUid: String) -> Unit,
    onReissueUserBadge: (targetUid: String) -> Unit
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
                text = "Only Owner and Operational Admin can manage people, guardian links, and timetables.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    val isOwner = user.isOwner
    var selectedSection by remember { mutableIntStateOf(0) } // 0=People, 1=Guardians, 2=Timetables

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Admin Management",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (isOwner) {
                "Owner Access Â· Can manage all 6 Gorontalo branches & all roles"
            } else {
                "Operational Admin Access Â· Scoped to ${user.primaryBranch.displayName} (non-executive roles)"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )

        // 1-Tap Kota Gorontalo Cloud Setup Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Kota Gorontalo Cloud Setup (1-Tap)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = if (state.isLiveFirebaseSession) {
                        "Registers your approved Kota Gorontalo Front Office Kiosk in Firestore and seeds starter schedules so multiple devices sync live."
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
                    Text(if (state.isCloudSyncing) "Syncing with Firebase..." else "Initialize Kota Gorontalo Cloud")
                }
            }
        }

        val sections = listOf(
            "People" to Icons.Filled.People,
            "Guardians" to Icons.Filled.FamilyRestroom,
            "Timetables" to Icons.Filled.CalendarMonth,
            "Intake" to Icons.Filled.PersonAdd
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_section_tabs")
        ) {
            sections.forEachIndexed { idx, (label, icon) ->
                SegmentedButton(
                    selected = selectedSection == idx,
                    onClick = { selectedSection = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = sections.size),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = selectedSection == idx) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
        }

        when (selectedSection) {
            0 -> ManagePeopleSection(
                state = state,
                currentUserUid = user.uid,
                isOwner = isOwner,
                defaultBranch = user.primaryBranch,
                onAddPerson = onAddPerson,
                onImportRoster = onImportRoster,
                onUpdatePerson = onUpdatePerson,
                onSetPersonActive = onSetPersonActive,
                onPromoteStudent = onPromoteStudent,
                onReissueUserBadge = onReissueUserBadge
            )
            1 -> ManageGuardiansSection(
                state = state,
                onLinkGuardian = onLinkGuardian,
                onUnlinkGuardian = onUnlinkGuardian
            )
            2 -> ManageTimetablesSection(
                state = state,
                isOwner = isOwner,
                defaultBranch = user.primaryBranch,
                onAddTimetable = onAddTimetable,
                onUpdateTimetable = onUpdateTimetable,
                onDeleteTimetable = onDeleteTimetable
            )
            3 -> StudentIntakeCockpit(
                state = state,
                onSubmitApplication = onSubmitApplication,
                onApproveApplication = onApproveApplication,
                onArchiveApplication = onArchiveApplication,
                onRestoreApplication = onRestoreApplication
            )
        }
    }
}

