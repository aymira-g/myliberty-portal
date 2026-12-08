package com.myliberty.portal.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myliberty.portal.core.WitaClock
import com.myliberty.portal.export.TuitionReceiptFormatter
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.CashCloseStatus
import com.myliberty.portal.model.DailyCashClose
import com.myliberty.portal.model.PaymentMethod
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TuitionPayment
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertyStatusBadge

private enum class CashCloseHistoryFilter(val label: String) {
    ALL("All"),
    UNVERIFIED("Unverified"),
    DISCREPANCIES("Discrepancies")
}

@Composable
fun DailyCashCloseSection(
    user: PortalUser,
    tuitionPayments: List<TuitionPayment>,
    cashCloses: List<DailyCashClose>,
    onSubmitCashClose: (branch: Branch, countedCashIdr: Long, note: String) -> Unit,
    onVerifyCashClose: (closeId: String, verifyNote: String) -> Unit,
    isLiveFirebaseSession: Boolean = false
) {
    val todayYmd = remember { WitaClock.todayYmd() }
    val branchOptions = remember(user) {
        if (user.isOwner) Branch.entries else user.allBranches
    }
    var selectedBranch by remember(branchOptions) { mutableStateOf(branchOptions.firstOrNull() ?: user.primaryBranch) }
    var historyBranchFilter by remember(user.uid) { mutableStateOf<Branch?>(null) }
    var historyFilter by remember { mutableStateOf(CashCloseHistoryFilter.ALL) }
    var countedInput by remember { mutableStateOf("") }
    var closeNote by remember { mutableStateOf("") }
    var verifyTarget by remember { mutableStateOf<DailyCashClose?>(null) }

    val visibleCloses = remember(cashCloses, user, historyBranchFilter) {
        val base = if (user.canViewAllBranches) cashCloses
        else cashCloses.filter { it.branch in user.allBranches }
        if (user.canViewAllBranches && historyBranchFilter != null) {
            base.filter { it.branch == historyBranchFilter }
        } else {
            base
        }
    }
    val filteredCloses = remember(visibleCloses, historyFilter) {
        when (historyFilter) {
            CashCloseHistoryFilter.ALL -> visibleCloses
            CashCloseHistoryFilter.UNVERIFIED -> visibleCloses.filter { it.status == CashCloseStatus.SUBMITTED }
            CashCloseHistoryFilter.DISCREPANCIES -> visibleCloses.filter { it.hasDiscrepancy }
        }
    }
    val alreadyClosedToday = remember(cashCloses, selectedBranch, todayYmd) {
        cashCloses.any { it.id == "${selectedBranch.id}_$todayYmd" }
    }
    val todayCashReceipts = remember(tuitionPayments, selectedBranch, todayYmd) {
        tuitionPayments.filter { p ->
            p.branch == selectedBranch &&
                p.method == PaymentMethod.CASH &&
                p.createdAtLabel.startsWith(todayYmd)
        }
    }
    val expectedTodayIdr = todayCashReceipts.sumOf { it.amountPaidIdr }
    val countedIdr = countedInput.filter { it.isDigit() }.toLongOrNull()
    val liveVariance = if (countedIdr != null) countedIdr - expectedTodayIdr else 0L
    val hasLiveDiscrepancy = countedIdr != null && liveVariance != 0L

    val unverifiedCount = visibleCloses.count { it.status == CashCloseStatus.SUBMITTED }
    val discrepancyCount = visibleCloses.count { it.hasDiscrepancy }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (user.canViewAllBranches) {
            val allBranchOptions: List<Branch?> = listOf(null) + Branch.entries
            LibertyDropdown(
                label = "History Branch Scope",
                selectedText = historyBranchFilter?.displayName ?: "All 6 Branches",
                options = allBranchOptions,
                optionLabel = { it?.displayName ?: "All 6 Branches" },
                onSelect = { historyBranchFilter = it }
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LibertyMetricCard(
                label = "Unverified",
                value = "$unverifiedCount",
                caption = if (unverifiedCount > 0) "Tap to review" else "All verified",
                isAlert = unverifiedCount > 0 && user.canViewAllBranches,
                onClick = { historyFilter = CashCloseHistoryFilter.UNVERIFIED },
                modifier = Modifier.weight(1f)
            )
            LibertyMetricCard(
                label = "Discrepancies",
                value = "$discrepancyCount",
                caption = if (discrepancyCount > 0) "Tap to inspect" else "All matched",
                isAlert = discrepancyCount > 0,
                onClick = { historyFilter = CashCloseHistoryFilter.DISCREPANCIES },
                modifier = Modifier.weight(1f)
            )
        }

        // Front Office & Owner end-of-day drawer close card
        if (user.canManageTuition) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Close Today's Cash Drawer ($todayYmd)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (branchOptions.size > 1) {
                        LibertyDropdown(
                            label = "Branch",
                            selectedText = selectedBranch.displayName,
                            options = branchOptions,
                            optionLabel = { it.displayName },
                            onSelect = { selectedBranch = it }
                        )
                    } else {
                        Text(
                            text = "Branch: ${selectedBranch.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Expected Cash (${todayCashReceipts.size} cash receipt(s)):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = TuitionReceiptFormatter.formatIdr(expectedTodayIdr),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (isLiveFirebaseSession) {
                        Text(
                            text = "Submitting automatically re-checks ALL of today's ${selectedBranch.displayName} cash receipts directly from Firebase.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (alreadyClosedToday) {
                        LibertyStatusBadge(
                            text = "Drawer already closed for ${selectedBranch.displayName} today",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        OutlinedTextField(
                            value = countedInput,
                            onValueChange = { countedInput = it.filter { ch -> ch.isDigit() }.take(11) },
                            label = { Text("Actual Cash Counted (IDR) *") },
                            placeholder = { Text(expectedTodayIdr.toString()) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (countedIdr != null) {
                            val varianceText = when {
                                liveVariance == 0L -> "Matched exactly (Rp 0 variance)"
                                liveVariance > 0L -> "Surplus: +${TuitionReceiptFormatter.formatIdr(liveVariance)}"
                                else -> "Shortage: -${TuitionReceiptFormatter.formatIdr(-liveVariance)}"
                            }
                            LibertyStatusBadge(
                                text = varianceText,
                                containerColor = if (hasLiveDiscrepancy) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (hasLiveDiscrepancy) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }

                        OutlinedTextField(
                            value = closeNote,
                            onValueChange = { closeNote = it.take(400) },
                            label = { Text(if (hasLiveDiscrepancy) "Explanation Note (Required for discrepancy) *" else "Drawer Note (Optional)") },
                            placeholder = { Text("e.g., Petty cash change or bank deposit slip number") },
                            supportingText = { Text("${closeNote.length}/400") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )

                        val canSubmit = countedIdr != null && (!hasLiveDiscrepancy || closeNote.trim().isNotBlank())
                        Button(
                            enabled = canSubmit,
                            onClick = {
                                val amt = countedIdr ?: return@Button
                                onSubmitCashClose(selectedBranch, amt, closeNote.trim())
                                countedInput = ""
                                closeNote = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Submit Daily Cash Close")
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Cash Close History",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (historyFilter != CashCloseHistoryFilter.ALL) {
                FilterChip(
                    selected = true,
                    onClick = { historyFilter = CashCloseHistoryFilter.ALL },
                    label = { Text("${historyFilter.label} · Reset") }
                )
            }
        }

        if (filteredCloses.isEmpty()) {
            LibertyEmptyStateCard(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "No matching daily cash closes",
                subtitle = if (historyFilter == CashCloseHistoryFilter.ALL) {
                    "Front Office submits one end-of-day cash drawer check per branch each day."
                } else {
                    "No cash close entries match the '${historyFilter.label}' filter."
                }
            )
        } else {
            filteredCloses.forEach { close ->
                CashCloseHistoryCard(
                    close = close,
                    user = user,
                    onVerifyClick = { verifyTarget = close }
                )
            }
        }

        if (isLiveFirebaseSession || cashCloses.size >= 90) {
            Text(
                text = "Spark \$0 sync loads up to the latest 90 cash closes. Executive Maker-Checker verification confirms drawer totals against physical handover.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }

    verifyTarget?.let { target ->
        var verifyNote by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { verifyTarget = null },
            title = { Text("Verify Daily Cash Close?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${target.branch.displayName} · ${target.dateWita}\n" +
                            "Expected: ${TuitionReceiptFormatter.formatIdr(target.expectedCashIdr)}\n" +
                            "Counted: ${TuitionReceiptFormatter.formatIdr(target.countedCashIdr)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = verifyNote,
                        onValueChange = { verifyNote = it.take(300) },
                        label = { Text("Verification Note (Optional)") },
                        placeholder = { Text("e.g., Verified against cash handover") },
                        supportingText = { Text("${verifyNote.length}/300") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onVerifyCashClose(target.id, verifyNote.trim())
                        verifyTarget = null
                    }
                ) { Text("Verify") }
            },
            dismissButton = {
                TextButton(onClick = { verifyTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CashCloseHistoryCard(
    close: DailyCashClose,
    user: PortalUser,
    onVerifyClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${close.branch.displayName} · ${close.dateWita}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                LibertyStatusBadge(
                    text = close.status.label,
                    containerColor = if (close.status == CashCloseStatus.VERIFIED) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (close.status == CashCloseStatus.VERIFIED) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LibertyStatusBadge(
                    text = "Expected: ${TuitionReceiptFormatter.formatIdr(close.expectedCashIdr)}",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                LibertyStatusBadge(
                    text = if (close.hasDiscrepancy) {
                        val sign = if (close.varianceIdr > 0) "+" else "-"
                        "Variance: $sign${TuitionReceiptFormatter.formatIdr(kotlin.math.abs(close.varianceIdr))}"
                    } else {
                        "Matched"
                    },
                    containerColor = if (close.hasDiscrepancy) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (close.hasDiscrepancy) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
            }

            Text(
                text = "Counted: ${TuitionReceiptFormatter.formatIdr(close.countedCashIdr)} (${close.cashReceiptCount} cash receipt(s)) · By ${close.submittedByName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (close.note.isNotBlank()) {
                Text(
                    text = "Note: ${close.note}",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (close.status == CashCloseStatus.VERIFIED && !close.verifiedByName.isNullOrBlank()) {
                Text(
                    text = buildString {
                        append("Verified by ${close.verifiedByName}")
                        if (close.verifyNote.isNotBlank()) append(" — \"${close.verifyNote}\"")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (close.canBeVerifiedBy(user)) {
                Button(
                    onClick = onVerifyClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Verify Cash Close (Maker-Checker)")
                }
            } else if (close.status == CashCloseStatus.SUBMITTED && user.matchesUid(close.submittedByUid)) {
                Text(
                    text = "Maker-Checker: awaiting another Executive to verify",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
