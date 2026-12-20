package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.friendlyFirestoreMessage
import com.example.data.CatalogRepository
import com.example.data.FinanceRepository
import com.example.data.OrderRepository
import com.example.data.UserRepository
import com.example.model.AdminSettings
import com.example.model.AdvertisementRecord
import com.example.model.ApprovalStatus
import com.example.model.AuditLog
import com.example.model.Category
import com.example.model.CommissionRecord
import com.example.model.Delivery
import com.example.model.DriverProfile
import com.example.model.ExpenseRecord
import com.example.model.MarketPrice
import com.example.model.Order
import com.example.model.PaymentRecord
import com.example.model.Product
import com.example.model.RefundRecord
import com.example.model.SellerOrder
import com.example.model.SellerProfile
import com.example.model.SettlementRecord
import com.example.model.SubscriptionRecord
import com.example.model.SupportTicket
import com.example.model.UserAccount
import com.example.model.UserRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val userRepo: UserRepository,
    private val catalogRepo: CatalogRepository,
    private val orderRepo: OrderRepository,
    private val financeRepo: FinanceRepository
) : ViewModel() {

    val users: StateFlow<List<UserAccount>> = userRepo.observeAllUsersForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sellers: StateFlow<List<SellerProfile>> = userRepo.observeAllSellersForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val drivers: StateFlow<List<DriverProfile>> = userRepo.observeAllDriversForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val categories: StateFlow<List<Category>> = catalogRepo.observeAllCategoriesForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val products: StateFlow<List<Product>> = catalogRepo.observeAllProductsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val marketPrices: StateFlow<List<MarketPrice>> = catalogRepo.observeActiveMarketPrices()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val orders: StateFlow<List<Order>> = orderRepo.observeAllOrdersForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sellerOrders: StateFlow<List<SellerOrder>> = orderRepo.observeAllSellerOrdersForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val deliveries: StateFlow<List<Delivery>> = orderRepo.observeAllDeliveriesForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val payments: StateFlow<List<PaymentRecord>> = financeRepo.observeAllPaymentsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val commissions: StateFlow<List<CommissionRecord>> = financeRepo.observeAllCommissionsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settlements: StateFlow<List<SettlementRecord>> = financeRepo.observeAllSettlementsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscriptions: StateFlow<List<SubscriptionRecord>> = financeRepo.observeAllSubscriptionsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val advertisements: StateFlow<List<AdvertisementRecord>> = financeRepo.observeAllAdsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val refunds: StateFlow<List<RefundRecord>> = financeRepo.observeAllRefundsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val expenses: StateFlow<List<ExpenseRecord>> = financeRepo.observeAllExpensesForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val supportTickets: StateFlow<List<SupportTicket>> = financeRepo.observeAllSupportTicketsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = financeRepo.observeAuditLogsForAdmin()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun updateUserStatus(userId: String, role: UserRole, status: ApprovalStatus, reason: String = "") {
        launchAdmin("User status updated to ${status.name}") {
            userRepo.adminUpdateApprovalStatus(userId, role, status, reason)
        }
    }

    fun seedDefaultCategories() {
        launchAdmin("Default wholesale categories initialized") {
            catalogRepo.seedDefaultCategoriesIfAdmin()
        }
    }

    fun createCategory(name: String, description: String) {
        launchAdmin("Category created") {
            catalogRepo.createCategory(name, description, (categories.value.size + 1).toLong())
        }
    }

    fun approveProductPrice(product: Product, approveProposed: Boolean, toggleFeatured: Boolean) {
        val targetPrice = if (approveProposed && product.proposedPriceNaira != null) {
            product.proposedPriceNaira
        } else {
            product.wholesalePriceNaira
        }
        launchAdmin("Product price & visibility updated") {
            catalogRepo.adminApproveProductPrice(product.id, targetPrice, toggleFeatured)
        }
    }

    fun upsertMarketPrice(
        existingId: String?,
        productName: String,
        categoryId: String,
        categoryName: String,
        unit: String,
        officialPrice: Double,
        minPrice: Double,
        maxPrice: Double,
        previousPrice: Double,
        effectiveDateText: String,
        notes: String?
    ) {
        launchAdmin("Official market price saved") {
            catalogRepo.upsertMarketPrice(
                existingId, productName, categoryId, categoryName, unit,
                officialPrice, minPrice, maxPrice, previousPrice, effectiveDateText, notes
            )
        }
    }

    fun assignDriver(delivery: Delivery, driver: DriverProfile) {
        launchAdmin("Driver ${driver.fullName} assigned to ${delivery.deliveryRef}") {
            orderRepo.adminAssignDriver(delivery, driver)
        }
    }

    fun autoAssignAvailableDriver(delivery: Delivery) {
        val candidate = drivers.value.firstOrNull {
            it.approvalEnum() == ApprovalStatus.APPROVED && it.available
        }
        if (candidate == null) {
            _message.value = "No approved available drivers online right now"
            return
        }
        assignDriver(delivery, candidate)
    }

    fun verifyOrderPaidAndGenerateLedgers(order: Order) {
        launchAdmin("Order ${order.orderRef} confirmed PAID and settlements/receipts generated") {
            financeRepo.adminVerifyAndMarkOrderPaid(order, sellerOrders.value)
        }
    }

    fun completeDeliveryAndSettleDriver(delivery: Delivery) {
        launchAdmin("Delivery ${delivery.deliveryRef} settled and driver receipt issued") {
            orderRepo.adminCompleteOrderDeliverySettlement(delivery)
        }
    }

    fun markSettlementPaid(settlementId: String) {
        launchAdmin("Settlement marked PAID") {
            financeRepo.adminApproveSettlement(settlementId)
        }
    }

    fun approveSubscription(sub: SubscriptionRecord) {
        launchAdmin("Subscription ${sub.plan} activated") {
            financeRepo.adminApproveSubscription(sub)
        }
    }

    fun approveAdvertisement(ad: AdvertisementRecord, approved: Boolean) {
        launchAdmin(if (approved) "Advertisement activated" else "Advertisement rejected") {
            financeRepo.adminApproveAdvertisement(ad, approved)
        }
    }

    fun resolveSupportTicket(
        ticket: SupportTicket,
        response: String,
        decision: String,
        issueRefund: Boolean,
        refundSellerId: String? = null,
        refundOrderId: String? = null,
        refundOrderRef: String? = null,
        refundBuyerId: String? = null,
        refundAmountNaira: Double? = null,
        commissionReversedNaira: Double? = null
    ) {
        launchAdmin("Support ticket resolved") {
            financeRepo.adminResolveSupportTicket(
                ticket = ticket,
                response = response,
                decision = decision,
                issueRefund = issueRefund,
                refundSellerId = refundSellerId,
                refundOrderId = refundOrderId,
                refundOrderRef = refundOrderRef,
                refundBuyerId = refundBuyerId,
                refundAmountNaira = refundAmountNaira,
                commissionReversedNaira = commissionReversedNaira
            )
        }
    }

    fun addExpense(title: String, category: String, amountNaira: Double, notes: String?) {
        launchAdmin("Operating expense recorded") {
            financeRepo.adminAddExpense(title, category, amountNaira, notes)
        }
    }

    fun saveSettings(settings: AdminSettings) {
        launchAdmin("Platform settings saved & audited") {
            financeRepo.adminSavePlatformSettings(settings)
        }
    }

    private fun launchAdmin(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val res = block()
            _message.value = res.fold(
                onSuccess = { successMsg },
                onFailure = { friendlyFirestoreMessage(it, "Administrative action failed") }
            )
        }
    }
}
