package com.myliberty.portal.export

import android.content.Context
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.UserRole

data class ParsedRosterRow(
    val rowNumber: Int,
    val displayName: String,
    val email: String,
    val roles: List<UserRole>,
    val branches: List<Branch>,
    val studentDivision: Division?,
    val ageGroup: AgeGroup?,
    val academicLevel: AcademicLevel?
)

data class RosterImportParseResult(
    val validRows: List<ParsedRosterRow>,
    val skippedReasons: List<String>
)

/**
 * Pure on-device CSV parser & template generator for 1-Tap Roster Import ($0 Spark Plan).
 * Supports Excel / Google Sheets CSV exports with forgiving case-insensitive matching
 * and enforces Owner vs. Operational Admin governance rules before any write occurs.
 */
object RosterCsvImporter {

    private val executiveRoles = setOf(UserRole.OWNER, UserRole.DIRECTOR, UserRole.VICE_DIRECTOR)
    private val allBranchEligibleRoles = setOf(
        UserRole.OWNER,
        UserRole.DIRECTOR,
        UserRole.VICE_DIRECTOR,
        UserRole.INSTRUCTOR_LEADER
    )

    fun buildSampleTemplateCsv(): String {
        val header = listOf(
            "Full Name",
            "Email",
            "Role",
            "Branch",
            "Division",
            "Age Group",
            "Academic Level"
        ).joinToString(",") { AttendanceCsvExporter.escapeCsvCell(it) }

        val examples = listOf(
            listOf("Nadia Putri", "nadia.putri@myliberty.sch.id", "Student", "Kota Gorontalo", "English Course", "Sophomore", "Warrior"),
            listOf("Aisyah Rahman", "aisyah.r@myliberty.sch.id", "Student", "Kota Gorontalo", "Kids Course & Kindergarten", "Kindergarten A", ""),
            listOf("Fajar Pratama", "fajar.instr@myliberty.sch.id", "Instructor", "Kota Gorontalo", "", "", ""),
            listOf("Siti Nurhaliza", "siti.parent@myliberty.sch.id", "Parent", "Kota Gorontalo", "", "", "")
        ).map { row -> row.joinToString(",") { AttendanceCsvExporter.escapeCsvCell(it) } }

        return (listOf(header) + examples).joinToString("\n")
    }

    fun shareSampleTemplate(context: Context) = AttendanceCsvExporter.shareCsvFile(
        context = context,
        filePrefix = "myliberty_roster_template",
        csvContent = buildSampleTemplateCsv(),
        title = "MyLiberty Roster Import Template (.csv)"
    )

    fun parseRosterCsv(
        csvText: String,
        isOwner: Boolean,
        allowedBranches: List<Branch>,
        existingEmails: Set<String>,
        allowedRoles: Set<UserRole>? = null
    ): RosterImportParseResult {
        val cleanText = csvText.removePrefix("\uFEFF")
        val lines = cleanText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) {
            return RosterImportParseResult(emptyList(), listOf("The CSV file is empty."))
        }

        val valid = mutableListOf<ParsedRosterRow>()
        val skipped = mutableListOf<String>()
        val seenEmails = existingEmails.map { it.trim().lowercase() }.toMutableSet()

        // Skip header row if first line looks like column headers
        val firstCells = splitCsvLine(lines.first())
        val startIndex = if (firstCells.firstOrNull()?.contains("name", ignoreCase = true) == true) 1 else 0

