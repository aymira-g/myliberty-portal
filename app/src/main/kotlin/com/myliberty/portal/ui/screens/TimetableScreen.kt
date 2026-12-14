package com.myliberty.portal.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.theme.LibertyNavy
import com.myliberty.portal.ui.theme.LibertySlateAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    state: PortalUiState,
    onSelectDay: (String) -> Unit,
    onMarkClassRollCall: (TimetableEntry, String, AttendanceStatus) -> Unit
) {
    val user = state.currentUser
    val canTakeRollCall = user?.canTakeClassRollCall == true
    var activeRollCallClass by remember { mutableStateOf<TimetableEntry?>(null) }

    BackHandler(enabled = activeRollCallClass != null) {
        activeRollCallClass = null
    }

    activeRollCallClass?.let { entry ->
        ClassRollCallView(
            entry = entry,
            state = state,
            onBack = { activeRollCallClass = null },
            onMarkStatus = { studentUid, status -> onMarkClassRollCall(entry, studentUid, status) }
        )
        return
    }

    val branchOptions = remember(user?.uid, user?.hasProvinceWideAcademicScope, user?.allBranches) {
        when {
            user == null -> emptyList()
            user.canViewAllBranches || user.hasProvinceWideAcademicScope -> listOf<Branch?>(null) + Branch.entries
            user.allBranches.size > 1 -> listOf<Branch?>(null) + user.allBranches
            else -> listOf<Branch?>(user.primaryBranch)
        }
    }
    var selectedBranchFilter by remember(user?.uid) {
        mutableStateOf<Branch?>(
            if (user == null || user.canViewAllBranches || user.hasProvinceWideAcademicScope || user.allBranches.size > 1) {
                null
            } else {
                user.primaryBranch
            }
        )
    }

    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val todayDayChip = remember { WitaClock.todayTimetableDay() }
    val todayYmd = remember { WitaClock.todayYmd() }

    val supportsMyClassesToggle = remember(user?.uid, user?.allRoles, user?.isParent) {
        user != null && (UserRole.INSTRUCTOR in user.allRoles || UserRole.STUDENT in user.allRoles || user.isParent)
    }
    var myClassesOnly by remember(user?.uid) {
        mutableStateOf(user != null && !user.isEmployee && (UserRole.STUDENT in user.allRoles || user.isParent))
    }

    val activeSuspensionEventsToday = remember(state.branchEvents, todayYmd, selectedBranchFilter, user) {
        state.branchEvents.filter { evt ->
            evt.isVisibleTo(user ?: return@filter false) &&
                evt.suspendsClassesOn(todayYmd, selectedBranchFilter)
        }
    }

    val entriesForDay = remember(
        state.timetable,
        state.selectedDay,
        selectedBranchFilter,
        user,
        myClassesOnly,
        state.demoUsers
    ) {
        state.timetable
            .filter { entry ->
                entry.status.isActiveBatch &&
                    entry.dayOfWeek == state.selectedDay &&
                    (selectedBranchFilter == null || entry.branch == selectedBranchFilter) &&
                    (user == null || user.canViewAllBranches || user.hasProvinceWideAcademicScope || entry.branch in user.allBranches) &&
                    (!myClassesOnly || user == null || entry.isRelevantToUser(user, state.demoUsers))
            }
            .sortedBy { it.startTime }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${selectedBranchFilter?.displayName ?: "All 6 Branches"} Timetable",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (canTakeRollCall) {
                "Tap any class below to open Class-by-Class Classroom Roll Call."
            } else {
                "Saved locally on your phone so checking class times works offline and uses zero extra database reads."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        state.lastOfflineCacheLabel?.let { savedAt ->
            Text(
                text = "Offline copy saved on this phone · $savedAt",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (branchOptions.size > 1) {
            LibertyDropdown(
                label = "Branch Schedule",
                selectedText = selectedBranchFilter?.displayName ?: "All Assigned Branches",
                options = branchOptions,
                optionLabel = { it?.displayName ?: "All Assigned Branches" },
                onSelect = { selectedBranchFilter = it }
            )
        }

        if (supportsMyClassesToggle) {
            val scopeOptions = listOf(true to "My Classes", false to "All Classes")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                scopeOptions.forEachIndexed { idx, (onlyMine, label) ->
                    SegmentedButton(
                        selected = myClassesOnly == onlyMine,
                        onClick = { myClassesOnly = onlyMine },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = scopeOptions.size),
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }

        if (state.selectedDay == todayDayChip && activeSuspensionEventsToday.isNotEmpty()) {
            val holidayTitles = activeSuspensionEventsToday.joinToString(", ") { it.title }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.EventBusy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "No Classes Today · Holiday / Suspension",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "$holidayTitles — Classroom Roll Call is paused for suspended branches today.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Sleek compact Mon–Sat pill selector (no text clipping on narrow phones; dot marks today in WITA)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEach { day ->
                val isSelected = state.selectedDay == day
                val isToday = day == todayDayChip
                Surface(
                    onClick = { onSelectDay(day) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("timetable_day_${day.lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = if (isSelected) null else BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                        if (isToday) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }

        if (entriesForDay.isEmpty()) {
            LibertyEmptyStateCard(
                icon = Icons.Filled.EventAvailable,
                title = "No scheduled classes on ${state.selectedDay}",
                subtitle = "Select another day or branch above to check upcoming classes and rooms."
            )
        } else {
            entriesForDay.forEach { entry ->
                val isSuspendedToday = state.selectedDay == todayDayChip &&
                    state.branchEvents.any { it.suspendsClassesOn(todayYmd, entry.branch) }
                val accentColor = when (entry.division) {
                    Division.ENGLISH_COURSE -> LibertyNavy
                    else -> LibertySlateAccent
                }
                Card(
                    onClick = {
                        if (canTakeRollCall && !isSuspendedToday) activeRollCallClass = entry
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        // Division accent strip for 1-second schedule scanning
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .fillMaxHeight()
                                .background(accentColor)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${entry.startTime} – ${entry.endTime} WITA",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                LibertyStatusBadge(
                                    text = entry.division.displayName,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = entry.className,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MeetingRoom,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                val liveInstructor = entry.resolvedInstructorName(state.demoUsers)
                                val liveSub = entry.resolvedSubstituteName(state.demoUsers)
                                val instructorLabel = if (entry.hasSubstitute) {
                                    "Sub: ${liveSub ?: entry.substituteInstructorName} (for $liveInstructor)"
                                } else {
                                    liveInstructor
                                }
                                val roomLine = if (selectedBranchFilter == null && branchOptions.size > 1) {
                                    "${entry.branch.displayName} · ${entry.room} · $instructorLabel"
                                } else {
                                    "${entry.room} · $instructorLabel"
                                }
                                Text(
                                    text = roomLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val tags = buildList {
                                entry.ageGroup?.let { add("${it.displayName} (${it.ageOrGradeHint})") }
                                entry.academicLevel?.let { add("Level: ${it.displayName}") }
                                add("${entry.activeEnrolledCount(state.demoUsers)} / ${entry.maxCapacity} seats")
                            }
                            if (tags.isNotEmpty()) {
                                Text(
                                    text = tags.joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (isSuspendedToday) {
                                LibertyStatusBadge(
                                    text = "Classes Suspended Today",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else if (canTakeRollCall) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Tap for Classroom Roll Call",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassRollCallView(
    entry: TimetableEntry,
    state: PortalUiState,
    onBack: () -> Unit,
    onMarkStatus: (String, AttendanceStatus) -> Unit
) {
    val today = WitaClock.todayYmd()
    val classStudents = remember(state.demoUsers, entry) {
        state.demoUsers.filter { entry.includesStudent(it) }
    }

    val classRecordsToday = remember(state.studentAttendance, entry, today) {
        state.studentAttendance
            .filter { it.id == "cls_${entry.id}_${it.studentUid}_$today" }
    }
    fun recordFor(student: com.myliberty.portal.model.PortalUser) =
        classRecordsToday.firstOrNull { student.matchesUid(it.studentUid) }

    val presentCount = classRecordsToday.count { it.status == AttendanceStatus.PRESENT }
    val lateCount = classRecordsToday.count { it.status == AttendanceStatus.LATE }
    val absentCount = classRecordsToday.count { it.status == AttendanceStatus.ABSENT }
    val excusedCount = classRecordsToday.count { it.status == AttendanceStatus.EXCUSED }

    val context = LocalContext.current
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var photoShareError by remember { mutableStateOf<String?>(null) }

    fun shareClassPhotoUri(uri: Uri) {
        val caption = "Today's learning moments in ${entry.className} (${entry.branch.displayName}) at MY LIBERTY International English School! 🌟"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "MyLiberty Class Photo · ${entry.className}")
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val ok = runCatching {
            context.startActivity(
                Intent.createChooser(shareIntent, "Share Class Photo to WhatsApp")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
        photoShareError = if (ok) null else "Could not open share sheet for class photo."
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingPhotoUri
        if (saved && uri != null) {
            shareClassPhotoUri(uri)
        }
    }

    fun launchCameraCapture() {
        val uri = runCatching {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeId = entry.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val photoFile = File(exportsDir, "class_photo_${safeId}_${System.currentTimeMillis()}.jpg")
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        }.getOrNull()
        if (uri == null) {
            photoShareError = "Could not prepare temporary photo file."
            return
        }
        pendingPhotoUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraCapture()
        else photoShareError = "Camera permission denied — tap 'Gallery Photo' to pick an existing photo instead."
    }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) shareClassPhotoUri(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Classroom Roll Call",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${entry.className} · ${entry.room} · $today",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            OutlinedButton(onClick = onBack) {
                Text("← Back")
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Live Class Tally (${classStudents.size} Enrolled)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Present: $presentCount  ·  Late: $lateCount  ·  Absent: $absentCount  ·  Excused: $excusedCount",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val unmarkedStudents = classStudents.filter { recordFor(it) == null }
                val haptics = LocalHapticFeedback.current
                if (unmarkedStudents.isNotEmpty()) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            unmarkedStudents.forEach { stu ->
                                onMarkStatus(stu.uid, AttendanceStatus.PRESENT)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Text("Mark All ${unmarkedStudents.size} Unmarked as Present")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoShareError = null
                            val hasCam = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCam) launchCameraCapture()
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Snap & Share Photo", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            photoShareError = null
                            pickGalleryLauncher.launch("image/*")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery Photo", maxLines = 1)
                    }
                }
                photoShareError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (classStudents.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Text(
                    text = "No enrolled students match this class's division, age group, and academic level yet. Add students in Manage → People.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            classStudents.forEach { student ->
                val currentStatus = recordFor(student)?.status
                val frontOfficeArrival = state.studentAttendance.firstOrNull {
                    student.matchesUid(it.studentUid) && it.date == today && it.scope == CheckInScope.BRANCH_ARRIVAL
                }
                val approvedExcuse = state.excuseRequests.firstOrNull {
                    student.matchesUid(it.studentUid) && it.date == today && it.status == ExcuseStatus.APPROVED
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(student.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = currentStatus?.label ?: "Not marked",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (currentStatus != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (frontOfficeArrival != null) {
                            Text(
                                text = "✓ Scanned at Front Office Kiosk (${frontOfficeArrival.timeLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (approvedExcuse != null) {
                            Text(
                                text = "Approved Parent Excuse: \"${approvedExcuse.reason}\"",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        val chipHaptics = LocalHapticFeedback.current
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AttendanceStatus.entries.forEach { status ->
                                FilterChip(
                                    selected = currentStatus == status,
                                    onClick = {
                                        chipHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMarkStatus(student.uid, status)
                                    },
                                    label = { Text(status.label) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
