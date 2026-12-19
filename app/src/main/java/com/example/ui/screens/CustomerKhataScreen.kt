package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CustomerEntry
import com.example.data.CustomerStatus
import com.example.data.DeliveryMode
import com.example.data.DocStatus
import com.example.data.ExpenseEntry
import com.example.data.ServiceCategory
import com.example.data.WhatsAppTemplate
import com.example.ui.CafeSathiViewModel
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.RoseOnContainer
import com.example.ui.theme.WhatsAppGreen
import com.example.utils.ImageProcessor
import com.example.utils.PdfAndPrintToolkit
import java.text.SimpleDateFormat
import java.util.Locale

private enum class KhataFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    COMPLETED("Completed"),
    DUE_ONLY("Advance / Due")
}

@Composable
fun CustomerKhataScreen(
    shopName: String,
    isGuestMode: Boolean,
    customers: List<CustomerEntry>,
    expenses: List<ExpenseEntry>,
    onBackHome: () -> Unit,
    onSaveCustomer: (
        existingId: String?,
        tokenNo: Int,
        name: String,
        phone: String,
        serviceName: String,
        serviceCategory: ServiceCategory,
        totalCharge: Double,
        paidAmount: Double,
        status: CustomerStatus,
        docStatus: DocStatus,
        deliveryMode: DeliveryMode,
        notes: String
    ) -> Unit,
    onMarkPaid: (CustomerEntry) -> Unit,
    onToggleDocs: (CustomerEntry) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onSendToAutoFill: (CustomerEntry) -> Unit,
    onAddExpense: (String, String, Double) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onLoadSampleData: () -> Unit,
    onResetDemoData: () -> Unit,
    onRequestSignIn: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackHome)
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(KhataFilter.ALL) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<CustomerEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<CustomerEntry?>(null) }
    var waPickerFor by remember { mutableStateOf<CustomerEntry?>(null) }
    var showExpenseSection by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }

    val kpis = remember(customers, expenses) { CafeSathiViewModel.computeKpis(customers, expenses) }

    val filtered = remember(customers, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        customers.filter { entry ->
            val filterMatch = when (activeFilter) {
                KhataFilter.ALL -> true
                KhataFilter.PENDING -> !entry.completedFlag
                KhataFilter.COMPLETED -> entry.completedFlag
                KhataFilter.DUE_ONLY -> entry.dueAmount > 0.0
            }
            val queryMatch = q.isEmpty() ||
                entry.name.lowercase().contains(q) ||
                entry.phone.contains(q) ||
                entry.serviceName.lowercase().contains(q) ||
                entry.serviceCategory.lowercase().contains(q) ||
                "#${entry.tokenNo}".contains(q)
            filterMatch && queryMatch
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Khata & Queue (খাতা)",
                subtitle = if (isGuestMode) "Local Demo Mode • tokens, expenses & CSV" else "Cloud-synced tokens, docs, expenses & CSV",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = {
                                if (customers.isEmpty()) {
                                    onMessage("No records to export yet")
                                    return@IconButton
                                }
                                val csv = PdfAndPrintToolkit.buildCustomersCsv(customers)
                                runCatching {
                                    PdfAndPrintToolkit.shareFile(
                                        context,
                                        csv.toByteArray(Charsets.UTF_8),
                                        "cafesathi_khata.csv",
                                        "text/csv",
                                        "Export Khata CSV"
                                    )
                                }.onFailure { onMessage("CSV export failed") }
                            },
                            modifier = Modifier.testTag("khata_export_csv_btn")
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = "Export CSV", tint = MaterialTheme.colorScheme.primary)
                        }
                        Button(
                            onClick = {
                                editingEntry = null
                                showFormDialog = true
                            },
                            modifier = Modifier.testTag("khata_add_btn"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
            )
        }

        // Guest / Demo Mode Controls Banner (non-blocking)
        if (isGuestMode) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandBlueContainer.copy(alpha = 0.65f)),
                    border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CloudOff, null, tint = BrandBlue, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Local Storage Mode (Offline Ready)", style = MaterialTheme.typography.labelLarge, color = BrandBlue)
                                Text(
                                    "All Khata tickets, expenses & tools work privately on this device.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onLoadSampleData,
                                modifier = Modifier.height(48.dp).testTag("khata_load_sample_btn"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Load Sample Cafe Data", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onResetDemoData,
                                modifier = Modifier.height(48.dp).testTag("khata_reset_demo_btn"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset Demo", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // 4 KPI Cards (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KhataKpiTile("Customers", "${kpis.totalCustomers}", Icons.Rounded.Groups, BrandBlueContainer, BrandBlue, Modifier.weight(1f))
                    KhataKpiTile("Today Paid", "₹${ImageProcessor.formatMoney(kpis.todayCollection)}", Icons.Rounded.AccountBalanceWallet, EmeraldContainer, EmeraldOnContainer, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KhataKpiTile(
                        "Pending Due",
                        "₹${ImageProcessor.formatMoney(kpis.totalPendingDue)}",
                        Icons.Rounded.PendingActions,
                        if (kpis.totalPendingDue > 0) RoseContainer else MaterialTheme.colorScheme.surfaceVariant,
                        if (kpis.totalPendingDue > 0) RoseOnContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        Modifier.weight(1f)
                    )
                    KhataKpiTile(
                        "Today Profit",
                        "₹${ImageProcessor.formatMoney(kpis.todayProfit)}",
                        Icons.Rounded.TrendingUp,
                        if (kpis.todayProfit >= 0) EmeraldContainer else AmberContainer,
                        if (kpis.todayProfit >= 0) EmeraldOnContainer else AmberOnContainer,
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // Daily Expense Tracker toggle card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showExpenseSection = !showExpenseSection }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.ReceiptLong, null, tint = AmberOnContainer, modifier = Modifier.size(18.dp))
                            Text(
                                "Daily Expenses: ₹${ImageProcessor.formatMoney(kpis.todayExpense)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")
                            )
                        }
                        TextButton(onClick = { showAddExpenseDialog = true }) {
                            Text("+ Log Expense")
                        }
                    }
                    AnimatedVisibility(visible = showExpenseSection) {
                        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            if (expenses.isEmpty()) {
                                Text("No expenses logged yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                expenses.take(6).forEach { exp ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(exp.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                                            Text(exp.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text("₹${ImageProcessor.formatMoney(exp.amount)}", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = RoseOnContainer)
                                        IconButton(onClick = { onDeleteExpense(exp.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", tint = RoseDanger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search & Filter chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth().testTag("khata_search_input"),
                    placeholder = { Text("Search token #, name, phone, service…") },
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

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KhataFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = filter == activeFilter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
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
                            if (customers.isEmpty()) "No Customer Tickets Yet" else "No matching records",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Tap Add to issue a queue token, track docs & send WhatsApp updates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id.ifBlank { "${it.tokenNo}_${it.name}" } }) { entry ->
                KhataTicketCard(
                    entry = entry,
                    onMarkPaid = { onMarkPaid(entry) },
                    onToggleDocs = { onToggleDocs(entry) },
                    onEdit = {
                        editingEntry = entry
                        showFormDialog = true
                    },
                    onDelete = { pendingDelete = entry },
                    onSendToAutoFill = { onSendToAutoFill(entry) },
                    onOpenWhatsApp = { waPickerFor = entry }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }

    // 4-Template WhatsApp Picker Dialog
    waPickerFor?.let { entry ->
        AlertDialog(
            onDismissRequest = { waPickerFor = null },
            title = { Text("Send WhatsApp Update") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Token #${entry.tokenNo} • ${entry.name} (${entry.serviceName})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WhatsAppTemplate.entries.forEach { tmpl ->
                        Button(
                            onClick = {
                                val ok = ImageProcessor.openWhatsAppUpdate(
                                    context = context,
                                    phoneRaw = entry.phone,
                                    customerName = entry.name,
                                    serviceName = entry.serviceName,
                                    status = entry.status,
                                    dueAmount = entry.dueAmount,
                                    tokenNo = entry.tokenNo,
                                    template = tmpl,
                                    shopName = shopName
                                )
                                waPickerFor = null
                                if (!ok) onMessage("Enter a valid 10-digit Indian phone number")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tmpl.label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { waPickerFor = null }) { Text("Close") }
            }
        )
    }

    if (showFormDialog) {
        val nextTok = remember(customers) { (customers.maxOfOrNull { it.tokenNo } ?: 0) + 1 }
        KhataEntryDialog(
            existing = editingEntry,
            defaultToken = nextTok,
            onDismiss = { showFormDialog = false },
            onSubmit = { tok, name, phone, svc, cat, total, paid, status, docs, delivery, notes ->
                onSaveCustomer(editingEntry?.id, tok, name, phone, svc, cat, total, paid, status, docs, delivery, notes)
                showFormDialog = false
            }
        )
    }

    if (showAddExpenseDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Paper & Ink") }
        var amountStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddExpenseDialog = false },
            title = { Text("Log Daily Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description *") }, singleLine = true)
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Paper & Ink", "Electricity", "Internet", "Rent", "Other").forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountStr.toDoubleOrNull() ?: 0.0
                        if (title.isNotBlank() && amt > 0.0) {
                            onAddExpense(title, category, amt)
                            showAddExpenseDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddExpenseDialog = false }) { Text("Cancel") } }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Token #${target.tokenNo}?") },
            text = { Text("Remove ${target.name} (${target.serviceName}) from ${if (isGuestMode) "local Khata" else "cloud Khata"}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomer(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseDanger)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun KhataKpiTile(label: String, value: String, icon: ImageVector, bg: Color, tint: Color, modifier: Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
            }
            Column {
                Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KhataTicketCard(
    entry: CustomerEntry,
    onMarkPaid: () -> Unit,
    onToggleDocs: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSendToAutoFill: () -> Unit,
    onOpenWhatsApp: () -> Unit
) {
    val dateStr = remember(entry.createdAt) {
        entry.createdAt?.toDate()?.let {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
        } ?: "Just now"
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("khata_ticket_${entry.tokenNo}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            "#${entry.tokenNo}",
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(entry.name, style = MaterialTheme.typography.titleMedium)
                        Text(entry.serviceName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.primary)
                        Text("${entry.phone.ifBlank { "No phone" }} • $dateStr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                StatusPill(
                    entry.status,
                    if (entry.completedFlag) EmeraldContainer else AmberContainer,
                    if (entry.completedFlag) EmeraldOnContainer else AmberOnContainer
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusPill(entry.serviceCategory, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                StatusPill(
                    "Docs: ${entry.docStatus}",
                    if (entry.docsCollectedFlag) EmeraldContainer else AmberContainer,
                    if (entry.docsCollectedFlag) EmeraldOnContainer else AmberOnContainer,
                    modifier = Modifier.clickable(onClick = onToggleDocs)
                )
                StatusPill(entry.deliveryMode, BrandBlueContainer.copy(alpha = 0.7f), BrandBlue)
            }

            if (entry.notes.isNotBlank()) {
                Text("Note: ${entry.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    MoneyMini("Total", "₹${ImageProcessor.formatMoney(entry.totalCharge)}", MaterialTheme.colorScheme.onSurface)
                    MoneyMini("Paid", "₹${ImageProcessor.formatMoney(entry.paidAmount)}", EmeraldOnContainer)
                    MoneyMini("Due", "₹${ImageProcessor.formatMoney(entry.dueAmount)}", if (entry.dueAmount > 0) RoseOnContainer else EmeraldOnContainer)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onOpenWhatsApp,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                }
                if (entry.dueAmount > 0 || !entry.completedFlag) {
                    OutlinedButton(onClick = onMarkPaid, modifier = Modifier.height(48.dp), shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldOnContainer, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paid", style = MaterialTheme.typography.labelMedium)
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ticket", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ticket", tint = RoseDanger, modifier = Modifier.size(20.dp))
                }
            }

            OutlinedButton(
                onClick = onSendToAutoFill,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("khata_send_autofill_${entry.tokenNo}"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.AutoFixHigh, null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send to Auto-Fill", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun MoneyMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = color)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KhataEntryDialog(
    existing: CustomerEntry?,
    defaultToken: Int,
    onDismiss: () -> Unit,
    onSubmit: (
        tokenNo: Int,
        name: String,
        phone: String,
        service: String,
        category: ServiceCategory,
        total: Double,
        paid: Double,
        status: CustomerStatus,
        docStatus: DocStatus,
        deliveryMode: DeliveryMode,
        notes: String
    ) -> Unit
) {
    var tokenText by remember { mutableStateOf((existing?.tokenNo ?: defaultToken).toString()) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var service by remember { mutableStateOf(existing?.serviceName ?: "") }
    var category by remember {
        mutableStateOf(ServiceCategory.entries.firstOrNull { it.displayName == existing?.serviceCategory } ?: ServiceCategory.EXAM)
    }
    var totalText by remember { mutableStateOf(existing?.totalCharge?.let { ImageProcessor.formatMoney(it) } ?: "") }
    var paidText by remember { mutableStateOf(existing?.paidAmount?.let { ImageProcessor.formatMoney(it) } ?: "") }
    var status by remember { mutableStateOf(if (existing?.completedFlag == true) CustomerStatus.COMPLETED else CustomerStatus.PENDING) }
    var docStatus by remember { mutableStateOf(if (existing?.docsCollectedFlag == true) DocStatus.COLLECTED else DocStatus.PENDING) }
    var deliveryMode by remember {
        mutableStateOf(if (existing?.deliveryMode == DeliveryMode.WHATSAPP_PDF.displayName) DeliveryMode.WHATSAPP_PDF else DeliveryMode.PICKUP)
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    val totalVal = totalText.toDoubleOrNull() ?: 0.0
    val paidVal = paidText.toDoubleOrNull() ?: 0.0
    val dueVal = (totalVal - paidVal).coerceAtLeast(0.0)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (existing == null) "New Khata Ticket" else "Edit Ticket", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tokenText,
                        onValueChange = { tokenText = it.filter(Char::isDigit).take(5) },
                        modifier = Modifier.width(88.dp),
                        label = { Text("Token #") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.weight(1f).testTag("khata_input_name"),
                        label = { Text("Customer Name *") },
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(10) },
                    modifier = Modifier.fillMaxWidth().testTag("khata_input_phone"),
                    label = { Text("WhatsApp Phone (10 digits)") },
                    prefix = { Text("+91 ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )

                OutlinedTextField(
                    value = service,
                    onValueChange = { service = it },
                    modifier = Modifier.fillMaxWidth().testTag("khata_input_service"),
                    label = { Text("Service / Form Name *") },
                    singleLine = true
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ServiceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = totalText,
                        onValueChange = { totalText = it.filter { c -> c.isDigit() || c == '.' } },
                        modifier = Modifier.weight(1f),
                        label = { Text("Total (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { input ->
                            paidText = input.filter { c -> c.isDigit() || c == '.' }
                            if (totalVal > 0 && (paidText.toDoubleOrNull() ?: 0.0) >= totalVal) {
                                status = CustomerStatus.COMPLETED
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("Paid (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (dueVal > 0) RoseContainer.copy(alpha = 0.7f) else EmeraldContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Due Amount", style = MaterialTheme.typography.labelMedium)
                        Text("₹${ImageProcessor.formatMoney(dueVal)}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CustomerStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.displayName) })
                    }
                    DocStatus.entries.forEach { ds ->
                        FilterChip(selected = docStatus == ds, onClick = { docStatus = ds }, label = { Text("Docs: ${ds.displayName}") })
                    }
                    DeliveryMode.entries.forEach { dm ->
                        FilterChip(selected = deliveryMode == dm, onClick = { deliveryMode = dm }, label = { Text(dm.displayName) })
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Notes (optional)") },
                    singleLine = true
                )

                Button(
                    onClick = {
                        onSubmit(
                            tokenText.toIntOrNull() ?: defaultToken,
                            name, phone, service, category, totalVal, paidVal,
                            status, docStatus, deliveryMode, notes
                        )
                    },
                    enabled = name.isNotBlank() && service.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("khata_save_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (existing == null) "Save Ticket" else "Update Ticket")
                }
            }
        }
    }
}