        for (i in startIndex until lines.size) {
            val rowNum = i + 1
            val cells = splitCsvLine(lines[i])
            val name = cells.getOrNull(0)?.trim().orEmpty()
            val email = cells.getOrNull(1)?.trim().orEmpty()
            val roleRaw = cells.getOrNull(2)?.trim().orEmpty()
            val branchRaw = cells.getOrNull(3)?.trim().orEmpty()
            val divisionRaw = cells.getOrNull(4)?.trim().orEmpty()
            val ageRaw = cells.getOrNull(5)?.trim().orEmpty()
            val levelRaw = cells.getOrNull(6)?.trim().orEmpty()

            if (name.isEmpty()) {
                skipped.add("Row $rowNum: Missing Full Name.")
                continue
            }
            if (!email.contains("@")) {
                skipped.add("Row $rowNum ($name): Invalid email '$email'.")
                continue
            }
            val emailKey = email.lowercase()
            if (emailKey in seenEmails) {
                skipped.add("Row $rowNum ($name): Email '$email' already exists (skipped duplicate).")
                continue
            }

            // Parse 1 or more roles (separated by ; or |)
            val parsedRoles = roleRaw
                .split(";", "|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { matchRole(it) }
                .distinct()
                .ifEmpty { listOf(UserRole.STUDENT) }

            if (!isOwner && parsedRoles.any { it in executiveRoles }) {
                skipped.add("Row $rowNum ($name): Only Owner can import Executive roles.")
                continue
            }
            if (allowedRoles != null && parsedRoles.any { it !in allowedRoles }) {
                val forbidden = parsedRoles.filter { it !in allowedRoles }.joinToString(", ") { it.displayName }
                skipped.add("Row $rowNum ($name): Your role cannot import $forbidden profiles.")
                continue
            }

            // Parse branch ("All 6 Gorontalo Branches" / "all" or single branch)
            val parsedBranches = matchBranches(
                raw = branchRaw,
                isOwner = isOwner,
                roles = parsedRoles,
                allowedBranches = allowedBranches
            )
            if (parsedBranches == null) {
                skipped.add("Row $rowNum ($name): Branch '$branchRaw' is not valid or outside your branch scope.")
                continue
            }

            val isStudent = UserRole.STUDENT in parsedRoles
            val division = if (isStudent) matchDivision(divisionRaw) ?: Division.ENGLISH_COURSE else null
            val ageGroup = if (isStudent && division != null) {
                matchAgeGroup(ageRaw, division == Division.KIDS_DIVISION)
                    ?: if (division == Division.KIDS_DIVISION) AgeGroup.PLAYGROUP else AgeGroup.FRESHMAN
            } else {
                null
            }
            val academicLevel = if (isStudent && division?.hasAcademicLevels == true) {
                matchAcademicLevel(levelRaw) ?: AcademicLevel.WARRIOR
            } else {
                null
            }

            seenEmails.add(emailKey)
            valid.add(
                ParsedRosterRow(
                    rowNumber = rowNum,
                    displayName = name,
                    email = email,
                    roles = parsedRoles,
                    branches = parsedBranches,
                    studentDivision = division,
                    ageGroup = ageGroup,
                    academicLevel = academicLevel
                )
            )
        }

        return RosterImportParseResult(validRows = valid, skippedReasons = skipped)
    }

    /**
     * RFC-4180 aware single-line CSV splitter handling quoted commas and escaped double quotes.
     */
    fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var idx = 0
        while (idx < line.length) {
            val ch = line[idx]
            when {
                ch == '"' -> {
                    if (inQuotes && idx + 1 < line.length && line[idx + 1] == '"') {
                        current.append('"')
                        idx++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            idx++
        }
        result.add(current.toString())
        return result
    }

    private fun normalize(value: String): String =
        value.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")

    private fun matchRole(raw: String): UserRole? {
        val norm = normalize(raw)
        return UserRole.entries.firstOrNull {
            it.id == norm || normalize(it.displayName) == norm
        }
    }

    private fun matchBranches(
        raw: String,
        isOwner: Boolean,
        roles: List<UserRole>,
        allowedBranches: List<Branch>
    ): List<Branch>? {
        val fallback = allowedBranches.firstOrNull() ?: Branch.KOTA_GORONTALO
        if (raw.isBlank()) return listOf(fallback)
        val norm = normalize(raw)
        if (norm == "all" || norm.contains("all_6") || norm.contains("all_branch")) {
            return if (isOwner && roles.any { it in allBranchEligibleRoles }) {
                Branch.entries
            } else {
                null
            }
        }
        val matched = Branch.entries.firstOrNull {
            it.id == norm || normalize(it.displayName) == norm || normalize(it.displayName).contains(norm)
        } ?: return null
        return if (isOwner || matched in allowedBranches) listOf(matched) else null
    }

    private fun matchDivision(raw: String): Division? {
        if (raw.isBlank()) return null
        val norm = normalize(raw)
        return Division.entries.firstOrNull {
            it.id == norm || normalize(it.displayName) == norm || normalize(it.displayName).contains(norm)
        }
    }

    private fun matchAgeGroup(raw: String, isKids: Boolean): AgeGroup? {
        if (raw.isBlank()) return null
        val norm = normalize(raw)
        return AgeGroup.entries
            .filter { it.isKidsDivision == isKids }
            .firstOrNull { it.id == norm || normalize(it.displayName) == norm }
    }

    private fun matchAcademicLevel(raw: String): AcademicLevel? {
        if (raw.isBlank()) return null
        val norm = normalize(raw)
        return AcademicLevel.entries.firstOrNull {
            it.id == norm || normalize(it.displayName) == norm
        }
    }
}
