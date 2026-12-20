package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.MarketplaceConstants
import com.example.core.friendlyFirestoreMessage
import com.example.data.CatalogRepository
import com.example.data.FinanceRepository
import com.example.data.OrderRepository
import com.example.data.UserRepository
import com.example.model.AdType
import com.example.model.AdminSettings
import com.example.model.AdvertisementRecord
import com.example.model.Category
import com.example.model.FulfillmentStatus
import com.example.model.MarketPrice
import com.example.model.Product
import com.example.model.SellerOrder
import com.example.model.SettlementRecord
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SellerViewModel(
    private val catalogRepo: CatalogRepository,
    private val orderRepo: OrderRepository,
    private val financeRepo: FinanceRepository,
    private val userRepo: UserRepository,
    val sellerId: String
) : ViewModel() {

    val categories: StateFlow<List<Category>> = catalogRepo.observeActiveCategories()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sellerProducts: StateFlow<List<Product>> = catalogRepo.observeSellerProducts(sellerId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sellerOrders: StateFlow<List<SellerOrder>> = orderRepo.observeSellerOrders(sellerId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settlements: StateFlow<List<SettlementRecord>> = financeRepo.observeSellerSettlements(sellerId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscriptions: StateFlow<List<SubscriptionRecord>> = financeRepo.observeSellerSubscriptions(sellerId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val advertisements: StateFlow<List<AdvertisementRecord>> = financeRepo.observeSellerAds(sellerId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val marketPrices: StateFlow<List<MarketPrice>> = catalogRepo.observeActiveMarketPrices()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun addProduct(
        storeName: String,
        categoryId: String,
        categoryName: String,
        name: String,
        description: String,
        unit: String,
        wholesalePriceNaira: Double,
        officialMarketPriceNaira: Double,
        minOrderQuantity: Long,
        stockQuantity: Long,
        imageUrl: String?
    ) {
        viewModelScope.launch {
            val res = catalogRepo.createProduct(
                sellerId = sellerId,
                storeName = storeName,
                categoryId = categoryId,
                categoryName = categoryName,
                name = name,
                description = description,
                unit = unit,
                wholesalePriceNaira = wholesalePriceNaira,
                officialMarketPriceNaira = officialMarketPriceNaira,
                minOrderQuantity = minOrderQuantity,
                stockQuantity = stockQuantity,
                imageUrl = imageUrl
            )
            _message.value = res.fold(
                onSuccess = { "Product published to ${MarketplaceConstants.APP_BRAND_NAME}" },
                onFailure = { friendlyFirestoreMessage(it, "Could not add product") }
            )
        }
    }

    fun updateInventoryAndProposePrice(
        productId: String,
        stockQuantity: Long,
        minOrderQuantity: Long,
        active: Boolean,
        proposedPriceNaira: Double?
    ) {
        viewModelScope.launch {
            val res = catalogRepo.sellerUpdateProductInventory(
                productId = productId,
                stockQuantity = stockQuantity,
                minOrderQuantity = minOrderQuantity,
                active = active,
                proposedNewPriceNaira = proposedPriceNaira
            )
            _message.value = res.fold(
                onSuccess = {
                    if (proposedPriceNaira != null) "Inventory updated and price change sent for admin approval"
                    else "Inventory updated"
                },
                onFailure = { friendlyFirestoreMessage(it, "Update failed") }
            )
        }
    }

    fun updateOrderFulfillment(sellerOrderId: String, status: FulfillmentStatus) {
        viewModelScope.launch {
            val res = orderRepo.sellerUpdateFulfillment(sellerOrderId, status)
            _message.value = res.fold(
                onSuccess = { "Order status updated to ${status.name}" },
                onFailure = { friendlyFirestoreMessage(it, "Could not update order status") }
            )
        }
    }

    fun updateStoreInfo(storeName: String, marketLocation: String, storeAddress: String, state: String, lga: String) {
        viewModelScope.launch {
            val res = userRepo.updateStoreDetails(storeName, marketLocation, storeAddress, state, lga)
            _message.value = res.fold(
                onSuccess = { "Store settings updated" },
                onFailure = { friendlyFirestoreMessage(it, "Could not update store") }
            )
        }
    }

    fun requestSubscription(storeName: String, plan: SubscriptionPlan, settings: AdminSettings) {
        viewModelScope.launch {
            val res = financeRepo.sellerRequestSubscription(storeName, plan, settings)
            _message.value = res.fold(
                onSuccess = { "${plan.title} subscription request submitted" },
                onFailure = { friendlyFirestoreMessage(it, "Subscription request failed") }
            )
        }
    }

    fun requestAdvertisement(
        storeName: String,
        adType: AdType,
        targetId: String,
        targetTitle: String,
        settings: AdminSettings
    ) {
        viewModelScope.launch {
            val res = financeRepo.sellerRequestAdvertisement(storeName, adType, targetId, targetTitle, settings)
            _message.value = res.fold(
                onSuccess = { "Ad campaign submitted for payment & admin approval" },
                onFailure = { friendlyFirestoreMessage(it, "Ad request failed") }
            )
        }
    }
}
