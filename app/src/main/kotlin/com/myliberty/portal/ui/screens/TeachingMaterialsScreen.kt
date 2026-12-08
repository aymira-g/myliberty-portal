package com.myliberty.portal.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myliberty.portal.data.PortalRepository
import com.myliberty.portal.model.AcademicLevel
import com.myliberty.portal.model.Branch
import com.myliberty.portal.model.Division
import com.myliberty.portal.model.MaterialAudience
import com.myliberty.portal.model.MaterialType
import com.myliberty.portal.model.PortalUser
import com.myliberty.portal.model.TeachingMaterial
import com.myliberty.portal.ui.components.LibertyDropdown
import com.myliberty.portal.ui.components.LibertyEmptyStateCard
import com.myliberty.portal.ui.components.LibertySearchField
import com.myliberty.portal.ui.components.LibertyStatusBadge
import com.myliberty.portal.ui.components.LibertySubScreenTopBar
import com.myliberty.portal.ui.theme.StatusError
import com.myliberty.portal.ui.theme.StatusSuccess
import com.myliberty.portal.ui.theme.StatusSuccessContainer
import com.myliberty.portal.ui.theme.StatusWarning
import com.myliberty.portal.ui.theme.StatusWarningContainer

@Composable
fun TeachingMaterialsScreen(
    user: PortalUser,
    materials: List<TeachingMaterial>,
    parentIndonesianMode: Boolean = false,
    onBack: () -> Unit,
    onAddMaterial: (
        title: String,
        description: String,
        url: String,
        materialType: MaterialType,
        division: Division,
        academicLevel: AcademicLevel?,
        branch: Branch?,
        audience: MaterialAudience
    ) -> Unit,
    onDeleteMaterial: (String) -> Unit
) {
    val isParentId = user.isParent && !user.isEmployee && parentIndonesianMode
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedDivision by remember { mutableStateOf<Division?>(null) }
    var selectedLevel by remember { mutableStateOf<AcademicLevel?>(null) }
    var linkError by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TeachingMaterial?>(null) }

    val branchFilterOptions = remember(user.uid, user.canViewAllBranches, user.hasProvinceWideAcademicScope, user.allBranches) {
        when {
            user.canViewAllBranches || user.hasProvinceWideAcademicScope -> listOf<Branch?>(null) + Branch.entries
            user.allBranches.size > 1 -> listOf<Branch?>(null) + user.allBranches
            else -> emptyList()
        }
    }
    var selectedBranchFilter by remember(user.uid) { mutableStateOf<Branch?>(null) }

    val visibleMaterials = remember(materials, user) {
        materials.filter { it.isVisibleTo(user) }
    }
    val filtered = remember(visibleMaterials, selectedDivision, selectedLevel, selectedBranchFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        visibleMaterials
            .filter { selectedBranchFilter == null || it.branch == null || it.branch == selectedBranchFilter }
            .filter { selectedDivision == null || it.division == selectedDivision }
            .filter { selectedLevel == null || it.academicLevel == null || it.academicLevel == selectedLevel }
            .filter { m ->
                if (q.isBlank()) true
                else m.title.lowercase().contains(q) ||
                    m.description.lowercase().contains(q) ||
                    (m.academicLevel?.displayName?.lowercase()?.contains(q) == true) ||
                    m.division.displayName.lowercase().contains(q)
            }
            .sortedByDescending { it.createdAtMillis }
    }
    val sparkLimit = if (user.isEmployee) 120 else 80
    val hitSparkQueryWindow = materials.size >= sparkLimit

    Column(modifier = Modifier.fillMaxSize()) {
        LibertySubScreenTopBar(
            onBack = onBack,
            backLabel = "Back to Overview",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            trailingContent = {
                if (user.canManageTeachingMaterials) {
                    Button(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Add Link", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isParentId) {
                item {
                    Text(
                        text = "Materi & Tautan Belajar",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (branchFilterOptions.size > 1) {
                item {
                    LibertyDropdown(
                        label = "Branch Scope",
                        selectedText = selectedBranchFilter?.displayName ?: "All 6 Gorontalo Branches",
                        options = branchFilterOptions,
                        optionLabel = { it?.displayName ?: "All 6 Gorontalo Branches" },
                        onSelect = { selectedBranchFilter = it }
                    )
                }
            }

            item {
                LibertySearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = if (isParentId) {
                        "Cari slide, lembar latihan, atau level belajar..."
                    } else {
                        "Search lesson slides, worksheets, or Warrior–Epic levels..."
                    }
                )
            }

            linkError?.let { err ->
                item {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError
                    )
                }
            }

            if (hitSparkQueryWindow) {
                item {
                    Text(
                        text = "Showing the latest $sparkLimit links (Spark \$0 quota window).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedDivision == null,
                        onClick = {
                            selectedDivision = null
                            selectedLevel = null
                        },
                        label = { Text(if (isParentId) "Semua Divisi" else "All Divisions") }
                    )
                    Division.entries.forEach { div ->
                        FilterChip(
                            selected = selectedDivision == div,
                            onClick = {
                                selectedDivision = div
                                if (!div.hasAcademicLevels) selectedLevel = null
                            },
                            label = { Text(div.displayName) }
                        )
                    }
                }
            }

            if (selectedDivision == null || selectedDivision?.hasAcademicLevels == true) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedLevel == null,
                            onClick = { selectedLevel = null },
                            label = { Text(if (isParentId) "Semua Level" else "All Levels") }
                        )
                        AcademicLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = selectedLevel == lvl,
                                onClick = { selectedLevel = lvl },
                                label = { Text(lvl.displayName) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LibertyEmptyStateCard(
                        icon = Icons.Rounded.MenuBook,
                        title = if (isParentId) "Belum ada materi belajar" else "No teaching materials yet",
                        subtitle = when {
                            user.canManageTeachingMaterials -> "Tap '+ Add Link' to share Google Drive, Slides, PDF, or YouTube links (\$0 cost)."
                            isParentId -> "Tautan materi dan latihan yang dibagikan guru akan tampil di sini."
                            else -> "Study links and lesson handouts shared by your instructors will appear here."
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val shareMessage = item.buildPublicShareMessage()
                    TeachingMaterialCard(
                        item = item,
                        isParentId = isParentId,
                        canDelete = item.canBeDeletedBy(user),
                        onOpenLink = {
                            linkError = null
                            val res = runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                            }
                            if (res.isFailure) {
                                linkError = "Could not open link on this device: ${item.url}"
                            }
                        },
                        onShareLink = shareMessage?.let { msg ->
                            {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, item.title)
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Study Link"))
                            }
                        },
                        onDeleteClick = { pendingDelete = item }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddTeachingMaterialDialog(
            user = user,
            onDismiss = { showAddDialog = false },
            onSubmit = { title, desc, url, type, div, level, branch, audience ->
                onAddMaterial(title, desc, url, type, div, level, branch, audience)
                showAddDialog = false
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove Material Link?") },
            text = { Text("Delete \"${target.title}\"? This will be recorded in the Audit Log.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMaterial(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TeachingMaterialCard(
    item: TeachingMaterial,
    isParentId: Boolean = false,
    canDelete: Boolean,
    onOpenLink: () -> Unit,
    onShareLink: (() -> Unit)? = null,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LibertyStatusBadge(
                        text = item.materialType.label,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    item.academicLevel?.let { lvl ->
                        LibertyStatusBadge(
                            text = lvl.displayName,
                            containerColor = StatusSuccessContainer,
                            contentColor = StatusSuccess
                        )
                    }
                    if (item.audience == MaterialAudience.INSTRUCTORS_ONLY) {
                        LibertyStatusBadge(
                            text = "Instructors Only",
                            containerColor = StatusWarningContainer,
                            contentColor = StatusWarning
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onShareLink != null) {
                        IconButton(onClick = onShareLink, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = "Share study link",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete material",
                                tint = StatusError.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "${item.division.displayName} · ${item.branchDisplayLabel} · By ${item.createdByName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = onOpenLink,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(if (isParentId) "Buka Tautan Materi" else "Open Resource Link")
            }
        }
    }
}

@Composable
private fun AddTeachingMaterialDialog(
    user: PortalUser,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        url: String,
        materialType: MaterialType,
        division: Division,
        academicLevel: AcademicLevel?,
        branch: Branch?,
        audience: MaterialAudience
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var materialType by remember { mutableStateOf(MaterialType.SLIDES) }
    var division by remember { mutableStateOf(Division.ENGLISH_COURSE) }
    var level by remember { mutableStateOf<AcademicLevel?>(AcademicLevel.WARRIOR) }
    var audience by remember { mutableStateOf(MaterialAudience.STUDENTS_AND_PARENTS) }

    val branchOptions: List<Branch?> = remember(user) {
        if (user.canPublishAllBranchMaterials) listOf<Branch?>(null) + Branch.entries
        else user.allBranches
    }
    var selectedBranch by remember { mutableStateOf<Branch?>(branchOptions.firstOrNull()) }

    val urlValid = PortalRepository.isValidHttpsMaterialUrl(url)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Teaching Material Link", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title *") },
                    placeholder = { Text("e.g., Warrior Unit 2 Speaking Slides") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("HTTPS Link (Google Drive / YouTube / PDF) *") },
                    placeholder = { Text("https://drive.google.com/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!urlValid) {
                    Text(
                        text = "Link must start with https:// (links keep hosting 100% \$0 free).",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Notes / Instructions (Optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                LibertyDropdown(
                    label = "Resource Type",
                    selectedText = materialType.label,
                    options = MaterialType.entries,
                    optionLabel = { it.label },
                    onSelect = { materialType = it }
                )

                LibertyDropdown(
                    label = "Division",
                    selectedText = division.displayName,
                    options = Division.entries,
                    optionLabel = { it.displayName },
                    onSelect = {
                        division = it
                        if (!it.hasAcademicLevels) level = null
                        else if (level == null) level = AcademicLevel.WARRIOR
                    }
                )

                if (division.hasAcademicLevels) {
                    LibertyDropdown(
                        label = "Academic Level",
                        selectedText = level?.displayName ?: "All Levels",
                        options = listOf<AcademicLevel?>(null) + AcademicLevel.entries,
                        optionLabel = { it?.displayName ?: "All Levels" },
                        onSelect = { level = it }
                    )
                }

                LibertyDropdown(
                    label = "Branch Scope",
                    selectedText = selectedBranch?.displayName ?: "All 6 Gorontalo Branches",
                    options = branchOptions,
                    optionLabel = { it?.displayName ?: "All 6 Gorontalo Branches" },
                    onSelect = { selectedBranch = it }
                )

                Text("Who Can View", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MaterialAudience.entries.forEach { aud ->
                        FilterChip(
                            selected = audience == aud,
                            onClick = { audience = aud },
                            label = { Text(aud.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().isNotBlank() && urlValid,
                onClick = {
                    onSubmit(
                        title.trim(),
                        description.trim(),
                        url.trim(),
                        materialType,
                        division,
                        level,
                        selectedBranch,
                        audience
                    )
                }
            ) { Text("Save Link") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
