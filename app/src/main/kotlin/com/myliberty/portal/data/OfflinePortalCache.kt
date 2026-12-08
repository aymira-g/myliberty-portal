package com.myliberty.portal.data

import android.content.Context
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.BranchEvent
import com.myliberty.portal.model.BranchEventAudience
import com.myliberty.portal.model.BranchEventType
import com.myliberty.portal.model.ClassBatchStatus
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.StaffTask
import com.myliberty.portal.model.StaffTaskAssigneeType
import com.myliberty.portal.model.StaffTaskPriority
import com.myliberty.portal.model.StaffTaskType
import com.myliberty.portal.model.TimetableEntry

data class OfflineCachedData(
    val timetables: List<TimetableEntry>,
    val announcements: List<BranchAnnouncement>,
    val branchEvents: List<BranchEvent> = emptyList(),
    val staffTasks: List<StaffTask> = emptyList(),
    val savedAtLabel: String
)

/**
 * Lightweight on-device cache for Timetables, Home Notice Board, Branch Events, and Staff Tasks.
 * Uses Android SharedPreferences with pure-Kotlin encoding ($0 Spark Plan, zero extra dependencies)
 * so students, parents, and staff can view schedules, holidays, notices, and tasks even when offline.
 */
object OfflinePortalCache {
    private const val PREFS_NAME = "myliberty_offline_cache_v1"
    private const val KEY_TIMETABLES = "timetables_data"
    private const val KEY_ANNOUNCEMENTS = "announcements_data"
    private const val KEY_BRANCH_EVENTS = "branch_events_data"
    private const val KEY_STAFF_TASKS = "staff_tasks_data"
    private const val KEY_SAVED_AT = "saved_at_wita"
    private const val KEY_KIOSK_EXIT_PIN = "kiosk_exit_pin"
    private const val KEY_KIOSK_SOUND_ENABLED = "kiosk_sound_enabled"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_PARENT_INDONESIAN = "parent_indonesian_mode"

