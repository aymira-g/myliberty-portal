package com.myliberty.portal.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.AttendanceStatus
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.StudentAttendanceRecord

/**
 * Instructor Class Helper powered by Firebase AI Logic (Gemini Developer API — $0 Free Tier).
 * No API key is hardcoded in the Android APK; calls are authenticated through the
 * linked Firebase project (`myliberty-portal-gtlo`).
 */
class InstructorAiHelper {

    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(modelName = "gemini-2.5-flash")
    }

    suspend fun generateClassWarmup(
        division: Division,
        ageGroup: AgeGroup?,
        academicLevel: AcademicLevel?,
        topic: String
    ): Result<String> = runCatching {
        val cleanTopic = topic.trim().take(120).ifBlank { "Daily Conversation & Vocabulary" }
        val ageLine = ageGroup?.let { "- Age Group: ${it.displayName} (${it.ageOrGradeHint})\n" }.orEmpty()
        val levelText = academicLevel?.let { "Academic level: ${it.displayName} (MyLiberty scale: Warrior -> Elite -> Master -> Grand Master -> Epic)." }
            ?: "Non-course division (no Warrior-Epic level)."
        val prompt = """
            You are a helpful teaching assistant at MyLiberty School in Gorontalo, Indonesia.
            Create a concise, engaging 5-minute classroom warmup activity in plain, easy-to-follow steps.
            - Division: ${division.displayName}
            $ageLine- $levelText
            - Topic: $cleanTopic
            Include:
            1. Activity title & goal (1 line)
            2. 3 simple step-by-step instructions
            3. 3 quick questions the instructor can ask the class
            Keep it under 180 words.
        """.trimIndent()

        val response = model.generateContent(prompt)
        response.text?.trim() ?: "Gemini did not return a response. Please try again."
    }

    suspend fun summarizeAttendance(
        branch: Branch,
        records: List<StudentAttendanceRecord>
    ): Result<String> = runCatching {
        val prompt = buildAnonymousAttendancePrompt(branch, records)
        val response = model.generateContent(prompt)
        response.text?.trim() ?: "Gemini did not return a summary. Please try again."
    }

    suspend fun askClassQuestion(
        division: Division,
        academicLevel: AcademicLevel?,
        question: String
    ): Result<String> = runCatching {
        val cleanQuestion = question.trim().take(400)
        val context = buildString {
            append("Division: ${division.displayName}")
            academicLevel?.let { append(", Level: ${it.displayName}") }
        }
        val prompt = """
            You are a friendly teaching assistant at MyLiberty School in Gorontalo, Indonesia ($context).
            Answer the instructor's request clearly and concisely (under 180 words):
            $cleanQuestion
        """.trimIndent()

        val response = model.generateContent(prompt)
        response.text?.trim() ?: "Gemini did not return an answer. Please try again."
    }

    companion object {
        /**
         * Computes exact deduplicated per-student attendance counts locally on-device
         * (preferring Classroom Roll Call over Front Office Arrival) and builds an
         * anonymous prompt with ZERO student names sent to the external Gemini API.
         */
        fun buildAnonymousAttendancePrompt(
            branch: Branch,
            records: List<StudentAttendanceRecord>
        ): String {
            // Deduplicate by studentUid: Classroom Roll Call takes precedence over Front Office Arrival
            val perStudentLatest = records
                .groupBy { it.studentUid }
                .values
                .map { studentRecs ->
                    studentRecs.firstOrNull { it.scope == CheckInScope.CLASSROOM } ?: studentRecs.first()
                }

            val totalStudents = perStudentLatest.size
            val present = perStudentLatest.count { it.status == AttendanceStatus.PRESENT }
            val late = perStudentLatest.count { it.status == AttendanceStatus.LATE }
            val absent = perStudentLatest.count { it.status == AttendanceStatus.ABSENT }
            val excused = perStudentLatest.count { it.status == AttendanceStatus.EXCUSED }

            val byClass = perStudentLatest
                .groupBy { it.className }
                .entries
                .sortedBy { it.key }
                .joinToString("\n") { (className, list) ->
                    val p = list.count { it.status == AttendanceStatus.PRESENT }
                    val l = list.count { it.status == AttendanceStatus.LATE }
                    val a = list.count { it.status == AttendanceStatus.ABSENT }
                    val e = list.count { it.status == AttendanceStatus.EXCUSED }
                    "- $className: ${list.size} students (Present: $p, Late: $l, Absent: $a, Excused: $e)"
                }

            val statsBlock = if (totalStudents == 0) {
                "No student check-ins recorded yet today."
            } else {
                """
                Unique students recorded today: $totalStudents (deduplicated; Classroom Roll Call preferred over Front Office Arrival)
                Totals: Present=$present, Late=$late, Absent=$absent, Excused=$excused
                Per-class anonymous breakdown:
                $byClass
                """.trimIndent()
            }

            return """
                You are a helpful school assistant for an instructor at MyLiberty ${branch.displayName}.
                Write a clear, encouraging plain-English attendance recap (under 130 words) using ONLY the exact verified totals below (do not invent student names):
                1. Restate the exact totals clearly (Present, Late, Absent, Excused)
                2. Highlight any class with Late or Absent counts that may need a quick follow-up
                3. End with one encouraging 1-sentence note for the teaching team.

                Verified local attendance totals:
                $statsBlock
            """.trimIndent()
        }
    }
}
