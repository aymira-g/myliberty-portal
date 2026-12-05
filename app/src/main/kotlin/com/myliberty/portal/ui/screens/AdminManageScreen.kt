package com.myliberty.portal.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.qr.BadgeCardExporter
import com.myliberty.portal.ui.PortalUiState

/**
 * In-App Admin Management Screen.
 * Strictly restricted to Owner and Operational Admin.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminManageScreen(
    state: PortalUiState,
    onAddPerson: (
        displayName: String,
        email: String,
        roles: List<UserRole>,
        branch: Branch,
        studentDivision: Division?,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?
    ) -> Unit,
    onLinkGuardian: (parentUid: String, studentUid: String) -> Unit,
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
    onRunCloudSetup: () -> Unit
) {
    val activeAssignment = state.activeAssignment ?: return
    val activeRole = activeAssignment.role
    if (!activeRole.canManageDirectory) {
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

    val isOwner = activeRole == UserRole.OWNER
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
                "Operational Admin Access · Scoped to ${activeAssignment.branch.displayName} (non-executive roles)"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )

        // 1-Tap Kota Gorontalo Cloud Setup Card (Registers approved Kiosk + starter timetables in Firestore)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Kota Gorontalo Cloud Setup (1-Tap)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isCloudSyncing) "Syncing with Firebase..." else "Initialize Kota Gorontalo Cloud")
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("People", "Guardians", "Timetables").forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedSection == idx,
                    onClick = { selectedSection = idx },
                    label = { Text(label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (selectedSection) {
            0 -> ManagePeopleSection(
                state = state,
                isOwner = isOwner,
                defaultBranch = activeAssignment.branch,
                onAddPerson = onAddPerson
            )
            1 -> ManageGuardiansSection(
                state = state,
                onLinkGuardian = onLinkGuardian
            )
            2 -> ManageTimetablesSection(
                isOwner = isOwner,
                defaultBranch = activeAssignment.branch,
                onAddTimetable = onAddTimetable
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManagePeopleSection(
    state: PortalUiState,
    isOwner: Boolean,
    defaultBranch: Branch,
    onAddPerson: (String, String, List<UserRole>, Branch, Division?, AgeGroup?, AcademicLevel?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedBranch by remember { mutableStateOf(defaultBranch) }
    var selectedRoles by remember { mutableStateOf(setOf(UserRole.STUDENT)) }
    var selectedDivision by remember { mutableStateOf(Division.ENGLISH_COURSE) }
    var selectedAgeGroup by remember { mutableStateOf(AgeGroup.FRESHMAN) }
    var selectedLevel by remember { mutableStateOf(AcademicLevel.WARRIOR) }

    val allowedRoles = remember(isOwner) {
        if (isOwner) {
            UserRole.entries
        } else {
            // Operational Admin cannot grant Owner / Executive roles
            UserRole.entries.filter { it !in setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR) }
        }
    }
    val allowedBranches = remember(isOwner, defaultBranch) {
        if (isOwner) Branch.entries else listOf(defaultBranch)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Add Staff or Student", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Branch", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                allowedBranches.forEach { branch ->
                    FilterChip(
                        selected = selectedBranch == branch,
                        onClick = { selectedBranch = branch },
                        label = { Text(branch.displayName) }
                    )
                }
            }

            Text("Role(s) — Multi-role supported", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                allowedRoles.forEach { role ->
                    val isSelected = role in selectedRoles
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedRoles = if (isSelected && selectedRoles.size > 1) {
                                selectedRoles - role
                            } else {
                                selectedRoles + role
                            }
                        },
                        label = { Text(role.displayName) }
                    )
                }
            }

            if (UserRole.STUDENT in selectedRoles) {
                Text("Student Division", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Division.entries.forEach { div ->
                        FilterChip(
                            selected = selectedDivision == div,
                            onClick = {
                                selectedDivision = div
                                selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
                            },
                            label = { Text(div.displayName) }
                        )
                    }
                }

                val ageOptions = AgeGroup.entries.filter {
                    it.isKidsDivision == (selectedDivision == Division.KIDS_DIVISION)
                }
                Text("Age Grouping", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ageOptions.forEach { ag ->
                        FilterChip(
                            selected = selectedAgeGroup == ag,
                            onClick = { selectedAgeGroup = ag },
                            label = { Text("${ag.displayName} (${ag.ageOrGradeHint})") }
                        )
                    }
                }

                if (selectedDivision.hasAcademicLevels) {
                    Text("Academic Level (Course)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AcademicLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = selectedLevel == lvl,
                                onClick = { selectedLevel = lvl },
                                label = { Text(lvl.displayName) }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (name.isNotBlank() && email.isNotBlank()) {
                        onAddPerson(
                            name,
                            email,
                            selectedRoles.toList(),
                            selectedBranch,
                            if (UserRole.STUDENT in selectedRoles) selectedDivision else null,
                            if (UserRole.STUDENT in selectedRoles) selectedAgeGroup else null,
                            if (UserRole.STUDENT in selectedRoles && selectedDivision.hasAcademicLevels) selectedLevel else null
                        )
                        name = ""
                        email = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Create Profile & Auto-Generate Badge QR")
            }
        }
    }

    HorizontalDivider()
    Text("Directory (${state.demoUsers.size} People)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    val context = LocalContext.current
    var badgeExportStatus by remember { mutableStateOf<String?>(null) }
    badgeExportStatus?.let { statusMsg ->
        Text(
            text = statusMsg,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
    state.demoUsers.forEach { u ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(u.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = u.assignments.joinToString(" · ") { it.role.displayName },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${u.primaryBranch.displayName} · Badge: ${u.badgeToken}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val res = BadgeCardExporter.sharePrintableBadge(context, u)
                        badgeExportStatus = if (res.isSuccess) {
                            "Opened print/share sheet for ${u.displayName}'s Navy & Gold lanyard badge."
                        } else {
                            "Could not export badge: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Share / Print Lanyard Badge PNG")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageGuardiansSection(
    state: PortalUiState,
    onLinkGuardian: (String, String) -> Unit
) {
    val parents = state.demoUsers.filter { u -> u.assignments.any { it.role == UserRole.PARENT } }
    val students = state.demoUsers.filter { u -> u.assignments.any { it.role == UserRole.STUDENT } }

    var selectedParentUid by remember(parents) { mutableStateOf(parents.firstOrNull()?.uid.orEmpty()) }
    var selectedStudentUid by remember(students) { mutableStateOf(students.firstOrNull()?.uid.orEmpty()) }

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

            Text("Select Parent / Guardian", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                parents.forEach { p ->
                    FilterChip(
                        selected = selectedParentUid == p.uid,
                        onClick = { selectedParentUid = p.uid },
                        label = { Text(p.displayName) }
                    )
                }
            }

            Text("Select Student", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                students.forEach { s ->
                    FilterChip(
                        selected = selectedStudentUid == s.uid,
                        onClick = { selectedStudentUid = s.uid },
                        label = { Text(s.displayName) }
                    )
                }
            }

            Button(
                onClick = {
                    if (selectedParentUid.isNotBlank() && selectedStudentUid.isNotBlank()) {
                        onLinkGuardian(selectedParentUid, selectedStudentUid)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Verify & Save Guardian Link")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageTimetablesSection(
    isOwner: Boolean,
    defaultBranch: Branch,
    onAddTimetable: (Branch, Division, String, String, String, String, String, String, AgeGroup?, AcademicLevel?) -> Unit
) {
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

    val allowedBranches = if (isOwner) Branch.entries else listOf(defaultBranch)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Add Class to Timetable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            if (allowedBranches.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allowedBranches.forEach { b ->
                        FilterChip(
                            selected = selectedBranch == b,
                            onClick = { selectedBranch = b },
                            label = { Text(b.displayName) }
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Division.entries.forEach { div ->
                    FilterChip(
                        selected = selectedDivision == div,
                        onClick = {
                            selectedDivision = div
                            selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
                        },
                        label = { Text(div.displayName) }
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri").forEach { d ->
                    FilterChip(
                        selected = selectedDay == d,
                        onClick = { selectedDay = d },
                        label = { Text(d) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = className,
                onValueChange = { className = it },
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

            Button(
                onClick = {
                    if (className.isNotBlank()) {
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
                        className = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Class Schedule")
            }
        }
    }
}
