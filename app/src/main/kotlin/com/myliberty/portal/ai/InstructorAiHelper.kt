package com.myliberty.portal.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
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
        ageGroup: AgeGroup,
        academicLevel: AcademicLevel?,
        topic: String
    ): Result<String> = runCatching {
        val levelText = academicLevel?.let { "Academic level: ${it.displayName} (MyLiberty scale: Warrior -> Elite -> Master -> Grand Master -> Epic)." }
            ?: "Non-course division (no Warrior-Epic level)."
        val prompt = """
            You are a helpful teaching assistant at MyLiberty School in Gorontalo, Indonesia.
            Create a concise, engaging 5-minute classroom warmup activity in plain, easy-to-follow steps.
            - Division: ${division.displayName}
            - Age Group: ${ageGroup.displayName} (${ageGroup.ageOrGradeHint})
            - $levelText
            - Topic: ${topic.ifBlank { "Daily Conversation & Vocabulary" }}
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
        val summaryLines = if (records.isEmpty()) {
            "No student check-ins recorded yet today."
        } else {
            records.joinToString("\n") {
                "- ${it.studentName} | ${it.className} | ${it.status.label} | ${it.scope.label} (${it.timeLabel})"
            }
        }
        val prompt = """
            You are a helpful school assistant for an instructor at MyLiberty ${branch.displayName}.
            Summarize today's student attendance in clear, friendly plain English (under 140 words):
            1. Quick totals (Present, Late, Absent, Excused)
            2. Any students who need a quick check-in or follow-up
            3. One encouraging 1-sentence note for the instructor.

            Today's records:
            $summaryLines
        """.trimIndent()

        val response = model.generateContent(prompt)
        response.text?.trim() ?: "Gemini did not return a summary. Please try again."
    }

    suspend fun askClassQuestion(
        division: Division,
        academicLevel: AcademicLevel?,
        question: String
    ): Result<String> = runCatching {
        val context = buildString {
            append("Division: ${division.displayName}")
            academicLevel?.let { append(", Level: ${it.displayName}") }
        }
        val prompt = """
            You are a friendly teaching assistant at MyLiberty School in Gorontalo, Indonesia ($context).
            Answer the instructor's request clearly and concisely (under 180 words):
            $question
        """.trimIndent()

        val response = model.generateContent(prompt)
        response.text?.trim() ?: "Gemini did not return an answer. Please try again."
    }
}
