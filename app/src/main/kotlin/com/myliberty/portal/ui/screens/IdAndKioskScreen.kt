package com.myliberty.portal.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.delay
import com.myliberty.portal.R
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.CheckInScope
import com.myliberty.portal.model.KioskPunchMode
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.qr.KioskFeedbackTone
import com.myliberty.portal.qr.KioskQrCameraView
import com.myliberty.portal.qr.QrCodeGenerator
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.theme.LibertyDarkWhite
import com.myliberty.portal.ui.theme.LibertyNavy
import com.myliberty.portal.ui.theme.LibertyNavyDark
import com.myliberty.portal.ui.theme.LibertyNavyMid
import com.myliberty.portal.ui.theme.StatusSuccess
import com.myliberty.portal.ui.theme.StatusSuccessContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdAndKioskScreen(
    state: PortalUiState,
    onToggleKioskMode: (Boolean) -> Unit,
    onSetKioskBranch: (Branch) -> Unit,
    onUpdateKioskPin: (String) -> Boolean,
    onClearKioskPinError: () -> Unit = {},
    onSetKioskSoundEnabled: (Boolean) -> Unit,
    onTryExitKioskWithPin: (String) -> Boolean,
    onClearKioskConfirmation: () -> Unit,
    onSetPunchMode: (KioskPunchMode) -> Unit,
    onSetStudentScope: (CheckInScope) -> Unit,
    onSetKioskSelectedClassId: (String?) -> Unit = {},
    onScanBadge: (String) -> Unit,
    onReissueBadge: () -> Unit
) {
    val user = state.currentUser ?: return
    val isParentId = user.isParent && !user.isEmployee && state.parentIndonesianMode

    if (state.isKioskModeActive) {
        KioskScannerModeView(
            state = state,
            onClearKioskPinError = onClearKioskPinError,
            onSetKioskSoundEnabled = onSetKioskSoundEnabled,
            onTryExitKioskWithPin = onTryExitKioskWithPin,
            onClearKioskConfirmation = onClearKioskConfirmation,
            onSetPunchMode = onSetPunchMode,
            onSetStudentScope = onSetStudentScope,
            onSetKioskSelectedClassId = onSetKioskSelectedClassId,
            onScanBadge = onScanBadge
        )
        return
    }

    val qrBitmap = remember(user.badgeToken) {
        QrCodeGenerator.generateBadgeQr(user.badgeToken)
    }
    var showReissueConfirmDialog by remember { mutableStateOf(false) }
    var boostBrightness by remember { mutableStateOf(true) }
    val activity = LocalContext.current.findActivity()

    DisposableEffect(activity, boostBrightness) {
        val window = activity?.window
        val previousBrightness = window?.attributes?.screenBrightness
        if (window != null && boostBrightness) {
            val params = window.attributes
            params.screenBrightness = 0.95f
            window.attributes = params
        }
        onDispose {
            if (window != null && previousBrightness != null) {
                val params = window.attributes
                params.screenBrightness = previousBrightness
                window.attributes = params
            }
        }
    }

    if (showReissueConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showReissueConfirmDialog = false },
            title = { Text("Revoke & Reissue Badge QR?") },
            text = {
                Text(
                    "Your current printed lanyard QR badge (${user.badgeToken}) will stop working immediately at the Branch Kiosk, and a brand-new QR code will be created. Continue?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReissueConfirmDialog = false
                        onReissueBadge()
                    },
                    modifier = Modifier.testTag("confirm_reissue_badge_button")
                ) {
                    Text("Revoke & Reissue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReissueConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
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
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Branded Liberty Navy & Dark White ID Card Header matching printed physical lanyard
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(LibertyNavyMid, LibertyNavy, LibertyNavyDark)
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.myliberty_seal),
                            contentDescription = "MyLiberty Official School Seal",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .border(2.dp, LibertyDarkWhite, CircleShape)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "MYLIBERTY OFFICIAL ID BADGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = LibertyDarkWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${user.rolesSummary} · ${user.primaryBranch.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LibertyDarkWhite.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(LibertyDarkWhite)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (user.studentDivision != null) {
                        val badgeDetails = buildString {
                            append(user.studentDivision.displayName)
                            user.ageGroup?.let { append(" · ${it.displayName}") }
                            user.academicLevel?.let { append(" · ${it.displayName}") }
                        }
                        Text(
                            text = badgeDetails,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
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
                    FilterChip(
                        selected = boostBrightness,
                        onClick = { boostBrightness = !boostBrightness },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.LightMode,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(if (boostBrightness) "Bright QR Scan: ON" else "Bright QR Scan: OFF")
                        },
                        modifier = Modifier.testTag("toggle_qr_brightness_chip")
                    )
                    Text(
                        text = if (isParentId) {
                            "Kode QR resmi Anda. Tunjukkan di Kiosk cabang saat verifikasi kedatangan bersama resepsionis."
                        } else {
                            "Same QR code as your printed MyLiberty ID lanyard. Flash at the Branch Kiosk for Front Office visual check-in."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (user.canManageStaffDirectory) {
                        OutlinedButton(
                            onClick = { showReissueConfirmDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reissue_badge_button")
                        ) {
                            Text("Lost Badge? Revoke & Reissue New QR")
                        }
                    } else {
                        Text(
                            text = when {
                                isParentId ->
                                    "Kartu hilang? Hubungi Front Office atau Division Manager untuk mengganti kode QR Anda."
                                user.isEmployee ->
                                    "Lost your printed badge? Ask Operational Admin (HR) or Owner to revoke your old QR and issue a new one."
                                else ->
                                    "Lost your printed badge? Ask Front Office or Division Manager to revoke your old QR and issue a new one."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (user.canOperateKiosk) {
            var pinDraft by remember(state.kioskExitPin) { mutableStateOf(state.kioskExitPin) }
            val allowedKioskBranches = if (user.canViewAllBranches) Branch.entries else user.allBranches
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Branch Attendance Kiosk Mode (PIN Protected)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Turn this tablet or phone into the ${state.kioskBranch.displayName} Front Office or Classroom Badge Kiosk. The 4-digit PIN acts as a screen-level exit guard (pair with Android Settings -> App Pinning to lock the tablet Home button).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (allowedKioskBranches.size > 1) {
                        LibertyDropdown(
                            label = "Kiosk Branch",
                            selectedText = state.kioskBranch.displayName,
                            options = allowedKioskBranches,
                            optionLabel = { it.displayName },
                            onSelect = onSetKioskBranch
                        )
                    }
                    OutlinedTextField(
                        value = pinDraft,
                        onValueChange = {
                            if (it.length <= 4 && it.all(Char::isDigit)) {
                                pinDraft = it
                                onClearKioskPinError()
                            }
                        },
                        label = { Text("4-Digit Staff Exit PIN (default: 2026)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.kioskExitPin == "2026" && pinDraft == "2026") {
                        Text(
                            text = "Tip: Change the default 2026 PIN before leaving the kiosk tablet unattended.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    state.kioskPinError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            if (pinDraft == state.kioskExitPin || onUpdateKioskPin(pinDraft)) {
                                onToggleKioskMode(true)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lock & Launch ${state.kioskBranch.displayName} Kiosk")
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
    onClearKioskPinError: () -> Unit,
    onSetKioskSoundEnabled: (Boolean) -> Unit,
    onTryExitKioskWithPin: (String) -> Boolean,
    onClearKioskConfirmation: () -> Unit,
    onSetPunchMode: (KioskPunchMode) -> Unit,
    onSetStudentScope: (CheckInScope) -> Unit,
    onSetKioskSelectedClassId: (String?) -> Unit,
    onScanBadge: (String) -> Unit
) {
    val todayYmd = remember { WitaClock.todayYmd() }
    val todayStudentCount = remember(state.studentAttendance, state.kioskBranch, todayYmd) {
        state.studentAttendance.count { it.branch == state.kioskBranch && it.date == todayYmd }
    }
    val todayStaffCount = remember(state.staffTimeLogs, state.kioskBranch, todayYmd) {
        state.staffTimeLogs.count { it.branch == state.kioskBranch && it.date == todayYmd }
    }
    val holidaySuspensionsToday = remember(state.branchEvents, state.kioskBranch, todayYmd) {
        state.branchEvents.filter { it.suspendsClassesOn(todayYmd, state.kioskBranch) }
    }
    var manualCode by remember { mutableStateOf("") }
    var showExitPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current

    // Keep Front Office tablet or phone screen awake while Kiosk Mode is active (zero extra permissions)
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
        }
    }

    // Block Android Back gesture/button while Kiosk Mode is locked — require 4-digit Staff PIN
    BackHandler(enabled = true) {
        pinInput = ""
        onClearKioskPinError()
        showExitPinDialog = true
    }

    // Play crisp Kiosk feedback chime + haptic buzz & auto-clear visual verification banner after 4 seconds
    LaunchedEffect(state.lastKioskConfirmation) {
        val conf = state.lastKioskConfirmation
        if (conf != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (state.kioskSoundEnabled) {
                when {
                    !conf.success -> KioskFeedbackTone.playError()
                    conf.isDuplicateIgnored -> KioskFeedbackTone.playDuplicate()
                    else -> KioskFeedbackTone.playSuccess()
                }
            }
            delay(4000L)
            onClearKioskConfirmation()
        }
    }

    if (showExitPinDialog) {
        AlertDialog(
            onDismissRequest = {
                showExitPinDialog = false
                onClearKioskPinError()
            },
            title = { Text("Enter 4-Digit Staff PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Screen-level exit guard is active. Enter the 4-digit Staff PIN to leave Kiosk Mode.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            if (it.length <= 4 && it.all(Char::isDigit)) {
                                pinInput = it
                                onClearKioskPinError()
                            }
                        },
                        label = { Text("4-Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.kioskPinError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onTryExitKioskWithPin(pinInput)) {
                        showExitPinDialog = false
                        pinInput = ""
                    }
                }) {
                    Text("Unlock Kiosk")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExitPinDialog = false
                    onClearKioskPinError()
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideTablet = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(if (isWideTablet) 20.dp else 16.dp),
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
                        text = if (isWideTablet) {
                            "PIN Locked · Tablet Split-Screen · Today: $todayStudentCount Students · $todayStaffCount Staff"
                        } else {
                            "PIN Locked · Today: $todayStudentCount Students · $todayStaffCount Staff"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = state.kioskSoundEnabled,
                        onClick = { onSetKioskSoundEnabled(!state.kioskSoundEnabled) },
                        label = { Text(if (state.kioskSoundEnabled) "Sound On" else "Muted") }
                    )
                    OutlinedButton(onClick = {
                        pinInput = ""
                        onClearKioskPinError()
                        showExitPinDialog = true
                    }) {
                        Text("Unlock / Exit")
                    }
                }
            }

            if (holidaySuspensionsToday.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "Holiday / No Classes Today: ${holidaySuspensionsToday.joinToString(", ") { it.title }}",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            if (isWideTablet) {
                // Landscape / Tablet 2-Column Split-Screen Kiosk Layout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        KioskQrCameraView(onQrDetected = onScanBadge)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        KioskVerificationCard(state)
                        KioskControlsCard(state, onSetPunchMode, onSetStudentScope, onSetKioskSelectedClassId)
                        KioskManualBackupCard(
                            state = state,
                            manualCode = manualCode,
                            onManualCodeChange = { manualCode = it },
                            onScanBadge = {
                                onScanBadge(it)
                                manualCode = ""
                            }
                        )
                    }
                }
            } else {
                // Portrait Phone Stacked Kiosk Layout
                KioskControlsCard(state, onSetPunchMode, onSetStudentScope, onSetKioskSelectedClassId)
                KioskQrCameraView(onQrDetected = onScanBadge)
                KioskVerificationCard(state)
                KioskManualBackupCard(
                    state = state,
                    manualCode = manualCode,
                    onManualCodeChange = { manualCode = it },
                    onScanBadge = {
                        onScanBadge(it)
                        manualCode = ""
                    }
                )
            }
        }
    }
}

@Composable
private fun KioskControlsCard(
    state: PortalUiState,
    onSetPunchMode: (KioskPunchMode) -> Unit,
    onSetStudentScope: (CheckInScope) -> Unit,
    onSetKioskSelectedClassId: (String?) -> Unit
) {
    val activeBranchClasses = remember(state.timetable, state.kioskBranch) {
        state.timetable
            .filter { it.branch == state.kioskBranch && it.status.isActiveBatch }
            .sortedBy { it.startTime }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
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
            if (state.kioskStudentScope == CheckInScope.CLASSROOM && activeBranchClasses.isNotEmpty()) {
                val options: List<TimetableEntry?> = listOf(null) + activeBranchClasses
                val selectedEntry = activeBranchClasses.firstOrNull { it.id == state.kioskSelectedClassId }
                LibertyDropdown(
                    label = "Target Class Batch (Roster Check)",
                    selectedText = selectedEntry?.let { "${it.className} (${it.dayOfWeek} ${it.startTime})" }
                        ?: "General Classroom Check-In",
                    options = options,
                    optionLabel = { entry ->
                        entry?.let { "${it.className} (${it.dayOfWeek} ${it.startTime})" }
                            ?: "General Classroom Check-In"
                    },
                    onSelect = { onSetKioskSelectedClassId(it?.id) }
                )
            }
        }
    }
}

@Composable
private fun KioskVerificationCard(state: PortalUiState) {
    state.lastKioskConfirmation?.let { conf ->
        val bodyColor = if (conf.success) StatusSuccess else MaterialTheme.colorScheme.onErrorContainer
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (conf.success) StatusSuccessContainer else MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = conf.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (conf.success) StatusSuccess else MaterialTheme.colorScheme.error
                )
                Text(
                    text = "${conf.personName} (${conf.roleOrDivision})",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = bodyColor
                )
                Text(
                    text = "${conf.timestampLabel} · ${conf.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = bodyColor
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KioskManualBackupCard(
    state: PortalUiState,
    manualCode: String,
    onManualCodeChange: (String) -> Unit,
    onScanBadge: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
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
                onValueChange = onManualCodeChange,
                label = { Text("Badge QR Token (e.g. MLB-7K9P-2X4Q)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { if (manualCode.isNotBlank()) onScanBadge(manualCode) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Submit Badge Scan")
            }

            if (!state.isLiveFirebaseSession) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Quick Test Scans (Offline Demo Badges):",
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
