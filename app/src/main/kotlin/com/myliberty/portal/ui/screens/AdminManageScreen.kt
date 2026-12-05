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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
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
 * Uses clean Material 3 dropdowns, supports "All 6 Gorontalo Branches" for Owner/Executives/Instructor Leader,
 * and shows immediate inline validation & save feedback.
 */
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
                defaultBranch = user.primaryBranch,
                onAddPerson = onAddPerson,
                onPromoteStudent = onPromoteStudent,
                onReissueUserBadge = onReissueUserBadge
            )
            1 -> ManageGuardiansSection(
                state = state,
                onLinkGuardian = onLinkGuardian
            )
            2 -> ManageTimetablesSection(
                isOwner = isOwner,
                defaultBranch = user.primaryBranch,
                onAddTimetable = onAddTimetable
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> LibertyDropdown(
    label: String,
    selectedText: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { item ->
                DropdownMenuItem(
                    text = { Text(optionLabel(item)) },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    }
                )
            }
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
    isOwner: Boolean,
    defaultBranch: Branch,
    onAddPerson: (String, String, List<UserRole>, List<Branch>, Division?, AgeGroup?, AcademicLevel?) -> Unit,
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
    filteredUsers.forEach { u ->
        val branchDisplay = if (u.allBranches.size == Branch.entries.size) {
            "All 6 Gorontalo Branches"
        } else {
            u.allBranches.joinToString(", ") { it.displayName }
        }
        val nextLevel = if (u.studentDivision?.hasAcademicLevels == true && u.academicLevel != null) {
            AcademicLevel.entries.sortedBy { it.rank }.firstOrNull { it.rank > u.academicLevel.rank }
        } else {
            null
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(u.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reissue Badge")
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageGuardiansSection(
    state: PortalUiState,
    onLinkGuardian: (String, String) -> Unit
) {
    val parents = state.demoUsers.filter { u -> u.assignments.any { it.role == UserRole.PARENT } }
    val students = state.demoUsers.filter { u -> u.assignments.any { it.role == UserRole.STUDENT } }

    var selectedParent by remember(parents) { mutableStateOf(parents.firstOrNull()) }
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    var linkFeedback by remember { mutableStateOf<String?>(null) }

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
}

@Composable
private fun ManageTimetablesSection(
    isOwner: Boolean,
    defaultBranch: Branch,
    onAddTimetable: (Branch, Division, String, String, String, String, String, String, AgeGroup?, AcademicLevel?) -> Unit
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
}
