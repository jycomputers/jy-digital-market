package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.friendlyFirestoreMessage
import com.example.data.CatalogRepository
import com.example.data.FinanceRepository
import com.example.data.OrderRepository
import com.example.data.PaymentBackendUnavailableException
import com.example.data.PaymentInitializationResult
import com.example.data.PaymentVerificationStatus
import com.example.data.UserRepository
import com.example.model.AdminSettings
import com.example.model.AdvertisementRecord
import com.example.model.CartItem
import com.example.model.Category
import com.example.model.Delivery
import com.example.model.FavoriteProduct
import com.example.model.MarketPrice
import com.example.model.Order
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.Storefront
import com.example.util.PaymentCallbackEvent
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class PaymentVerificationUiState {
    data object Idle : PaymentVerificationUiState()
    data class Verifying(val orderRef: String) : PaymentVerificationUiState()
    data class Success(val orderRef: String, val message: String) : PaymentVerificationUiState()
    data class Pending(val orderRef: String, val message: String) : PaymentVerificationUiState()
    data class Failed(val orderRef: String, val message: String) : PaymentVerificationUiState()
}

class BuyerViewModel(
    private val catalogRepo: CatalogRepository,
    private val orderRepo: OrderRepository,
    private val financeRepo: FinanceRepository,
    private val userRepo: UserRepository,
    val currentUserId: String
) : ViewModel() {

    val categories: StateFlow<List<Category>> = catalogRepo.observeActiveCategories()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val productsState: StateFlow<UiState<List<Product>>> = catalogRepo.observeActiveProducts()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error(friendlyFirestoreMessage(fs ?: error, "Failed to load wholesale catalogue")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val marketPrices: StateFlow<List<MarketPrice>> = catalogRepo.observeActiveMarketPrices()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeStores: StateFlow<List<Storefront>> = userRepo.observeActiveStores()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeAds: StateFlow<List<AdvertisementRecord>> = financeRepo.observeActiveAds()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favorites: StateFlow<List<FavoriteProduct>> = catalogRepo.observeFavorites(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cartItems: StateFlow<List<CartItem>> = orderRepo.observeCart(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val buyerOrders: StateFlow<List<Order>> = orderRepo.observeBuyerOrders(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val buyerDeliveries: StateFlow<List<Delivery>> = orderRepo.observeBuyerDeliveries(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _pendingPaymentOrder = MutableStateFlow<Order?>(null)
    val pendingPaymentOrder: StateFlow<Order?> = _pendingPaymentOrder.asStateFlow()

    private val _paymentInitResult = MutableStateFlow<PaymentInitializationResult?>(null)
    val paymentInitResult: StateFlow<PaymentInitializationResult?> = _paymentInitResult.asStateFlow()

    private val _verificationState = MutableStateFlow<PaymentVerificationUiState>(PaymentVerificationUiState.Idle)
    val verificationState: StateFlow<PaymentVerificationUiState> = _verificationState.asStateFlow()

    private val _testCheckoutPreview = MutableStateFlow<Order?>(null)
    val testCheckoutPreview: StateFlow<Order?> = _testCheckoutPreview.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun clearPaymentSession() {
        _paymentInitResult.value = null
    }

    fun dismissTestCheckoutPreview() {
        _testCheckoutPreview.value = null
    }

    fun dismissPaymentVerificationState() {
        _verificationState.value = PaymentVerificationUiState.Idle
    }

    fun addToCart(product: Product, quantity: Long) {
        viewModelScope.launch {
            val res = orderRepo.addToCart(product, quantity)
            _message.value = res.fold(
                onSuccess = { "Added ${quantity}x ${product.name} to cart" },
                onFailure = { friendlyFirestoreMessage(it, "Could not add to cart") }
            )
        }
    }

    fun updateCartQuantity(item: CartItem, newQty: Long) {
        viewModelScope.launch {
            orderRepo.updateCartQuantity(item.productId, newQty, item.minOrderQuantity)
        }
    }

    fun removeFromCart(productId: String) {
        viewModelScope.launch { orderRepo.removeFromCart(productId) }
    }

    fun toggleFavorite(product: Product, currentlyFavorited: Boolean) {
        viewModelScope.launch {
            val res = catalogRepo.toggleFavorite(product, currentlyFavorited)
            _message.value = res.fold(
                onSuccess = { if (currentlyFavorited) "Removed from favourites" else "Saved to favourites" },
                onFailure = { friendlyFirestoreMessage(it, "Could not update favourites") }
            )
        }
    }

    fun reorderItems(order: Order, availableProducts: List<Product>) {
        viewModelScope.launch {
            var addedCount = 0
            order.itemsSummary.forEach { summary ->
                val pid = summary["productId"] as? String ?: return@forEach
                val qty = (summary["quantity"] as? Number)?.toLong() ?: 1L
                val prod = availableProducts.firstOrNull { it.id == pid }
                if (prod != null) {
                    if (orderRepo.addToCart(prod, qty).isSuccess) addedCount++
                }
            }
            _message.value = if (addedCount > 0) {
                "Added $addedCount items from ${order.orderRef} to your cart"
            } else {
                "No matching active products found to reorder"
            }
        }
    }

    fun placeOrderAndInitializePayment(
        buyerName: String,
        buyerShopName: String,
        buyerPhone: String,
        deliveryAddress: String,
        deliveryState: String,
        deliveryLga: String,
        deliveryLat: Double?,
        deliveryLng: Double?,
        settings: AdminSettings,
        paymentGateway: String,
        multiSellerConfirmed: Boolean,
        onOrderCreated: (Order) -> Unit
    ) {
        val currentCart = cartItems.value
        if (currentCart.isEmpty()) {
            _message.value = "Your cart is empty"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = orderRepo.placeMultiSellerOrder(
                buyerName = buyerName,
                buyerShopName = buyerShopName,
                buyerPhone = buyerPhone,
                deliveryAddress = deliveryAddress,
                deliveryState = deliveryState,
                deliveryLga = deliveryLga,
                deliveryLat = deliveryLat,
                deliveryLng = deliveryLng,
                cartItems = currentCart,
                settings = settings,
                paymentGateway = paymentGateway,
                multiSellerConfirmed = multiSellerConfirmed
            )
            _isBusy.value = false
            res.onSuccess { order ->
                _pendingPaymentOrder.value = order
                onOrderCreated(order)
                initializeOnlinePayment(order)
            }.onFailure { err ->
                _message.value = friendlyFirestoreMessage(err, "Checkout failed")
            }
        }
    }

    fun initializeOnlinePayment(order: Order) {
        viewModelScope.launch {
            _isBusy.value = true
            _pendingPaymentOrder.value = order
            val res = financeRepo.initializeGatewayPayment(
                orderId = order.id,
                reference = order.paymentReference,
                gateway = order.paymentMethod
            )
            _isBusy.value = false
            res.onSuccess { init ->
                _testCheckoutPreview.value = null
                _paymentInitResult.value = init
            }.onFailure { err ->
                if (err is PaymentBackendUnavailableException) {
                    _testCheckoutPreview.value = order
                } else {
                    _message.value = err.message ?: "Payment initialization failed"
                }
            }
        }
    }

    fun verifyOrderPayment(order: Order) {
        viewModelScope.launch {
            _isBusy.value = true
            _pendingPaymentOrder.value = order
            _verificationState.value = PaymentVerificationUiState.Verifying(order.orderRef)
            val res = financeRepo.verifyGatewayPayment(
                orderId = order.id,
                reference = order.paymentReference,
                gateway = order.paymentMethod
            )
            _isBusy.value = false
            when (res.status) {
                PaymentVerificationStatus.VERIFIED_PAID -> {
                    _paymentInitResult.value = null
                    _verificationState.value = PaymentVerificationUiState.Success(order.orderRef, res.message)
                    _message.value = res.message
                }
                PaymentVerificationStatus.PENDING -> {
                    _verificationState.value = PaymentVerificationUiState.Pending(order.orderRef, res.message)
                    _message.value = res.message
                }
                PaymentVerificationStatus.FAILED -> {
                    _verificationState.value = PaymentVerificationUiState.Failed(order.orderRef, res.message)
                    _message.value = res.message
                }
            }
        }
    }

    fun handlePaymentCallback(event: PaymentCallbackEvent) {
        viewModelScope.launch {
            val matchedOrder = buyerOrders.value.firstOrNull { it.paymentReference == event.reference }
                ?: _pendingPaymentOrder.value?.takeIf { it.paymentReference == event.reference }
                ?: orderRepo.findBuyerOrderByPaymentRef(currentUserId, event.reference)

            if (matchedOrder == null) {
                _verificationState.value = PaymentVerificationUiState.Failed(
                    orderRef = event.reference,
                    message = "Could not locate a matching order for payment reference ${event.reference}."
                )
                return@launch
            }

            _pendingPaymentOrder.value = matchedOrder
            if (matchedOrder.paymentStatus == PaymentStatus.PAID.name) {
                _paymentInitResult.value = null
                _verificationState.value = PaymentVerificationUiState.Success(
                    orderRef = matchedOrder.orderRef,
                    message = "Payment for ${matchedOrder.orderRef} is already verified and confirmed."
                )
                return@launch
            }

            if (event.gatewayStatus == "cancelled" || event.gatewayStatus == "canceled") {
                _verificationState.value = PaymentVerificationUiState.Pending(
                    orderRef = matchedOrder.orderRef,
                    message = "Checkout was closed before completion. Tap Verify Now if you were debited."
                )
                return@launch
            }

            verifyOrderPayment(matchedOrder)
        }
    }

    fun cancelUnpaidOrder(orderId: String) {
        viewModelScope.launch {
            val res = orderRepo.cancelUnpaidOrder(orderId)
            _message.value = res.fold(
                onSuccess = { "Order cancelled" },
                onFailure = { friendlyFirestoreMessage(it, "Could not cancel order") }
            )
        }
    }
}
