package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ApplicantProfile
import com.example.data.AutoFillFieldRow
import com.example.data.AutoFillMapper
import com.example.data.AutoFillTemplate
import com.example.data.ResizePreset
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.RoseDanger

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoFormFillScreen(
    shopName: String,
    isGuestMode: Boolean,
    applicants: List<ApplicantProfile>,
    activeSubTab: Int,
    selectedApplicantId: String?,
    draftApplicant: ApplicantProfile?,
    onSubTabChange: (Int) -> Unit,
    onSelectApplicant: (String?) -> Unit,
    onClearDraft: () -> Unit,
    onSaveApplicant: (existingId: String?, profile: ApplicantProfile) -> Unit,
    onDeleteApplicant: (String) -> Unit,
    onOpenResizerPreset: (ResizePreset) -> Unit,
    onBackHome: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackHome)
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var selectedTemplate by remember { mutableStateOf(AutoFillTemplate.SSC_CENTRAL) }
    var customSelectedKeys by remember { mutableStateOf(AutoFillMapper.allFieldKeys.map { it.first }.toSet()) }
    var vaultSearch by remember { mutableStateOf("") }
    var showEditDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ApplicantProfile?>(null) }
    var pendingDelete by remember { mutableStateOf<ApplicantProfile?>(null) }
    var showPrintSlip by remember { mutableStateOf(false) }
    var showExtensionModal by remember { mutableStateOf(false) }

    val activeProfile: ApplicantProfile? = remember(draftApplicant, selectedApplicantId, applicants) {
        draftApplicant
            ?: applicants.firstOrNull { it.id == selectedApplicantId }
            ?: applicants.firstOrNull()
    }

    val mappedRows = remember(activeProfile, selectedTemplate, customSelectedKeys) {
        activeProfile?.let { AutoFillMapper.mapFields(it, selectedTemplate, customSelectedKeys) } ?: emptyList()
    }

    val filteredApplicants = remember(applicants, vaultSearch) {
        val q = vaultSearch.trim().lowercase()
        if (q.isEmpty()) applicants
        else applicants.filter {
            it.fullName.lowercase().contains(q) ||
                it.mobile.contains(q) ||
                it.rollOrRegNo.lowercase().contains(q) ||
                it.qualification.lowercase().contains(q)
        }
    }

    fun copyText(label: String, text: String) {
        runCatching {
            clipboard.setText(AnnotatedString(text))
            onMessage("Copied $label")
        }.onFailure {
            onMessage("Clipboard unavailable")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Sub-tab switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeaderRow(
                title = "Auto Form Fill (অটো ফিল)",
                subtitle = if (isGuestMode) "Local Vault • Privacy-safe helper" else "Cloud-synced Vault • Privacy-safe helper",
                trailing = {
                    Button(
                        onClick = {
                            editingProfile = null
                            showEditDialog = true
                        },
                        modifier = Modifier.testTag("autofill_add_profile_btn"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Profile")
                    }
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SubTabPill(
                    label = "Auto-Fill Workspace",
                    selected = activeSubTab == 0,
                    onClick = { onSubTabChange(0) },
                    modifier = Modifier.weight(1f).testTag("autofill_tab_workspace")
                )
                SubTabPill(
                    label = "Profile Vault (${applicants.size})",
                    selected = activeSubTab == 1,
                    onClick = { onSubTabChange(1) },
                    modifier = Modifier.weight(1f).testTag("autofill_tab_vault")
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        if (activeSubTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Draft Banner if sent from Khata without vault match
                if (draftApplicant != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = AmberContainer,
                            border = BorderStroke(1.dp, AmberOnContainer.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Draft from Customer Khata", style = MaterialTheme.typography.labelLarge, color = AmberOnContainer)
                                    Text(
                                        "${draftApplicant.fullName} is ready. Complete details & save to Vault.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberOnContainer
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        editingProfile = draftApplicant
                                        showEditDialog = true
                                    }) {
                                        Text("Edit & Save")
                                    }
                                    IconButton(onClick = onClearDraft) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss draft", tint = AmberOnContainer)
                                    }
                                }
                            }
                        }
                    }
                }

                // Template Selector
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("1. Select Form Template", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutoFillTemplate.entries.forEach { tmpl ->
                                FilterChip(
                                    selected = selectedTemplate == tmpl,
                                    onClick = { selectedTemplate = tmpl },
                                    modifier = Modifier.testTag("template_${tmpl.id}"),
                                    label = { Text(tmpl.shortLabel, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                        Text(
                            "Target Portal: ${selectedTemplate.portalHint}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Custom field picker when CUSTOM template selected
                if (selectedTemplate == AutoFillTemplate.CUSTOM) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Choose fields for Custom Form", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AutoFillMapper.allFieldKeys.forEach { (key, label) ->
                                        val checked = key in customSelectedKeys
                                        FilterChip(
                                            selected = checked,
                                            onClick = {
                                                customSelectedKeys = if (checked) {
                                                    if (customSelectedKeys.size > 1) customSelectedKeys - key else customSelectedKeys
                                                } else customSelectedKeys + key
                                            },
                                            label = { Text(label.substringBefore(" ("), style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Applicant selector strip
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("2. Choose Applicant Profile", style = MaterialTheme.typography.titleSmall)
                        if (applicants.isEmpty() && draftApplicant == null) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                                    Text("No Saved Applicant Profiles Yet", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Add an applicant once, then reuse their exact spelling across SSC, WB Police, Scholarship & PAN forms.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(onClick = {
                                        editingProfile = null
                                        showEditDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add First Applicant")
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                applicants.forEach { app ->
                                    val isSelected = draftApplicant == null && activeProfile?.id == app.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectApplicant(app.id) },
                                        leadingIcon = {
                                            Icon(
                                                if (isSelected) Icons.Rounded.Check else Icons.Rounded.Person,
                                                null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                app.fullName.ifBlank { "Unnamed" },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Active Profile Quick Export Bar + Mapped Fields
                if (activeProfile != null) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = BrandBlueContainer.copy(alpha = 0.55f)),
                            border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.25f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            activeProfile.fullName.ifBlank { "Draft Applicant" },
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            "${activeProfile.mobile.ifBlank { "No phone" }} • ${activeProfile.category} • ${mappedRows.size} mapped fields",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingProfile = activeProfile
                                        showEditDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit active profile", tint = BrandBlue)
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionMiniButton("Copy TSV", Icons.Rounded.TableRows) {
                                        copyText("All Fields (TSV)", AutoFillMapper.toTsv(mappedRows))
                                    }
                                    ActionMiniButton("Copy JSON", Icons.Rounded.Code) {
                                        copyText("All Fields (JSON)", AutoFillMapper.toJson(mappedRows))
                                    }
                                    ActionMiniButton("Verify Slip", Icons.Rounded.Description) {
                                        showPrintSlip = true
                                    }
                                    ActionMiniButton("Helper Payload", Icons.Rounded.Extension) {
                                        showExtensionModal = true
                                    }
                                    ActionMiniButton("Resize Photo", Icons.Rounded.PhotoSizeSelectLarge) {
                                        val preset = ResizePreset.entries.firstOrNull { it.id == activeProfile.photoPreset }
                                            ?: selectedTemplate.recommendedPreset
                                        onOpenResizerPreset(preset)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            "3. Tap Copy on any row to paste cleanly into portal fields",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(mappedRows, key = { "${selectedTemplate.id}_${it.key}" }) { row ->
                        MappedFieldCard(
                            row = row,
                            onCopy = { copyText(row.label, row.value) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        } else {
            // Profile Vault Sub-tab
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = vaultSearch,
                        onValueChange = { vaultSearch = it },
                        modifier = Modifier.fillMaxWidth().testTag("vault_search_input"),
                        placeholder = { Text("Search applicant name, phone, roll/reg no…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (vaultSearch.isNotEmpty()) {
                                IconButton(onClick = { vaultSearch = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Badge, null, tint = EmeraldOnContainer, modifier = Modifier.size(18.dp))
                            Text(
                                "Privacy rule: Only Aadhaar last 4 digits / reference note are saved — never full 12-digit numbers.",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOnContainer
                            )
                        }
                    }
                }

                if (filteredApplicants.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    if (applicants.isEmpty()) "Profile Vault is Empty" else "No matching profiles",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    "Tap + Profile to save repeat customer details for instant Auto-Fill.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(filteredApplicants, key = { it.id.ifBlank { "${it.fullName}_${it.mobile}" } }) { profile ->
                        ApplicantVaultCard(
                            profile = profile,
                            onUse = { onSelectApplicant(profile.id) },
                            onEdit = {
                                editingProfile = profile
                                showEditDialog = true
                            },
                            onDelete = { pendingDelete = profile }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }

    if (showEditDialog) {
        ApplicantEditorDialog(
            existing = editingProfile,
            onDismiss = { showEditDialog = false },
            onSave = { existingId, updated ->
                onSaveApplicant(existingId, updated)
                showEditDialog = false
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Applicant Profile?") },
            text = { Text("Remove ${target.fullName} from your Auto Form Fill Vault?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteApplicant(target.id)
                        pendingDelete = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = RoseDanger)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }

    if (showPrintSlip && activeProfile != null) {
        val slipText = remember(shopName, activeProfile, selectedTemplate, mappedRows) {
            AutoFillMapper.toPrintSlipText(shopName, activeProfile, selectedTemplate, mappedRows)
        }
        AlertDialog(
            onDismissRequest = { showPrintSlip = false },
            title = { Text("Form Verification Slip") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = slipText,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    runCatching {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Form Verification Slip - ${activeProfile.fullName}")
                            putExtra(Intent.EXTRA_TEXT, slipText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share / Print Slip"))
                    }.onFailure { onMessage("No share target found") }
                }) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share / Print")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    copyText("Verification Slip", slipText)
                }) { Text("Copy") }
            }
        )
    }

    if (showExtensionModal && activeProfile != null) {
        val payload = remember(activeProfile, selectedTemplate, mappedRows) {
            AutoFillMapper.toExtensionPayload(activeProfile, selectedTemplate, mappedRows)
        }
        AlertDialog(
            onDismissRequest = { showExtensionModal = false },
            title = { Text("Extension / Helper Payload") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IndigoContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Note: Cross-origin government portals block direct web-app auto-submit for security. Copy this JSON payload into your local browser extension or desktop helper to populate form fields safely.",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = IndigoAccent
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = payload,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    copyText("Helper JSON Payload", payload)
                    showExtensionModal = false
                }) {
                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Payload")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExtensionModal = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SubTabPill(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActionMiniButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.height(48.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(icon, null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun MappedFieldCard(row: AutoFillFieldRow, onCopy: () -> Unit) {
    val isBlank = row.value.isBlank()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(row.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = if (isBlank) "Not set" else row.value,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isBlank) FontWeight.Normal else FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isBlank) AmberOnContainer else MaterialTheme.colorScheme.onSurface
                )
                if (row.hint.isNotBlank()) {
                    Text(row.hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                }
            }
            IconButton(
                onClick = onCopy,
                enabled = !isBlank,
                modifier = Modifier.testTag("copy_field_${row.key}")
            ) {
                Icon(
                    Icons.Rounded.ContentCopy,
                    contentDescription = "Copy ${row.label}",
                    tint = if (isBlank) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApplicantVaultCard(
    profile: ApplicantProfile,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val presetLabel = ResizePreset.entries.firstOrNull { it.id == profile.photoPreset }?.label ?: profile.photoPreset
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(profile.fullName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "${profile.mobile.ifBlank { "No mobile" }} • DOB: ${profile.dob.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (profile.qualification.isNotBlank()) {
                        Text(profile.qualification, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                StatusPill(profile.category.ifBlank { "General" }, BrandBlueContainer, BrandBlue)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusPill("Photo: $presetLabel", IndigoContainer, IndigoAccent)
                if (profile.rollOrRegNo.isNotBlank()) {
                    StatusPill("Reg: ${profile.rollOrRegNo}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (profile.aadhaarLast4.isNotBlank()) {
                    StatusPill("UID ****${profile.aadhaarLast4}", EmeraldContainer, EmeraldOnContainer)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onUse,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use in Auto-Fill")
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit profile")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete profile", tint = RoseDanger)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApplicantEditorDialog(
    existing: ApplicantProfile?,
    onDismiss: () -> Unit,
    onSave: (existingId: String?, profile: ApplicantProfile) -> Unit
) {
    val existingId = existing?.id?.takeIf { it.isNotBlank() }
    var fullName by remember { mutableStateOf(existing?.fullName ?: "") }
    var fatherName by remember { mutableStateOf(existing?.fatherName ?: "") }
    var motherName by remember { mutableStateOf(existing?.motherName ?: "") }
    var dob by remember { mutableStateOf(existing?.dob ?: "") }
    var gender by remember { mutableStateOf(existing?.gender ?: "Male") }
    var category by remember { mutableStateOf(existing?.category ?: "General") }
    var aadhaarLast4 by remember { mutableStateOf(existing?.aadhaarLast4 ?: "") }
    var pan by remember { mutableStateOf(existing?.pan ?: "") }
    var mobile by remember { mutableStateOf(existing?.mobile ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var pin by remember { mutableStateOf(existing?.pin ?: "") }
    var state by remember { mutableStateOf(existing?.state?.ifBlank { "West Bengal" } ?: "West Bengal") }
    var qualification by remember { mutableStateOf(existing?.qualification ?: "") }
    var rollOrRegNo by remember { mutableStateOf(existing?.rollOrRegNo ?: "") }
    var photoPreset by remember { mutableStateOf(existing?.photoPreset?.ifBlank { ResizePreset.SSC_PHOTO.id } ?: ResizePreset.SSC_PHOTO.id) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (existingId == null) "Save Applicant Profile" else "Edit Applicant Profile", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }

                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, modifier = Modifier.fillMaxWidth().testTag("vault_input_name"), label = { Text("Full Name *") }, singleLine = true)
                OutlinedTextField(value = fatherName, onValueChange = { fatherName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Father's Name") }, singleLine = true)
                OutlinedTextField(value = motherName, onValueChange = { motherName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Mother's Name") }, singleLine = true)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dob, onValueChange = { dob = it.take(15) }, modifier = Modifier.weight(1f), label = { Text("DOB (DD/MM/YYYY)") }, singleLine = true)
                    OutlinedTextField(value = mobile, onValueChange = { mobile = it.filter(Char::isDigit).take(10) }, modifier = Modifier.weight(1f), label = { Text("Mobile") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                }

                Text("Gender", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Male", "Female", "Other").forEach { g ->
                        FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g) })
                    }
                }

                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("General", "SC", "ST", "OBC-A", "OBC-B", "EWS").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = aadhaarLast4, onValueChange = { aadhaarLast4 = it.take(16) }, modifier = Modifier.weight(1f), label = { Text("Aadhaar Last 4 / Ref") }, singleLine = true)
                    OutlinedTextField(value = pan, onValueChange = { pan = it.uppercase().take(10) }, modifier = Modifier.weight(1f), label = { Text("PAN Number") }, singleLine = true)
                }

                OutlinedTextField(value = email, onValueChange = { email = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Email Address") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Full Address") }, maxLines = 2)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(6) }, modifier = Modifier.weight(0.8f), label = { Text("PIN") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = state, onValueChange = { state = it }, modifier = Modifier.weight(1.2f), label = { Text("State") }, singleLine = true)
                }

                OutlinedTextField(value = qualification, onValueChange = { qualification = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Qualification (Board / Year / %)") }, singleLine = true)
                OutlinedTextField(value = rollOrRegNo, onValueChange = { rollOrRegNo = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Roll / Registration No. / OTR") }, singleLine = true)

                Text("Default Photo / Sig Preset", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ResizePreset.entries.forEach { preset ->
                        FilterChip(selected = photoPreset == preset.id, onClick = { photoPreset = preset.id }, label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                Button(
                    onClick = {
                        onSave(
                            existingId,
                            ApplicantProfile(
                                id = existingId ?: "",
                                userId = existing?.userId ?: "",
                                fullName = fullName.trim(),
                                fatherName = fatherName.trim(),
                                motherName = motherName.trim(),
                                dob = dob.trim(),
                                gender = gender,
                                category = category,
                                aadhaarLast4 = aadhaarLast4.trim(),
                                pan = pan.trim().uppercase(),
                                mobile = mobile.trim(),
                                email = email.trim(),
                                address = address.trim(),
                                pin = pin.trim(),
                                state = state.trim(),
                                qualification = qualification.trim(),
                                rollOrRegNo = rollOrRegNo.trim(),
                                photoPreset = photoPreset
                            )
                        )
                    },
                    enabled = fullName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("vault_save_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Save, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (existingId == null) "Save to Profile Vault" else "Update Profile")
                }
            }
        }
    }
}
