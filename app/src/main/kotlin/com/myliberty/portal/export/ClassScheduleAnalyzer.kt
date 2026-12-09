package com.myliberty.portal.export

import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TimetableEntry

data class ScheduleConflict(
    val type: String, // "Room" or "Instructor"
    val branch: Branch,
    val dayOfWeek: String,
    val resourceName: String,
    val firstClassName: String,
    val secondClassName: String,
    val timeSummary: String
)

data class ClassManagementKpis(
    val activeBatches: Int,
    val totalEnrolled: Int,
    val totalCapacity: Int,
    val openSeats: Int,
    val underQuorumCount: Int,
    val conflictCount: Int
)

/**
 * Pure on-device Class Batch KPI & Schedule Conflict Analyzer ($0 Spark Plan).
 * Detects overlapping Room and Instructor bookings on the same branch & day
 * across all active batches (OPEN / IN_PROGRESS / FULL).
 */
object ClassScheduleAnalyzer {

    fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun rangesOverlap(startA: Int, endA: Int, startB: Int, endB: Int): Boolean {
        return startA < endB && startB < endA
    }

    fun findScheduleConflicts(
        entries: List<TimetableEntry>,
        users: List<PortalUser> = emptyList()
    ): List<ScheduleConflict> {
        val active = entries.filter { it.status.isActiveBatch }
        val conflicts = mutableListOf<ScheduleConflict>()
        for (i in active.indices) {
            val a = active[i]
            val startA = parseMinutes(a.startTime) ?: continue
            val endA = parseMinutes(a.endTime) ?: continue
            val instructorA = a.resolvedEffectiveInstructorName(users)
            for (j in i + 1 until active.size) {
                val b = active[j]
                if (a.branch != b.branch || !a.dayOfWeek.equals(b.dayOfWeek, ignoreCase = true)) continue
                val startB = parseMinutes(b.startTime) ?: continue
                val endB = parseMinutes(b.endTime) ?: continue
                if (!rangesOverlap(startA, endA, startB, endB)) continue

                if (a.room.isNotBlank() && a.room.equals(b.room, ignoreCase = true)) {
                    conflicts.add(
                        ScheduleConflict(
                            type = "Room",
                            branch = a.branch,
                            dayOfWeek = a.dayOfWeek,
                            resourceName = a.room,
                            firstClassName = a.className,
                            secondClassName = b.className,
                            timeSummary = "${a.dayOfWeek} ${a.startTime}-${a.endTime} vs ${b.startTime}-${b.endTime}"
                        )
                    )
                }
                val instructorB = b.resolvedEffectiveInstructorName(users)
                if (instructorA.isNotBlank() && instructorA.equals(instructorB, ignoreCase = true)) {
                    conflicts.add(
                        ScheduleConflict(
                            type = "Instructor",
                            branch = a.branch,
                            dayOfWeek = a.dayOfWeek,
                            resourceName = instructorA,
                            firstClassName = a.className,
                            secondClassName = b.className,
                            timeSummary = "${a.dayOfWeek} ${a.startTime}-${a.endTime} vs ${b.startTime}-${b.endTime}"
                        )
                    )
                }
            }
        }
        return conflicts
    }

    fun computeKpis(
        entries: List<TimetableEntry>,
        users: List<PortalUser> = emptyList()
    ): ClassManagementKpis {
        val active = entries.filter { it.status.isActiveBatch }
        val totalEnrolled = active.sumOf { it.activeEnrolledCount(users) }
        val totalCapacity = active.sumOf { it.maxCapacity }
        return ClassManagementKpis(
            activeBatches = active.size,
            totalEnrolled = totalEnrolled,
            totalCapacity = totalCapacity,
            openSeats = (totalCapacity - totalEnrolled).coerceAtLeast(0),
            underQuorumCount = active.count { it.isActiveUnderQuorum(users) },
            conflictCount = findScheduleConflicts(active, users).size
        )
    }
}
