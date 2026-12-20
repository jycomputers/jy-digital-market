package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FirebaseEnvironment
import com.example.core.MarketplaceConstants
import com.example.core.filterReceipts
import com.example.core.formatNaira
import com.example.core.formatTimestamp
import com.example.model.NotificationRecord
import com.example.model.ReceiptRecord
import com.example.model.ReceiptType
import com.example.model.SupportTicket
import com.example.model.TicketCategory
import com.example.model.UserAccount
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JYBrandMark
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColors
import com.example.util.PairedPrinter
import com.example.util.ReceiptPdfGenerator
import com.example.util.ThermalPaperWidth
import com.example.util.ThermalPrinterManager
import kotlinx.coroutines.launch

@Composable
fun ReceiptsScreen(
    receipts: List<ReceiptRecord>,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) BackHandler(onBack = onBack)
    var selectedReceipt by remember { mutableStateOf<ReceiptRecord?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("ALL") }

    val filteredReceipts = remember(receipts, searchQuery, selectedType) {
        filterReceipts(receipts, searchQuery, selectedType)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Digital & Printable Receipts (${filteredReceipts.size})")
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search receipt #, order ref, business...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search receipts") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("receipts_search_input")
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "ALL") {
                    FilterChip(
                        selected = selectedType == "ALL",
                        onClick = { selectedType = "ALL" },
                        label = { Text("All") }
                    )
                }
                items(ReceiptType.entries, key = { it.name }) { type ->
                    FilterChip(
                        selected = selectedType == type.name,
                        onClick = { selectedType = type.name },
                        label = { Text(type.label.removeSuffix(" Receipt")) }
                    )
                }
            }
        }
        if (filteredReceipts.isEmpty()) {
            val hasFilter = searchQuery.isNotBlank() || selectedType != "ALL"
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = if (hasFilter) "No matching receipts" else "No receipts generated yet",
                        description = if (hasFilter) {
                            "Clear your receipt search or type filter to see all saved receipts."
                        } else {
                            "Verified purchases, seller sales, and completed deliveries automatically generate PDF and thermal receipts."
                        }
                    )
                    if (hasFilter) {
                        OutlinedButton(
                            onClick = {
                                searchQuery = ""
                                selectedType = "ALL"
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Reset Filters")
                        }
                    }
                }
            }
        } else {
            items(filteredReceipts, key = { it.id }) { receipt ->
                val (bg, fg) = statusColors(receipt.paymentStatus)
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { selectedReceipt = receipt },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(receipt.receiptNumber, fontWeight = FontWeight.Bold)
                            StatusPill(ReceiptType.from(receipt.receiptType).label, bg, fg)
                        }
                        Text("Order: ${receipt.orderRef} • ${receipt.businessName}", style = MaterialTheme.typography.bodySmall)
                        Text("Total: ${formatNaira(receipt.totalPaidNaira)} • ${receipt.issuedAtText}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text("Tap to preview, download PDF, print A4, or print 58mm/80mm Bluetooth thermal receipt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (selectedReceipt != null) {
        ReceiptDetailAndPrintDialog(
            receipt = selectedReceipt!!,
            onDismiss = { selectedReceipt = null }
        )
    }
}

@Composable
private fun ReceiptDetailAndPrintDialog(
    receipt: ReceiptRecord,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var showPrinterPicker by remember { mutableStateOf<ThermalPaperWidth?>(null) }
    var pairedPrinters by remember { mutableStateOf<List<PairedPrinter>>(emptyList()) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val res = ThermalPrinterManager.getPairedPrinters(context)
            res.onSuccess { pairedPrinters = it }
            res.onFailure { statusFeedback = it.message }
        } else {
            statusFeedback = "Bluetooth permission is required for 58mm / 80mm thermal printing."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ReceiptType.from(receipt.receiptType).label, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = ThermalPrinterManager.formatEscPosText(receipt, ThermalPaperWidth.MM_58),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall
                )
                if (!statusFeedback.isNullOrBlank()) {
                    Text(statusFeedback!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            ReceiptPdfGenerator.generateReceiptPdf(context, receipt).fold(
                                onSuccess = { file ->
                                    statusFeedback = "Saved PDF: ${file.name}"
                                    ReceiptPdfGenerator.shareFile(context, file, "application/pdf", "Share JY Receipt PDF")
                                },
                                onFailure = { statusFeedback = it.message }
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF/Share")
                    }
                    OutlinedButton(
                        onClick = {
                            ReceiptPdfGenerator.printReceiptA4(context, receipt).fold(
                                onSuccess = { statusFeedback = "Sent to Android A4 Print Service" },
                                onFailure = { statusFeedback = it.message }
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print A4")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ThermalPrinterManager.hasBluetoothConnectPermission(context)) {
                                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                ThermalPrinterManager.getPairedPrinters(context).fold(
                                    onSuccess = {
                                        pairedPrinters = it
                                        showPrinterPicker = ThermalPaperWidth.MM_58
                                    },
                                    onFailure = { statusFeedback = it.message }
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("58mm BT")
                    }
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ThermalPrinterManager.hasBluetoothConnectPermission(context)) {
                                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                ThermalPrinterManager.getPairedPrinters(context).fold(
                                    onSuccess = {
                                        pairedPrinters = it
                                        showPrinterPicker = ThermalPaperWidth.MM_80
                                    },
                                    onFailure = { statusFeedback = it.message }
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("80mm BT")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    if (showPrinterPicker != null) {
        val width = showPrinterPicker!!
        AlertDialog(
            onDismissRequest = { showPrinterPicker = null },
            title = { Text("Select Paired ${width.label} Printer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pairedPrinters.isEmpty()) {
                        Text("No paired Bluetooth printers found. Pair your thermal printer in Android Bluetooth Settings first.")
                    } else {
                        pairedPrinters.forEach { printer ->
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val res = ThermalPrinterManager.printOverBluetooth(context, printer, receipt, width)
                                        statusFeedback = res.fold(
                                            onSuccess = { "Printed to ${printer.name} (${width.label})" },
                                            onFailure = { it.message ?: "Thermal print error" }
                                        )
                                        showPrinterPicker = null
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("${printer.name} (${printer.address})")
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showPrinterPicker = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<NotificationRecord>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<String>) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var filterUnreadOnly by remember { mutableStateOf(false) }
    val unreadIds = remember(notifications) { notifications.filter { !it.read }.map { it.id } }
    val displayed = remember(notifications, filterUnreadOnly) {
        if (filterUnreadOnly) notifications.filter { !it.read } else notifications
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    JYBrandMark(size = 36.dp, subtitle = "Verified Alerts & Order Updates")
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(title = "Notifications (${unreadIds.size} unread)")
                if (unreadIds.isNotEmpty()) {
                    TextButton(
                        onClick = { onMarkAllRead(unreadIds) },
                        modifier = Modifier.height(48.dp).testTag("mark_all_notifications_read")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mark all read")
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !filterUnreadOnly,
                    onClick = { filterUnreadOnly = false },
                    label = { Text("All (${notifications.size})") }
                )
                FilterChip(
                    selected = filterUnreadOnly,
                    onClick = { filterUnreadOnly = true },
                    label = { Text("Unread (${unreadIds.size})") }
                )
            }
        }
        if (displayed.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.NotificationsNone,
                    title = if (filterUnreadOnly) "All caught up" else "No notifications yet",
                    description = if (filterUnreadOnly) {
                        "Every notification in your inbox has been read."
                    } else {
                        "Order updates, payment confirmations, account approvals, and delivery alerts appear here."
                    }
                )
            }
        } else {
            items(displayed, key = { it.id }) { notif ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { if (!notif.read) onMarkRead(notif.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(notif.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (!notif.read) {
                                StatusPill("NEW", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                        if (notif.type.isNotBlank()) {
                            Text(
                                text = notif.type.replace("_", " "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(notif.body, style = MaterialTheme.typography.bodySmall)
                        Text(formatTimestamp(notif.createdAt), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun SupportTicketsScreen(
    account: UserAccount,
    tickets: List<SupportTicket>,
    onSubmitTicket: (String, String, TicketCategory, String, String, String, Boolean) -> Unit,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) BackHandler(onBack = onBack)
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Support & Disputes (${tickets.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Button(onClick = { showCreate = true }, modifier = Modifier.height(48.dp).testTag("new_support_ticket_button")) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("New Ticket")
                }
            }
        }
        if (tickets.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.SupportAgent,
                    title = "Need help with an order or delivery?",
                    description = "Submit a complaint, refund request, or feedback directly to platform administration."
                )
            }
        } else {
            items(tickets, key = { it.id }) { ticket ->
                val (bg, fg) = statusColors(ticket.status)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ticket.subject, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(ticket.status, bg, fg)
                        }
                        Text("Category: ${TicketCategory.from(ticket.category).label} • Ref: ${ticket.orderRef}", style = MaterialTheme.typography.labelSmall)
                        Text(ticket.description, style = MaterialTheme.typography.bodySmall)
                        if (!ticket.adminResponse.isNullOrBlank()) {
                            HorizontalDivider()
                            Text("Admin Response: ${ticket.adminResponse}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var category by remember { mutableStateOf(TicketCategory.DELIVERY_ISSUE) }
        var orderRef by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var requestRefund by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Submit Support Ticket") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelectorField(
                        label = "Issue Category",
                        selectedValue = category.label,
                        options = TicketCategory.entries.map { it.label },
                        onOptionSelected = { label -> category = TicketCategory.entries.first { it.label == label } }
                    )
                    OutlinedTextField(value = orderRef, onValueChange = { orderRef = it }, label = { Text("Order Ref (Optional)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description *") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = requestRefund, onCheckedChange = { requestRefund = it })
                        Text("Request Order Refund Review")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitTicket(account.fullName, account.role, category, orderRef, subject, description, requestRefund)
                        showCreate = false
                    },
                    enabled = subject.trim().length >= 3 && description.trim().length >= 5,
                    modifier = Modifier.height(48.dp)
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ProfileAndSettingsScreen(
    account: UserAccount,
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    onUpdateProfile: (String, String, String, String, String, String) -> Unit,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by remember(account) { mutableStateOf(account.fullName) }
    var phone by remember(account) { mutableStateOf(account.phone) }
    var business by remember(account) { mutableStateOf(account.shopOrBusinessName) }
    var address by remember(account) { mutableStateOf(account.address) }
    var state by remember(account) { mutableStateOf(account.state) }
    var lga by remember(account) { mutableStateOf(account.lga) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    JYBrandMark(
                        size = 82.dp,
                        useFullLogo = true,
                        subtitle = "${account.role} • ${account.approvalStatus}",
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(account.email, style = MaterialTheme.typography.bodyMedium)
                    }
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = business, onValueChange = { business = it }, label = { Text("Shop / Business Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                    DropdownSelectorField("State", state.ifBlank { "Lagos" }, MarketplaceConstants.NIGERIAN_STATES, { state = it })
                    OutlinedTextField(value = lga, onValueChange = { lga = it }, label = { Text("LGA") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onUpdateProfile(fullName, phone, business, address, state, lga) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save Profile Changes") }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DarkMode, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text("Dark Appearance", fontWeight = FontWeight.SemiBold)
                        }
                        Switch(checked = isDarkTheme, onCheckedChange = onToggleDarkTheme)
                    }
                    OutlinedButton(onClick = onOpenSupport, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Customer Support & Disputes")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            val context = LocalContext.current
            val diagnostics = remember(context) { FirebaseEnvironment.diagnostics(context) }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Firebase & Service Environment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Project: ${diagnostics.projectId} (#${diagnostics.projectNumber})", style = MaterialTheme.typography.bodySmall)
                    Text("Firestore DB: ${diagnostics.databaseId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (diagnostics.isEmulatorMode) "Connection: Local Firebase Emulator (Debug)" else "Connection: Firebase Spark Plan Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Auth, Firestore catalogue/orders/receipts, PDF/A4/BT printing & in-app notifications operate without Blaze. Gateway checkout, webhooks & FCM server pushes require Blaze Cloud Functions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
