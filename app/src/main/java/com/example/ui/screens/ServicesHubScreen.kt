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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CatalogData
import com.example.data.HubDomain
import com.example.data.ResizePreset
import com.example.data.ServiceSopItem
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.NotoSansBengali
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.WhatsAppContainer
import com.example.ui.theme.WhatsAppGreen
import com.example.utils.ImageProcessor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesHubScreen(
    shopName: String,
    onBackHome: () -> Unit,
    onOpenResizerPreset: (ResizePreset) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackHome)
    val context = LocalContext.current

    var selectedDomain by remember { mutableStateOf(HubDomain.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var activeSop by remember { mutableStateOf<ServiceSopItem?>(null) }

    val filtered = remember(selectedDomain, searchQuery) {
        val q = searchQuery.trim().lowercase()
        CatalogData.servicesCatalog.filter { item ->
            val domainMatch = selectedDomain == HubDomain.ALL || item.domain == selectedDomain
            val queryMatch = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.titleBn.contains(q) ||
                item.requiredDocs.any { it.lowercase().contains(q) } ||
                item.feeNote.lowercase().contains(q)
            domainMatch && queryMatch
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Services Hub & SOP (পরিষেবা)",
                subtitle = "All cyber cafe works, required docs & rejection tips"
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("services_search_input"),
                placeholder = { Text("Search PAN, Aadhaar, e-District, IRCTC, GST, PVC…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HubDomain.entries.forEach { domain ->
                    val selected = domain == selectedDomain
                    FilterChip(
                        selected = selected,
                        onClick = { selectedDomain = domain },
                        modifier = Modifier.testTag("service_domain_${domain.name.lowercase()}"),
                        label = { Text(domain.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { item ->
            ServiceHubCard(item = item, onClick = { activeSop = item })
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }

    activeSop?.let { sop ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSop = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        StatusPill(
                            text = "${sop.domain.label} • ${sop.turnaround}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(sop.title, style = MaterialTheme.typography.titleLarge)
                        Text(
                            sop.titleBn,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = NotoSansBengali),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { activeSop = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close SOP")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Fee Guide: ${sop.feeNote}",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = EmeraldOnContainer
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text("Required Documents Checklist", style = MaterialTheme.typography.titleMedium)
                sop.requiredDocs.forEach { doc ->
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldOnContainer, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                        Text(doc, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RoseContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = RoseOnContainer, modifier = Modifier.size(16.dp))
                            Text("Common Rejection Reasons", style = MaterialTheme.typography.labelLarge, color = RoseOnContainer)
                        }
                        sop.rejectionReasons.forEach { reason ->
                            Text("• $reason", style = MaterialTheme.typography.bodySmall, color = RoseOnContainer)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val slip = buildString {
                                appendLine("📄 ${sop.title} (${sop.titleBn})")
                                appendLine("Fee: ${sop.feeNote}")
                                appendLine("Time: ${sop.turnaround}")
                                appendLine("\nRequired Documents:")
                                sop.requiredDocs.forEach { appendLine("✅ $it") }
                                appendLine("\nAvoid Rejection:")
                                sop.rejectionReasons.forEach { appendLine("⚠️ $it") }
                                appendLine("\n- $shopName")
                            }
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, slip)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(share, "Share Customer Slip"))
                            }.onFailure { onMessage("No share target available") }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Slip", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = {
                            if (!ImageProcessor.openExternalUrl(context, sop.officialUrl)) {
                                onMessage("Unable to open official portal")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Official Portal", style = MaterialTheme.typography.labelLarge)
                    }
                }

                sop.photoPreset?.let { preset ->
                    OutlinedButton(
                        onClick = {
                            activeSop = null
                            onOpenResizerPreset(preset)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Resize Photo with ${preset.label} Preset")
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceHubCard(
    item: ServiceSopItem,
    onClick: () -> Unit
) {
    val (icon: ImageVector, tint: Color, bg: Color) = when (item.domain) {
        HubDomain.EXAMS -> Triple(Icons.Rounded.School, BrandBlue, BrandBlueContainer)
        HubDomain.IDENTITY -> Triple(Icons.Rounded.Badge, IndigoAccent, IndigoContainer)
        HubDomain.BANKING -> Triple(Icons.Rounded.AccountBalance, WhatsAppGreen, WhatsAppContainer)
        HubDomain.TRAVEL -> Triple(Icons.Rounded.Flight, Color(0xFFB45309), Color(0xFFFEF3C7))
        else -> Triple(Icons.Rounded.Print, Color(0xFF0F766E), Color(0xFFCCFBF1))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("service_card_${item.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    item.titleBn,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = NotoSansBengali),
                    color = tint
                )
                Text(
                    text = "${item.requiredDocs.size} docs • ${item.feeNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open SOP",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
