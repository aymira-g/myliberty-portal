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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.ExcuseStatus
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.PortalUiState

@Composable
fun TimetableScreen(
    state: PortalUiState,
    onSelectDay: (String) -> Unit,
    onMarkClassRollCall: (TimetableEntry, String, AttendanceStatus) -> Unit
) {
    val user = state.currentUser
    val canTakeRollCall = user?.canTakeClassRollCall == true
    var activeRollCallClass by remember { mutableStateOf<TimetableEntry?>(null) }

    activeRollCallClass?.let { entry ->
        ClassRollCallView(
            entry = entry,
            state = state,
            onBack = { activeRollCallClass = null },
            onMarkStatus = { studentUid, status -> onMarkClassRollCall(entry, studentUid, status) }
        )
        return
    }

    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val entriesForDay = state.timetable.filter { it.dayOfWeek == state.selectedDay }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Kota Gorontalo Timetable",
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEach { day ->
                FilterChip(
                    selected = state.selectedDay == day,
                    onClick = { onSelectDay(day) },
                    label = { Text(day) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (entriesForDay.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Text(
                    text = "No scheduled classes on ${state.selectedDay}.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            entriesForDay.forEach { entry ->
                Card(
                    onClick = {
                        if (canTakeRollCall) activeRollCallClass = entry
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${entry.startTime} – ${entry.endTime} WITA",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = entry.division.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = entry.className,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${entry.room} · ${entry.instructorName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val tags = buildList {
                            entry.ageGroup?.let { add("${it.displayName} (${it.ageOrGradeHint})") }
                            entry.academicLevel?.let { add("Level: ${it.displayName}") }
                        }
                        if (tags.isNotEmpty()) {
                            Text(
                                text = tags.joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (canTakeRollCall) {
                            Text(
                                text = "Tap for Classroom Roll Call →",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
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
        state.demoUsers.filter { u ->
            u.badgeActive &&
                UserRole.STUDENT in u.allRoles &&
                entry.branch in u.allBranches &&
                u.studentDivision == entry.division &&
                (entry.ageGroup == null || u.ageGroup == null || u.ageGroup == entry.ageGroup) &&
                (entry.academicLevel == null || u.academicLevel == null || u.academicLevel == entry.academicLevel)
        }
    }

    val classRecordsByStudent = remember(state.studentAttendance, entry, today) {
        state.studentAttendance
            .filter { it.id == "cls_${entry.id}_${it.studentUid}_$today" }
            .associateBy { it.studentUid }
    }

    val presentCount = classRecordsByStudent.values.count { it.status == AttendanceStatus.PRESENT }
    val lateCount = classRecordsByStudent.values.count { it.status == AttendanceStatus.LATE }
    val absentCount = classRecordsByStudent.values.count { it.status == AttendanceStatus.ABSENT }
    val excusedCount = classRecordsByStudent.values.count { it.status == AttendanceStatus.EXCUSED }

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
                val unmarkedStudents = classStudents.filter { it.uid !in classRecordsByStudent }
                if (unmarkedStudents.isNotEmpty()) {
                    Button(
                        onClick = {
                            unmarkedStudents.forEach { stu ->
                                onMarkStatus(stu.uid, AttendanceStatus.PRESENT)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Text("Mark All ${unmarkedStudents.size} Unmarked as Present")
                    }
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
                val currentStatus = classRecordsByStudent[student.uid]?.status
                val frontOfficeArrival = state.studentAttendance.firstOrNull {
                    it.studentUid == student.uid && it.date == today && it.scope == CheckInScope.BRANCH_ARRIVAL
                }
                val approvedExcuse = state.excuseRequests.firstOrNull {
                    it.studentUid == student.uid && it.date == today && it.status == ExcuseStatus.APPROVED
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
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AttendanceStatus.entries.forEach { status ->
                                FilterChip(
                                    selected = currentStatus == status,
                                    onClick = { onMarkStatus(student.uid, status) },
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
