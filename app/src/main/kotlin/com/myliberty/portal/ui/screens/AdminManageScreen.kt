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
                "Owner Access · Can manage all 6 Gorontalo branches & all roles"
            } else {
                "Operational Admin Access · Scoped to ${user.primaryBranch.displayName} (non-executive roles)"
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

private data class BranchOption(
    val label: String,
    val branches: List<Branch>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManagePeopleSection(
    state: PortalUiState,
    currentUserUid: String,
    isOwner: Boolean,
    defaultBranch: Branch,
    onAddPerson: (String, String, List<UserRole>, List<Branch>, Division?, AgeGroup?, AcademicLevel?) -> Unit,
    onImportRoster: (List<ParsedRosterRow>) -> Unit,
    onUpdatePerson: (String, String, String, List<UserRole>, List<Branch>, Division?, AgeGroup?, AcademicLevel?) -> Unit,
    onSetPersonActive: (String, Boolean) -> Unit,
    onPromoteStudent: (String) -> Unit,
    onReissueUserBadge: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedRoles by remember { mutableStateOf(listOf(UserRole.STUDENT)) }
    var selectedDivision by remember { mutableStateOf(Division.ENGLISH_COURSE) }
    var selectedAgeGroup by remember { mutableStateOf(AgeGroup.FRESHMAN) }
    var selectedLevel by remember { mutableStateOf(AcademicLevel.WARRIOR) }
    var formFeedback by remember { mutableStateOf<String?>(null) }
    var formIsError by remember { mutableStateOf(false) }

    val allowedRoles = remember(isOwner) {
        if (isOwner) {
            UserRole.entries
        } else {
            UserRole.entries.filter { it !in setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR) }
        }
    }

    // "All 6 Gorontalo Branches" option appears for Owner, Executives (Director/Vice Director), and Instructor Leader
    val supportsAllBranches = selectedRoles.any {
        it in setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR, UserRole.INSTRUCTOR_LEADER)
    }

    val branchOptions = remember(isOwner, defaultBranch, supportsAllBranches) {
        buildList {
            if (isOwner && supportsAllBranches) {
                add(BranchOption("All 6 Gorontalo Branches", Branch.entries))
            }
            val singleBranches = if (isOwner) Branch.entries else listOf(defaultBranch)
            singleBranches.forEach { b -> add(BranchOption(b.displayName, listOf(b))) }
        }
    }
    var selectedBranchOption by remember(branchOptions) {
        mutableStateOf(branchOptions.first())
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Add Staff or Student", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    formFeedback = null
                },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    formFeedback = null
                },
                label = { Text("Email Address (e.g. name@myliberty.sch.id)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Role Dropdown (supports multi-role: selecting a role adds/toggles it; tap pill below to remove)
            LibertyDropdown(
                label = "Add / Toggle Role (Multi-role supported)",
                selectedText = selectedRoles.joinToString(" · ") { it.displayName },
                options = allowedRoles,
                optionLabel = { role ->
                    val prefix = if (role in selectedRoles) "✓ " else ""
                    "$prefix${role.displayName} (${role.orgGroup})"
                },
                onSelect = { role ->
                    selectedRoles = if (role in selectedRoles) {
                        if (selectedRoles.size > 1) selectedRoles - role else selectedRoles
                    } else {
                        selectedRoles + role
                    }
                    formFeedback = null
                }
            )

            // Selected Roles removable pills
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                selectedRoles.forEach { role ->
                    InputChip(
                        selected = true,
                        onClick = {
                            if (selectedRoles.size > 1) selectedRoles = selectedRoles - role
                        },
                        label = { Text(if (selectedRoles.size > 1) "${role.displayName} ×" else role.displayName) }
                    )
                }
            }

            // Branch Dropdown (includes "All 6 Gorontalo Branches" for Owner / Executives / Instructor Leader)
            LibertyDropdown(
                label = "Branch Scope",
                selectedText = selectedBranchOption.label,
                options = branchOptions,
                optionLabel = { it.label },
                onSelect = { selectedBranchOption = it }
            )

            if (UserRole.STUDENT in selectedRoles) {
                LibertyDropdown(
                    label = "Student Division",
                    selectedText = selectedDivision.displayName,
                    options = Division.entries,
                    optionLabel = { it.displayName },
                    onSelect = { div ->
                        selectedDivision = div
                        selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
                    }
                )

                val ageOptions = AgeGroup.entries.filter {
                    it.isKidsDivision == (selectedDivision == Division.KIDS_DIVISION)
                }
                LibertyDropdown(
                    label = "Age Grouping",
                    selectedText = "${selectedAgeGroup.displayName} (${selectedAgeGroup.ageOrGradeHint})",
                    options = ageOptions,
                    optionLabel = { "${it.displayName} (${it.ageOrGradeHint})" },
                    onSelect = { selectedAgeGroup = it }
                )

                if (selectedDivision.hasAcademicLevels) {
                    LibertyDropdown(
                        label = "Academic Level (Course)",
                        selectedText = selectedLevel.displayName,
                        options = AcademicLevel.entries,
                        optionLabel = { it.displayName },
                        onSelect = { selectedLevel = it }
                    )
                }
            }

            formFeedback?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (formIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanEmail = email.trim()
                    when {
                        cleanName.isEmpty() -> {
                            formIsError = true
                            formFeedback = "Please enter the person's Full Name first."
                        }
                        cleanEmail.isEmpty() || !cleanEmail.contains("@") || !cleanEmail.contains(".") -> {
                            formIsError = true
                            formFeedback = "Please enter a valid Email Address (for example: name@myliberty.sch.id)."
                        }
                        else -> {
                            onAddPerson(
                                cleanName,
                                cleanEmail,
                                selectedRoles,
                                selectedBranchOption.branches,
                                if (UserRole.STUDENT in selectedRoles) selectedDivision else null,
                                if (UserRole.STUDENT in selectedRoles) selectedAgeGroup else null,
                                if (UserRole.STUDENT in selectedRoles && selectedDivision.hasAcademicLevels) selectedLevel else null
                            )
                            formIsError = false
                            formFeedback = "Created profile for $cleanName (${selectedBranchOption.label}) — see Directory below!"
                            name = ""
                            email = ""
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Create Profile & Auto-Generate Badge QR")
            }
        }
    }

    HorizontalDivider()
    var searchQuery by remember { mutableStateOf("") }
    val filteredUsers = remember(state.demoUsers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            state.demoUsers
        } else {
            state.demoUsers.filter { u ->
                u.displayName.lowercase().contains(q) ||
                    u.email.lowercase().contains(q) ||
                    u.badgeToken.lowercase().contains(q) ||
                    u.rolesSummary.lowercase().contains(q) ||
                    u.allBranches.any { it.displayName.lowercase().contains(q) } ||
                    (u.academicLevel?.displayName?.lowercase()?.contains(q) == true)
            }
        }
    }

    Text(
        text = "Directory (${filteredUsers.size} of ${state.demoUsers.size} People)",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Search name, email, role, level, or badge code...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    val context = LocalContext.current
    var badgeExportStatus by remember { mutableStateOf<String?>(null) }
    var importFeedback by remember { mutableStateOf<String?>(null) }
    var pendingImportResult by remember { mutableStateOf<RosterImportParseResult?>(null) }
    var editingUser by remember { mutableStateOf<PortalUser?>(null) }
    var pendingDeactivateUser by remember { mutableStateOf<PortalUser?>(null) }

    val allowedImportBranches = remember(isOwner, defaultBranch) {
        if (isOwner) Branch.entries else listOf(defaultBranch)
    }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Could not read selected file.")
            }.onSuccess { csvText ->
                val existingEmails = state.demoUsers.map { it.email }.toSet()
                pendingImportResult = RosterCsvImporter.parseRosterCsv(
                    csvText = csvText,
                    isOwner = isOwner,
                    allowedBranches = allowedImportBranches,
                    existingEmails = existingEmails
                )
                importFeedback = null
            }.onFailure { err ->
                importFeedback = "Could not open CSV file: ${err.localizedMessage ?: "unknown error"}"
            }
        }
    }

    pendingImportResult?.let { result ->
        AlertDialog(
            onDismissRequest = { pendingImportResult = null },
            title = { Text("Preview Roster Import") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Ready to import ${result.validRows.size} person(s) with auto-generated QR badges.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (result.validRows.isNotEmpty()) {
                        result.validRows.take(6).forEach { row ->
                            val roleNames = row.roles.joinToString(", ") { it.displayName }
                            val branchName = if (row.branches.size == Branch.entries.size) {
                                "All 6 Gorontalo Branches"
                            } else {
                                row.branches.joinToString(", ") { it.displayName }
                            }
                            Text(
                                text = "• ${row.displayName} ($roleNames · $branchName)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (result.validRows.size > 6) {
                            Text(
                                text = "...and ${result.validRows.size - 6} more people.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (result.skippedReasons.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Skipped (${result.skippedReasons.size} row(s)):",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        result.skippedReasons.take(6).forEach { reason ->
                            Text(
                                text = "• $reason",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (result.skippedReasons.size > 6) {
                            Text(
                                text = "...and ${result.skippedReasons.size - 6} more skipped.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportRoster(result.validRows)
                        importFeedback = "Imported ${result.validRows.size} people (${result.skippedReasons.size} skipped)."
                        pendingImportResult = null
                    },
                    enabled = result.validRows.isNotEmpty()
                ) {
                    Text("Import ${result.validRows.size} People")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportResult = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 1-Tap Bulk Roster CSV Import Card
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Bulk Import Roster (.csv from Excel / Sheets)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Upload 50–100 students or staff at once. Every person automatically gets a unique QR badge code, and duplicate emails are safely skipped.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val res = RosterCsvImporter.shareSampleTemplate(context)
                        importFeedback = if (res.isSuccess) {
                            "Opened sample CSV template! Fill it in Excel or Google Sheets, then tap 'Import CSV File'."
                        } else {
                            "Could not share template: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Sample CSV")
                }
                Button(
                    onClick = {
                        csvPickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                    },
                    enabled = !state.isCloudSyncing,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Import CSV File")
                }
            }
            importFeedback?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    editingUser?.let { target ->
        EditPersonDialog(
            target = target,
            isOwner = isOwner,
            defaultBranch = defaultBranch,
            allowedRoles = allowedRoles,
            onDismiss = { editingUser = null },
            onSave = { name, email, roles, branches, div, age, lvl ->
                onUpdatePerson(target.uid, name, email, roles, branches, div, age, lvl)
                editingUser = null
            }
        )
    }

    pendingDeactivateUser?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeactivateUser = null },
            title = { Text("Deactivate ${target.displayName}?") },
            text = {
                Text(
                    "Their QR badge (${target.badgeToken}) will stop working at the Kiosk immediately and they will be hidden from active roll calls. " +
                        "All past attendance and timecard history stays safely saved, and you can reactivate them anytime."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetPersonActive(target.uid, false)
                        pendingDeactivateUser = null
                    }
                ) {
                    Text("Deactivate")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeactivateUser = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    badgeExportStatus?.let { statusMsg ->
        Text(
            text = statusMsg,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
    if (filteredUsers.isEmpty()) {
        Text(
            text = "No people match \"$searchQuery\".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    val executiveRoleSet = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR)
    filteredUsers.forEach { u ->
        val branchDisplay = if (u.allBranches.size == Branch.entries.size) {
            "All 6 Gorontalo Branches"
        } else {
            u.allBranches.joinToString(", ") { it.displayName }
        }
        val nextLevel = if (u.badgeActive && u.studentDivision?.hasAcademicLevels == true && u.academicLevel != null) {
            AcademicLevel.entries.sortedBy { it.rank }.firstOrNull { it.rank > u.academicLevel.rank }
        } else {
            null
        }
        val canModifyTarget = isOwner || u.allRoles.none { it in executiveRoleSet }
        val isSelf = u.uid == currentUserUid
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (u.badgeActive) {
                    MaterialTheme.colorScheme.surfaceContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = u.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (!u.badgeActive) {
                        LibertyStatusBadge(
                            text = "Inactive",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                Text(
                    text = u.rolesSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (u.studentDivision != null) {
                    val studentMeta = buildString {
                        append(u.studentDivision.displayName)
                        u.ageGroup?.let { append(" · ${it.displayName}") }
                        u.academicLevel?.let { append(" · Level: ${it.displayName}") }
                    }
                    Text(
                        text = studentMeta,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = "$branchDisplay · Badge: ${u.badgeToken}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (nextLevel != null) {
                    Button(
                        onClick = { onPromoteStudent(u.uid) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Promote Level: ${u.academicLevel?.displayName} → ${nextLevel.displayName}")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val res = BadgeCardExporter.sharePrintableBadge(context, u)
                            badgeExportStatus = if (res.isSuccess) {
                                "Opened print/share sheet for ${u.displayName}'s Navy & Gold lanyard badge."
                            } else {
                                "Could not export badge: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Print Badge")
                    }
                    OutlinedButton(
                        onClick = { onReissueUserBadge(u.uid) },
                        enabled = u.badgeActive,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reissue Badge")
                    }
                }
                if (canModifyTarget) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { editingUser = u },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Edit Profile")
                        }
                        if (!isSelf) {
                            OutlinedButton(
                                onClick = {
                                    if (u.badgeActive) {
                                        pendingDeactivateUser = u
                                    } else {
                                        onSetPersonActive(u.uid, true)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (u.badgeActive) "Deactivate" else "Reactivate")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditPersonDialog(
    target: PortalUser,
    isOwner: Boolean,
    defaultBranch: Branch,
    allowedRoles: List<UserRole>,
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        email: String,
        roles: List<UserRole>,
        branches: List<Branch>,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) -> Unit
) {
    var fullName by remember(target.uid) { mutableStateOf(target.displayName) }
    var email by remember(target.uid) { mutableStateOf(target.email) }
    var selectedRoles by remember(target.uid) { mutableStateOf(target.allRoles.toSet()) }
    var selectedBranches by remember(target.uid) { mutableStateOf(target.allBranches) }
    var selectedDivision by remember(target.uid) { mutableStateOf(target.studentDivision ?: Division.ENGLISH_COURSE) }
    var selectedAgeGroup by remember(target.uid) {
        mutableStateOf(
            target.ageGroup ?: if (selectedDivision == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
        )
    }
    var selectedLevel by remember(target.uid) { mutableStateOf(target.academicLevel ?: AcademicLevel.WARRIOR) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val allBranchRoles = setOf(
        UserRole.OWNER,
        UserRole.DIRECTOR,
        UserRole.VICE_DIRECTOR,
        UserRole.INSTRUCTOR_LEADER
    )
    val canAssignAllBranches = isOwner && selectedRoles.any { it in allBranchRoles }
    val branchOptions = remember(isOwner, canAssignAllBranches, defaultBranch) {
        val list = mutableListOf<BranchOption>()
        if (canAssignAllBranches) {
            list.add(BranchOption("All 6 Gorontalo Branches", Branch.entries))
        }
        val singleBranches = if (isOwner) Branch.entries else listOf(defaultBranch)
        singleBranches.forEach { b -> list.add(BranchOption(b.displayName, listOf(b))) }
        list
    }
    val selectedBranchLabel = if (selectedBranches.size == Branch.entries.size && canAssignAllBranches) {
        "All 6 Gorontalo Branches"
    } else {
        selectedBranches.firstOrNull()?.displayName ?: defaultBranch.displayName
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        validationError = null
                    },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        validationError = null
                    },
                    label = { Text("Email Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LibertyDropdown(
                    label = "Add / Toggle Role",
                    selectedText = selectedRoles.joinToString(", ") { it.displayName },
                    options = allowedRoles,
                    optionLabel = { role ->
                        val check = if (role in selectedRoles) "✓ " else ""
                        "$check${role.displayName}"
                    },
                    onSelect = { role ->
                        val updated = if (role in selectedRoles && selectedRoles.size > 1) {
                            selectedRoles - role
                        } else {
                            selectedRoles + role
                        }
                        selectedRoles = updated
                        val stillAllowsAll = isOwner && updated.any { it in allBranchRoles }
                        if (!stillAllowsAll && selectedBranches.size > 1) {
                            selectedBranches = listOf(defaultBranch)
                        }
                    }
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectedRoles.forEach { role ->
                        InputChip(
                            selected = true,
                            onClick = {
                                if (selectedRoles.size > 1) {
                                    selectedRoles = selectedRoles - role
                                }
                            },
                            label = { Text(if (selectedRoles.size > 1) "${role.displayName} ×" else role.displayName) }
                        )
                    }
                }

                LibertyDropdown(
                    label = "Branch Assignment",
                    selectedText = selectedBranchLabel,
                    options = branchOptions,
                    optionLabel = { it.label },
                    onSelect = { selectedBranches = it.branches }
                )

                if (UserRole.STUDENT in selectedRoles) {
                    LibertyDropdown(
                        label = "Division",
                        selectedText = selectedDivision.displayName,
                        options = Division.entries,
                        optionLabel = { it.displayName },
                        onSelect = { div ->
                            selectedDivision = div
                            selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
                        }
                    )
                    val ageOptions = AgeGroup.entries.filter {
                        it.isKidsDivision == (selectedDivision == Division.KIDS_DIVISION)
                    }
                    LibertyDropdown(
                        label = "Age Grouping",
                        selectedText = selectedAgeGroup.displayName,
                        options = ageOptions,
                        optionLabel = { it.displayName },
                        onSelect = { selectedAgeGroup = it }
                    )
                    if (selectedDivision.hasAcademicLevels) {
                        LibertyDropdown(
                            label = "Academic Level (Course)",
                            selectedText = selectedLevel.displayName,
                            options = AcademicLevel.entries,
                            optionLabel = { it.displayName },
                            onSelect = { selectedLevel = it }
                        )
                    }
                }

                validationError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = fullName.trim()
                    val trimmedEmail = email.trim()
                    when {
                        trimmedName.isEmpty() -> validationError = "Full Name cannot be empty."
                        !trimmedEmail.contains("@") -> validationError = "Please enter a valid Email address."
                        else -> onSave(
                            trimmedName,
                            trimmedEmail,
                            selectedRoles.toList(),
                            selectedBranches,
                            if (UserRole.STUDENT in selectedRoles) selectedDivision else null,
                            if (UserRole.STUDENT in selectedRoles) selectedAgeGroup else null,
                            if (UserRole.STUDENT in selectedRoles && selectedDivision.hasAcademicLevels) selectedLevel else null
                        )
                    }
                }
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ManageGuardiansSection(
    state: PortalUiState,
    onLinkGuardian: (String, String) -> Unit,
    onUnlinkGuardian: (String, String) -> Unit
) {
    val parents = state.demoUsers.filter { u -> u.assignments.any { it.role == UserRole.PARENT } }
    val students = state.demoUsers.filter { u -> u.assignments.any { it.role == UserRole.STUDENT } }
    val studentsByUid = remember(state.demoUsers) { state.demoUsers.associateBy { it.uid } }

    var selectedParent by remember(parents) { mutableStateOf(parents.firstOrNull()) }
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    var linkFeedback by remember { mutableStateOf<String?>(null) }
    var pendingUnlink by remember { mutableStateOf<Pair<PortalUser, PortalUser>?>(null) }

    pendingUnlink?.let { (parent, child) ->
        AlertDialog(
            onDismissRequest = { pendingUnlink = null },
            title = { Text("Remove Guardian Link?") },
            text = {
                Text(
                    "Unlink ${parent.displayName} from ${child.displayName}? " +
                        "${parent.displayName} will no longer see ${child.displayName}'s attendance or submit excuse notes for them."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUnlinkGuardian(parent.uid, child.uid)
                        linkFeedback = "Removed link: ${parent.displayName} -/- ${child.displayName}."
                        pendingUnlink = null
                    }
                ) {
                    Text("Unlink")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnlink = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Verify & Link Parent to Child", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Child safety rule: Parents can never self-link. Only Owner or Operational Admin can verify and connect a parent to a student.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (parents.isEmpty() || students.isEmpty()) {
                Text(
                    text = "Add at least one Parent and one Student in the People tab first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                LibertyDropdown(
                    label = "Select Parent / Guardian",
                    selectedText = selectedParent?.displayName ?: "Choose Parent",
                    options = parents,
                    optionLabel = { "${it.displayName} (${it.email})" },
                    onSelect = { selectedParent = it }
                )

                LibertyDropdown(
                    label = "Select Student",
                    selectedText = selectedStudent?.displayName ?: "Choose Student",
                    options = students,
                    optionLabel = { "${it.displayName} (${it.studentDivision?.displayName ?: "Student"})" },
                    onSelect = { selectedStudent = it }
                )

                linkFeedback?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Button(
                    onClick = {
                        val p = selectedParent
                        val s = selectedStudent
                        if (p != null && s != null) {
                            onLinkGuardian(p.uid, s.uid)
                            linkFeedback = "Linked ${p.displayName} -> ${s.displayName}!"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Verify & Save Guardian Link")
                }
            }
        }
    }

    val existingLinks = remember(state.demoUsers, studentsByUid) {
        state.demoUsers.flatMap { parent ->
            parent.linkedStudentIds.mapNotNull { stuUid ->
                studentsByUid[stuUid]?.let { child -> parent to child }
            }
        }
    }

    HorizontalDivider()
    Text(
        text = "Verified Parent–Child Links (${existingLinks.size})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
    if (existingLinks.isEmpty()) {
        Text(
            text = "No verified guardian links yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    existingLinks.forEach { (parent, child) ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${parent.displayName} → ${child.displayName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${child.studentDivision?.displayName ?: "Student"} · ${child.primaryBranch.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { pendingUnlink = parent to child }) {
                    Text("Unlink")
                }
            }
        }
    }
}

@Composable
private fun ManageTimetablesSection(
    state: PortalUiState,
    isOwner: Boolean,
    defaultBranch: Branch,
    onAddTimetable: (Branch, Division, String, String, String, String, String, String, AgeGroup?, AcademicLevel?) -> Unit,
    onUpdateTimetable: (String, Branch, Division, String, String, String, String, String, String, AgeGroup?, AcademicLevel?) -> Unit,
    onDeleteTimetable: (String) -> Unit
) {
    val allowedBranches = if (isOwner) Branch.entries else listOf(defaultBranch)
    var selectedBranch by remember { mutableStateOf(defaultBranch) }
    var selectedDivision by remember { mutableStateOf(Division.ENGLISH_COURSE) }
    var selectedDay by remember { mutableStateOf("Mon") }
    var className by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("Room 101") }
    var instructor by remember { mutableStateOf("Rina Suleman") }
    var startTime by remember { mutableStateOf("14:00") }
    var endTime by remember { mutableStateOf("15:30") }
    var selectedAgeGroup by remember { mutableStateOf(AgeGroup.FRESHMAN) }
    var selectedLevel by remember { mutableStateOf(AcademicLevel.WARRIOR) }
    var scheduleFeedback by remember { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<TimetableEntry?>(null) }
    var pendingDeleteEntry by remember { mutableStateOf<TimetableEntry?>(null) }

    editingEntry?.let { entry ->
        EditTimetableDialog(
            entry = entry,
            allowedBranches = allowedBranches,
            onDismiss = { editingEntry = null },
            onSave = { branch, div, name, rm, instr, day, start, end, age, lvl ->
                onUpdateTimetable(entry.id, branch, div, name, rm, instr, day, start, end, age, lvl)
                editingEntry = null
            }
        )
    }

    pendingDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            title = { Text("Remove '${entry.className}'?") },
            text = {
                Text(
                    "This removes ${entry.dayOfWeek} ${entry.startTime}–${entry.endTime} (${entry.room}) from the Timetable. " +
                        "Past attendance records will stay safely saved."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTimetable(entry.id)
                        pendingDeleteEntry = null
                    }
                ) {
                    Text("Remove Class")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Add Class to Timetable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            LibertyDropdown(
                label = "Branch",
                selectedText = selectedBranch.displayName,
                options = allowedBranches,
                optionLabel = { it.displayName },
                onSelect = { selectedBranch = it }
            )

            LibertyDropdown(
                label = "Division",
                selectedText = selectedDivision.displayName,
                options = Division.entries,
                optionLabel = { it.displayName },
                onSelect = { div ->
                    selectedDivision = div
                    selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
                }
            )

            LibertyDropdown(
                label = "Day of Week",
                selectedText = selectedDay,
                options = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat"),
                optionLabel = { it },
                onSelect = { selectedDay = it }
            )

            OutlinedTextField(
                value = className,
                onValueChange = {
                    className = it
                    scheduleFeedback = null
                },
                label = { Text("Class Name (e.g. English Elite A)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = instructor,
                    onValueChange = { instructor = it },
                    label = { Text("Instructor") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = { Text("Start (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = endTime,
                    onValueChange = { endTime = it },
                    label = { Text("End (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            scheduleFeedback?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            Button(
                onClick = {
                    if (className.isBlank()) {
                        scheduleFeedback = "Please enter a Class Name first."
                    } else {
                        onAddTimetable(
                            selectedBranch,
                            selectedDivision,
                            className,
                            room,
                            instructor,
                            selectedDay,
                            startTime,
                            endTime,
                            selectedAgeGroup,
                            if (selectedDivision.hasAcademicLevels) selectedLevel else null
                        )
                        scheduleFeedback = "Added '$className' ($selectedDay $startTime-$endTime) to Timetable!"
                        className = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Class Schedule")
            }
        }
    }

    val manageableTimetables = remember(state.timetable, isOwner, defaultBranch) {
        if (isOwner) state.timetable else state.timetable.filter { it.branch == defaultBranch }
    }

    HorizontalDivider()
    Text(
        text = "Scheduled Classes (${manageableTimetables.size})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
    if (manageableTimetables.isEmpty()) {
        Text(
            text = "No scheduled classes yet. Add your first class above.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    manageableTimetables.forEach { entry ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(entry.className, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${entry.dayOfWeek} · ${entry.startTime}–${entry.endTime} · ${entry.room}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                val meta = buildString {
                    append(entry.division.displayName)
                    entry.ageGroup?.let { append(" · ${it.displayName}") }
                    entry.academicLevel?.let { append(" · ${it.displayName}") }
                }
                Text(
                    text = "$meta · Instructor: ${entry.instructorName} · ${entry.branch.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { editingEntry = entry },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Edit Class")
                    }
                    OutlinedButton(
                        onClick = { pendingDeleteEntry = entry },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Remove")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditTimetableDialog(
    entry: TimetableEntry,
    allowedBranches: List<Branch>,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    var selectedBranch by remember(entry.id) { mutableStateOf(entry.branch) }
    var selectedDivision by remember(entry.id) { mutableStateOf(entry.division) }
    var selectedDay by remember(entry.id) { mutableStateOf(entry.dayOfWeek) }
    var className by remember(entry.id) { mutableStateOf(entry.className) }
    var room by remember(entry.id) { mutableStateOf(entry.room) }
    var instructor by remember(entry.id) { mutableStateOf(entry.instructorName) }
    var startTime by remember(entry.id) { mutableStateOf(entry.startTime) }
    var endTime by remember(entry.id) { mutableStateOf(entry.endTime) }
    var selectedAgeGroup by remember(entry.id) {
        mutableStateOf(
            entry.ageGroup ?: if (entry.division == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
        )
    }
    var selectedLevel by remember(entry.id) { mutableStateOf(entry.academicLevel ?: AcademicLevel.WARRIOR) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Class Schedule") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LibertyDropdown(
                    label = "Branch",
                    selectedText = selectedBranch.displayName,
                    options = allowedBranches,
                    optionLabel = { it.displayName },
                    onSelect = { selectedBranch = it }
                )
                LibertyDropdown(
                    label = "Division",
                    selectedText = selectedDivision.displayName,
                    options = Division.entries,
                    optionLabel = { it.displayName },
                    onSelect = { div ->
                        selectedDivision = div
                        selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
                    }
                )
                LibertyDropdown(
                    label = "Day of Week",
                    selectedText = selectedDay,
                    options = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat"),
                    optionLabel = { it },
                    onSelect = { selectedDay = it }
                )
                val ageOptions = AgeGroup.entries.filter {
                    it.isKidsDivision == (selectedDivision == Division.KIDS_DIVISION)
                }
                LibertyDropdown(
                    label = "Age Grouping",
                    selectedText = selectedAgeGroup.displayName,
                    options = ageOptions,
                    optionLabel = { it.displayName },
                    onSelect = { selectedAgeGroup = it }
                )
                if (selectedDivision.hasAcademicLevels) {
                    LibertyDropdown(
                        label = "Academic Level (Course)",
                        selectedText = selectedLevel.displayName,
                        options = AcademicLevel.entries,
                        optionLabel = { it.displayName },
                        onSelect = { selectedLevel = it }
                    )
                }
                OutlinedTextField(
                    value = className,
                    onValueChange = {
                        className = it
                        validationError = null
                    },
                    label = { Text("Class Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructor,
                    onValueChange = { instructor = it },
                    label = { Text("Instructor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Start (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("End (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                validationError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (className.isBlank()) {
                        validationError = "Class Name cannot be empty."
                    } else {
                        onSave(
                            selectedBranch,
                            selectedDivision,
                            className.trim(),
                            room.trim(),
                            instructor.trim(),
                            selectedDay,
                            startTime.trim(),
                            endTime.trim(),
                            selectedAgeGroup,
                            if (selectedDivision.hasAcademicLevels) selectedLevel else null
                        )
                    }
                }
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
