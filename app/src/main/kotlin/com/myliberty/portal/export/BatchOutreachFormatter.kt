package com.myliberty.portal.export

import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TimetableEntry

data class OpenBatchOutreachSummary(
    val openBatches: List<TimetableEntry>,
    val needsQuorumCount: Int,
    val totalOpenSeats: Int
)

enum class PromoLanguage(val code: String, val label: String) {
    INDONESIAN("ID", "Bahasa"),
    ENGLISH("EN", "English")
}

/**
 * Pure on-device helper for Open Batches & Marketing Outreach ($0 Spark Plan).
 * Surfaces open/in-progress Class Batches with remaining seats (excluding FULL/COMPLETED/CANCELLED,
 * prioritizing under-quorum batches) and builds ready-to-share WhatsApp / social promo text.
 */
object BatchOutreachFormatter {

    fun openSeatsFor(batch: TimetableEntry, users: List<PortalUser> = emptyList()): Int =
        batch.activeOpenSeats(users)

    fun neededForQuorum(batch: TimetableEntry, users: List<PortalUser> = emptyList()): Int =
        (batch.minQuorum - batch.activeEnrolledCount(users)).coerceAtLeast(0)

    fun summarizeOpenBatches(
        batches: List<TimetableEntry>,
        users: List<PortalUser> = emptyList()
    ): OpenBatchOutreachSummary {
        val open = batches
            .filter { it.canEnrollMoreActive(users) && openSeatsFor(it, users) > 0 }
            .sortedWith(
                compareByDescending<TimetableEntry> { it.isActiveUnderQuorum(users) }
                    .thenByDescending { openSeatsFor(it, users) }
                    .thenBy { it.branch.displayName }
                    .thenBy { it.className }
            )
        return OpenBatchOutreachSummary(
            openBatches = open,
            needsQuorumCount = open.count { it.isActiveUnderQuorum(users) },
            totalOpenSeats = open.sumOf { openSeatsFor(it, users) }
        )
    }

    fun buildPromoMessage(
        batch: TimetableEntry,
        language: PromoLanguage = PromoLanguage.INDONESIAN,
        users: List<PortalUser> = emptyList()
    ): String {
        val showLevel = batch.division.hasAcademicLevels && batch.academicLevel != null
        val showAge = batch.division.hasAgeGroups && batch.ageGroup != null
        val openSeats = openSeatsFor(batch, users)
        val needed = neededForQuorum(batch, users)
        val underQuorum = batch.isActiveUnderQuorum(users)

        if (language == PromoLanguage.ENGLISH) {
            val levelLine = if (showLevel) "Level: ${batch.academicLevel!!.displayName}\n" else ""
            val ageLine = if (showAge) "Age Group: ${batch.ageGroup!!.displayName} (${batch.ageGroup.ageOrGradeHint})\n" else ""
            val urgency = if (underQuorum) {
                "Opening soon — $needed more student(s) needed to launch!"
            } else {
                "Limited availability — only $openSeats seat(s) left!"
            }
            return buildString {
                appendLine("*MY LIBERTY INTERNATIONAL ENGLISH SCHOOL*")
                appendLine("Open Enrollment — ${batch.branch.displayName}")
                appendLine()
                appendLine("*Class:* ${batch.className}")
                appendLine("Division: ${batch.division.displayName}")
                append(levelLine)
                append(ageLine)
                appendLine("Schedule: ${batch.dayOfWeek}, ${batch.startTime}–${batch.endTime} WITA")
                appendLine("Seats Available: $openSeats / ${batch.maxCapacity}")
                appendLine()
                appendLine(urgency)
                append("Reply to this message or visit MyLiberty ${batch.branch.displayName} Front Office to reserve a seat!")
            }
        }

        val levelLine = if (showLevel) "Level: ${batch.academicLevel!!.displayName}\n" else ""
        val ageLine = if (showAge) "Kelompok Usia: ${batch.ageGroup!!.displayName} (${batch.ageGroup.ageOrGradeHint})\n" else ""
        val urgency = if (underQuorum) {
            "Segera dibuka — butuh $needed siswa lagi untuk mulai kelas!"
        } else {
            "Kuota terbatas — tersisa $openSeats kursi lagi!"
        }
        return buildString {
            appendLine("*MY LIBERTY INTERNATIONAL ENGLISH SCHOOL*")
            appendLine("Pendaftaran Dibuka — ${batch.branch.displayName}")
            appendLine()
            appendLine("*Kelas:* ${batch.className}")
            appendLine("Divisi: ${batch.division.displayName}")
            append(levelLine)
            append(ageLine)
            appendLine("Jadwal: ${batch.dayOfWeek}, ${batch.startTime}–${batch.endTime} WITA")
            appendLine("Sisa Kuota: $openSeats / ${batch.maxCapacity} kursi")
            appendLine()
            appendLine(urgency)
            append("Balas pesan ini atau kunjungi Front Office MyLiberty ${batch.branch.displayName} untuk mengamankan kursi!")
        }
    }
}
