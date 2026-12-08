package com.myliberty.portal.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.AgeGroup
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyHeroBanner
import com.myliberty.portal.ui.components.LibertySubScreenTopBar
import kotlinx.coroutines.delay

@Composable
fun InstructorAiScreen(
    state: PortalUiState,
    onClose: () -> Unit,
    onGenerateWarmup: (Division, AgeGroup?, AcademicLevel?, String) -> Unit,
    onSummarizeAttendance: (Branch?) -> Unit,
    onAskQuestion: (Division, AcademicLevel?, String) -> Unit,
    onClearResponse: () -> Unit = {}
) {
    val user = state.currentUser
    val context = LocalContext.current
    var selectedDivision by remember { mutableStateOf(Division.ENGLISH_COURSE) }
    var selectedAgeGroup by remember { mutableStateOf(AgeGroup.SOPHOMORE) }
    var selectedLevel by remember { mutableStateOf(AcademicLevel.MASTER) }
    var topic by remember { mutableStateOf("Past Tense Storytelling") }
    var customQuestion by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }

    val recapBranchOptions = remember(user?.uid, user?.canViewAllBranches, user?.hasProvinceWideAcademicScope, user?.allBranches) {
        when {
            user == null -> emptyList()
            user.canViewAllBranches || user.hasProvinceWideAcademicScope -> Branch.entries
            user.allBranches.size > 1 -> user.allBranches
            else -> listOf(user.primaryBranch)
        }
    }
    var selectedRecapBranch by remember(user?.uid) {
        mutableStateOf(user?.primaryBranch ?: Branch.KOTA_GORONTALO)
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(2000L)
            copiedFeedback = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LibertySubScreenTopBar(
            onBack = onClose,
            backButtonTestTag = "instructor_ai_back_button"
        )

        LibertyHeroBanner(
            badgeText = "INSTRUCTOR TOOLKIT · FREE TIER",
            title = "Instructor AI Helper",
            subtitle = "Generate 5-minute class warmups, quiz prompts, and attendance recaps in seconds."
        )

        // 1. Quick 5-Minute Lesson Warmup Generator
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "1. Quick 5-Minute Class Warmup",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                LibertyDropdown(
                    label = "Division",
                    selectedText = selectedDivision.displayName,
                    options = Division.entries,
                    optionLabel = { it.displayName },
                    onSelect = { div ->
                        selectedDivision = div
                        selectedAgeGroup = if (div == Division.KIDS_DIVISION) AgeGroup.KINDERGARTEN_A else AgeGroup.SOPHOMORE
                    }
                )

                val showAgeGroup = selectedDivision == Division.ENGLISH_COURSE || selectedDivision == Division.KIDS_DIVISION
                if (showAgeGroup) {
                    val ageOptions = AgeGroup.entries.filter {
                        it.isKidsDivision == (selectedDivision == Division.KIDS_DIVISION)
                    }
                    LibertyDropdown(
                        label = "Age Grouping",
                        selectedText = selectedAgeGroup.displayName,
                        options = ageOptions,
                        optionLabel = { it.displayName },
                        onSelect = { selectedAgeGroup = it }
                    )
                }

                if (selectedDivision.hasAcademicLevels) {
                    LibertyDropdown(
                        label = "Academic Level (Course)",
                        selectedText = selectedLevel.displayName,
                        options = AcademicLevel.entries,
                        optionLabel = { it.displayName },
                        onSelect = { selectedLevel = it }
                    )
                }

                OutlinedTextField(
                    value = topic,
                    onValueChange = { if (it.length <= 120) topic = it },
                    label = { Text("Lesson Topic (max 120 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (recapBranchOptions.size > 1) {
                    LibertyDropdown(
                        label = "Attendance Recap Branch",
                        selectedText = selectedRecapBranch.displayName,
                        options = recapBranchOptions,
                        optionLabel = { it.displayName },
                        onSelect = { selectedRecapBranch = it }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onGenerateWarmup(
                                selectedDivision,
                                if (showAgeGroup) selectedAgeGroup else null,
                                if (selectedDivision.hasAcademicLevels) selectedLevel else null,
                                topic
                            )
                        },
                        enabled = !state.isAiLoading,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_generate_warmup_button")
                    ) {
                        Text("Generate Warmup")
                    }
                    OutlinedButton(
                        onClick = { onSummarizeAttendance(selectedRecapBranch) },
                        enabled = !state.isAiLoading,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_attendance_recap_button")
                    ) {
                        Text("Attendance Recap")
                    }
                }
            }
        }

        // 2. Ask Anything About Your Class
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "2. Ask Anything for Class",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = customQuestion,
                    onValueChange = { if (it.length <= 400) customQuestion = it },
                    label = { Text("e.g. Give me 5 easy quiz questions (${customQuestion.length}/400)") },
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_ask_question_button")
                ) {
                    Text("Ask Class Assistant")
                }
            }
        }

        // 3. AI Response Card with 1-Tap Copy & Share
        if (state.isAiLoading) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Preparing class ideas...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        state.aiError?.let { err ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Could not load assistant response",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        state.aiResponse?.let { reply ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = "Class Assistant Result",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearResponse) {
                            Text("Clear")
                        }
                    }
                    Text(
                        text = reply,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("MyLiberty Class Assistant", reply))
                                copiedFeedback = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_copy_response_button")
                        ) {
                            Icon(
                                imageVector = if (copiedFeedback) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (copiedFeedback) "Copied!" else "Copy")
                        }
                        Button(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "MyLiberty Class Material")
                                    putExtra(Intent.EXTRA_TEXT, reply)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Class Material"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_share_response_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}
