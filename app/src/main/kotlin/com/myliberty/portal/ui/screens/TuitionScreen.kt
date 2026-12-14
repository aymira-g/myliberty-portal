package com.myliberty.portal.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myliberty.portal.R
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.AttendanceCsvExporter
import com.myliberty.portal.export.ReceiptCardImageExporter
import com.myliberty.portal.export.TuitionReceiptFormatter
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.PaymentMethod
import com.myliberty.portal.model.PaymentPlan
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.StudentApplication
import com.myliberty.portal.model.TuitionPayment
import com.myliberty.portal.model.TuitionStatus
import com.myliberty.portal.model.UserRole
import com.myliberty.portal.ui.PortalUiState
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar

/**
 * Tuition Payments & 1-Tap WhatsApp Digital Receipts Screen.
 * Recording payments is STRICTLY limited to Owner (all 6 branches) and Front Office (assigned branch).
 * Operational Admin is explicitly excluded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuitionScreen(
    state: PortalUiState,
    onClose: () -> Unit,
    onRecordPayment: (
        studentUid: String,
        periodLabel: String,
        paymentPlan: PaymentPlan,
        method: PaymentMethod,
        amountDueIdr: Long,
        amountPaidIdr: Long,
        parentPhone: String,
        note: String
    ) -> Unit,
    onSubmitCashClose: (branch: Branch, countedCashIdr: Long, note: String) -> Unit = { _, _, _ -> },
    onVerifyCashClose: (closeId: String, verifyNote: String) -> Unit = { _, _ -> }
) {
    val user = state.currentUser ?: return
    val isParentId = user.isParent && !user.isEmployee && state.parentIndonesianMode
    val context = LocalContext.current
    var showRecordDialog by remember { mutableStateOf(false) }
    var activeReceiptCard by remember { mutableStateOf<TuitionPayment?>(null) }
    val cashCloseOnlyMode = user.canViewTuitionDashboard && !user.canReadTuitionReceipts
    var sectionTab by remember(user.uid, cashCloseOnlyMode) {
        mutableIntStateOf(if (cashCloseOnlyMode) 1 else 0)
    } // 0=Receipts, 1=Daily Cash Close
    var selectedFilterTab by remember { mutableIntStateOf(0) } // 0=All, 1=Paid, 2=Partial, 3=Due
    var selectedBranchFilter by remember(user.uid) { mutableStateOf<Branch?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var shareError by remember { mutableStateOf<String?>(null) }

    val linkedChildUids = remember(user, state.demoUsers) {
        user.resolvedLinkedStudentUids(state.demoUsers)
    }

    val visiblePayments = remember(state.tuitionPayments, user, linkedChildUids, selectedBranchFilter) {
        val base = when {
            user.canViewAllBranches -> state.tuitionPayments
            user.canManageTuition -> state.tuitionPayments.filter { it.branch in user.allBranches }
            linkedChildUids.isNotEmpty() -> state.tuitionPayments.filter { it.studentUid in linkedChildUids }
            else -> state.tuitionPayments.filter { user.matchesUid(it.studentUid) }
        }
        if (user.canViewAllBranches && selectedBranchFilter != null) {
            base.filter { it.branch == selectedBranchFilter }
        } else {
            base
        }
    }

    val eligibleStudents = remember(state.demoUsers, user) {
        state.demoUsers.filter { u ->
            u.badgeActive &&
                UserRole.STUDENT in u.allRoles &&
                (user.isOwner || u.allBranches.any { it in user.allBranches })
        }
    }

    val filteredPayments = remember(visiblePayments, selectedFilterTab, searchQuery) {
        val q = searchQuery.trim().lowercase()
        visiblePayments.filter { p ->
            val statusOk = when (selectedFilterTab) {
                1 -> p.status == TuitionStatus.PAID
                2 -> p.status == TuitionStatus.PARTIAL
                3 -> p.status == TuitionStatus.DUE
                else -> true
            }
            val queryOk = q.isEmpty() ||
                p.studentName.lowercase().contains(q) ||
                p.receiptNumber.lowercase().contains(q) ||
                p.periodLabel.lowercase().contains(q)
            statusOk && queryOk
        }
    }

    val totalCollected = visiblePayments.sumOf { it.amountPaidIdr }
    val paidCount = visiblePayments.count { it.status == TuitionStatus.PAID }
    val partialOrDueCount = visiblePayments.count { it.status != TuitionStatus.PAID }

    if (showRecordDialog) {
        RecordTuitionPaymentDialog(
            students = eligibleStudents,
            showStudentBranch = user.isOwner,
            onDismiss = { showRecordDialog = false },
            onSave = { studentUid, period, plan, method, due, paid, phone, note ->
                onRecordPayment(studentUid, period, plan, method, due, paid, phone, note)
                showRecordDialog = false
            }
        )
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
            backButtonTestTag = "tuition_back_button"
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = when {
                    cashCloseOnlyMode -> "Daily Cash Close Verification"
                    isParentId -> "Pembayaran & Kuitansi Digital"
                    else -> "Tuition & Digital Receipts"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    cashCloseOnlyMode -> "Verify end-of-day Front Office cash closes for your branch (Maker-Checker)"
                    user.canManageTuition -> "Owner & Front Office · Record payments & send WhatsApp receipts"
                    isParentId -> "Kuitansi pembayaran resmi elektronik"
                    else -> "Official electronic payment receipts"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (user.canViewTuitionDashboard && user.canReadTuitionReceipts) {
            val sectionLabels = listOf("Receipts", "Daily Cash Close")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                sectionLabels.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = sectionTab == idx,
                        onClick = { sectionTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = sectionLabels.size),
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }

        if (user.canViewTuitionDashboard && (cashCloseOnlyMode || sectionTab == 1)) {
            DailyCashCloseSection(
                user = user,
                tuitionPayments = state.tuitionPayments,
                cashCloses = state.dailyCashCloses,
                onSubmitCashClose = onSubmitCashClose,
                onVerifyCashClose = onVerifyCashClose,
                isLiveFirebaseSession = state.isLiveFirebaseSession
            )
            return
        }

        if (user.canViewAllBranches) {
            val branchOptions: List<Branch?> = listOf(null) + Branch.entries
            LibertyDropdown(
                label = "Branch Scope",
                selectedText = selectedBranchFilter?.displayName ?: "All 6 Branches",
                options = branchOptions,
                optionLabel = { it?.displayName ?: "All 6 Branches" },
                onSelect = { selectedBranchFilter = it }
            )
        }

        if (user.canViewTuitionDashboard) {
            val partialCount = visiblePayments.count { it.status == TuitionStatus.PARTIAL }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibertyMetricCard(
                    label = "Collected",
                    value = TuitionReceiptFormatter.formatIdr(totalCollected),
                    caption = "$paidCount Paid · Tap to filter",
                    onClick = { selectedFilterTab = 1 },
                    modifier = Modifier.weight(1f)
                )
                LibertyMetricCard(
                    label = "Partial / Due",
                    value = "$partialOrDueCount",
                    caption = if (partialOrDueCount > 0) "Tap to review" else "All settled",
                    isAlert = partialOrDueCount > 0,
                    onClick = { selectedFilterTab = if (partialCount > 0) 2 else 3 },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (user.canManageTuition) {
                Button(
                    onClick = { showRecordDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Record Payment")
                }
            }
            if (user.canViewTuitionDashboard) {
                OutlinedButton(
                    onClick = {
                        val csv = TuitionReceiptFormatter.buildTuitionPaymentsCsv(filteredPayments)
                        val res = AttendanceCsvExporter.shareCsvFile(
                            context = context,
                            filePrefix = "myliberty_tuition_payments",
                            csvContent = csv,
                            title = "Share Tuition Payments CSV"
                        )
                        exportStatus = if (res.isSuccess) {
                            "Opened share sheet for Tuition CSV (${filteredPayments.size} rows)."
                        } else {
                            "Export failed: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Export CSV")
                }
            }
        }

        exportStatus?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        shareError?.let { errMsg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { shareError = null }) {
                        Text(if (isParentId) "Tutup" else "Dismiss")
                    }
                }
            }
        }

        val filterLabels = if (isParentId) {
            listOf("Semua", "Lunas", "Cicilan", "Belum")
        } else {
            listOf("All", "Paid", "Partial", "Due")
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            filterLabels.forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedFilterTab == idx,
                    onClick = { selectedFilterTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = filterLabels.size),
                    label = { Text(label, maxLines = 1) }
                )
            }
        }

        LibertySearchField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = if (isParentId) {
                "Cari nama siswa, no. kuitansi, atau periode..."
            } else {
                "Search student, receipt no., or period..."
            }
        )

        if (filteredPayments.isEmpty()) {
            LibertyEmptyStateCard(
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                title = if (isParentId) "Belum Ada Kuitansi Pembayaran" else "No Tuition Receipts Found",
                subtitle = when {
                    user.canManageTuition -> "Tap '+ Record Payment' to log a student tuition payment and send a WhatsApp receipt."
                    isParentId -> "Belum ada kuitansi resmi yang sesuai filter ini."
                    else -> "No official payment receipts match this filter yet."
                }
            )
        } else {
            filteredPayments.forEach { p ->
                val remaining = (p.amountDueIdr - p.amountPaidIdr).coerceAtLeast(0L)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = p.studentName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            val (bg, fg) = when (p.status) {
                                TuitionStatus.PAID -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                TuitionStatus.PARTIAL -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                TuitionStatus.DUE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                            }
                            LibertyStatusBadge(text = p.status.label, containerColor = bg, contentColor = fg)
                        }

                        Text(
                            text = "${p.receiptNumber} · ${p.periodLabel} · ${p.paymentPlan.label} · ${p.method.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = (if (isParentId) "Dibayar: " else "Paid: ") +
                                TuitionReceiptFormatter.formatIdr(p.amountPaidIdr) +
                                if (remaining > 0L) {
                                    (if (isParentId) "  |  Sisa: " else "  |  Remaining: ") +
                                        TuitionReceiptFormatter.formatIdr(remaining)
                                } else "",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${p.division.displayName} · ${p.branch.displayName} · ${p.createdAtLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (p.note.isNotBlank()) {
                            Text(
                                text = (if (isParentId) "Catatan: " else "Note: ") + p.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val hasCallableWa = StudentApplication.hasCallableWhatsAppDigits(p.parentPhone)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { activeReceiptCard = p },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isParentId) "Kartu Kuitansi" else "Receipt Card", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    shareError = null
                                    val receiptText = TuitionReceiptFormatter.buildWhatsAppReceiptMessage(p)
                                    val opened = if (hasCallableWa) {
                                        val digits = TuitionReceiptFormatter.normalizeWhatsAppNumber(p.parentPhone)
                                        val encoded = Uri.encode(receiptText)
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=$encoded"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.isSuccess
                                    } else {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "MyLiberty Payment Receipt ${p.receiptNumber}")
                                            putExtra(Intent.EXTRA_TEXT, receiptText)
                                        }
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Send Digital Receipt")
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.isSuccess
                                    }
                                    if (!opened) {
                                        shareError = if (isParentId) {
                                            "Tidak dapat membuka WhatsApp atau aplikasi berbagi untuk kuitansi ini."
                                        } else {
                                            "Could not open WhatsApp or share sheet for receipt ${p.receiptNumber}."
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    when {
                                        hasCallableWa && isParentId -> "WhatsApp"
                                        hasCallableWa -> "WhatsApp"
                                        isParentId -> "Bagikan Teks"
                                        else -> "Share Text"
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.isLiveFirebaseSession || state.tuitionPayments.size >= 50) {
            val windowCap = if (user.canViewTuitionDashboard) 150 else 50
            Text(
                text = if (isParentId) {
                    "Menampilkan hingga $windowCap kuitansi terbaru (Spark \$0)."
                } else {
                    "Spark \$0 sync loads up to the latest $windowCap receipts. Totals above reflect loaded receipts."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }

    activeReceiptCard?.let { receipt ->
        OfficialDigitalReceiptDialog(
            payment = receipt,
            isParentId = isParentId,
            onDismiss = { activeReceiptCard = null },
            onSharePng = {
                val uriRes = ReceiptCardImageExporter.renderReceiptPngUri(context, receipt)
                val opened = uriRes.mapCatching { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "MyLiberty Official Receipt ${receipt.receiptNumber}")
                        putExtra(Intent.EXTRA_TEXT, TuitionReceiptFormatter.buildWhatsAppReceiptMessage(receipt))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Share Official Receipt Image")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.isSuccess
                if (!opened) {
                    shareError = if (isParentId) {
                        "Gagal membuat atau membagikan gambar kuitansi resmi."
                    } else {
                        "Could not generate or share PNG image for receipt ${receipt.receiptNumber}."
                    }
                }
            }
        )
    }
}

@Composable
private fun OfficialDigitalReceiptDialog(
    payment: TuitionPayment,
    isParentId: Boolean,
    onDismiss: () -> Unit,
    onSharePng: () -> Unit
) {
    val remaining = (payment.amountDueIdr - payment.amountPaidIdr).coerceAtLeast(0L)
    val (bg, fg) = when (payment.status) {
        TuitionStatus.PAID -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        TuitionStatus.PARTIAL -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        TuitionStatus.DUE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.school_logo),
                    contentDescription = "MyLiberty School Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(40.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MY LIBERTY",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "International English School",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LibertyStatusBadge(
                        text = if (isParentId) "KUITANSI RESMI · ${payment.status.label}" else "OFFICIAL RECEIPT · ${payment.status.label}",
                        containerColor = bg,
                        contentColor = fg
                    )
                    Text(
                        text = payment.receiptNumber,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
                ReceiptDetailRow(if (isParentId) "Nama Siswa" else "Student Name", payment.studentName)
                ReceiptDetailRow(if (isParentId) "Cabang" else "Campus Branch", payment.branch.displayName)
                ReceiptDetailRow(if (isParentId) "Divisi" else "Division", payment.division.displayName)
                ReceiptDetailRow(if (isParentId) "Paket Bayar" else "Payment Plan", payment.paymentPlan.label)
                ReceiptDetailRow(if (isParentId) "Periode" else "Billing Period", payment.periodLabel)
                ReceiptDetailRow(if (isParentId) "Metode" else "Method", payment.method.label)
                HorizontalDivider()
                ReceiptDetailRow(if (isParentId) "Tagihan" else "Amount Due", TuitionReceiptFormatter.formatIdr(payment.amountDueIdr))
                ReceiptDetailRow(if (isParentId) "Dibayar" else "Amount Paid", TuitionReceiptFormatter.formatIdr(payment.amountPaidIdr), bold = true)
                ReceiptDetailRow(if (isParentId) "Sisa" else "Remaining", TuitionReceiptFormatter.formatIdr(remaining))
                HorizontalDivider()
                ReceiptDetailRow(if (isParentId) "Petugas" else "Recorded By", payment.recordedByName)
                ReceiptDetailRow(if (isParentId) "Tanggal" else "Issued At", payment.createdAtLabel)
                if (payment.note.isNotBlank()) {
                    Text(
                        text = (if (isParentId) "Catatan: " else "Note: ") + payment.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onSharePng) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isParentId) "Bagikan Gambar" else "Share Receipt PNG")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isParentId) "Tutup" else "Close") }
        }
    )
}

@Composable
private fun ReceiptDetailRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RecordTuitionPaymentDialog(
    students: List<PortalUser>,
    showStudentBranch: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        studentUid: String,
        periodLabel: String,
        paymentPlan: PaymentPlan,
        method: PaymentMethod,
        amountDueIdr: Long,
        amountPaidIdr: Long,
        parentPhone: String,
        note: String
    ) -> Unit
) {
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    var periodLabel by remember { mutableStateOf(WitaClock.todayYmd().take(7)) }
    var selectedPlan by remember { mutableStateOf(PaymentPlan.MONTHLY) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.QRIS) }
    var amountDueText by remember { mutableStateOf("350000") }
    var amountPaidText by remember { mutableStateOf("350000") }
    var parentPhone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Tuition Payment") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (students.isEmpty()) {
                    Text(
                        text = "No active students found in your branch yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    LibertyDropdown(
                        label = "Select Student",
                        selectedText = selectedStudent?.displayName ?: "Choose Student",
                        options = students,
                        optionLabel = { stu ->
                            val div = stu.studentDivision?.displayName ?: "Student"
                            if (showStudentBranch) "${stu.displayName} ($div · ${stu.primaryBranch.displayName})"
                            else "${stu.displayName} ($div)"
                        },
                        onSelect = { selectedStudent = it }
                    )
                    OutlinedTextField(
                        value = periodLabel,
                        onValueChange = { periodLabel = it.take(40); error = null },
                        label = { Text("Billing Period (e.g. 2026-12 or Term 1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LibertyDropdown(
                        label = "Payment Plan",
                        selectedText = selectedPlan.label,
                        options = PaymentPlan.entries,
                        optionLabel = { it.label },
                        onSelect = { selectedPlan = it }
                    )
                    LibertyDropdown(
                        label = "Payment Method",
                        selectedText = selectedMethod.label,
                        options = PaymentMethod.entries,
                        optionLabel = { it.label },
                        onSelect = { selectedMethod = it }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountDueText,
                            onValueChange = { if (it.all(Char::isDigit)) amountDueText = it.take(9); error = null },
                            label = { Text("Due (Rp)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = amountPaidText,
                            onValueChange = { if (it.all(Char::isDigit)) amountPaidText = it.take(9); error = null },
                            label = { Text("Paid (Rp)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = parentPhone,
                        onValueChange = { parentPhone = it.take(32) },
                        label = { Text("Parent WhatsApp (optional, e.g. 0812...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(300) },
                        label = { Text("Note (optional)") },
                        supportingText = { Text("${note.length}/300") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val stu = selectedStudent
                    val due = amountDueText.toLongOrNull()
                    val paid = amountPaidText.toLongOrNull()
                    when {
                        stu == null -> error = "Please select a student."
                        due == null || paid == null -> error = "Please enter valid IDR amounts."
                        due !in 1L..100_000_000L -> error = "Amount Due must be between Rp 1 and Rp 100.000.000."
                        paid !in 0L..100_000_000L -> error = "Amount Paid must be between Rp 0 and Rp 100.000.000."
                        else -> onSave(
                            stu.uid,
                            periodLabel.trim(),
                            selectedPlan,
                            selectedMethod,
                            due,
                            paid,
                            parentPhone.trim(),
                            note.trim()
                        )
                    }
                },
                enabled = students.isNotEmpty()
            ) {
                Text("Save & Generate Receipt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
