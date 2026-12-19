package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AlertFilter
import com.example.data.DeadlineUrgency
import com.example.data.DirectUrlValidator
import com.example.data.ExamAlert
import com.example.data.LinkVerificationStatus
import com.example.data.ResizePreset
import com.example.data.SlugResolver
import com.example.ui.AlertsUiState
import com.example.ui.components.FeedSourcesDialog
import com.example.ui.components.JsonImportDialog
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.NotoSansBengali
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOnContainer
import com.example.utils.ImageProcessor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsScreen(
    state: AlertsUiState,
    onBackHome: () -> Unit,
    onFilterChange: (AlertFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleHideExpired: (Boolean) -> Unit,
    onApplicantNameChange: (String) -> Unit,
    onRefreshNow: () -> Unit,
    onTogglePush: (Boolean) -> Unit,
    onImportJson: (List<ExamAlert>, Boolean) -> Unit,
    onUpdateUrlAndStatus: (String, String, LinkVerificationStatus) -> Result<Unit>,
    onSaveToKhata: (ExamAlert) -> Unit,
    onMakePoster: (ExamAlert) -> Unit,
    onOpenResizer: (ResizePreset, String?) -> Unit,
    onOpenPdfTool: (String) -> Unit,
    onToggleFeedSource: (String, Boolean) -> Unit,
    onAddFeedSource: (String, String, String, String, String) -> Unit,
    onDeleteFeedSource: (String) -> Unit,
    onResetFeedSources: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackHome)
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var expandedId by remember { mutableStateOf<String?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showFeedsDialog by remember { mutableStateOf(false) }
    var editingLinkFor by remember { mutableStateOf<ExamAlert?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onTogglePush(granted)
        if (!granted) onMessage("Notification permission denied")
    }

    val needsUrlCheckCount = remember(state.alerts) { state.alerts.count { it.needsUrlCheck } }
    val expiredCount = remember(state.alerts) { state.alerts.count { it.isExpired } }
    val existingIds = remember(state.alerts) { state.alerts.map { it.id }.toSet() }

    val filtered = remember(state.alerts, state.activeFilter, state.searchQuery, state.hideExpired) {
        val q = state.searchQuery.trim().lowercase()
        state.alerts.filter { alert ->
            if (state.hideExpired && alert.isExpired) return@filter false
            val matchesFilter = when (state.activeFilter) {
                AlertFilter.ALL -> true
                AlertFilter.SCHEMES -> alert.recordType.equals("scheme", ignoreCase = true) ||
                    alert.category.contains("scheme", ignoreCase = true) ||
                    alert.category.contains("scholarship", ignoreCase = true)
                AlertFilter.CLOSING_SOON -> alert.closingSoon
                AlertFilter.NEEDS_URL_CHECK -> alert.needsUrlCheck
                else -> alert.tags.any { it.equals(state.activeFilter.label, ignoreCase = true) } ||
                    alert.category.equals(state.activeFilter.label, ignoreCase = true) ||
                    alert.region.equals(state.activeFilter.label, ignoreCase = true)
            }
            val matchesQuery = q.isEmpty() ||
                alert.title.lowercase().contains(q) ||
                alert.authority.lowercase().contains(q) ||
                alert.category.lowercase().contains(q) ||
                alert.region.lowercase().contains(q) ||
                alert.recordType.lowercase().contains(q) ||
                alert.titleBn.contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Exam & Job Alerts (বিজ্ঞপ্তি)",
                subtitle = "Live countdowns, URL checks & JSON bulk import",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showFeedsDialog = true },
                            modifier = Modifier.testTag("alerts_feed_sources_btn")
                        ) {
                            Icon(Icons.Rounded.RssFeed, contentDescription = "Configure RSS/JSON Feeds", tint = MaterialTheme.colorScheme.primary)
                        }
                        Button(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.height(48.dp).testTag("alerts_import_json_btn"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Import", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(
                            onClick = onRefreshNow,
                            enabled = !state.isSyncing,
                            modifier = Modifier.testTag("alerts_refresh_btn")
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh alerts", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            )
        }

        // Sync info + Notification Toggle bar
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Last Synced: ${state.lastSyncedLabel}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = state.statusNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Instant alert notifications",
                            tint = if (state.pushEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Switch(
                            checked = state.pushEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onTogglePush(enable)
                                }
                            },
                            modifier = Modifier.testTag("alerts_push_switch")
                        )
                    }
                }
            }
        }

        // Search
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alerts_search_input"),
                placeholder = { Text("Search SSC, WB Police, Admit Card, Result…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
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

        // Scrollable Filter Chips + Hide Expired toggle
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AlertFilter.entries.forEach { filter ->
                        val selected = filter == state.activeFilter
                        val chipLabel = when (filter) {
                            AlertFilter.NEEDS_URL_CHECK -> "${filter.label} ($needsUrlCheckCount)"
                            else -> filter.label
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onFilterChange(filter) },
                            modifier = Modifier.testTag("alert_filter_${filter.name.lowercase()}"),
                            label = {
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = when (filter) {
                                    AlertFilter.CLOSING_SOON -> RoseContainer
                                    AlertFilter.NEEDS_URL_CHECK -> AmberContainer
                                    AlertFilter.SCHEMES -> EmeraldContainer
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                selectedLabelColor = when (filter) {
                                    AlertFilter.CLOSING_SOON -> RoseOnContainer
                                    AlertFilter.NEEDS_URL_CHECK -> AmberOnContainer
                                    AlertFilter.SCHEMES -> EmeraldOnContainer
                                    else -> MaterialTheme.colorScheme.onPrimary
                                }
                            )
                        )
                    }
                    FilterChip(
                        selected = state.hideExpired,
                        onClick = { onToggleHideExpired(!state.hideExpired) },
                        modifier = Modifier.testTag("alert_toggle_hide_expired"),
                        leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Hide Expired ($expiredCount)", style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No alerts match this filter", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap Refresh, Import JSON, or choose All to view notices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { alert ->
                ExamAlertDetailCard(
                    alert = alert,
                    applicantName = state.applicantNameInput,
                    onApplicantNameChange = onApplicantNameChange,
                    expanded = expandedId == alert.id,
                    onToggle = { expandedId = if (expandedId == alert.id) null else alert.id },
                    onEditUrl = { editingLinkFor = alert },
                    onSaveToKhata = { onSaveToKhata(alert) },
                    onMakePoster = { onMakePoster(alert) },
                    onOpenResizer = { preset, fileName -> onOpenResizer(preset, fileName) },
                    onOpenPdfTool = onOpenPdfTool,
                    onCopyText = { text, msg ->
                        runCatching {
                            clipboard.setText(AnnotatedString(text))
                            onMessage(msg)
                        }
                    },
                    onOpenPortal = {
                        val url = alert.directNotificationUrl.ifBlank { alert.officialUrl }
                        if (!ImageProcessor.openExternalUrl(context, url)) {
                            onMessage("Could not open link")
                        }
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }

    if (showImportDialog) {
        JsonImportDialog(
            existingIds = existingIds,
            onDismiss = { showImportDialog = false },
            onCommitImport = onImportJson,
            onMessage = onMessage
        )
    }

    if (showFeedsDialog) {
        FeedSourcesDialog(
            sources = state.feedSources,
            isSyncing = state.isSyncing,
            onDismiss = { showFeedsDialog = false },
            onToggleSource = onToggleFeedSource,
            onAddSource = onAddFeedSource,
            onDeleteSource = onDeleteFeedSource,
            onResetDefaults = onResetFeedSources,
            onSyncNow = onRefreshNow
        )
    }

    editingLinkFor?.let { target ->
        UrlVerificationDialog(
            alert = target,
            onDismiss = { editingLinkFor = null },
            onSave = { url, status ->
                val result = onUpdateUrlAndStatus(target.id, url, status)
                if (result.isSuccess) {
                    editingLinkFor = null
                }
                result
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamAlertDetailCard(
    alert: ExamAlert,
    applicantName: String,
    onApplicantNameChange: (String) -> Unit,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEditUrl: () -> Unit,
    onSaveToKhata: () -> Unit,
    onMakePoster: () -> Unit,
    onOpenResizer: (ResizePreset, String?) -> Unit,
    onOpenPdfTool: (String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onOpenPortal: () -> Unit
) {
    val slug = remember(applicantName) { SlugResolver.toSlug(applicantName) }
    val (deadlineBg, deadlineFg) = when (alert.deadlineUrgency) {
        DeadlineUrgency.EXPIRED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        DeadlineUrgency.CLOSING_TODAY -> RoseContainer to RoseOnContainer
        DeadlineUrgency.CLOSING_SOON -> AmberContainer to AmberOnContainer
        DeadlineUrgency.ACTIVE -> EmeraldContainer to EmeraldOnContainer
        DeadlineUrgency.UNKNOWN -> BrandBlueContainer to BrandBlue
    }
    val (linkBg, linkFg) = when (alert.linkStatus) {
        LinkVerificationStatus.VERIFIED_DIRECT -> EmeraldContainer to EmeraldOnContainer
        LinkVerificationStatus.HOMEPAGE_WARNING -> AmberContainer to AmberOnContainer
        LinkVerificationStatus.INVALID_URL -> RoseContainer to RoseOnContainer
        LinkVerificationStatus.PENDING_CHECK -> BrandBlueContainer to BrandBlue
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("exam_alert_${alert.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (alert.isExpired) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = when (alert.deadlineUrgency) {
                DeadlineUrgency.CLOSING_TODAY -> RoseOnContainer.copy(alpha = 0.5f)
                DeadlineUrgency.CLOSING_SOON -> AmberOnContainer.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val isScheme = alert.recordType.equals("scheme", ignoreCase = true)
                        StatusPill(
                            text = if (isScheme) "Scheme" else "Exam",
                            containerColor = if (isScheme) EmeraldContainer else BrandBlueContainer,
                            contentColor = if (isScheme) EmeraldOnContainer else BrandBlue
                        )
                        StatusPill(
                            text = alert.category,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (alert.pinned) {
                            StatusPill("Pinned", AmberContainer, AmberOnContainer)
                        }
                        if (alert.deadlineBadgeText.isNotBlank()) {
                            StatusPill(alert.deadlineBadgeText, deadlineBg, deadlineFg)
                        }
                        StatusPill(alert.linkStatus.label, linkBg, linkFg)
                        if (alert.isHomepageOnly) {
                            StatusPill("isHomepageOnly", AmberContainer, AmberOnContainer)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (alert.pinned) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = AmberOnContainer, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            text = alert.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (alert.isExpired) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (alert.titleBn.isNotBlank()) {
                        Text(
                            text = alert.titleBn,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = NotoSansBengali),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = alert.authority,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = deadlineFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${alert.startDate} → ${alert.mandatoryLastDateText}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (alert.closingSoon) deadlineFg else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = alert.vacancyFeeSummary,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Expand notification"
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Direct URL Verification Panel
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = linkBg.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, linkFg.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(
                                        if (alert.linkStatus == LinkVerificationStatus.VERIFIED_DIRECT) Icons.Rounded.Verified else Icons.Rounded.Warning,
                                        null,
                                        tint = linkFg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text("Direct URL: ${alert.linkStatus.label}", style = MaterialTheme.typography.labelLarge, color = linkFg)
                                }
                                TextButton(onClick = onEditUrl) {
                                    Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Verify / Edit")
                                }
                            }
                            Text(
                                text = alert.directNotificationUrl.ifBlank { "No URL provided" },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            alert.linkIssues.forEach { issue ->
                                Text("• $issue", style = MaterialTheme.typography.labelSmall, color = linkFg)
                            }
                        }
                    }

                    // Applicant Name -> Dynamic Slug & File Name Resolver
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = applicantName,
                                onValueChange = onApplicantNameChange,
                                modifier = Modifier.fillMaxWidth().testTag("applicant_slug_input"),
                                label = { Text("Applicant Name (auto filename slug)") },
                                placeholder = { Text("e.g., Subrata Pramanik") },
                                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                                supportingText = { Text("Slug: $slug", fontFamily = FontFamily.Monospace) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp)
                            )

                            Text("Documents & Suggested File Names", style = MaterialTheme.typography.labelLarge)
                            alert.documents.forEach { doc ->
                                val resolvedName = SlugResolver.resolveFileName(doc.suggestedFileName, applicantName)
                                val isPdfTool = doc.toolType.equals("pdf-compressor", ignoreCase = true)
                                val isRequired = doc.mandatory.equals("Required", ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                                itemVerticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldOnContainer, modifier = Modifier.size(14.dp))
                                                Text(doc.name, style = MaterialTheme.typography.labelLarge)
                                                StatusPill(
                                                    text = doc.mandatory.ifBlank { "Required" },
                                                    containerColor = if (isRequired) BrandBlueContainer else AmberContainer,
                                                    contentColor = if (isRequired) BrandBlue else AmberOnContainer
                                                )
                                                StatusPill(
                                                    text = if (isPdfTool) "PDF" else "IMG",
                                                    containerColor = if (isPdfTool) RoseContainer else EmeraldContainer,
                                                    contentColor = if (isPdfTool) RoseOnContainer else EmeraldOnContainer
                                                )
                                            }
                                            Text(doc.rule, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                resolvedName,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = BrandBlue,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row {
                                            IconButton(onClick = { onCopyText(resolvedName, "Copied: $resolvedName") }) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy filename", modifier = Modifier.size(18.dp))
                                            }
                                            if (isPdfTool) {
                                                IconButton(onClick = { onOpenPdfTool(resolvedName) }) {
                                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Open PDF Compressor", tint = RoseOnContainer, modifier = Modifier.size(18.dp))
                                                }
                                            } else {
                                                IconButton(onClick = { onOpenResizer(doc.preset, resolvedName) }) {
                                                    Icon(Icons.Rounded.Crop, contentDescription = "Resize with this filename", tint = BrandBlue, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // WhatsApp Caption Copy Panel
                    if (alert.whatsappCaption.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("WhatsApp Caption", style = MaterialTheme.typography.labelLarge, color = EmeraldOnContainer)
                                    TextButton(
                                        onClick = { onCopyText(alert.whatsappCaption, "WhatsApp caption copied!") },
                                        modifier = Modifier.testTag("wa_caption_copy_${alert.id}")
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copy Caption")
                                    }
                                }
                                Text(
                                    text = alert.whatsappCaption,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = NotoSansBengali),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(onClick = onSaveToKhata, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save to Khata", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(onClick = onOpenPortal, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Direct Link", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val resolvedPhoto = alert.documents.firstOrNull { !it.toolType.equals("pdf-compressor", true) }?.let {
                                    SlugResolver.resolveFileName(it.suggestedFileName, applicantName)
                                }
                                onOpenResizer(alert.recommendedPreset, resolvedPhoto)
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Resize", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(onClick = onMakePoster, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Poster", style = MaterialTheme.typography.labelMedium)
                        }
                        if (alert.whatsappCaption.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onCopyText(alert.whatsappCaption, "WhatsApp caption copied!") },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("WA Caption", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UrlVerificationDialog(
    alert: ExamAlert,
    onDismiss: () -> Unit,
    onSave: (String, LinkVerificationStatus) -> Result<Unit>
) {
    var urlInput by remember { mutableStateOf(alert.directNotificationUrl.ifBlank { alert.officialUrl }) }
    var selectedStatus by remember { mutableStateOf(alert.linkStatus) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val liveValidation = remember(urlInput) { DirectUrlValidator.validate(urlInput) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify Direct Notice URL") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(alert.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        errorMsg = null
                    },
                    modifier = Modifier.fillMaxWidth().testTag("url_verify_input"),
                    label = { Text("directNotificationUrl (HTTPS required)") },
                    singleLine = false,
                    maxLines = 3
                )

                if (liveValidation.issues.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (!liveValidation.isHttps || !liveValidation.isValidSyntax) RoseContainer else AmberContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            liveValidation.issues.forEach { issue ->
                                Text(
                                    "• $issue",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!liveValidation.isHttps || !liveValidation.isValidSyntax) RoseOnContainer else AmberOnContainer
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        "✓ Looks like a direct HTTPS notification/PDF link.",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldOnContainer
                    )
                }

                Text("linkVerification.status", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinkVerificationStatus.entries.forEach { status ->
                        val blocked = status == LinkVerificationStatus.VERIFIED_DIRECT && !liveValidation.canMarkVerifiedDirect
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = {
                                if (blocked) {
                                    errorMsg = "Cannot mark Verified Direct while URL validation fails."
                                } else {
                                    selectedStatus = status
                                    errorMsg = null
                                }
                            },
                            label = { Text(status.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                errorMsg?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = RoseOnContainer)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val res = onSave(urlInput, selectedStatus)
                if (res.isFailure) {
                    errorMsg = res.exceptionOrNull()?.localizedMessage ?: "Validation failed"
                }
            }) { Text("Save Status") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
