package com.myliberty.portal.export

import com.myliberty.portal.model.TimetableEntry

data class OpenBatchOutreachSummary(
    val openBatches: List<TimetableEntry>,
    val needsQuorumCount: Int,
    val totalOpenSeats: Int
)

/**
 * Pure on-device helper for Open Batches & Marketing Outreach ($0 Spark Plan).
 * Surfaces active Class Batches with remaining seats (prioritizing under-quorum batches)
 * and builds ready-to-share WhatsApp / social promo text.
 */
object BatchOutreachFormatter {

    fun openSeatsFor(batch: TimetableEntry): Int = (batch.maxCapacity - batch.enrolledCount).coerceAtLeast(0)

    fun neededForQuorum(batch: TimetableEntry): Int = (batch.minQuorum - batch.enrolledCount).coerceAtLeast(0)

    fun summarizeOpenBatches(batches: List<TimetableEntry>): OpenBatchOutreachSummary {
        val open = batches
            .filter { it.status.isActiveBatch && openSeatsFor(it) > 0 }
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

    fun buildPromoMessage(batch: TimetableEntry): String {
        val levelLine = batch.academicLevel?.let { "Level: ${it.displayName}\n" }.orEmpty()
        val ageLine = batch.ageGroup?.let { "Age Group: ${it.displayName} (${it.ageOrGradeHint})\n" }.orEmpty()
        val openSeats = openSeatsFor(batch)
        val needed = neededForQuorum(batch)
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
            appendLine("Schedule: ${batch.dayOfWeek}, ${batch.startTime}–${batch.endTime} WITA (${batch.room})")
            appendLine("Seats Available: $openSeats / ${batch.maxCapacity}")
            appendLine()
            appendLine(urgency)
            append("Reply to this message or visit MyLiberty ${batch.branch.displayName} Front Office to reserve a seat!")
        }
    }
}
