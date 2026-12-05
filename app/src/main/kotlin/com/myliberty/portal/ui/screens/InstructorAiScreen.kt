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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Division
import com.myliberty.portal.ui.PortalUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstructorAiScreen(
    state: PortalUiState,
    onClose: () -> Unit,
    onGenerateWarmup: (Division, AgeGroup, AcademicLevel?, String) -> Unit,
    onSummarizeAttendance: () -> Unit,
    onAskQuestion: (Division, AcademicLevel?, String) -> Unit
) {
    var selectedDivision by remember { mutableStateOf(Division.ENGLISH_COURSE) }
    var selectedAgeGroup by remember { mutableStateOf(AgeGroup.SOPHOMORE) }
    var selectedLevel by remember { mutableStateOf(AcademicLevel.MASTER) }
    var topic by remember { mutableStateOf("Past Tense Storytelling") }
    var customQuestion by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Instructor AI Helper",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Powered by Gemini (Firebase AI Logic · Free Tier)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            OutlinedButton(onClick = onClose) {
                Text("Back")
            }
        }

        // 1. Quick 5-Minute Lesson Warmup Generator
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Quick 5-Minute Class Warmup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Division.entries.forEach { div ->
                        FilterChip(
                            selected = selectedDivision == div,
                            onClick = {
                                selectedDivision = div
                                selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.KINDERGARTEN_A else AgeGroup.SOPHOMORE
                            },
                            label = { Text(div.displayName) }
                        )
                    }
                }

                val ageOptions = AgeGroup.entries.filter {
                    it.isKidsDivision == (selectedDivision == Division.KIDS_DIVISION)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ageOptions.forEach { ag ->
                        FilterChip(
                            selected = selectedAgeGroup == ag,
                            onClick = { selectedAgeGroup = ag },
                            label = { Text(ag.displayName) }
                        )
                    }
                }

                if (selectedDivision.hasAcademicLevels) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AcademicLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = selectedLevel == lvl,
                                onClick = { selectedLevel = lvl },
                                label = { Text(lvl.displayName) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Lesson Topic") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onGenerateWarmup(
                                selectedDivision,
                                selectedAgeGroup,
                                if (selectedDivision.hasAcademicLevels) selectedLevel else null,
                                topic
                            )
                        },
                        enabled = !state.isAiLoading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Generate Warmup")
                    }
                    OutlinedButton(
                        onClick = onSummarizeAttendance,
                        enabled = !state.isAiLoading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Attendance Recap")
                    }
                }
            }
        }

        // 2. Ask Gemini Anything About Your Class
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("2. Ask Gemini Anything for Class", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = customQuestion,
                    onValueChange = { customQuestion = it },
                    label = { Text("e.g. Give me 5 easy quiz questions for Warrior level") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (customQuestion.isNotBlank()) {
                            onAskQuestion(
                                selectedDivision,
                                if (selectedDivision.hasAcademicLevels) selectedLevel else null,
                                customQuestion
                            )
                        }
                    },
                    enabled = !state.isAiLoading && customQuestion.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ask Gemini")
                }
            }
        }

        // 3. Gemini Response Card
        if (state.isAiLoading) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator()
                Text(
                    text = "  Gemini is thinking...",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        state.aiError?.let { err ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Could not reach Gemini", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(err, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        state.aiResponse?.let { reply ->
            HorizontalDivider()
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Gemini Class Assistant",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = reply,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}
