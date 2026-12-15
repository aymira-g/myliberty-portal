package com.myliberty.portal.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.ApplicationStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.PaymentPlan
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.StudentApplication
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar

/**
 * Full-screen Student Intake wrapper opened from Home for Front Office & Division Marketing.
 */
@Composable
fun StudentIntakeScreen(
    state: PortalUiState,
    onClose: () -> Unit,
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
    onRestoreApplication: (applicationId: String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LibertySubScreenTopBar(
            onBack = onClose,
            backButtonTestTag = "intake_back_button"
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Student Intake & Admissions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Log inquiries, detect duplicates, message parents & enroll",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        StudentIntakeCockpit(
            state = state,
            onSubmitApplication = onSubmitApplication,
            onApproveApplication = onApproveApplication,
            onArchiveApplication = onArchiveApplication,
            onRestoreApplication = onRestoreApplication
        )
    }
}

/**
 * Reusable Admissions Cockpit embedded in BOTH Manage → Intake (Owner, Front Office, Division Manager)
 * and StudentIntakeScreen (Executives, Division Manager, Operational Leader, Front Office, Division Marketing).
 * Operational Admin is strictly HR and excluded from Student Intake.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentIntakeCockpit(
    state: PortalUiState,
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
    onRestoreApplication: (applicationId: String) -> Unit
) {
    val user = state.currentUser ?: return
    val context = LocalContext.current
    val canApprove = user.canApproveStudentIntake
    val canArchiveOrRestore = user.canArchiveStudentIntake
    val allowedBranches = remember(user) {
        if (user.isOwner) Branch.entries else user.allBranches
    }

    var activeStatusTab by remember { mutableIntStateOf(0) } // 0=Pending, 1=Approved, 2=Archived
    var selectedBranchFilter by remember(user.uid) { mutableStateOf<Branch?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var whatsappError by remember { mutableStateOf<String?>(null) }
    var showNewInquiryDialog by remember { mutableStateOf(false) }
    var approvingApp by remember { mutableStateOf<StudentApplication?>(null) }
    var archivingApp by remember { mutableStateOf<StudentApplication?>(null) }

    val scopedApps = remember(state.studentApplications, user, selectedBranchFilter) {
        val base = if (user.canViewAllBranches) {
            state.studentApplications
        } else {
            state.studentApplications.filter { it.branch in user.allBranches }
        }
        selectedBranchFilter?.let { branch -> base.filter { it.branch == branch } } ?: base
    }
    val pendingCount = scopedApps.count { it.status == ApplicationStatus.PENDING }
    val approvedCount = scopedApps.count { it.status == ApplicationStatus.APPROVED }
    val archivedCount = scopedApps.count { it.status == ApplicationStatus.ARCHIVED }

    val selectedStatus = when (activeStatusTab) {
        0 -> ApplicationStatus.PENDING
        1 -> ApplicationStatus.APPROVED
        else -> ApplicationStatus.ARCHIVED
    }

    val filteredApps = remember(scopedApps, selectedStatus, searchQuery) {
        val q = searchQuery.trim().lowercase()
        scopedApps.filter { app ->
            app.status == selectedStatus && (
                q.isEmpty() ||
                    app.studentName.lowercase().contains(q) ||
                    app.studentEmail.lowercase().contains(q) ||
                    app.parentName.lowercase().contains(q) ||
                    app.parentPhone.lowercase().contains(q)
                )
        }
    }

    if (showNewInquiryDialog) {
        NewInquiryDialog(
            allowedBranches = allowedBranches,
            onDismiss = { showNewInquiryDialog = false },
            onSubmit = { name, email, pName, pPhone, branch, div, age, lvl, notes ->
                onSubmitApplication(name, email, pName, pPhone, branch, div, age, lvl, notes)
                showNewInquiryDialog = false
            }
        )
    }

    approvingApp?.let { app ->
        val dupWarnings = remember(app, state.demoUsers, state.studentApplications) {
            computeDuplicateWarnings(app, state)
        }
        val availableBatches = remember(state.timetable, state.demoUsers, app.branch, user) {
            if (!user.canManageClasses) emptyList()
            else state.timetable.filter { it.branch == app.branch && it.canEnrollMoreActive(state.demoUsers) }
        }
        ApprovePlacementDialog(
            app = app,
            duplicateWarnings = dupWarnings,
            availableBatches = availableBatches,
            users = state.demoUsers,
            onDismiss = { approvingApp = null },
            onConfirm = { div, age, lvl, plan, createParent, batchId ->
                onApproveApplication(app.id, div, age, lvl, plan, createParent, batchId)
                approvingApp = null
            }
        )
    }

    archivingApp?.let { app ->
        ArchiveApplicationDialog(
            app = app,
            onDismiss = { archivingApp = null },
            onConfirm = { reason ->
                onArchiveApplication(app.id, reason)
                archivingApp = null
            }
        )
    }

    if (user.canSubmitStudentIntake) {
        Button(
            onClick = { showNewInquiryDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+ Log Walk-In / New Student Inquiry")
        }
    }

    if (user.canViewAllBranches) {
        val branchOptions: List<Branch?> = listOf(null) + Branch.entries
        LibertyDropdown(
            label = "Branch Scope",
            selectedText = selectedBranchFilter?.displayName ?: "All 6 Branches",
            options = branchOptions,
            optionLabel = { it?.displayName ?: "All 6 Branches" },
            onSelect = { selectedBranchFilter = it }
        )
    }

    whatsappError?.let { errMsg ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = errMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { whatsappError = null }) {
                    Text("Dismiss")
                }
            }
        }
    }

    val tabLabels = listOf(
        "Pending ($pendingCount)",
        "Approved ($approvedCount)",
        "Archived ($archivedCount)"
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        tabLabels.forEachIndexed { idx, label ->
            SegmentedButton(
                selected = activeStatusTab == idx,
                onClick = { activeStatusTab = idx },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabLabels.size),
                label = { Text(label, maxLines = 1) }
            )
        }
    }

    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Search applicant, email, parent, or WhatsApp...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    if (filteredApps.isEmpty()) {
        LibertyEmptyStateCard(
            icon = Icons.Rounded.PersonAdd,
            title = "No ${selectedStatus.label} Applications",
            subtitle = if (selectedStatus == ApplicationStatus.PENDING) {
                "Tap '+ Log Walk-In / New Student Inquiry' to record a prospective student."
            } else {
                "No applications in ${selectedStatus.label} yet."
            }
        )
    } else {
        filteredApps.forEach { app ->
            val duplicates = remember(app, state.demoUsers, state.studentApplications) {
                if (app.status == ApplicationStatus.PENDING) computeDuplicateWarnings(app, state) else emptyList()
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = app.studentName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        val (bg, fg) = when (app.status) {
                            ApplicationStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            ApplicationStatus.APPROVED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                            ApplicationStatus.ARCHIVED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                        }
                        LibertyStatusBadge(text = app.status.label, containerColor = bg, contentColor = fg)
                    }

                    val programSummary = buildString {
                        append(app.division.displayName)
                        app.ageGroup?.let { append(" · ${it.displayName}") }
                        app.academicLevel?.let { append(" · ${it.displayName}") }
                    }
                    Text(
                        text = "$programSummary · ${app.branch.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = app.studentEmail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (app.parentName.isNotBlank() || app.parentPhone.isNotBlank()) {
                        Text(
                            text = "Parent: ${app.parentName.ifBlank { "—" }} · WA: ${app.parentPhone.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (app.notes.isNotBlank()) {
                        Text(
                            text = "Note: ${app.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (app.status == ApplicationStatus.APPROVED) {
                        Text(
                            text = "Plan: ${app.paymentPlan.label} · Approved by ${app.reviewedByName ?: "Admin"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (app.status == ApplicationStatus.ARCHIVED && !app.archiveReason.isNullOrBlank()) {
                        Text(
                            text = "Archive reason: ${app.archiveReason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (duplicates.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Possible Duplicate Detected (Best-Effort Check)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                duplicates.take(2).forEach { w ->
                                    Text(
                                        text = "• $w",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Text(
                                    text = "Checked against loaded profiles & latest 100 inquiries.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (StudentApplication.hasCallableWhatsAppDigits(app.parentPhone)) {
                            OutlinedButton(
                                onClick = {
                                    whatsappError = null
                                    val digits = StudentApplication.normalizeIndonesianWaNumber(app.parentPhone)
                                    val greeting = Uri.encode(
                                        "Halo ${app.parentName.ifBlank { "Bapak/Ibu" }}, kami dari MyLiberty ${app.branch.displayName} terkait pendaftaran ${app.studentName} (${app.division.displayName})."
                                    )
                                    val opened = runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$greeting"))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }.isSuccess
                                    if (!opened) {
                                        whatsappError = "Could not open WhatsApp or browser for ${app.parentPhone}."
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text("WhatsApp", maxLines = 1)
                            }
                        }
                        if (app.status == ApplicationStatus.PENDING && canApprove) {
                            Button(
                                onClick = { approvingApp = app },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text("Approve", maxLines = 1)
                            }
                        }
                        if (app.status == ApplicationStatus.PENDING && canArchiveOrRestore) {
                            OutlinedButton(
                                onClick = { archivingApp = app },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text("Archive", maxLines = 1)
                            }
                        }
                        if (app.status == ApplicationStatus.ARCHIVED && canArchiveOrRestore) {
                            Button(
                                onClick = { onRestoreApplication(app.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Restore")
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.isLiveFirebaseSession || state.studentApplications.size >= 100) {
        Text(
            text = "Spark \$0 sync loads up to the latest 100 inquiries. Older archived records may not appear in search or duplicate checks.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

private fun computeDuplicateWarnings(app: StudentApplication, state: PortalUiState): List<String> {
    val warnings = mutableListOf<String>()
    val normEmail = app.studentEmail.trim().lowercase()
    val normName = app.studentName.trim().lowercase()
    state.demoUsers.forEach { u ->
        if (u.email.trim().lowercase() == normEmail) {
            warnings.add("Existing profile '${u.displayName}' already uses ${u.email}.")
        } else if (u.displayName.trim().lowercase() == normName) {
            warnings.add("Existing profile '${u.displayName}' has the same name.")
        }
    }
    state.studentApplications.forEach { other ->
        if (other.id != app.id && other.status == ApplicationStatus.PENDING) {
            if (other.studentEmail.trim().lowercase() == normEmail) {
                warnings.add("Another pending inquiry uses ${other.studentEmail}.")
            }
        }
    }
    return warnings
}

@Composable
private fun NewInquiryDialog(
    allowedBranches: List<Branch>,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, Branch, Division, AgeGroup?, AcademicLevel?, String) -> Unit
) {
    var studentName by remember { mutableStateOf("") }
    var studentEmail by remember { mutableStateOf("") }
    var parentName by remember { mutableStateOf("") }
    var parentPhone by remember { mutableStateOf("") }
    var selectedBranch by remember { mutableStateOf(allowedBranches.firstOrNull() ?: Branch.KOTA_GORONTALO) }
    var selectedDivision by remember { mutableStateOf(Division.ENGLISH_COURSE) }
    var selectedAgeGroup by remember { mutableStateOf(AgeGroup.FRESHMAN) }
    var selectedLevel by remember { mutableStateOf(AcademicLevel.WARRIOR) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Student Inquiry") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it.take(StudentApplication.MAX_NAME_LENGTH); error = null },
                    label = { Text("Student Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = studentEmail,
                    onValueChange = { studentEmail = it.take(StudentApplication.MAX_EMAIL_LENGTH); error = null },
                    label = { Text("Student / Contact Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = parentName,
                    onValueChange = { parentName = it.take(StudentApplication.MAX_NAME_LENGTH) },
                    label = { Text("Parent / Guardian Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = parentPhone,
                    onValueChange = { parentPhone = it.take(StudentApplication.MAX_PHONE_LENGTH) },
                    label = { Text("Parent WhatsApp (e.g. 0812...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                if (selectedDivision.hasAgeGroups) {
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
                }
                if (selectedDivision.hasAcademicLevels) {
                    LibertyDropdown(
                        label = "Recommended Level (Course)",
                        selectedText = selectedLevel.displayName,
                        options = AcademicLevel.entries,
                        optionLabel = { it.displayName },
                        onSelect = { selectedLevel = it }
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(StudentApplication.MAX_NOTES_LENGTH) },
                    label = { Text("Notes / Source (e.g. Walk-in, Instagram)") },
                    supportingText = { Text("${notes.length}/${StudentApplication.MAX_NOTES_LENGTH}") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = studentName.trim()
                    val cleanEmail = studentEmail.trim().lowercase()
                    when {
                        cleanName.isEmpty() -> error = "Please enter Student Full Name."
                        !StudentApplication.isValidEmail(cleanEmail) ->
                            error = "Please enter a valid Email address (e.g. student@domain.com)."
                        else -> onSubmit(
                            cleanName,
                            cleanEmail,
                            parentName.trim(),
                            parentPhone.trim(),
                            selectedBranch,
                            selectedDivision,
                            if (selectedDivision.hasAgeGroups) selectedAgeGroup else null,
                            if (selectedDivision.hasAcademicLevels) selectedLevel else null,
                            notes.trim()
                        )
                    }
                }
            ) {
                Text("Save Inquiry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ApprovePlacementDialog(
    app: StudentApplication,
    duplicateWarnings: List<String>,
    availableBatches: List<TimetableEntry>,
    users: List<PortalUser> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (Division, AgeGroup?, AcademicLevel?, PaymentPlan, Boolean, String?) -> Unit
) {
    var selectedDivision by remember(app.id) { mutableStateOf(app.division) }
    var selectedAgeGroup by remember(app.id) {
        mutableStateOf(
            app.ageGroup ?: if (app.division == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
        )
    }
    var selectedLevel by remember(app.id) { mutableStateOf(app.academicLevel ?: AcademicLevel.WARRIOR) }
    var selectedPlan by remember(app.id) { mutableStateOf(app.paymentPlan) }
    var selectedBatch by remember(app.id) { mutableStateOf<TimetableEntry?>(null) }
    var createParentProfile by remember(app.id) { mutableStateOf(app.parentName.isNotBlank()) }
    var overrideDuplicate by remember(app.id) { mutableStateOf(false) }

    val effectiveAgeGroup = if (selectedDivision.hasAgeGroups) selectedAgeGroup else null
    val effectiveLevel = if (selectedDivision.hasAcademicLevels) selectedLevel else null
    val matchingBatches = remember(availableBatches, selectedDivision, effectiveAgeGroup, effectiveLevel) {
        availableBatches.filter { batch ->
            batch.division == selectedDivision &&
                (batch.ageGroup == null || effectiveAgeGroup == null || batch.ageGroup == effectiveAgeGroup) &&
                (batch.academicLevel == null || effectiveLevel == null || batch.academicLevel == effectiveLevel)
        }
    }
    val validSelectedBatch = selectedBatch?.takeIf { picked -> matchingBatches.any { it.id == picked.id } }

    val canConfirm = duplicateWarnings.isEmpty() || overrideDuplicate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Approve & Enroll ${app.studentName}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Creates an official Student profile in ${app.branch.displayName} with a unique QR lanyard badge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LibertyDropdown(
                    label = "Division",
                    selectedText = selectedDivision.displayName,
                    options = Division.entries,
                    optionLabel = { it.displayName },
                    onSelect = { div ->
                        selectedDivision = div
                        selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
                        selectedBatch = null
                    }
                )
                if (selectedDivision.hasAgeGroups) {
                    val ageOptions = AgeGroup.entries.filter {
                        it.isKidsDivision == (selectedDivision == Division.KIDS_DIVISION)
                    }
                    LibertyDropdown(
                        label = "Age Grouping",
                        selectedText = selectedAgeGroup.displayName,
                        options = ageOptions,
                        optionLabel = { it.displayName },
                        onSelect = {
                            selectedAgeGroup = it
                            selectedBatch = null
                        }
                    )
                }
                if (selectedDivision.hasAcademicLevels) {
                    LibertyDropdown(
                        label = "Starting Academic Level",
                        selectedText = selectedLevel.displayName,
                        options = AcademicLevel.entries,
                        optionLabel = { it.displayName },
                        onSelect = {
                            selectedLevel = it
                            selectedBatch = null
                        }
                    )
                }
                LibertyDropdown(
                    label = "Payment Plan",
                    selectedText = selectedPlan.label,
                    options = PaymentPlan.entries,
                    optionLabel = { it.label },
                    onSelect = { selectedPlan = it }
                )
                if (matchingBatches.isNotEmpty()) {
                    val batchOptions: List<TimetableEntry?> = listOf(null) + matchingBatches
                    LibertyDropdown(
                        label = "Enroll into Class Batch (Optional)",
                        selectedText = validSelectedBatch?.let { "${it.className} (${it.activeEnrolledCount(users)}/${it.maxCapacity})" }
                            ?: "Don't assign a class yet",
                        options = batchOptions,
                        optionLabel = { b ->
                            b?.let { "${it.className} (${it.dayOfWeek} ${it.startTime} · ${it.activeEnrolledCount(users)}/${it.maxCapacity})" }
                                ?: "Don't assign a class yet"
                        },
                        onSelect = { selectedBatch = it }
                    )
                }
                if (app.parentName.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = createParentProfile, onCheckedChange = { createParentProfile = it })
                        Text(
                            text = "Also create & link Parent profile (${app.parentName})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (duplicateWarnings.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = overrideDuplicate, onCheckedChange = { overrideDuplicate = it })
                        Text(
                            text = "Duplicate warning reviewed — enroll anyway",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        selectedDivision,
                        effectiveAgeGroup,
                        effectiveLevel,
                        selectedPlan,
                        createParentProfile,
                        validSelectedBatch?.id
                    )
                },
                enabled = canConfirm
            ) {
                Text("Enroll & Generate Badge")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ArchiveApplicationDialog(
    app: StudentApplication,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember(app.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Archive ${app.studentName}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Moves this inquiry to Archived. You can restore it to Pending anytime.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(StudentApplication.MAX_ARCHIVE_REASON_LENGTH) },
                    label = { Text("Reason (e.g. Schedule conflict / Duplicate)") },
                    supportingText = { Text("${reason.length}/${StudentApplication.MAX_ARCHIVE_REASON_LENGTH}") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(reason.trim().ifBlank { "Archived by staff" }) }) {
                Text("Archive")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
