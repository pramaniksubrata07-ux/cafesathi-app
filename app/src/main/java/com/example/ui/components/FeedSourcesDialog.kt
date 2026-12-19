package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FeedSourceConfig
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.RoseOnContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedSourcesDialog(
    sources: List<FeedSourceConfig>,
    isSyncing: Boolean,
    onDismiss: () -> Unit,
    onToggleSource: (String, Boolean) -> Unit,
    onAddSource: (name: String, type: String, url: String, region: String, recordType: String) -> Unit,
    onDeleteSource: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onSyncNow: () -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("rss") }
    var selectedRegion by remember { mutableStateOf("West Bengal") }
    var selectedRecordType by remember { mutableStateOf("scheme") }
    var formError by remember { mutableStateOf<String?>(null) }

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
                        Text("Feed Sources (RSS / JSON)", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Auto-dedupes by canonical URL & preserves Verified Direct links",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close feed sources")
                    }
                }

                // Active Sources List
                sources.forEach { src ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.RssFeed, null, tint = BrandBlue, modifier = Modifier.size(15.dp))
                                    Text(src.name, style = MaterialTheme.typography.labelLarge)
                                    StatusPill(
                                        src.type.uppercase(),
                                        if (src.type == "json") AmberContainer else BrandBlueContainer,
                                        if (src.type == "json") AmberOnContainer else BrandBlue
                                    )
                                    StatusPill(
                                        src.defaultRecordType.replaceFirstChar { it.uppercase() },
                                        EmeraldContainer,
                                        EmeraldOnContainer
                                    )
                                }
                                Text(
                                    text = src.url,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Default region: ${src.defaultRegion}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = src.enabled,
                                    onCheckedChange = { onToggleSource(src.id, it) }
                                )
                                IconButton(onClick = { onDeleteSource(src.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove source", tint = RoseOnContainer, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetDefaults,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Defaults", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            onSyncNow()
                            onDismiss()
                        },
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("feed_sources_sync_now_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Run Feed Sync", style = MaterialTheme.typography.labelMedium)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text("Add Custom Feed (RSS or Worker JSON URL)", style = MaterialTheme.typography.titleSmall)

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it; formError = null },
                    modifier = Modifier.fillMaxWidth().testTag("feed_source_name_input"),
                    label = { Text("Feed Name (e.g., WB Schemes JSON)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it; formError = null },
                    modifier = Modifier.fillMaxWidth().testTag("feed_source_url_input"),
                    label = { Text("Feed URL (https://...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected = selectedType == "rss", onClick = { selectedType = "rss" }, label = { Text("RSS XML") })
                    FilterChip(selected = selectedType == "json", onClick = { selectedType = "json" }, label = { Text("JSON Feed") })
                    FilterChip(selected = selectedRegion == "West Bengal", onClick = { selectedRegion = "West Bengal" }, label = { Text("WB") })
                    FilterChip(selected = selectedRegion == "Central Govt", onClick = { selectedRegion = "Central Govt" }, label = { Text("Central") })
                    FilterChip(selected = selectedRecordType == "exam", onClick = { selectedRecordType = "exam" }, label = { Text("Exam") })
                    FilterChip(selected = selectedRecordType == "scheme", onClick = { selectedRecordType = "scheme" }, label = { Text("Scheme") })
                }

                formError?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = RoseOnContainer)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val trimmedUrl = urlInput.trim()
                            val trimmedName = nameInput.trim().ifBlank { if (selectedType == "json") "Custom JSON Feed" else "Custom RSS Feed" }
                            if (!trimmedUrl.startsWith("https://", ignoreCase = true)) {
                                formError = "Enter a valid https:// feed URL"
                            } else {
                                onAddSource(trimmedName, selectedType, trimmedUrl, selectedRegion, selectedRecordType)
                                nameInput = ""
                                urlInput = ""
                                formError = null
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("feed_source_add_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Feed")
                    }
                }
            }
        }
    }
}
