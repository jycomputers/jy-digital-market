package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FirebaseEnvironment
import com.example.core.MarketplaceConstants
import com.example.core.formatNaira
import com.example.core.formatTimestamp
import com.example.data.RefundInput
import com.example.data.validateRefundInput
import com.example.model.AdminSettings
import com.example.model.AdvertisementRecord
import com.example.model.ApprovalStatus
import com.example.model.AuditLog
import com.example.model.Category
import com.example.model.CommissionRecord
import com.example.model.Delivery
import com.example.model.DeliveryStatus
import com.example.model.DriverProfile
import com.example.model.ExpenseRecord
import com.example.model.FinancialPeriod
import com.example.model.MarketPrice
import com.example.model.Order
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.RefundRecord
import com.example.model.SellerProfile
import com.example.model.SettlementRecord
import com.example.model.SubscriptionRecord
import com.example.model.SupportTicket
import com.example.model.UserAccount
import com.example.model.UserRole
import com.example.ui.components.BrandHeroBanner
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColors
import com.example.util.ReceiptPdfGenerator
import com.example.viewmodel.AdminViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDashboardTab(
    adminViewModel: AdminViewModel,
    users: List<UserAccount>,
    orders: List<Order>,
    deliveries: List<Delivery>,
    categories: List<Category>,
    commissions: List<CommissionRecord>,
    subscriptions: List<SubscriptionRecord>,
    advertisements: List<AdvertisementRecord>,
    settings: AdminSettings,
    onNavigateTab: (Int) -> Unit
) {
    val pendingApprovals = users.count { it.approvalEnum() == ApprovalStatus.PENDING }
    val paidOrders = orders.filter { it.paymentStatus == PaymentStatus.PAID.name }
    val gmv = paidOrders.sumOf { it.goodsSubtotalNaira }
    val totalComm = commissions.sumOf { it.commissionAmountNaira } +
        deliveries.filter { it.statusEnum() == DeliveryStatus.DELIVERED }.sumOf { it.platformDeliveryCommissionNaira }
    val subRev = subscriptions.filter { it.status == "ACTIVE" }.sumOf { it.priceNaira }
    val adRev = advertisements.filter { it.status == "ACTIVE" }.sumOf { it.priceNaira }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BrandHeroBanner(
                title = "Platform Administrator Console",
                subtitle = "Exclusive owner control (${MarketplaceConstants.AUTHORIZED_ADMIN_EMAIL}) • Currency: ₦",
                badgeText = "VERIFIED OWNER ACCESS"
            )
        }

        if (categories.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("First-Time Setup Required", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Initialize the 11 standard Nigerian wholesale categories and default platform pricing (2% commission, ₦5,000 delivery).", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    adminViewModel.seedDefaultCategories()
                                    adminViewModel.saveSettings(settings)
                                },
                                modifier = Modifier.height(48.dp).testTag("admin_seed_defaults_button")
                            ) {
                                Text("Initialize Categories & Config")
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricKpiCard(
                    title = "Registered Users",
                    value = "${users.size}",
                    icon = Icons.Default.Group,
                    subtitle = "$pendingApprovals pending approvals",
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Paid GMV",
                    value = formatNaira(gmv),
                    icon = Icons.Default.MonetizationOn,
                    subtitle = "${paidOrders.size} paid orders",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricKpiCard(
                    title = "Platform Commissions",
                    value = formatNaira(totalComm),
                    icon = Icons.Default.AccountBalance,
                    subtitle = "Subs + Ads: ${formatNaira(subRev + adRev)}",
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Deliveries",
                    value = "${deliveries.size}",
                    icon = Icons.Default.LocalShipping,
                    subtitle = "${deliveries.count { it.statusEnum() == DeliveryStatus.UNASSIGNED }} unassigned",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionHeader(title = "Quick Administrative Actions")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onNavigateTab(1) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Users ($pendingApprovals)")
                    }
                    OutlinedButton(onClick = { onNavigateTab(2) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Catalog & Prices")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onNavigateTab(3) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Orders & Dispatch")
                    }
                    OutlinedButton(onClick = { onNavigateTab(4) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Finance & Reports")
                    }
                }
            }
        }
    }
}

