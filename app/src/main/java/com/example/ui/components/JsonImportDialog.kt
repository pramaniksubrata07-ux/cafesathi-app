package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ExamAlert
import com.example.data.ExamJsonImporter
import com.example.data.JsonImportDryRun
import com.example.data.LinkVerificationStatus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOnContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JsonImportDialog(
    existingIds: Set<String>,
    onDismiss: () -> Unit,
    onCommitImport: (alerts: List<ExamAlert>, replaceAll: Boolean) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var rawJson by remember { mutableStateOf("") }
    var replaceAll by remember { mutableStateOf(false) }
    var dryRun by remember { mutableStateOf<JsonImportDryRun?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { content ->
                rawJson = content
                dryRun = ExamJsonImporter.dryRunParse(content, existingIds)
                onMessage("Loaded .json file for preview")
            }.onFailure {
                onMessage("Could not read selected .json file")
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Import Exam Alerts JSON", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Saved locally (cafesathi_exams_v1) • Zero login needed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close JSON importer")
                    }
                }

                // Quick action buttons: Load Sample JSON + Upload .json File
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val sample = ExamJsonImporter.sampleJsonPayload()
                            rawJson = sample
                            dryRun = ExamJsonImporter.dryRunParse(sample, existingIds)
                        },
                        modifier = Modifier.height(48.dp).testTag("load_sample_json_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Code, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Load Sample JSON", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier.height(48.dp).testTag("upload_json_file_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Upload .json File", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Large JSON input box
                OutlinedTextField(
                    value = rawJson,
                    onValueChange = {
                        rawJson = it
                        dryRun = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 130.dp, max = 210.dp)
                        .testTag("json_import_textarea"),
                    placeholder = { Text("Paste { \"generatedAt\": \"...\", \"items\": [...] } or \"exams\": [...] JSON…") },
                    textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(12.dp)
                )

                // Import mode switcher
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !replaceAll,
                        onClick = { replaceAll = false },
                        modifier = Modifier.weight(1f),
                        leadingIcon = { Icon(Icons.Rounded.MergeType, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Merge by ID", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    FilterChip(
                        selected = replaceAll,
                        onClick = { replaceAll = true },
                        modifier = Modifier.weight(1f),
                        leadingIcon = { Icon(Icons.Rounded.SyncAlt, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Replace All Demo", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberOnContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.surface,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }

                OutlinedButton(
                    onClick = { dryRun = ExamJsonImporter.dryRunParse(rawJson, existingIds) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dry_run_preview_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Preview, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Validate & Dry-Run Preview")
                }

                // Dry-run Preview Summary + Table
                dryRun?.let { run ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text("Dry-Run Preview Summary", style = MaterialTheme.typography.titleSmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SummaryChip("Total", "${run.totalItems}", BrandBlueContainer, BrandBlue, Modifier.weight(1f))
                        SummaryChip("Valid", "${run.validItems}", EmeraldContainer, EmeraldOnContainer, Modifier.weight(1f))
                        SummaryChip("Warnings", "${run.warningCount}", AmberContainer, AmberOnContainer, Modifier.weight(1f))
                        SummaryChip("Dup IDs", "${run.duplicateIds.size}", RoseContainer, RoseOnContainer, Modifier.weight(1f))
                    }

                    if (run.errors.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(10.dp), color = RoseContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                run.errors.take(4).forEach { err ->
                                    Text("• $err", style = MaterialTheme.typography.labelSmall, color = RoseOnContainer)
                                }
                            }
                        }
                    }

                    if (run.duplicateIds.isNotEmpty()) {
                        Text(
                            "Duplicate / Updating IDs: ${run.duplicateIds.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberOnContainer
                        )
                    }

                    if (run.parsedAlerts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            run.parsedAlerts.forEach { item ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(item.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "id: ${item.id} • Last: ${item.lastDate} (${item.deadlineBadgeText})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            val (bg, fg) = when (item.linkStatus) {
                                                LinkVerificationStatus.VERIFIED_DIRECT -> EmeraldContainer to EmeraldOnContainer
                                                LinkVerificationStatus.HOMEPAGE_WARNING -> AmberContainer to AmberOnContainer
                                                LinkVerificationStatus.INVALID_URL -> RoseContainer to RoseOnContainer
                                                LinkVerificationStatus.PENDING_CHECK -> BrandBlueContainer to BrandBlue
                                            }
                                            StatusPill(
                                                text = if (item.recordType.equals("scheme", true)) "Scheme" else "Exam",
                                                containerColor = if (item.recordType.equals("scheme", true)) EmeraldContainer else BrandBlueContainer,
                                                contentColor = if (item.recordType.equals("scheme", true)) EmeraldOnContainer else BrandBlue
                                            )
                                            StatusPill(item.linkStatus.label, bg, fg)
                                            if (item.isHomepageOnly) {
                                                StatusPill("isHomepageOnly: true", AmberContainer, AmberOnContainer)
                                            }
                                            if (item.documents.isNotEmpty()) {
                                                StatusPill("${item.documents.size} doc templates", BrandBlueContainer, BrandBlue)
                                            }
                                        }
                                        if (item.linkIssues.isNotEmpty()) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Rounded.Warning, null, tint = AmberOnContainer, modifier = Modifier.size(13.dp))
                                                Text(item.linkIssues.first(), style = MaterialTheme.typography.labelSmall, color = AmberOnContainer)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onCommitImport(run.parsedAlerts, replaceAll)
                            onDismiss()
                        },
                        enabled = run.parsedAlerts.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("commit_json_import_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            if (replaceAll) "Replace All (${run.validItems} Exams)"
                            else "Commit Merge (${run.validItems} Exams)"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryChip(label: String, value: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = bg) {
        Column(modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = fg)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
        }
    }
}
