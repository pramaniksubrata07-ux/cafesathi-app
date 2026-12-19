package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CafeTab
import com.example.data.ExamAlert
import com.example.data.ResizePreset
import com.example.data.ToolkitTool
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueContainer
import com.example.ui.theme.BrandBlueDark
import com.example.ui.theme.BrandBlueDeep
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.NotoSansBengali
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.WhatsAppContainer
import com.example.ui.theme.WhatsAppGreen

private data class HomeQuickAction(
    val id: String,
    val title: String,
    val titleBn: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    shopName: String,
    isGuestMode: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    alerts: List<ExamAlert>,
    lastSyncedLabel: String,
    customerCount: Int,
    pendingDue: Double,
    isExpandedWidth: Boolean,
    onNavigateTab: (CafeTab) -> Unit,
    onSelectTool: (ToolkitTool) -> Unit,
    onOpenResizerPreset: (ResizePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = remember(onNavigateTab, onSelectTool) {
        listOf(
            HomeQuickAction("qa_autofill", "Auto Form Fill", "অটো ফিল ভল্ট", "Vault, Templates & JSON", Icons.Rounded.AutoFixHigh, IndigoAccent, IndigoContainer) { onNavigateTab(CafeTab.AUTO_FILL) },
            HomeQuickAction("qa_resizer", "Photo & Sig Resizer", "ফটো ও স্বাক্ষর", "SSC / WBPSC / PAN KB", Icons.Rounded.PhotoSizeSelectLarge, BrandBlue, BrandBlueContainer) { onSelectTool(ToolkitTool.RESIZER) },
            HomeQuickAction("qa_passport", "Passport Sheet", "পাসপোর্ট শিট", "4×6 (6/8) & A4 (30)", Icons.Rounded.GridView, IndigoAccent, IndigoContainer) { onSelectTool(ToolkitTool.PASSPORT) },
            HomeQuickAction("qa_pdf", "PDF Toolkit", "পিডিএফ টুলস", "Merge, Split, Compress", Icons.Rounded.PictureAsPdf, RoseOnContainer, RoseContainer) { onSelectTool(ToolkitTool.PDF) },
            HomeQuickAction("qa_pvc", "PVC Card Layout", "পিভিসি কার্ড", "A4 CR80 Front + Back", Icons.Rounded.CreditCard, Color(0xFF0F766E), Color(0xFFCCFBF1)) { onSelectTool(ToolkitTool.PVC) },
            HomeQuickAction("qa_poster", "Shop Poster", "স্ট্যাটাস পোস্টার", "WhatsApp Status Art", Icons.Rounded.Campaign, AmberOnContainer, AmberContainer) { onSelectTool(ToolkitTool.POSTER) },
            HomeQuickAction("qa_services", "Services Hub & SOP", "পরিষেবা গাইড", "Docs & Rejection Tips", Icons.Rounded.MenuBook, WhatsAppGreen, WhatsAppContainer) { onNavigateTab(CafeTab.SERVICES) },
            HomeQuickAction("qa_khata", "Customer Khata", "খাতা ও টোকেন", "Queue, Dues & WhatsApp", Icons.Rounded.AccountBalanceWallet, BrandBlueDeep, BrandBlueContainer) { onNavigateTab(CafeTab.KHATA) }
        )
    }

    val q = searchQuery.trim().lowercase()
    val filteredActions = remember(q, actions) {
        if (q.isEmpty()) actions
        else actions.filter { it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) || it.titleBn.contains(q) }
    }
    val filteredAlerts = remember(q, alerts) {
        if (q.isEmpty()) alerts.take(4)
        else alerts.filter { it.title.lowercase().contains(q) || it.authority.lowercase().contains(q) || it.category.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(BrandBlueDeep, BrandBlue, BrandBlueDark)))
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(Color.White.copy(alpha = 0.08f), size.height * 0.85f, Offset(size.width * 0.92f, size.height * 0.1f))
                    drawCircle(Color.White.copy(alpha = 0.05f), size.height * 0.55f, Offset(size.width * 0.72f, size.height * 0.95f))
                }
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.18f)) {
                            Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.VerifiedUser, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Text(
                                    if (isGuestMode) "Demo Mode • Local • Alerts: $lastSyncedLabel"
                                    else "Cloud Synced • Alerts: $lastSyncedLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Text(
                        text = "নমস্কার, $shopName",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NotoSansBengali, fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "All-in-one cyber cafe desk: auto form fill vault, live exam alerts, SOP hub, Khata & 100% private local tools.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroPill("${alerts.size} Alerts")
                        HeroPill("$customerCount Khata")
                        if (pendingDue > 0) HeroPill("₹${pendingDue.toLong()} Due")
                    }
                    Button(
                        onClick = { onNavigateTab(CafeTab.KHATA) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrandBlueDeep),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.AccountBalanceWallet, null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Customer Khata", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Live Alerts Ticker Bar
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onNavigateTab(CafeTab.ALERTS) }
                    .testTag("home_live_ticker"),
                shape = RoundedCornerShape(12.dp),
                color = RoseContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, RoseOnContainer.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = RoseOnContainer, modifier = Modifier.size(16.dp))
                        Text("LIVE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = RoseOnContainer)
                    }
                    alerts.take(4).forEach { alert ->
                        Text(
                            text = "• ${alert.title}${alert.daysRemaining?.let { " (${it}d left)" } ?: ""}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = RoseOnContainer,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Quick Search
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
                placeholder = { Text("Search tools, SSC GD, WB Police, PDF, PVC, Poster…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }

        // 6-Card Toolkit Grid
        if (filteredActions.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeaderRow(
                        title = "Complete Cyber Cafe Toolkit",
                        subtitle = "Fast local tools + SOP directory"
                    )
                    val chunkSize = if (isExpandedWidth) 3 else 2
                    filteredActions.chunked(chunkSize).forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowItems.forEach { act ->
                                HomeQuickActionCard(act, Modifier.weight(1f))
                            }
                            repeat(chunkSize - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Important Form Alerts Preview
        item {
            SectionHeaderRow(
                title = "Top Exam & Form Alerts",
                subtitle = "Verified WB & Central deadlines",
                trailing = {
                    TextButton(onClick = { onNavigateTab(CafeTab.ALERTS) }) {
                        Text("See All")
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(16.dp))
                    }
                }
            )
        }

        items(filteredAlerts, key = { it.id }) { alert ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onNavigateTab(CafeTab.ALERTS) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(alert.category, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            if (alert.daysRemaining != null && alert.daysRemaining >= 0) {
                                StatusPill(
                                    "${alert.daysRemaining}d left",
                                    if (alert.closingSoon) RoseContainer else EmeraldContainer,
                                    if (alert.closingSoon) RoseOnContainer else EmeraldOnContainer
                                )
                            }
                        }
                        Text(alert.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${alert.lastDate} • ${alert.vacancyFeeSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onOpenResizerPreset(alert.recommendedPreset) }) {
                        Icon(Icons.Rounded.PhotoSizeSelectLarge, contentDescription = "Resize photo", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
private fun HeroPill(text: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.16f)) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            color = Color.White
        )
    }
}

@Composable
private fun HomeQuickActionCard(action: HomeQuickAction, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = action.onClick)
            .testTag(action.id),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(action.bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(action.icon, contentDescription = action.title, tint = action.tint, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(action.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(action.titleBn, style = MaterialTheme.typography.labelSmall.copy(fontFamily = NotoSansBengali), color = action.tint, maxLines = 1)
                Text(action.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
