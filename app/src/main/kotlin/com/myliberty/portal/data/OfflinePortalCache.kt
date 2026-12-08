package com.myliberty.portal.data

import android.content.Context
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.BranchAnnouncement
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.TimetableEntry

data class OfflineCachedData(
    val timetables: List<TimetableEntry>,
    val announcements: List<BranchAnnouncement>,
    val savedAtLabel: String
)

/**
 * Lightweight on-device cache for Timetables and Home Notice Board announcements.
 * Uses Android SharedPreferences with pure-Kotlin encoding ($0 Spark Plan, zero extra dependencies)
 * so students, parents, and staff can view schedules and notices even when offline.
 */
object OfflinePortalCache {
    private const val PREFS_NAME = "myliberty_offline_cache_v1"
    private const val KEY_TIMETABLES = "timetables_data"
    private const val KEY_ANNOUNCEMENTS = "announcements_data"
    private const val KEY_SAVED_AT = "saved_at_wita"
    private const val KEY_KIOSK_EXIT_PIN = "kiosk_exit_pin"
    private const val KEY_KIOSK_SOUND_ENABLED = "kiosk_sound_enabled"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_PARENT_INDONESIAN = "parent_indonesian_mode"

    fun save(
        context: Context,
        timetables: List<TimetableEntry>,
        announcements: List<BranchAnnouncement>,
        savedAtLabel: String = WitaClock.nowDateTimeLabelWita()
    ): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_TIMETABLES, serializeTimetables(timetables))
            .putString(KEY_ANNOUNCEMENTS, serializeAnnouncements(announcements))
            .putString(KEY_SAVED_AT, savedAtLabel)
            .apply()
        return savedAtLabel
    }

    fun load(context: Context): OfflineCachedData? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedAt = prefs.getString(KEY_SAVED_AT, null) ?: return null
        val ttRaw = prefs.getString(KEY_TIMETABLES, "").orEmpty()
        val annRaw = prefs.getString(KEY_ANNOUNCEMENTS, "").orEmpty()
        return OfflineCachedData(
            timetables = deserializeTimetables(ttRaw),
            announcements = deserializeAnnouncements(annRaw),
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
                e.academicLevel?.id.orEmpty()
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
                academicLevel = AcademicLevel.entries.firstOrNull { it.id == cols.getOrNull(10) }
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
}
