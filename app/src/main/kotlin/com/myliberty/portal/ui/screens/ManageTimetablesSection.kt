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


@Composable
internal fun ManageTimetablesSection(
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
                    "This removes ${entry.dayOfWeek} ${entry.startTime}â€“${entry.endTime} (${entry.room}) from the Timetable. " +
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
                    text = "${entry.dayOfWeek} Â· ${entry.startTime}â€“${entry.endTime} Â· ${entry.room}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                val meta = buildString {
                    append(entry.division.displayName)
                    entry.ageGroup?.let { append(" Â· ${it.displayName}") }
                    entry.academicLevel?.let { append(" Â· ${it.displayName}") }
                }
                Text(
                    text = "$meta Â· Instructor: ${entry.instructorName} Â· ${entry.branch.displayName}",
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
