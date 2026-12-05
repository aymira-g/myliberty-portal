package com.myliberty.portal.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.KioskPunchMode
import com.myliberty.portal.qr.KioskQrCameraView
import com.myliberty.portal.qr.QrCodeGenerator
import com.myliberty.portal.ui.PortalUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdAndKioskScreen(
    state: PortalUiState,
    onToggleKioskMode: (Boolean) -> Unit,
    onSetPunchMode: (KioskPunchMode) -> Unit,
    onSetStudentScope: (CheckInScope) -> Unit,
    onScanBadge: (String) -> Unit,
    onReissueBadge: () -> Unit
) {
    val user = state.currentUser ?: return
    val activeRole = state.activeAssignment?.role ?: return

    if (state.isKioskModeActive) {
        KioskScannerModeView(
            state = state,
            onExitKiosk = { onToggleKioskMode(false) },
            onSetPunchMode = onSetPunchMode,
            onSetStudentScope = onSetStudentScope,
            onScanBadge = onScanBadge
        )
        return
    }

    val qrBitmap = remember(user.badgeToken) {
        QrCodeGenerator.generateBadgeQr(user.badgeToken)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "MYLIBERTY OFFICIAL ID BADGE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${activeRole.displayName} · ${user.primaryBranch.displayName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (user.studentDivision != null) {
                    val badgeDetails = buildString {
                        append(user.studentDivision.displayName)
                        user.ageGroup?.let { append(" · ${it.displayName}") }
                        user.academicLevel?.let { append(" · ${it.displayName}") }
                    }
                    Text(
                        text = badgeDetails,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(14.dp)
                ) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "MyLiberty Badge QR Code",
                        modifier = Modifier.size(200.dp)
                    )
                }

                Text(
                    text = user.badgeToken,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Same QR code as your printed MyLiberty ID lanyard. Flash at the Branch Kiosk for Front Office visual check-in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                OutlinedButton(
                    onClick = onReissueBadge,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lost Badge? Revoke & Reissue New QR")
                }
            }
        }

        if (activeRole.canOperateKiosk) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Branch Attendance Kiosk Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Turn this tablet or phone into the Kota Gorontalo Front Office or Classroom Badge Kiosk for employees and students.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Button(
                        onClick = { onToggleKioskMode(true) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Launch Kota Gorontalo Kiosk")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KioskScannerModeView(
    state: PortalUiState,
    onExitKiosk: () -> Unit,
    onSetPunchMode: (KioskPunchMode) -> Unit,
    onSetStudentScope: (CheckInScope) -> Unit,
    onScanBadge: (String) -> Unit
) {
    var manualCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${state.kioskBranch.displayName} Kiosk",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Online Mode · 2-Min Duplicate Protection Active",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            OutlinedButton(onClick = onExitKiosk) {
                Text("Exit Kiosk")
            }
        }

        // Employee Clock In / Out Mode Toggle
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Employee Scan Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KioskPunchMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.kioskPunchMode == mode,
                            onClick = { onSetPunchMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Text("Student Scan Location", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckInScope.entries.forEach { scope ->
                        FilterChip(
                            selected = state.kioskStudentScope == scope,
                            onClick = { onSetStudentScope(scope) },
                            label = { Text(scope.label) }
                        )
                    }
                }
            }
        }

        // Live CameraX + ML Kit Badge QR Scanner
        KioskQrCameraView(onQrDetected = onScanBadge)

        // Visual Verification Confirmation Banner (3-second Front Office check)
        state.lastKioskConfirmation?.let { conf ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (conf.success) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = conf.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${conf.personName} (${conf.roleOrDivision})",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${conf.timestampLabel} · ${conf.subtitle}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Manual / Simulated Badge Scanner Input
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Scan or Enter Badge Code",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    label = { Text("Badge QR Token (e.g. MLB-7K9P-2X4Q)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (manualCode.isNotBlank()) {
                            onScanBadge(manualCode)
                            manualCode = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Submit Badge Scan")
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Quick Test Scans (Kota Gorontalo Pilot Badges):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.demoUsers.forEach { sample ->
                        OutlinedButton(onClick = { onScanBadge(sample.badgeToken) }) {
                            Text("${sample.displayName.substringBefore(" ")} (${sample.assignments.first().role.displayName})")
                        }
                    }
                }
            }
        }
    }
}
