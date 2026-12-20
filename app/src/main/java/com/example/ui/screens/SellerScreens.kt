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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.core.MarketplaceConstants
import com.example.core.formatNaira
import com.example.core.formatTimestamp
import com.example.model.AdType
import com.example.model.AdminSettings
import com.example.model.AdvertisementRecord
import com.example.model.Category
import com.example.model.FulfillmentStatus
import com.example.model.MarketPrice
import com.example.model.Product
import com.example.model.SellerOrder
import com.example.model.SellerProfile
import com.example.model.SettlementRecord
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionRecord
import com.example.model.UserAccount
import com.example.ui.components.BrandHeroBanner
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.PhotoPickerField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColors
import com.example.util.LocationHelper

@Composable
fun SellerDashboardTab(
    account: UserAccount,
    sellerProfile: SellerProfile?,
    products: List<Product>,
    sellerOrders: List<SellerOrder>,
    settlements: List<SettlementRecord>,
    onOpenProducts: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenReceipts: () -> Unit
) {
    val totalRevenue = sellerOrders.filter { it.paymentStatus == "PAID" }.sumOf { it.sellerNetSettlementNaira }
    val pendingOrders = sellerOrders.count { it.fulfillmentEnum() in listOf(FulfillmentStatus.PENDING_ACCEPTANCE, FulfillmentStatus.ACCEPTED, FulfillmentStatus.PREPARING) }
    val completedOrders = sellerOrders.count { it.fulfillmentEnum() == FulfillmentStatus.DELIVERED }
    val lowStock = products.count { it.stockQuantity <= 10L }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BrandHeroBanner(
                title = sellerProfile?.businessName ?: account.shopOrBusinessName,
                subtitle = "${sellerProfile?.marketLocation.orEmpty()} • Plan: ${sellerProfile?.subscriptionPlan ?: "BASIC"}",
                badgeText = "WHOLESALE SELLER PORTAL"
            )
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricKpiCard(
                    title = "Net Sales",
                    value = formatNaira(totalRevenue),
                    icon = Icons.Default.MonetizationOn,
                    subtitle = "${settlements.count { it.status == "PAID" }} paid settlements",
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Active Orders",
                    value = "$pendingOrders",
                    icon = Icons.Default.ShoppingBag,
                    subtitle = "$completedOrders completed",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricKpiCard(
                    title = "Products",
                    value = "${products.size}",
                    icon = Icons.Default.Inventory2,
                    subtitle = "${products.count { it.active }} active",
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Low Stock",
                    value = "$lowStock",
                    icon = Icons.Default.WarningAmber,
                    subtitle = "≤ 10 units remaining",
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenProducts, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Products")
                }
                OutlinedButton(onClick = onOpenOrders, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Orders")
                }
                OutlinedButton(onClick = onOpenReceipts, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Receipts")
                }
            }
        }

        item {
            SectionHeader(title = "Recent Store Orders", actionText = "All Orders", onActionClick = onOpenOrders)
        }

        if (sellerOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingBag,
                    title = "No store orders yet",
                    description = "When buyers pay for products from your wholesale store, split orders appear here immediately."
                )
            }
        } else {
            items(sellerOrders.take(5), key = { it.id }) { sOrder ->
                val (bg, fg) = statusColors(sOrder.fulfillmentStatus)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(sOrder.orderRef, fontWeight = FontWeight.Bold)
                            StatusPill(sOrder.fulfillmentStatus, bg, fg)
                        }
                        Text("${sOrder.buyerShopName} • Net ${formatNaira(sOrder.sellerNetSettlementNaira)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun SellerProductsTab(
    storeName: String,
    categories: List<Category>,
    products: List<Product>,
    marketPrices: List<MarketPrice>,
    onAddProduct: (
        storeName: String,
        categoryId: String,
        categoryName: String,
        name: String,
        description: String,
        unit: String,
        wholesalePrice: Double,
        officialMarketPrice: Double,
        moq: Long,
        stock: Long,
        imageUrl: String?
    ) -> Unit,
    onUpdateInventory: (
        productId: String,
        stock: Long,
        moq: Long,
        active: Boolean,
        proposedPrice: Double?
    ) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }

    val availableCategories = remember(categories) {
        if (categories.isNotEmpty()) {
            categories.map { it.id to it.name }
        } else {
            MarketplaceConstants.DEFAULT_CATEGORIES.map { it.first to it.second }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Wholesale Inventory (${products.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.height(48.dp).testTag("seller_add_product_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Product")
                }
            }
        }

        if (products.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Inventory2,
                    title = "No wholesale listings yet",
                    description = "Tap 'Add Product' to list your bulk commodities with MOQ, stock, and wholesale Naira pricing."
                )
            }
        } else {
            items(products, key = { it.id }) { prod ->
                val (bg, fg) = statusColors(if (prod.active) prod.priceApprovalStatus else "SUSPENDED")
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(prod.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(if (prod.active) prod.priceApprovalStatus else "INACTIVE", bg, fg)
                        }
                        Text("${prod.categoryName} • ${prod.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Wholesale: ${formatNaira(prod.wholesalePriceNaira)} • Stock: ${prod.stockQuantity} • MOQ: ${prod.minOrderQuantity}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (prod.proposedPriceNaira != null && prod.priceApprovalStatus == "PENDING_REVIEW") {
                            Text("Pending Admin Approval Price: ${formatNaira(prod.proposedPriceNaira)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                        }
                        OutlinedButton(
                            onClick = { editingProduct = prod },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Update Stock / Propose Price Change")
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddSellerProductDialog(
            storeName = storeName,
            categoryPairs = availableCategories,
            marketPrices = marketPrices,
            onDismiss = { showAddDialog = false },
            onSubmit = { catId, catName, name, desc, unit, price, refPrice, moq, stock, img ->
                onAddProduct(storeName, catId, catName, name, desc, unit, price, refPrice, moq, stock, img)
                showAddDialog = false
            }
        )
    }

    if (editingProduct != null) {
        val target = editingProduct!!
        var stockText by remember(target.id) { mutableStateOf(target.stockQuantity.toString()) }
        var moqText by remember(target.id) { mutableStateOf(target.minOrderQuantity.toString()) }
        var active by remember(target.id) { mutableStateOf(target.active) }
        var proposedPriceText by remember(target.id) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { editingProduct = null },
            title = { Text("Update ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = stockText, onValueChange = { stockText = it }, label = { Text("Stock Quantity") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = moqText, onValueChange = { moqText = it }, label = { Text("Minimum Order Quantity") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = proposedPriceText, onValueChange = { proposedPriceText = it }, label = { Text("Propose New Price ₦ (Admin Approved)") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Listing Active")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateInventory(
                            target.id,
                            stockText.toLongOrNull() ?: target.stockQuantity,
                            moqText.toLongOrNull() ?: target.minOrderQuantity,
                            active,
                            proposedPriceText.toDoubleOrNull()
                        )
                        editingProduct = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingProduct = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AddSellerProductDialog(
    storeName: String,
    categoryPairs: List<Pair<String, String>>,
    marketPrices: List<MarketPrice>,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, Double, Double, Long, Long, String?) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(categoryPairs.first()) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("50kg Bag") }
    var priceText by remember { mutableStateOf("") }
    var officialPriceText by remember { mutableStateOf("") }
    var moqText by remember { mutableStateOf("1") }
    var stockText by remember { mutableStateOf("50") }
    var photoUri by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Wholesale Product ($storeName)", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownSelectorField(
                    label = "Category",
                    selectedValue = selectedCategory.second,
                    options = categoryPairs.map { it.second },
                    onOptionSelected = { chosenName ->
                        selectedCategory = categoryPairs.firstOrNull { it.second == chosenName } ?: selectedCategory
                    }
                )
                OutlinedTextField(value = name, onValueChange = {
                    name = it
                    val matched = marketPrices.firstOrNull { mp -> mp.productName.contains(it, ignoreCase = true) }
                    if (matched != null && officialPriceText.isBlank()) {
                        officialPriceText = matched.officialPriceNaira.toLong().toString()
                    }
                }, label = { Text("Product Name *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit (e.g. 50kg Bag, Carton) *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Wholesale Price (₦) *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = officialPriceText, onValueChange = { officialPriceText = it }, label = { Text("Official Market Price Ref (₦)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = moqText, onValueChange = { moqText = it }, label = { Text("MOQ") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = stockText, onValueChange = { stockText = it }, label = { Text("Stock") }, modifier = Modifier.weight(1f))
                }
                PhotoPickerField("Product Photo", photoUri, { photoUri = it })
            }
        },
        confirmButton = {
            val valid = name.trim().length >= 2 && description.trim().length >= 4 && (priceText.toDoubleOrNull() ?: 0.0) > 0.0
            Button(
                onClick = {
                    onSubmit(
                        selectedCategory.first,
                        selectedCategory.second,
                        name,
                        description,
                        unit,
                        priceText.toDoubleOrNull() ?: 0.0,
                        officialPriceText.toDoubleOrNull() ?: 0.0,
                        moqText.toLongOrNull() ?: 1L,
                        stockText.toLongOrNull() ?: 0L,
                        photoUri
                    )
                },
                enabled = valid,
                modifier = Modifier.height(48.dp)
            ) { Text("Publish") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SellerOrdersTab(
    sellerOrders: List<SellerOrder>,
    onUpdateFulfillment: (String, FulfillmentStatus) -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Incoming Seller Orders (${sellerOrders.size})")
        }
        if (sellerOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingBag,
                    title = "No seller orders received yet",
                    description = "Orders containing your products will appear here once buyers check out."
                )
            }
        } else {
            items(sellerOrders, key = { it.id }) { sOrder ->
                val (bg, fg) = statusColors(sOrder.fulfillmentStatus)
                val status = sOrder.fulfillmentEnum()
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(sOrder.orderRef, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            StatusPill(sOrder.fulfillmentStatus, bg, fg)
                        }
                        Text("Buyer: ${sOrder.buyerShopName} (${sOrder.buyerName})", style = MaterialTheme.typography.bodyMedium)
                        Text("Delivery: ${sOrder.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
                        Text("Payment: ${sOrder.paymentStatus} • Commission (${sOrder.commissionRatePercent}%): ${formatNaira(sOrder.commissionAmountNaira)}", style = MaterialTheme.typography.bodySmall)
                        Text("Net Store Settlement: ${formatNaira(sOrder.sellerNetSettlementNaira)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                        if (!sOrder.driverName.isNullOrBlank()) {
                            Text("Assigned Driver: ${sOrder.driverName}", style = MaterialTheme.typography.labelMedium)
                        }
                        HorizontalDivider()
                        sOrder.items.forEach { item ->
                            Text("• ${item["quantity"]}x ${item["productName"]} (${formatNaira((item["totalNaira"] as? Number)?.toDouble() ?: 0.0)})", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { LocationHelper.dialPhoneNumber(context, sOrder.buyerPhone) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = "Call Buyer", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Call")
                            }
                            if (sOrder.paymentStatus == "PAID") {
                                when (status) {
                                    FulfillmentStatus.PENDING_ACCEPTANCE -> {
                                        Button(
                                            onClick = { onUpdateFulfillment(sOrder.id, FulfillmentStatus.ACCEPTED) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text("Accept") }
                                        OutlinedButton(
                                            onClick = { onUpdateFulfillment(sOrder.id, FulfillmentStatus.REJECTED) },
                                            modifier = Modifier.height(48.dp)
                                        ) { Text("Reject") }
                                    }
                                    FulfillmentStatus.ACCEPTED -> {
                                        Button(
                                            onClick = { onUpdateFulfillment(sOrder.id, FulfillmentStatus.PREPARING) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text("Start Preparing") }
                                    }
                                    FulfillmentStatus.PREPARING -> {
                                        Button(
                                            onClick = { onUpdateFulfillment(sOrder.id, FulfillmentStatus.READY_FOR_PICKUP) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text("Ready for Pickup") }
                                    }
                                    else -> {}
                                }
                            } else {
                                Text("Awaiting verified buyer payment", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.align(Alignment.CenterVertically))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SellerBusinessTab(
    sellerProfile: SellerProfile?,
    products: List<Product>,
    categories: List<Category>,
    settlements: List<SettlementRecord>,
    subscriptions: List<SubscriptionRecord>,
    advertisements: List<AdvertisementRecord>,
    settings: AdminSettings,
    onUpdateStore: (String, String, String, String, String) -> Unit,
    onRequestSubscription: (String, SubscriptionPlan) -> Unit,
    onRequestAd: (String, AdType, String, String) -> Unit
) {
    var storeName by remember(sellerProfile) { mutableStateOf(sellerProfile?.businessName.orEmpty()) }
    var marketLocation by remember(sellerProfile) { mutableStateOf(sellerProfile?.marketLocation.orEmpty()) }
    var storeAddress by remember(sellerProfile) { mutableStateOf(sellerProfile?.storeAddress.orEmpty()) }
    var state by remember(sellerProfile) { mutableStateOf(sellerProfile?.state ?: "Lagos") }
    var lga by remember(sellerProfile) { mutableStateOf(sellerProfile?.lga.orEmpty()) }

    var showAdDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Wholesale Store Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Store Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = marketLocation, onValueChange = { marketLocation = it }, label = { Text("Market Location") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = storeAddress, onValueChange = { storeAddress = it }, label = { Text("Pickup Address") }, modifier = Modifier.fillMaxWidth())
                    DropdownSelectorField("State", state, MarketplaceConstants.NIGERIAN_STATES, { state = it })
                    OutlinedTextField(value = lga, onValueChange = { lga = it }, label = { Text("LGA") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onUpdateStore(storeName, marketLocation, storeAddress, state, lga) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Save Store Details") }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Seller Subscription Plans", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("Current Plan: ${sellerProfile?.subscriptionPlan ?: "BASIC"}", style = MaterialTheme.typography.bodyMedium)
                    SubscriptionPlan.entries.forEach { plan ->
                        val fee = when (plan) {
                            SubscriptionPlan.BASIC -> 0.0
                            SubscriptionPlan.PROFESSIONAL -> settings.proSubscriptionNaira
                            SubscriptionPlan.PREMIUM -> settings.premiumSubscriptionNaira
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${plan.title} — ${if (fee == 0.0) "Free" else "${formatNaira(fee)}/mo"}", fontWeight = FontWeight.SemiBold)
                                Text(plan.listingLimitLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(
                                onClick = { onRequestSubscription(storeName.ifBlank { "My Store" }, plan) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (plan.name == sellerProfile?.subscriptionPlan) "Active" else "Select")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Promotions & Ads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Button(onClick = { showAdDialog = true }, modifier = Modifier.height(48.dp)) {
                            Text("New Ad")
                        }
                    }
                    if (advertisements.isEmpty()) {
                        Text("Promote products (₦${settings.featuredProductWeeklyNaira.toLong()}/wk), store (₦${settings.featuredStoreMonthlyNaira.toLong()}/mo), or categories (₦${settings.sponsoredCategoryMonthlyNaira.toLong()}/mo).", style = MaterialTheme.typography.bodySmall)
                    } else {
                        advertisements.forEach { ad ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${ad.targetTitle} (${ad.adType})", style = MaterialTheme.typography.bodySmall)
                                Text("${ad.status} • ${formatNaira(ad.priceNaira)}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Settlement Ledger (${settlements.size})")
        }
        items(settlements, key = { it.id }) { stl ->
            val (bg, fg) = statusColors(stl.status)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Order ${stl.orderRef}", fontWeight = FontWeight.Bold)
                        StatusPill(stl.status, bg, fg)
                    }
                    Text("Gross: ${formatNaira(stl.grossAmountNaira)} • Commission: ${formatNaira(stl.deductionNaira)} • Net: ${formatNaira(stl.netPayoutNaira)}", style = MaterialTheme.typography.bodySmall)
                    Text(formatTimestamp(stl.createdAt), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (showAdDialog) {
        var selectedAdType by remember { mutableStateOf(AdType.FEATURED_PRODUCT) }
        var targetTitle by remember { mutableStateOf(products.firstOrNull()?.name ?: storeName) }
        var targetId by remember { mutableStateOf(products.firstOrNull()?.id ?: sellerProfile?.userId.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showAdDialog = false },
            title = { Text("Create Advertisement Campaign") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DropdownSelectorField(
                        label = "Campaign Type",
                        selectedValue = selectedAdType.label,
                        options = AdType.entries.map { it.label },
                        onOptionSelected = { label ->
                            selectedAdType = AdType.entries.first { it.label == label }
                            when (selectedAdType) {
                                AdType.FEATURED_PRODUCT -> {
                                    targetId = products.firstOrNull()?.id ?: "store"
                                    targetTitle = products.firstOrNull()?.name ?: storeName
                                }
                                AdType.FEATURED_STORE -> {
                                    targetId = sellerProfile?.userId.orEmpty().ifBlank { "store" }
                                    targetTitle = storeName.ifBlank { "Wholesale Store" }
                                }
                                AdType.SPONSORED_CATEGORY -> {
                                    targetId = categories.firstOrNull()?.id ?: "cat_rice_grains"
                                    targetTitle = categories.firstOrNull()?.name ?: "Rice and Grains"
                                }
                            }
                        }
                    )
                    OutlinedTextField(
                        value = targetTitle,
                        onValueChange = { targetTitle = it },
                        label = { Text("Promoted Product / Store / Category") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRequestAd(storeName.ifBlank { "Store" }, selectedAdType, targetId.ifBlank { "target" }, targetTitle.ifBlank { storeName })
                        showAdDialog = false
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Submit Ad") }
            },
            dismissButton = {
                TextButton(onClick = { showAdDialog = false }) { Text("Cancel") }
            }
        )
    }
}
