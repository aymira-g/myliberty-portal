package com.myliberty.portal.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.export.BatchOutreachFormatter
import com.myliberty.portal.export.PromoLanguage
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TimetableEntry
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertyMetricCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar

private enum class OutreachFilter(val label: String) {
    ALL_OPEN("All Open"),
    NEEDS_QUORUM("Needs Quorum")
}

@Composable
fun OpenBatchesOutreachScreen(
    user: PortalUser,
    timetables: List<TimetableEntry>,
    users: List<PortalUser> = emptyList(),
    onBack: () -> Unit,
    isLiveFirebaseSession: Boolean = false
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(OutreachFilter.ALL_OPEN) }
    var divisionFilter by remember { mutableStateOf<Division?>(null) }
    var selectedBranchFilter by remember(user.uid) { mutableStateOf<Branch?>(null) }
    var promoLanguage by remember { mutableStateOf(PromoLanguage.INDONESIAN) }
    var feedbackBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // message to isError

    Column(modifier = Modifier.fillMaxSize()) {
        LibertySubScreenTopBar(
            onBack = onBack,
            backLabel = "Back to Overview",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        if (!user.canViewOpenBatchesOutreach) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                LibertyEmptyStateCard(
                    icon = Icons.Rounded.Lock,
                    title = "Outreach Access Restricted",
                    subtitle = "Open Batches & Outreach is available to Marketing, Front Office, Operational Leader, Division Manager, and Executive roles."
                )
            }
            return
        }

        val scopedBatches = remember(timetables, user, selectedBranchFilter) {
            val base = if (user.canViewAllBranches) timetables
            else timetables.filter { it.branch in user.allBranches }
            selectedBranchFilter?.let { branch -> base.filter { it.branch == branch } } ?: base
        }
        val summary = remember(scopedBatches, users) {
            BatchOutreachFormatter.summarizeOpenBatches(scopedBatches, users)
        }
        val filtered = remember(summary.openBatches, users, filter, divisionFilter, searchQuery) {
            val q = searchQuery.trim().lowercase()
            summary.openBatches
                .filter { filter != OutreachFilter.NEEDS_QUORUM || it.isActiveUnderQuorum(users) }
                .filter { divisionFilter == null || it.division == divisionFilter }
                .filter { b ->
                    if (q.isBlank()) true
                    else b.className.lowercase().contains(q) ||
                        b.branch.displayName.lowercase().contains(q) ||
                        b.division.displayName.lowercase().contains(q) ||
                        b.dayOfWeek.lowercase().contains(q) ||
                        (b.ageGroup?.displayName?.lowercase()?.contains(q) == true) ||
                        (b.academicLevel?.displayName?.lowercase()?.contains(q) == true)
                }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Open Batches & Outreach",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Fill open seats & under-quorum classes with 1-tap WhatsApp / social promo text",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (user.canViewAllBranches) {
                item {
                    val branchOptions: List<Branch?> = listOf(null) + Branch.entries
                    LibertyDropdown(
                        label = "Branch Scope",
                        selectedText = selectedBranchFilter?.displayName ?: "All 6 Branches",
                        options = branchOptions,
                        optionLabel = { it?.displayName ?: "All 6 Branches" },
                        onSelect = { selectedBranchFilter = it }
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibertyMetricCard(
                        label = "Open Batches",
                        value = summary.openBatches.size.toString(),
                        caption = "Tap to view all",
                        onClick = { filter = OutreachFilter.ALL_OPEN },
                        modifier = Modifier.weight(1f)
                    )
                    LibertyMetricCard(
                        label = "Needs Quorum",
                        value = summary.needsQuorumCount.toString(),
                        caption = if (summary.needsQuorumCount > 0) "Tap to filter" else "All met",
                        isAlert = summary.needsQuorumCount > 0,
                        onClick = { filter = OutreachFilter.NEEDS_QUORUM },
                        modifier = Modifier.weight(1f)
                    )
                    LibertyMetricCard(
                        label = "Open Seats",
                        value = summary.totalOpenSeats.toString(),
                        caption = "Total slots",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            feedbackBanner?.let { (message, isError) ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { feedbackBanner = null }) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }

            item {
                LibertySearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search class, day, age group, or Warrior–Epic..."
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Promo Text Language",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PromoLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = promoLanguage == lang,
                                onClick = { promoLanguage = lang },
                                label = { Text("${lang.label} (${lang.code})") }
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutreachFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) }
                        )
                    }
                    Division.entries.forEach { div ->
                        FilterChip(
                            selected = divisionFilter == div,
                            onClick = { divisionFilter = if (divisionFilter == div) null else div },
                            label = { Text(div.displayName) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LibertyEmptyStateCard(
                        icon = Icons.Rounded.Campaign,
                        title = "No open batches match this filter",
                        subtitle = "Every matching Class Batch is full or closed right now."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { batch ->
                    OpenBatchOutreachCard(
                        batch = batch,
                        users = users,
                        promoLanguage = promoLanguage,
                        onCopyPromo = {
                            val promo = BatchOutreachFormatter.buildPromoMessage(batch, promoLanguage, users)
                            clipboard.setText(AnnotatedString(promo))
                            feedbackBanner = "Copied ${promoLanguage.label} promo for ${batch.className}." to false
                        },
                        onSharePromo = {
                            val promo = BatchOutreachFormatter.buildPromoMessage(batch, promoLanguage, users)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, promo)
                            }
                            val opened = runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Class Promo"))
                            }.isSuccess
                            if (!opened) {
                                feedbackBanner = "Could not open share sheet — tap Copy to paste into WhatsApp or Instagram." to true
                            }
                        }
                    )
                }
            }

            if (isLiveFirebaseSession || timetables.size >= 200) {
                item {
                    Text(
                        text = "Spark \$0 sync loads up to 200 timetable batches. If total batches exceed 200, older batches may not appear here.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenBatchOutreachCard(
    batch: TimetableEntry,
    users: List<PortalUser>,
    promoLanguage: PromoLanguage,
    onCopyPromo: () -> Unit,
    onSharePromo: () -> Unit
) {
    val activeEnrolled = batch.activeEnrolledCount(users)
    val underQuorum = batch.isActiveUnderQuorum(users)
    val fillRatio = if (batch.maxCapacity > 0) {
        (activeEnrolled.toFloat() / batch.maxCapacity.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LibertyStatusBadge(
                    text = if (underQuorum) {
                        "Needs ${BatchOutreachFormatter.neededForQuorum(batch, users)} for Quorum"
                    } else {
                        "${BatchOutreachFormatter.openSeatsFor(batch, users)} Seats Left"
                    },
                    containerColor = if (underQuorum) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (underQuorum) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
                LibertyStatusBadge(
                    text = batch.branch.displayName,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Text(
                text = batch.className,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = buildString {
                    append(batch.division.displayName)
                    if (batch.division.hasAgeGroups) {
                        batch.ageGroup?.let { append(" · ${it.displayName}") }
                    }
                    if (batch.division.hasAcademicLevels) {
                        batch.academicLevel?.let { append(" · ${it.displayName}") }
                    }
                    append(" · ${batch.dayOfWeek} ${batch.startTime}–${batch.endTime} (${batch.room})")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LinearProgressIndicator(
                progress = { fillRatio },
                modifier = Modifier.fillMaxWidth(),
                color = if (underQuorum) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Text(
                text = "$activeEnrolled / ${batch.maxCapacity} enrolled (Min quorum: ${batch.minQuorum})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyPromo,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Copy (${promoLanguage.code})", maxLines = 1)
                }
                Button(
                    onClick = onSharePromo,
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Share Promo", maxLines = 1)
                }
            }
        }
    }
}