    fun save(
        context: Context,
        timetables: List<TimetableEntry>,
        announcements: List<BranchAnnouncement>,
        branchEvents: List<BranchEvent> = emptyList(),
        staffTasks: List<StaffTask> = emptyList(),
        savedAtLabel: String = WitaClock.nowDateTimeLabelWita()
    ): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_TIMETABLES, serializeTimetables(timetables))
            .putString(KEY_ANNOUNCEMENTS, serializeAnnouncements(announcements))
            .putString(KEY_BRANCH_EVENTS, serializeBranchEvents(branchEvents))
            .putString(KEY_STAFF_TASKS, serializeStaffTasks(staffTasks))
            .putString(KEY_SAVED_AT, savedAtLabel)
            .apply()
        return savedAtLabel
    }

    fun load(context: Context): OfflineCachedData? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedAt = prefs.getString(KEY_SAVED_AT, null) ?: return null
        val ttRaw = prefs.getString(KEY_TIMETABLES, "").orEmpty()
        val annRaw = prefs.getString(KEY_ANNOUNCEMENTS, "").orEmpty()
        val evtRaw = prefs.getString(KEY_BRANCH_EVENTS, "").orEmpty()
        val taskRaw = prefs.getString(KEY_STAFF_TASKS, "").orEmpty()
        return OfflineCachedData(
            timetables = deserializeTimetables(ttRaw),
            announcements = deserializeAnnouncements(annRaw),
            branchEvents = deserializeBranchEvents(evtRaw),
            staffTasks = deserializeStaffTasks(taskRaw),
            savedAtLabel = savedAt
        )
    }

    fun saveKioskExitPin(context: Context, pin: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_KIOSK_EXIT_PIN, pin).apply()
    }

    fun loadKioskExitPin(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_KIOSK_EXIT_PIN, null)?.takeIf { it.length == 4 && it.all(Char::isDigit) }
    }

    fun saveKioskSoundEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_KIOSK_SOUND_ENABLED, enabled).apply()
    }

    fun loadKioskSoundEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_KIOSK_SOUND_ENABLED, true)
    }

    fun saveThemeMode(context: Context, themeModeId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_MODE, themeModeId).apply()
    }

    fun loadThemeMode(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_THEME_MODE, null)
    }

    fun saveParentIndonesianMode(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PARENT_INDONESIAN, enabled).apply()
    }

    fun loadParentIndonesianMode(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PARENT_INDONESIAN, false)
    }

    // --- Pure-Kotlin Serialization (100% JVM unit-testable) ---

    private fun escapeField(raw: String?): String =
        raw.orEmpty()
            .replace("\\", "\\\\")
            .replace("\t", "\\t")
            .replace("\n", "\\n")
            .replace("\r", "")

    private fun unescapeField(raw: String): String {
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            if (raw[i] == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    '\\' -> out.append('\\')
                    't' -> out.append('\t')
                    'n' -> out.append('\n')
                    else -> out.append(raw[i + 1])
                }
                i += 2
            } else {
                out.append(raw[i])
                i++
            }
        }
        return out.toString()
    }

    fun serializeTimetables(entries: List<TimetableEntry>): String {
        return entries.joinToString("\n") { e ->
            listOf(
                e.id,
                e.branch.id,
                e.division.id,
                e.className,
                e.room,
                e.instructorName,
                e.dayOfWeek,
                e.startTime,
                e.endTime,
                e.ageGroup?.id.orEmpty(),
                e.academicLevel?.id.orEmpty(),
                e.enrolledStudentIds.joinToString(","),
                e.maxCapacity.toString(),
                e.minQuorum.toString(),
                e.status.name,
                e.substituteInstructorUid.orEmpty(),
                e.substituteInstructorName.orEmpty(),
                e.instructorUid.orEmpty()
            ).joinToString("\t") { escapeField(it) }
        }
    }

    fun deserializeTimetables(raw: String): List<TimetableEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val cols = line.split("\t").map { unescapeField(it) }
            if (cols.size < 9) return@mapNotNull null
            val branch = Branch.entries.firstOrNull { it.id == cols[1] } ?: return@mapNotNull null
            val division = Division.entries.firstOrNull { it.id == cols[2] } ?: return@mapNotNull null
            val enrolled = cols.getOrNull(11)
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            TimetableEntry(
                id = cols[0],
                branch = branch,
                division = division,
                className = cols[3],
                room = cols[4],
                instructorName = cols[5],
                dayOfWeek = cols[6],
                startTime = cols[7],
                endTime = cols[8],
                ageGroup = AgeGroup.entries.firstOrNull { it.id == cols.getOrNull(9) },
                academicLevel = AcademicLevel.entries.firstOrNull { it.id == cols.getOrNull(10) },
                enrolledStudentIds = enrolled,
                maxCapacity = cols.getOrNull(12)?.toIntOrNull()?.coerceIn(1, 100) ?: 15,
                minQuorum = cols.getOrNull(13)?.toIntOrNull()?.coerceIn(1, 50) ?: 4,
                status = ClassBatchStatus.entries.firstOrNull { it.name == cols.getOrNull(14) } ?: ClassBatchStatus.OPEN,
                substituteInstructorUid = cols.getOrNull(15)?.ifBlank { null },
                substituteInstructorName = cols.getOrNull(16)?.ifBlank { null },
                instructorUid = cols.getOrNull(17)?.ifBlank { null }
            )
        }
    }

    fun serializeAnnouncements(items: List<BranchAnnouncement>): String {
        return items.joinToString("\n") { a ->
            listOf(
                a.id,
                a.title,
                a.body,
                a.branchId,
                a.pinned.toString(),
                a.authorUid,
                a.authorName,
                a.createdAtLabel
            ).joinToString("\t") { escapeField(it) }
        }
    }

    fun deserializeAnnouncements(raw: String): List<BranchAnnouncement> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val cols = line.split("\t").map { unescapeField(it) }
            if (cols.size < 8) return@mapNotNull null
            BranchAnnouncement(
                id = cols[0],
                title = cols[1],
                body = cols[2],
                branchId = cols[3],
                pinned = cols[4].toBooleanStrictOrNull() ?: false,
                authorUid = cols[5],
                authorName = cols[6],
                createdAtLabel = cols[7]
            )
        }
    }

    fun serializeBranchEvents(items: List<BranchEvent>): String {
        return items.joinToString("\n") { e ->
            listOf(
                e.id,
                e.title,
                e.description,
                e.eventType.id,
                e.branch?.id ?: "ALL",
                e.startDateWita,
                e.endDateWita,
                e.classesSuspended.toString(),
                e.audience.id,
                e.createdByUid,
                e.createdByName,
                e.createdAtLabel,
                e.createdAtMillis.toString()
            ).joinToString("\t") { escapeField(it) }
        }
    }

    fun deserializeBranchEvents(raw: String): List<BranchEvent> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val cols = line.split("\t").map { unescapeField(it) }
            if (cols.size < 12) return@mapNotNull null
            BranchEvent(
                id = cols[0],
                title = cols[1],
                description = cols[2],
                eventType = BranchEventType.entries.firstOrNull { it.id == cols[3] } ?: BranchEventType.HOLIDAY,
                branch = if (cols[4] == "ALL") null else Branch.entries.firstOrNull { it.id == cols[4] },
                startDateWita = cols[5],
                endDateWita = cols[6],
                classesSuspended = cols[7].toBooleanStrictOrNull() ?: false,
                audience = BranchEventAudience.entries.firstOrNull { it.id == cols[8] } ?: BranchEventAudience.ALL_USERS,
                createdByUid = cols[9],
                createdByName = cols[10],
                createdAtLabel = cols[11],
                createdAtMillis = cols.getOrNull(12)?.toLongOrNull() ?: 0L
            )
        }
    }

    fun serializeStaffTasks(items: List<StaffTask>): String {
        return items.joinToString("\n") { t ->
            listOf(
                t.id,
                t.branch?.id ?: "ALL",
                t.title,
                t.details,
                t.taskType.id,
                t.priority.id,
                t.isPinned.toString(),
                t.assigneeType.id,
                t.assigneeValue,
                t.assigneeName,
                t.dueDateWita.orEmpty(),
                t.completed.toString(),
                t.completedByUid.orEmpty(),
                t.completedByName.orEmpty(),
                t.completedAtMillis?.toString().orEmpty(),
                t.createdByUid,
                t.createdByName,
                t.createdAtLabel,
                t.createdAtMillis.toString()
            ).joinToString("\t") { escapeField(it) }
        }
    }

    fun deserializeStaffTasks(raw: String): List<StaffTask> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val cols = line.split("\t").map { unescapeField(it) }
            if (cols.size < 18) return@mapNotNull null
            StaffTask(
                id = cols[0],
                branch = if (cols[1] == "ALL") null else Branch.entries.firstOrNull { it.id == cols[1] },
                title = cols[2],
                details = cols[3],
                taskType = StaffTaskType.entries.firstOrNull { it.id == cols[4] } ?: StaffTaskType.DIRECTIVE,
                priority = StaffTaskPriority.entries.firstOrNull { it.id == cols[5] } ?: StaffTaskPriority.NORMAL,
                isPinned = cols[6].toBooleanStrictOrNull() ?: false,
                assigneeType = StaffTaskAssigneeType.entries.firstOrNull { it.id == cols[7] } ?: StaffTaskAssigneeType.ALL_STAFF,
                assigneeValue = cols[8],
                assigneeName = cols[9],
                dueDateWita = cols[10].ifBlank { null },
                completed = cols[11].toBooleanStrictOrNull() ?: false,
                completedByUid = cols[12].ifBlank { null },
                completedByName = cols[13].ifBlank { null },
                completedAtMillis = cols[14].toLongOrNull(),
                createdByUid = cols[15],
                createdByName = cols[16],
                createdAtLabel = cols[17],
                createdAtMillis = cols.getOrNull(18)?.toLongOrNull() ?: 0L
            )
        }
    }
}