@Composable
fun AdminUsersTab(
    users: List<UserAccount>,
    sellers: List<SellerProfile>,
    drivers: List<DriverProfile>,
    onUpdateStatus: (String, UserRole, ApprovalStatus, String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf("ALL") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search users, stores, emails, phones") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "BUYER", "SELLER", "DRIVER").forEach { r ->
                    item {
                        FilterChip(selected = roleFilter == r, onClick = { roleFilter = r }, label = { Text(r) })
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "PENDING", "APPROVED", "SUSPENDED", "REJECTED").forEach { s ->
                    item {
                        FilterChip(selected = statusFilter == s, onClick = { statusFilter = s }, label = { Text(s) })
                    }
                }
            }
        }

        val filtered = users.filter { u ->
            val matchSearch = search.isBlank() ||
                u.fullName.contains(search, ignoreCase = true) ||
                u.email.contains(search, ignoreCase = true) ||
                u.shopOrBusinessName.contains(search, ignoreCase = true)
            val matchRole = roleFilter == "ALL" || u.role == roleFilter
            val matchStatus = statusFilter == "ALL" || u.approvalStatus == statusFilter
            matchSearch && matchRole && matchStatus && u.roleEnum() != UserRole.ADMIN
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Group,
                    title = "No matching marketplace users",
                    description = "Registered buyers, sellers, and delivery drivers appear here for verification and account control."
                )
            }
        } else {
            items(filtered, key = { it.id }) { user ->
                val (bg, fg) = statusColors(user.approvalStatus)
                val sellerInfo = sellers.firstOrNull { it.userId == user.userId }
                val driverInfo = drivers.firstOrNull { it.userId == user.userId }
                val role = user.roleEnum()

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${user.role} • ${user.shopOrBusinessName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                            StatusPill(user.approvalStatus, bg, fg)
                        }
                        Text("${user.email} • ${user.phone}", style = MaterialTheme.typography.bodySmall)
                        Text("${user.address}, ${user.lga}, ${user.state}", style = MaterialTheme.typography.bodySmall)
                        if (sellerInfo != null) {
                            Text("Business ID: ${sellerInfo.businessIdInfo} • Market: ${sellerInfo.marketLocation}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (driverInfo != null) {
                            Text("Vehicle: ${driverInfo.vehicleType} (${driverInfo.vehiclePlateNumber}) • ID: ${driverInfo.idDocumentInfo}", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (user.approvalEnum() != ApprovalStatus.APPROVED) {
                                Button(
                                    onClick = { onUpdateStatus(user.userId, role, ApprovalStatus.APPROVED, "Verified by Administrator") },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Approve") }
                            }
                            if (user.approvalEnum() == ApprovalStatus.PENDING) {
                                OutlinedButton(
                                    onClick = { onUpdateStatus(user.userId, role, ApprovalStatus.REJECTED, "Verification rejected") },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Reject") }
                            }
                            if (user.approvalEnum() == ApprovalStatus.APPROVED) {
                                OutlinedButton(
                                    onClick = { onUpdateStatus(user.userId, role, ApprovalStatus.SUSPENDED, "Suspended by Administrator") },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Suspend") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCatalogTab(
    categories: List<Category>,
    products: List<Product>,
    marketPrices: List<MarketPrice>,
    onSeedCategories: () -> Unit,
    onCreateCategory: (String, String) -> Unit,
    onApproveProductPrice: (Product, Boolean, Boolean) -> Unit,
    onUpsertMarketPrice: (String?, String, String, String, String, Double, Double, Double, Double, String, String?) -> Unit
) {
    var showNewCatDialog by remember { mutableStateOf(false) }
    var showMarketPriceDialog by remember { mutableStateOf(false) }
    var editingPrice by remember { mutableStateOf<MarketPrice?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(title = "Categories (${categories.size})", actionText = "New Category", onActionClick = { showNewCatDialog = true })
            if (categories.isEmpty()) {
                Button(onClick = onSeedCategories, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Default.Category, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Seed 11 Default Wholesale Categories")
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(selected = true, onClick = {}, label = { Text(cat.name) })
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Central Market Prices (${marketPrices.size})", actionText = "Add Price", onActionClick = {
                editingPrice = null
                showMarketPriceDialog = true
            })
        }
        if (marketPrices.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.MonetizationOn,
                    title = "No official market prices published",
                    description = "Publish official benchmark prices for rice, vegetable oil, beverages, and staples."
                )
            }
        } else {
            items(marketPrices, key = { it.id }) { mp ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${mp.productName} (${mp.unit})", fontWeight = FontWeight.Bold)
                            Text("Official: ${formatNaira(mp.officialPriceNaira)} • Range: ${formatNaira(mp.minIndicativePriceNaira)}-${formatNaira(mp.maxIndicativePriceNaira)}", style = MaterialTheme.typography.bodySmall)
                            Text("Effective: ${mp.effectiveDateText}", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = {
                            editingPrice = mp
                            showMarketPriceDialog = true
                        }) { Text("Edit") }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Seller Product Approvals (${products.size})")
        }
        items(products, key = { it.id }) { prod ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${prod.name} (${prod.storeName})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(formatNaira(prod.wholesalePriceNaira), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    if (prod.priceApprovalStatus == "PENDING_REVIEW" && prod.proposedPriceNaira != null) {
                        Text("Proposed Price Change: ${formatNaira(prod.proposedPriceNaira)}", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (prod.priceApprovalStatus == "PENDING_REVIEW" && prod.proposedPriceNaira != null) {
                            Button(
                                onClick = { onApproveProductPrice(prod, true, prod.featured) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Approve New Price") }
                        }
                        OutlinedButton(
                            onClick = { onApproveProductPrice(prod, false, !prod.featured) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(if (prod.featured) "Unfeature" else "Feature Product") }
                    }
                }
            }
        }
    }

    if (showNewCatDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCatDialog = false },
            title = { Text("Create Product Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.trim().length >= 2 && desc.trim().length >= 2) {
                        onCreateCategory(name, desc)
                        showNewCatDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewCatDialog = false }) { Text("Cancel") } }
        )
    }

    if (showMarketPriceDialog) {
        val existing = editingPrice
        val catList = if (categories.isNotEmpty()) categories.map { it.id to it.name } else MarketplaceConstants.DEFAULT_CATEGORIES.map { it.first to it.second }
        var selectedCat by remember(existing) {
            mutableStateOf(catList.firstOrNull { it.first == existing?.categoryId } ?: catList.first())
        }
        var name by remember(existing) { mutableStateOf(existing?.productName.orEmpty()) }
        var unit by remember(existing) { mutableStateOf(existing?.unit ?: "50kg Bag") }
        var official by remember(existing) { mutableStateOf(existing?.officialPriceNaira?.toLong()?.toString().orEmpty()) }
        var minP by remember(existing) { mutableStateOf(existing?.minIndicativePriceNaira?.toLong()?.toString().orEmpty()) }
        var maxP by remember(existing) { mutableStateOf(existing?.maxIndicativePriceNaira?.toLong()?.toString().orEmpty()) }
        var prevP by remember(existing) { mutableStateOf(existing?.previousPriceNaira?.toLong()?.toString() ?: "0") }
        var dateText by remember(existing) {
            mutableStateOf(existing?.effectiveDateText ?: SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()))
        }
        var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showMarketPriceDialog = false },
            title = { Text(if (existing == null) "Publish Market Price" else "Edit Market Price") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelectorField(
                        label = "Category",
                        selectedValue = selectedCat.second,
                        options = catList.map { it.second },
                        onOptionSelected = { chosen ->
                            selectedCat = catList.firstOrNull { it.second == chosen } ?: selectedCat
                        }
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Commodity Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = official, onValueChange = { official = it }, label = { Text("Official Price (₦) *") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = minP, onValueChange = { minP = it }, label = { Text("Min ₦") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxP, onValueChange = { maxP = it }, label = { Text("Max ₦") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = prevP, onValueChange = { prevP = it }, label = { Text("Previous Price (₦)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Effective Date") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Market Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                val off = official.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        val mn = minP.toDoubleOrNull() ?: off
                        val mx = (maxP.toDoubleOrNull() ?: off).coerceAtLeast(mn)
                        onUpsertMarketPrice(
                            existing?.id,
                            name,
                            selectedCat.first,
                            selectedCat.second,
                            unit,
                            off,
                            mn,
                            mx,
                            prevP.toDoubleOrNull() ?: 0.0,
                            dateText,
                            notes
                        )
                        showMarketPriceDialog = false
                    },
                    enabled = name.trim().length >= 2 && off > 0.0
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showMarketPriceDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AdminOperationsTab(
    adminViewModel: AdminViewModel,
    orders: List<Order>,
    deliveries: List<Delivery>,
    drivers: List<DriverProfile>,
    subscriptions: List<SubscriptionRecord>,
    advertisements: List<AdvertisementRecord>
) {
    var assignDeliveryTarget by remember { mutableStateOf<Delivery?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(title = "Orders & Payment Verification (${orders.size})")
        }
        if (orders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingBag,
                    title = "No marketplace orders yet",
                    description = "All multi-seller buyer orders appear here for payment auditing and ledger generation."
                )
            }
        } else {
            items(orders, key = { it.id }) { ord ->
                val (pBg, pFg) = statusColors(ord.paymentStatus)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${ord.orderRef} • ${ord.buyerShopName}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(ord.paymentStatus, pBg, pFg)
                        }
                        Text("Total: ${formatNaira(ord.totalAmountNaira)} (${ord.paymentMethod}) • ${ord.sellerIds.size} seller(s)", style = MaterialTheme.typography.bodySmall)
                        if (ord.paymentStatus == PaymentStatus.PENDING.name && ord.orderStatus != "CANCELLED") {
                            Button(
                                onClick = { adminViewModel.verifyOrderPaidAndGenerateLedgers(ord) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Confirm Payment & Generate Ledgers/Receipts")
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Delivery Dispatch & Settlements (${deliveries.size})")
        }
        items(deliveries, key = { it.id }) { del ->
            val (dBg, dFg) = statusColors(del.status)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${del.deliveryRef} (${del.orderRef})", fontWeight = FontWeight.Bold)
                        StatusPill(del.status, dBg, dFg)
                    }
                    Text("Store: ${del.storeName} -> Buyer: ${del.buyerName}", style = MaterialTheme.typography.bodySmall)
                    Text("Driver: ${del.driverName ?: "Unassigned"} • Driver Pay: ${formatNaira(del.driverAllocationNaira)}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (del.statusEnum() == DeliveryStatus.UNASSIGNED) {
                            Button(
                                onClick = { assignDeliveryTarget = del },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Assign Driver") }
                            OutlinedButton(
                                onClick = { adminViewModel.autoAssignAvailableDriver(del) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Auto-Assign") }
                        } else if (del.statusEnum() in listOf(DeliveryStatus.IN_TRANSIT, DeliveryStatus.DELIVERED)) {
                            Button(
                                onClick = { adminViewModel.completeDeliveryAndSettleDriver(del) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Finalize Delivery & Issue Driver Receipt") }
                        }
                    }
                }
            }
        }

        val pendingSubs = subscriptions.filter { it.status == "PENDING_PAYMENT" }
        if (pendingSubs.isNotEmpty()) {
            item { SectionHeader(title = "Pending Seller Subscriptions (${pendingSubs.size})") }
            items(pendingSubs, key = { it.id }) { sub ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sub.storeName} • ${sub.plan}", fontWeight = FontWeight.Bold)
                            Text(formatNaira(sub.priceNaira), style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = { adminViewModel.approveSubscription(sub) }, modifier = Modifier.height(48.dp)) {
                            Text("Activate")
                        }
                    }
                }
            }
        }

        val pendingAds = advertisements.filter { it.status in listOf("PENDING_PAYMENT", "PENDING_APPROVAL") }
        if (pendingAds.isNotEmpty()) {
            item { SectionHeader(title = "Pending Advertisements (${pendingAds.size})") }
            items(pendingAds, key = { it.id }) { ad ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${ad.storeName} • ${ad.adType}", fontWeight = FontWeight.Bold)
                        Text("${ad.targetTitle} (${formatNaira(ad.priceNaira)})", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { adminViewModel.approveAdvertisement(ad, true) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Approve") }
                            OutlinedButton(onClick = { adminViewModel.approveAdvertisement(ad, false) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Reject") }
                        }
                    }
                }
            }
        }
    }

    if (assignDeliveryTarget != null) {
        val target = assignDeliveryTarget!!
        val approvedDrivers = drivers.filter { it.approvalEnum() == ApprovalStatus.APPROVED }
        AlertDialog(
            onDismissRequest = { assignDeliveryTarget = null },
            title = { Text("Assign Driver to ${target.deliveryRef}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (approvedDrivers.isEmpty()) {
                        Text("No approved drivers found. Approve a driver in the Users tab first.")
                    } else {
                        approvedDrivers.forEach { drv ->
                            OutlinedButton(
                                onClick = {
                                    adminViewModel.assignDriver(target, drv)
                                    assignDeliveryTarget = null
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("${drv.fullName} (${drv.vehicleType}) ${if (drv.available) "• Online" else "• Offline"}")
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { assignDeliveryTarget = null }) { Text("Close") } }
        )
    }
}

@Composable
fun AdminFinanceTab(
    adminViewModel: AdminViewModel,
    sellers: List<SellerProfile>,
    orders: List<Order>,
    deliveries: List<Delivery>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionRecord>,
    settlements: List<SettlementRecord>,
    subscriptions: List<SubscriptionRecord>,
    advertisements: List<AdvertisementRecord>,
    refunds: List<RefundRecord>,
    expenses: List<ExpenseRecord>,
    supportTickets: List<SupportTicket>,
    auditLogs: List<AuditLog>,
    settings: AdminSettings,
    initialSubSection: String = "FINANCE"
) {
    val context = LocalContext.current
    var selectedPeriod by remember { mutableStateOf(FinancialPeriod.MONTH) }
    var subSection by remember(initialSubSection) { mutableStateOf(initialSubSection) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var resolvingTicket by remember { mutableStateOf<SupportTicket?>(null) }

    val cutoffSec = remember(selectedPeriod) {
        (System.currentTimeMillis() / 1000L) - (selectedPeriod.days * 86400L)
    }

    val periodOrders = orders.filter { it.paymentStatus == PaymentStatus.PAID.name && (it.createdAt?.seconds ?: Long.MAX_VALUE) >= cutoffSec }
    val gmv = periodOrders.sumOf { it.goodsSubtotalNaira }
    val goodsComm = commissions.filter { (it.createdAt?.seconds ?: Long.MAX_VALUE) >= cutoffSec }.sumOf { it.commissionAmountNaira }
    val deliveryComm = deliveries.filter { it.statusEnum() == DeliveryStatus.DELIVERED && (it.createdAt?.seconds ?: Long.MAX_VALUE) >= cutoffSec }.sumOf { it.platformDeliveryCommissionNaira }
    val subRev = subscriptions.filter { it.status == "ACTIVE" }.sumOf { it.priceNaira }
    val adRev = advertisements.filter { it.status == "ACTIVE" }.sumOf { it.priceNaira }
    val gatewayFees = payments.filter { it.status == "VERIFIED_PAID" }.sumOf { it.gatewayFeeNaira }
    val refundTotal = refunds.sumOf { it.amountNaira }
    val expenseTotal = expenses.sumOf { it.amountNaira }
    val netPlatformIncome = (goodsComm + deliveryComm + subRev + adRev) - (gatewayFees + expenseTotal + refundTotal)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("FINANCE" to "Financials", "SETTLEMENTS" to "Settlements", "SETTINGS" to "Settings", "SUPPORT" to "Disputes", "AUDIT" to "Audit Logs").forEach { (key, label) ->
                    item {
                        FilterChip(selected = subSection == key, onClick = { subSection = key }, label = { Text(label) })
                    }
                }
            }
        }

        when (subSection) {
            "FINANCE" -> {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FinancialPeriod.entries.forEach { p ->
                            item {
                                FilterChip(selected = selectedPeriod == p, onClick = { selectedPeriod = p }, label = { Text(p.label) })
                            }
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Financial Statement (${selectedPeriod.label})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            HorizontalDivider()
                            FinanceLine("Gross Merchandise Volume (GMV)", formatNaira(gmv))
                            FinanceLine("Goods Commissions (2%)", formatNaira(goodsComm))
                            FinanceLine("Delivery Commissions (₦1,000/trip)", formatNaira(deliveryComm))
                            FinanceLine("Subscription Revenue", formatNaira(subRev))
                            FinanceLine("Advertisement Revenue", formatNaira(adRev))
                            FinanceLine("Payment Gateway Charges", "-${formatNaira(gatewayFees)}")
                            FinanceLine("Refunds Issued", "-${formatNaira(refundTotal)}")
                            FinanceLine("Operating Expenses", "-${formatNaira(expenseTotal)}")
                            HorizontalDivider()
                            FinanceLine("Net Platform Income", formatNaira(netPlatformIncome), bold = true)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showExpenseDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Expense")
                        }
                        OutlinedButton(
                            onClick = {
                                val csv = buildString {
                                    appendLine("Metric,Amount_Naira")
                                    appendLine("Period,${selectedPeriod.label}")
                                    appendLine("GMV,$gmv")
                                    appendLine("Goods_Commission,$goodsComm")
                                    appendLine("Delivery_Commission,$deliveryComm")
                                    appendLine("Subscription_Revenue,$subRev")
                                    appendLine("Ad_Revenue,$adRev")
                                    appendLine("Gateway_Charges,$gatewayFees")
                                    appendLine("Refunds,$refundTotal")
                                    appendLine("Expenses,$expenseTotal")
                                    appendLine("Net_Platform_Income,$netPlatformIncome")
                                }
                                ReceiptPdfGenerator.exportFinancialReportCsv(context, "JY_Finance_${selectedPeriod.name}", csv)
                                    .onSuccess { ReceiptPdfGenerator.shareFile(context, it, "text/csv", "Export CSV Financial Report") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                val lines = listOf(
                                    "Reporting Period: ${selectedPeriod.label}",
                                    "Gross Merchandise Volume (GMV): ${formatNaira(gmv)}",
                                    "Goods Commissions: ${formatNaira(goodsComm)}",
                                    "Delivery Commissions: ${formatNaira(deliveryComm)}",
                                    "Subscription Revenue: ${formatNaira(subRev)}",
                                    "Advertisement Revenue: ${formatNaira(adRev)}",
                                    "Gateway Fees: ${formatNaira(gatewayFees)}",
                                    "Refunds: ${formatNaira(refundTotal)}",
                                    "Operating Expenses: ${formatNaira(expenseTotal)}",
                                    "NET PLATFORM INCOME: ${formatNaira(netPlatformIncome)}"
                                )
                                ReceiptPdfGenerator.exportFinancialReportPdf(context, "JY_Finance_${selectedPeriod.name}", "Financial Report", lines)
                                    .onSuccess { ReceiptPdfGenerator.shareFile(context, it, "application/pdf", "Export PDF Financial Report") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                    }
                }
            }

            "SETTLEMENTS" -> {
                if (settlements.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Default.MonetizationOn, "No settlement records", "Seller & driver settlements are created when orders and deliveries complete.")
                    }
                } else {
                    items(settlements, key = { it.id }) { stl ->
                        val (bg, fg) = statusColors(stl.status)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${stl.recipientType}: ${stl.recipientName}", fontWeight = FontWeight.Bold)
                                    StatusPill(stl.status, bg, fg)
                                }
                                Text("Order ${stl.orderRef} • Net Payout: ${formatNaira(stl.netPayoutNaira)}", style = MaterialTheme.typography.bodySmall)
                                if (stl.status != "PAID") {
                                    Button(onClick = { adminViewModel.markSettlementPaid(stl.id) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                        Text("Mark Settlement Paid")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "SETTINGS" -> {
                item {
                    AdminSettingsForm(settings = settings, onSave = { adminViewModel.saveSettings(it) })
                }
                item {
                    val diagnostics = remember(context) { FirebaseEnvironment.diagnostics(context) }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Spark vs Blaze Service Readiness", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Project: ${diagnostics.projectId} • Mode: ${if (diagnostics.isEmulatorMode) "Local Emulator" else "Spark Plan"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Text("Active on Current Plan:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            diagnostics.sparkActiveCapabilities.forEach { cap ->
                                Text("• $cap", style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider()
                            Text("Requires Blaze Upgrade in Production:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            diagnostics.blazeRequiredCapabilities.forEach { cap ->
                                Text("• $cap", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            "SUPPORT" -> {
                if (supportTickets.isEmpty()) {
                    item {
                        EmptyStateCard(Icons.Default.SupportAgent, "No support disputes", "Customer, seller, and driver support tickets appear here.")
                    }
                } else {
                    items(supportTickets, key = { it.id }) { ticket ->
                        val (bg, fg) = statusColors(ticket.status)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(ticket.subject, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    StatusPill(ticket.status, bg, fg)
                                }
                                Text("${ticket.userName} (${ticket.userRole}) • Order: ${ticket.orderRef}", style = MaterialTheme.typography.labelSmall)
                                Text(ticket.description, style = MaterialTheme.typography.bodySmall)
                                if (ticket.status != "RESOLVED") {
                                    Button(onClick = { resolvingTicket = ticket }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                        Text("Resolve Dispute")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "AUDIT" -> {
                items(auditLogs, key = { it.id }) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(log.action, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            Text(log.details, style = MaterialTheme.typography.bodySmall)
                            Text("${log.actorEmail} • ${formatTimestamp(log.createdAt)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showExpenseDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Operations") }
        var amount by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExpenseDialog = false },
            title = { Text("Record Platform Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Expense Title *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (₦) *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                val amt = amount.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        adminViewModel.addExpense(title, category, amt, notes)
                        showExpenseDialog = false
                    },
                    enabled = title.trim().length >= 2 && amt > 0.0
                ) { Text("Record") }
            },
            dismissButton = { TextButton(onClick = { showExpenseDialog = false }) { Text("Cancel") } }
        )
    }

    if (resolvingTicket != null) {
        val ticket = resolvingTicket!!
        val matchedOrder = remember(ticket.orderRef, orders) {
            val trimmed = ticket.orderRef.trim()
            if (trimmed.isBlank()) null
            else orders.firstOrNull {
                it.orderRef.equals(trimmed, ignoreCase = true) || it.id == trimmed
            }
        }
        val candidateSellers = remember(sellers, matchedOrder) {
            val orderSellers = matchedOrder?.sellerIds.orEmpty().toSet()
            val narrowed = if (orderSellers.isNotEmpty()) {
                sellers.filter { it.userId in orderSellers || it.id in orderSellers }
            } else {
                sellers
            }
            narrowed.ifEmpty { sellers }
        }
        var response by remember(ticket.id) { mutableStateOf("") }
        var decision by remember(ticket.id) { mutableStateOf("Resolved by Administrator") }
        var issueRefund by remember(ticket.id) { mutableStateOf(ticket.refundRequested) }
        var selectedSellerLabel by remember(ticket.id, candidateSellers) {
            mutableStateOf(
                if (candidateSellers.size == 1) {
                    val s = candidateSellers.first()
                    "${s.businessName} (${s.userId})"
                } else ""
            )
        }
        var refundOrderRefText by remember(ticket.id) { mutableStateOf(ticket.orderRef) }
        var refundAmountText by remember(ticket.id) { mutableStateOf("") }
        var commissionReversedText by remember(ticket.id) { mutableStateOf("0") }

        val sellerOptions = remember(candidateSellers) {
            candidateSellers.map { "${it.businessName} (${it.userId})" }
        }
        val selectedSeller = candidateSellers.firstOrNull {
            "${it.businessName} (${it.userId})" == selectedSellerLabel
        }
        val parsedAmount = refundAmountText.trim().toDoubleOrNull() ?: 0.0
        val parsedCommission = commissionReversedText.trim().toDoubleOrNull() ?: 0.0
        val effectiveOrderId = matchedOrder?.id ?: refundOrderRefText.trim()
        val effectiveBuyerId = matchedOrder?.buyerId?.ifBlank { ticket.userId } ?: ticket.userId

        val refundValidation = if (issueRefund) {
            validateRefundInput(
                RefundInput(
                    orderId = effectiveOrderId,
                    orderRef = refundOrderRefText.trim(),
                    buyerId = effectiveBuyerId,
                    sellerId = selectedSeller?.userId.orEmpty(),
                    amountNaira = parsedAmount,
                    commissionReversedNaira = parsedCommission,
                    reason = decision.trim()
                )
            )
        } else {
            null
        }

        AlertDialog(
            onDismissRequest = { resolvingTicket = null },
            title = { Text("Resolve: ${ticket.subject}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = response,
                        onValueChange = { response = it },
                        label = { Text("Admin Response *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = decision,
                        onValueChange = { decision = it },
                        label = { Text("Resolution Decision *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = issueRefund, onCheckedChange = { issueRefund = it })
                        Text("Issue Refund Record")
                    }
                    if (issueRefund) {
                        if (sellerOptions.isEmpty()) {
                            Text(
                                text = "No registered sellers available to attribute a refund.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            DropdownSelectorField(
                                label = "Refund Seller *",
                                selectedValue = selectedSellerLabel,
                                options = sellerOptions,
                                onOptionSelected = { selectedSellerLabel = it }
                            )
                        }
                        OutlinedTextField(
                            value = refundOrderRefText,
                            onValueChange = { refundOrderRefText = it },
                            label = { Text("Order Reference *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = refundAmountText,
                            onValueChange = { refundAmountText = it },
                            label = { Text("Refund Amount (₦) *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = commissionReversedText,
                            onValueChange = { commissionReversedText = it },
                            label = { Text("Reversed Commission (₦)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        refundValidation?.exceptionOrNull()?.let { err ->
                            Text(
                                text = err.message ?: "Enter valid refund details.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val refundReady = !issueRefund || (refundValidation?.isSuccess == true)
                Button(
                    onClick = {
                        adminViewModel.resolveSupportTicket(
                            ticket = ticket,
                            response = response,
                            decision = decision,
                            issueRefund = issueRefund,
                            refundSellerId = selectedSeller?.userId,
                            refundOrderId = effectiveOrderId,
                            refundOrderRef = refundOrderRefText.trim(),
                            refundBuyerId = effectiveBuyerId,
                            refundAmountNaira = parsedAmount,
                            commissionReversedNaira = parsedCommission
                        )
                        resolvingTicket = null
                    },
                    enabled = response.trim().length >= 3 && decision.trim().length >= 3 && refundReady
                ) { Text("Resolve") }
            },
            dismissButton = { TextButton(onClick = { resolvingTicket = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FinanceLine(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AdminSettingsForm(settings: AdminSettings, onSave: (AdminSettings) -> Unit) {
    var comm by remember(settings) { mutableStateOf(settings.goodsCommissionPercent.toString()) }
    var delFee by remember(settings) { mutableStateOf(settings.deliveryFeeNaira.toLong().toString()) }
    var drvPay by remember(settings) { mutableStateOf(settings.driverAllocationNaira.toLong().toString()) }
    var delComm by remember(settings) { mutableStateOf(settings.platformDeliveryCommissionNaira.toLong().toString()) }
    var proSub by remember(settings) { mutableStateOf(settings.proSubscriptionNaira.toLong().toString()) }
    var premSub by remember(settings) { mutableStateOf(settings.premiumSubscriptionNaira.toLong().toString()) }
    var autoAssign by remember(settings) { mutableStateOf(settings.autoAssignDriver) }
    var gateway by remember(settings) { mutableStateOf(settings.paymentGatewayProvider) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Platform Configuration & Commission Rules", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedTextField(value = comm, onValueChange = { comm = it }, label = { Text("Goods Commission (%)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = delFee, onValueChange = { delFee = it }, label = { Text("Standard Delivery Fee (₦)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = drvPay, onValueChange = { drvPay = it }, label = { Text("Driver Allocation (₦)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = delComm, onValueChange = { delComm = it }, label = { Text("Platform Delivery Commission (₦)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = proSub, onValueChange = { proSub = it }, label = { Text("Pro Seller Monthly (₦)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = premSub, onValueChange = { premSub = it }, label = { Text("Premium Seller Monthly (₦)") }, modifier = Modifier.fillMaxWidth())
            DropdownSelectorField("Primary Gateway", gateway, listOf("PAYSTACK", "FLUTTERWAVE"), { gateway = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Auto-Assign Available Drivers")
                Switch(checked = autoAssign, onCheckedChange = { autoAssign = it })
            }
            Button(
                onClick = {
                    onSave(
                        settings.copy(
                            goodsCommissionPercent = comm.toDoubleOrNull() ?: settings.goodsCommissionPercent,
                            deliveryFeeNaira = delFee.toDoubleOrNull() ?: settings.deliveryFeeNaira,
                            driverAllocationNaira = drvPay.toDoubleOrNull() ?: settings.driverAllocationNaira,
                            platformDeliveryCommissionNaira = delComm.toDoubleOrNull() ?: settings.platformDeliveryCommissionNaira,
                            proSubscriptionNaira = proSub.toDoubleOrNull() ?: settings.proSubscriptionNaira,
                            premiumSubscriptionNaira = premSub.toDoubleOrNull() ?: settings.premiumSubscriptionNaira,
                            autoAssignDriver = autoAssign,
                            paymentGatewayProvider = gateway
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Save Platform Settings")
            }
        }
    }
}
