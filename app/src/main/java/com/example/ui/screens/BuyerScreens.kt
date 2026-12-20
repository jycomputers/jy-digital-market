package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ProductSortOption
import com.example.core.UiState
import com.example.core.filterAndSortProducts
import com.example.core.formatNaira
import com.example.core.formatTimestamp
import com.example.data.PaymentInitializationResult
import com.example.model.AdminSettings
import com.example.model.AdvertisementRecord
import com.example.model.BuyerProfile
import com.example.model.CartItem
import com.example.model.Category
import com.example.model.Delivery
import com.example.model.FavoriteProduct
import com.example.model.MarketPrice
import com.example.model.Order
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.UserAccount
import com.example.ui.components.BrandHeroBanner
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColors
import com.example.util.LocationHelper
import kotlinx.coroutines.launch

@Composable
fun BuyerMarketplaceTab(
    account: UserAccount,
    categories: List<Category>,
    productsState: UiState<List<Product>>,
    marketPrices: List<MarketPrice>,
    activeAds: List<AdvertisementRecord>,
    favorites: List<FavoriteProduct>,
    onAddToCart: (Product, Long) -> Unit,
    onToggleFavorite: (Product, Boolean) -> Unit,
    onOpenMarketPrices: () -> Unit,
    onOpenReceipts: () -> Unit,
    onOpenFavorites: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf("ALL") }
    var maxPriceFilter by remember { mutableStateOf<Double?>(null) }
    var inStockOnly by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(ProductSortOption.FEATURED) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var showCompareDialog by remember { mutableStateOf(false) }

    val favoriteIds = remember(favorites) { favorites.map { it.productId }.toSet() }

    if (selectedProduct != null) {
        val prod = selectedProduct!!
        BackHandler { selectedProduct = null }
        BuyerProductDetailDialog(
            product = prod,
            isFavorited = prod.id in favoriteIds,
            onDismiss = { selectedProduct = null },
            onToggleFavorite = { onToggleFavorite(prod, prod.id in favoriteIds) },
            onAddToCart = { qty ->
                onAddToCart(prod, qty)
                selectedProduct = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BrandHeroBanner(
                title = "Welcome, ${account.shopOrBusinessName.ifBlank { account.fullName }}",
                subtitle = "Compare verified wholesale prices, buy directly from distributors, and get shop delivery.",
                badgeText = "BUYER WHOLESALE PORTAL",
                showFullOfficialLogo = true
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showCompareDialog = true },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Compare", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenMarketPrices,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Prices", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenReceipts,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Receipts", maxLines = 1)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search rice, oil, cartons, stores...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search products") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("buyer_clear_search_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("buyer_search_input")
                )
                IconButton(
                    onClick = onOpenFavorites,
                    modifier = Modifier.testTag("buyer_favorites_button")
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = "Saved Favorites", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (activeAds.isNotEmpty()) {
            item {
                SectionHeader(title = "Sponsored Wholesale Promotions")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(activeAds, key = { it.id }) { ad ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier.width(256.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.jy_brand_symbol),
                                    contentDescription = ad.targetTitle,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Fit
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ad.adType.replace("_", " "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = ad.targetTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("By ${ad.storeName}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == "ALL",
                        onClick = { selectedCategoryId = "ALL" },
                        label = { Text("All Categories") }
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) }
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tiers = listOf(null to "Any Price", 25000.0 to "≤ ₦25,000", 50000.0 to "≤ ₦50,000", 100000.0 to "≤ ₦100,000")
                items(tiers) { (limit, label) ->
                    FilterChip(
                        selected = maxPriceFilter == limit,
                        onClick = { maxPriceFilter = limit },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "in_stock_chip") {
                    FilterChip(
                        selected = inStockOnly,
                        onClick = { inStockOnly = !inStockOnly },
                        label = { Text("In Stock Only") }
                    )
                }
                items(ProductSortOption.entries, key = { it.name }) { option ->
                    FilterChip(
                        selected = sortOption == option,
                        onClick = { sortOption = option },
                        label = { Text(option.label) }
                    )
                }
            }
        }

        if (marketPrices.isNotEmpty()) {
            item {
                SectionHeader(title = "Today's Official Market Prices", actionText = "View All", onActionClick = onOpenMarketPrices)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(marketPrices.take(6), key = { it.id }) { mp ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.width(185.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(mp.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(mp.unit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Text(formatNaira(mp.officialPriceNaira), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                Text("Range: ${formatNaira(mp.minIndicativePriceNaira)} - ${formatNaira(mp.maxIndicativePriceNaira)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Wholesale Products")
        }

        when (productsState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Storefront,
                        title = "Unable to load products",
                        description = productsState.message
                    )
                }
            }
            is UiState.Success -> {
                val filtered = filterAndSortProducts(
                    products = productsState.data,
                    searchQuery = searchQuery,
                    selectedCategoryId = selectedCategoryId,
                    maxPriceFilter = maxPriceFilter,
                    inStockOnly = inStockOnly,
                    sortOption = sortOption
                )

                if (filtered.isEmpty()) {
                    val hasActiveFilters = searchQuery.isNotBlank() ||
                        selectedCategoryId != "ALL" ||
                        maxPriceFilter != null ||
                        inStockOnly
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            EmptyStateCard(
                                icon = Icons.Default.Storefront,
                                title = "No wholesale products found",
                                description = "Approved sellers can list wholesale items here, or adjust your search and price filters."
                            )
                            if (hasActiveFilters) {
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedCategoryId = "ALL"
                                        maxPriceFilter = null
                                        inStockOnly = false
                                        sortOption = ProductSortOption.FEATURED
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Reset Filters")
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { product ->
                        BuyerProductCard(
                            product = product,
                            isFavorited = product.id in favoriteIds,
                            onCardClick = { selectedProduct = product },
                            onToggleFavorite = { onToggleFavorite(product, product.id in favoriteIds) },
                            onQuickAdd = { onAddToCart(product, product.minOrderQuantity) }
                        )
                    }
                }
            }
        }
    }

    if (showCompareDialog && productsState is UiState.Success) {
        SellerComparisonDialog(
            products = productsState.data,
            onAddToCart = { onAddToCart(it, it.minOrderQuantity) },
            onDismiss = { showCompareDialog = false }
        )
    }
}

@Composable
private fun BuyerProductCard(
    product: Product,
    isFavorited: Boolean,
    onCardClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onQuickAdd: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!product.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = product.imageUrl,
                    contentDescription = product.name,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_wholesale_provisions_1797501219479),
                    contentDescription = product.name,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = product.storeName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (product.featured) {
                        StatusPill(
                            label = "FEATURED",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${product.unit} • MOQ ${product.minOrderQuantity} • Stock ${product.stockQuantity}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = formatNaira(product.wholesalePriceNaira),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (product.officialMarketPriceNaira > 0) {
                            val savings = product.officialMarketPriceNaira - product.wholesalePriceNaira
                            Text(
                                text = if (savings > 0) {
                                    "Official: ${formatNaira(product.officialMarketPriceNaira)} (Save ${formatNaira(savings)})"
                                } else {
                                    "Official: ${formatNaira(product.officialMarketPriceNaira)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (savings > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (isFavorited) "Remove favorite" else "Save favorite",
                                tint = if (isFavorited) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onQuickAdd,
                            enabled = product.stockQuantity >= product.minOrderQuantity,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = "Add to cart", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuyerProductDetailDialog(
    product: Product,
    isFavorited: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToCart: (Long) -> Unit
) {
    var quantity by remember(product.id) { mutableLongStateOf(product.minOrderQuantity.coerceAtLeast(1L)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(product.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!product.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = product.imageUrl,
                        contentDescription = product.name,
                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                Text("Seller Store: ${product.storeName}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text("Category: ${product.categoryName} • Unit: ${product.unit}", style = MaterialTheme.typography.bodySmall)
                Text(product.description, style = MaterialTheme.typography.bodyMedium)
                HorizontalDivider()
                Text("Wholesale Price: ${formatNaira(product.wholesalePriceNaira)} / ${product.unit}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (product.officialMarketPriceNaira > 0) {
                    Text("Official Market Price Reference: ${formatNaira(product.officialMarketPriceNaira)}", style = MaterialTheme.typography.bodySmall)
                }
                Text("Minimum Order Quantity: ${product.minOrderQuantity} • Available Stock: ${product.stockQuantity}", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Order Quantity", fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (quantity > product.minOrderQuantity) quantity-- }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                        }
                        Text("$quantity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { if (quantity < product.stockQuantity) quantity++ }) {
                            Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                        }
                    }
                }
                Text("Line Subtotal: ${formatNaira(product.wholesalePriceNaira * quantity)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onToggleFavorite, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(if (isFavorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isFavorited) "Saved in Favourites" else "Save to Favourites")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAddToCart(quantity) },
                enabled = product.stockQuantity >= product.minOrderQuantity,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Add to Cart")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun SellerComparisonDialog(
    products: List<Product>,
    onAddToCart: (Product) -> Unit,
    onDismiss: () -> Unit
) {
    val grouped = remember(products) {
        products.groupBy { it.name.trim().lowercase() }.values.filter { it.size >= 1 }.take(20)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compare Wholesale Seller Prices", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (grouped.isEmpty()) {
                    Text("No active products available for comparison yet.")
                } else {
                    grouped.forEach { offers ->
                        val sorted = offers.sortedBy { it.wholesalePriceNaira }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(sorted.first().name, fontWeight = FontWeight.Bold)
                                sorted.forEachIndexed { idx, offer ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (idx == 0) "${offer.storeName} (Lowest Price)" else offer.storeName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text("${formatNaira(offer.wholesalePriceNaira)} / ${offer.unit}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                        TextButton(onClick = { onAddToCart(offer) }) {
                                            Text("Add")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun BuyerCartAndCheckoutTab(
    account: UserAccount,
    buyerProfile: BuyerProfile?,
    cartItems: List<CartItem>,
    settings: AdminSettings,
    isBusy: Boolean,
    paymentInitResult: PaymentInitializationResult?,
    pendingPaymentOrder: Order?,
    testCheckoutPreview: Order? = null,
    onUpdateQuantity: (CartItem, Long) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSaveNewAddress: (String) -> Unit,
    onPlaceOrderAndPay: (
        buyerName: String,
        buyerShopName: String,
        buyerPhone: String,
        deliveryAddress: String,
        deliveryState: String,
        deliveryLga: String,
        deliveryLat: Double?,
        deliveryLng: Double?,
        gateway: String,
        multiSellerConfirmed: Boolean
    ) -> Unit,
    onVerifyOrderPayment: (Order) -> Unit,
    onRetryPaymentInit: (Order) -> Unit = {},
    onDismissTestPreview: () -> Unit = {},
    onClearPaymentSession: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedAddresses = buyerProfile?.savedAddresses.orEmpty().ifEmpty {
        listOf("${account.address}, ${account.lga}, ${account.state}")
    }
    var selectedAddress by remember(savedAddresses) { mutableStateOf(savedAddresses.first()) }
    var newAddressInput by remember { mutableStateOf("") }
    var showAddAddressDialog by remember { mutableStateOf(false) }
    var deliveryLat by remember { mutableStateOf<Double?>(null) }
    var deliveryLng by remember { mutableStateOf<Double?>(null) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var selectedGateway by remember(settings.paymentGatewayProvider) {
        mutableStateOf(settings.paymentGatewayProvider.ifBlank { "PAYSTACK" })
    }
    var multiSellerConfirmed by remember { mutableStateOf(true) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val coords = LocationHelper.getLastKnownCoordinates(context)
                if (coords != null) {
                    deliveryLat = coords.first
                    deliveryLng = coords.second
                    gpsStatus = "GPS pinned: ${"%.4f".format(coords.first)}, ${"%.4f".format(coords.second)}"
                } else {
                    gpsStatus = "Location enabled; coordinates unavailable indoors"
                }
            }
        } else {
            gpsStatus = "Location permission denied"
        }
    }

    if (testCheckoutPreview != null) {
        val koboPreview = kotlin.math.round(testCheckoutPreview.totalAmountNaira * 100.0).toLong()
        AlertDialog(
            onDismissRequest = onDismissTestPreview,
            title = { Text("TEST Checkout Preview (Spark Mode)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "TEST MODE ONLY — NOT A REAL PAYMENT. Order status remains PENDING in Firestore.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text("Order Reference: ${testCheckoutPreview.orderRef}", fontWeight = FontWeight.SemiBold)
                    Text("Payment Reference: ${testCheckoutPreview.paymentReference}", style = MaterialTheme.typography.bodySmall)
                    Text("Gateway Selected: ${testCheckoutPreview.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                    Text("Authoritative Total: ${formatNaira(testCheckoutPreview.totalAmountNaira)} ($koboPreview kobo)", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Cloud Functions (initializePayment / verifyPayment / webhooks) are inactive while Firebase stays on the Spark plan. Your order is saved safely as PENDING in Orders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismissTestPreview,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Keep Order as Pending")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        onDismissTestPreview()
                        onRetryPaymentInit(testCheckoutPreview)
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Retry Gateway")
                }
            }
        )
    }

    if (paymentInitResult != null && pendingPaymentOrder != null) {
        AlertDialog(
            onDismissRequest = onClearPaymentSession,
            title = { Text("Complete Online Payment", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Order Reference: ${pendingPaymentOrder.orderRef}", fontWeight = FontWeight.SemiBold)
                    Text("Amount Due: ${formatNaira(pendingPaymentOrder.totalAmountNaira)}")
                    Text("Gateway: ${paymentInitResult.gateway}")
                    Text("Tap 'Open Checkout' to complete payment in ${paymentInitResult.gateway}, then return and tap 'Verify Payment Status'.")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(paymentInitResult.authorizationUrl)))
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Open Checkout")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onVerifyOrderPayment(pendingPaymentOrder) }) {
                        Text("Verify Payment")
                    }
                    TextButton(onClick = onClearPaymentSession) {
                        Text("Close")
                    }
                }
            }
        )
    }

    if (showAddAddressDialog) {
        AlertDialog(
            onDismissRequest = { showAddAddressDialog = false },
            title = { Text("Add Delivery Address") },
            text = {
                OutlinedTextField(
                    value = newAddressInput,
                    onValueChange = { newAddressInput = it },
                    label = { Text("Full Shop / Warehouse Address") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newAddressInput.trim().length >= 5) {
                            onSaveNewAddress(newAddressInput.trim())
                            selectedAddress = newAddressInput.trim()
                            newAddressInput = ""
                            showAddAddressDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAddressDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(title = "Wholesale Shopping Cart (${cartItems.size})")
        }

        if (cartItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingCart,
                    title = "Your wholesale cart is empty",
                    description = "Browse verified stores in the Marketplace tab and add wholesale goods to begin checkout."
                )
            }
        } else {
            val groupedBySeller = cartItems.groupBy { it.storeName }
            groupedBySeller.forEach { (storeName, items) ->
                item(key = "store_$storeName") {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(storeName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider()
                            items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.productName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("${formatNaira(item.unitPriceNaira)} / ${item.unit} (MOQ ${item.minOrderQuantity})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Line Total: ${formatNaira(item.lineTotalNaira)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onUpdateQuantity(item, item.quantity - 1) }) {
                                            Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                                        }
                                        Text("${item.quantity}", fontWeight = FontWeight.Bold)
                                        IconButton(onClick = { onUpdateQuantity(item, item.quantity + 1) }) {
                                            Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                                        }
                                        IconButton(onClick = { onRemoveItem(item.productId) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove item", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                val goodsSubtotal = cartItems.sumOf { it.lineTotalNaira }
                val deliveryFee = settings.deliveryFeeNaira
                val totalPayable = goodsSubtotal + deliveryFee
                val sellerCount = cartItems.map { it.sellerId }.distinct().size

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Multi-Seller Checkout & Delivery", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        DropdownSelectorField(
                            label = "Delivery Address",
                            selectedValue = selectedAddress,
                            options = savedAddresses,
                            onOptionSelected = { selectedAddress = it }
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { showAddAddressDialog = true },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Address")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (LocationHelper.hasLocationPermission(context)) {
                                        scope.launch {
                                            val coords = LocationHelper.getLastKnownCoordinates(context)
                                            if (coords != null) {
                                                deliveryLat = coords.first
                                                deliveryLng = coords.second
                                                gpsStatus = "GPS pinned: ${"%.4f".format(coords.first)}, ${"%.4f".format(coords.second)}"
                                            } else {
                                                gpsStatus = "GPS coordinates unavailable right now"
                                            }
                                        }
                                    } else {
                                        locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pin GPS")
                            }
                        }

                        if (!gpsStatus.isNullOrBlank()) {
                            Text(gpsStatus!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }

                        if (sellerCount > 1) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = multiSellerConfirmed,
                                        onCheckedChange = { multiSellerConfirmed = it }
                                    )
                                    Text(
                                        text = "Confirm multi-seller order split across $sellerCount wholesale stores under one unified payment.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        DropdownSelectorField(
                            label = "Online Payment Gateway",
                            selectedValue = selectedGateway,
                            options = listOf("PAYSTACK", "FLUTTERWAVE"),
                            onOptionSelected = { selectedGateway = it }
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Orders are created in Firestore as PENDING. Live Paystack/Flutterwave checkout requires Blaze Cloud Functions or local Functions Emulator; otherwise a non-paid TEST preview is shown.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Goods Subtotal ($sellerCount seller${if (sellerCount > 1) "s" else ""})")
                            Text(formatNaira(goodsSubtotal), fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Platform Delivery Fee")
                            Text(formatNaira(deliveryFee), fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Payable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(formatNaira(totalPayable), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }

                        Button(
                            onClick = {
                                onPlaceOrderAndPay(
                                    account.fullName,
                                    account.shopOrBusinessName,
                                    account.phone,
                                    selectedAddress,
                                    account.state,
                                    account.lga,
                                    deliveryLat,
                                    deliveryLng,
                                    selectedGateway,
                                    multiSellerConfirmed
                                )
                            },
                            enabled = !isBusy && (sellerCount <= 1 || multiSellerConfirmed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("place_order_pay_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(Icons.Default.Payment, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Place Order & Pay ${formatNaira(totalPayable)}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BuyerOrdersTab(
    orders: List<Order>,
    deliveries: List<Delivery>,
    products: List<Product>,
    onPayOrder: (Order) -> Unit,
    onVerifyPayment: (Order) -> Unit,
    onCancelUnpaidOrder: (String) -> Unit,
    onReorder: (Order, List<Product>) -> Unit
) {
    val context = LocalContext.current
    var filterStatus by remember { mutableStateOf("ALL") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "My Wholesale Orders (${orders.size})")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf("ALL" to "All", "PENDING" to "Unpaid", "PAID" to "Paid", "DELIVERED" to "Delivered")
                items(tabs) { (key, label) ->
                    FilterChip(
                        selected = filterStatus == key,
                        onClick = { filterStatus = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        val filteredOrders = orders.filter { ord ->
            when (filterStatus) {
                "PENDING" -> ord.paymentStatus == PaymentStatus.PENDING.name
                "PAID" -> ord.paymentStatus == PaymentStatus.PAID.name
                "DELIVERED" -> ord.orderStatus == "DELIVERED"
                else -> true
            }
        }

        if (filteredOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "No orders in this view",
                    description = "Orders you place will show real-time fulfillment, driver tracking, and payment status here."
                )
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                val linkedDeliveries = deliveries.filter { it.parentOrderId == order.id }
                val (payBg, payFg) = statusColors(order.paymentStatus)
                val (ordBg, ordFg) = statusColors(order.orderStatus)

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(order.orderRef, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(order.paymentStatus, payBg, payFg)
                                StatusPill(order.orderStatus, ordBg, ordFg)
                            }
                        }
                        Text(formatTimestamp(order.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${order.itemCount} units across ${order.sellerIds.size} seller(s) • Total ${formatNaira(order.totalAmountNaira)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Deliver to: ${order.deliveryAddress}", style = MaterialTheme.typography.bodySmall)

                        linkedDeliveries.forEach { del ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Delivery ${del.deliveryRef} • ${del.storeName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("Status: ${del.statusEnum().label} • Driver: ${del.driverName ?: "Awaiting Assignment"}", style = MaterialTheme.typography.bodySmall)
                                    if (del.estimatedDistanceKm != null) {
                                        Text("Estimated route: ${del.estimatedDistanceKm} km", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = {
                                            LocationHelper.openGoogleMapsNavigation(context, del.deliveryAddress, del.deliveryLat, del.deliveryLng)
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Track Route in Maps")
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (order.paymentStatus == PaymentStatus.PENDING.name && order.orderStatus != "CANCELLED") {
                                Button(
                                    onClick = { onPayOrder(order) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Pay Online")
                                }
                                OutlinedButton(
                                    onClick = { onVerifyPayment(order) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Verify")
                                }
                                TextButton(
                                    onClick = { onCancelUnpaidOrder(order.id) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onReorder(order, products) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Reorder Items")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BuyerMarketPricesScreen(
    marketPrices: List<MarketPrice>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var query by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search official commodity prices") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        val filtered = marketPrices.filter {
            query.isBlank() || it.productName.contains(query, ignoreCase = true) || it.categoryName.contains(query, ignoreCase = true)
        }
        if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                title = "No official prices published yet",
                description = "Platform administration publishes official indicative wholesale prices here."
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { mp ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(mp.productName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(formatNaira(mp.officialPriceNaira), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            }
                            Text("${mp.categoryName} • Unit: ${mp.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Indicative Range: ${formatNaira(mp.minIndicativePriceNaira)} – ${formatNaira(mp.maxIndicativePriceNaira)} • Previous: ${formatNaira(mp.previousPriceNaira)}", style = MaterialTheme.typography.bodySmall)
                            Text("Effective: ${mp.effectiveDateText}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BuyerFavoritesScreen(
    favorites: List<FavoriteProduct>,
    products: List<Product>,
    onAddToCart: (Product) -> Unit,
    onRemoveFavorite: (Product) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (favorites.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.FavoriteBorder,
                    title = "No saved favourite products",
                    description = "Tap the heart icon on any wholesale product to save it for quick restocking."
                )
            }
        } else {
            items(favorites, key = { it.id }) { fav ->
                val matched = products.firstOrNull { it.id == fav.productId }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fav.productName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${fav.storeName} • ${formatNaira(fav.wholesalePriceNaira)} / ${fav.unit}", style = MaterialTheme.typography.bodySmall)
                        }
                        Row {
                            if (matched != null) {
                                Button(onClick = { onAddToCart(matched) }, modifier = Modifier.height(48.dp)) {
                                    Text("Add")
                                }
                                Spacer(Modifier.width(6.dp))
                                IconButton(onClick = { onRemoveFavorite(matched) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove favorite")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
