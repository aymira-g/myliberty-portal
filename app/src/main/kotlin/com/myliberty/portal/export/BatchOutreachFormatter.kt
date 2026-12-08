package com.myliberty.portal.export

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

    fun openSeatsFor(batch: TimetableEntry): Int = (batch.maxCapacity - batch.enrolledCount).coerceAtLeast(0)

    fun neededForQuorum(batch: TimetableEntry): Int = (batch.minQuorum - batch.enrolledCount).coerceAtLeast(0)

    fun summarizeOpenBatches(batches: List<TimetableEntry>): OpenBatchOutreachSummary {
        val open = batches
            .filter { it.canEnrollMore && openSeatsFor(it) > 0 }
            .sortedWith(
                compareByDescending<TimetableEntry> { it.isUnderQuorum }
                    .thenByDescending { openSeatsFor(it) }
                    .thenBy { it.branch.displayName }
                    .thenBy { it.className }
            )
        return OpenBatchOutreachSummary(
            openBatches = open,
            needsQuorumCount = open.count { it.isUnderQuorum },
            totalOpenSeats = open.sumOf { openSeatsFor(it) }
        )
    }

    fun buildPromoMessage(
        batch: TimetableEntry,
        language: PromoLanguage = PromoLanguage.INDONESIAN
    ): String {
        val showLevel = batch.division.hasAcademicLevels && batch.academicLevel != null
        val showAge = batch.division.hasAgeGroups && batch.ageGroup != null
        val openSeats = openSeatsFor(batch)
        val needed = neededForQuorum(batch)

        if (language == PromoLanguage.ENGLISH) {
            val levelLine = if (showLevel) "Level: ${batch.academicLevel!!.displayName}\n" else ""
            val ageLine = if (showAge) "Age Group: ${batch.ageGroup!!.displayName} (${batch.ageGroup.ageOrGradeHint})\n" else ""
            val urgency = if (batch.isUnderQuorum) {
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
        val urgency = if (batch.isUnderQuorum) {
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
