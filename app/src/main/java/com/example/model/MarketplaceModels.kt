package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.BUYER.name,
    val approvalStatus: String = ApprovalStatus.APPROVED.name,
    val shopOrBusinessName: String = "",
    val address: String = "",
    val state: String = "",
    val lga: String = "",
    val profilePhotoUrl: String? = null,
    val fcmToken: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.from(role)
    fun approvalEnum(): ApprovalStatus = ApprovalStatus.from(approvalStatus)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "fullName" to fullName,
        "email" to email,
        "phone" to phone,
        "role" to role,
        "approvalStatus" to approvalStatus,
        "shopOrBusinessName" to shopOrBusinessName,
        "address" to address,
        "state" to state,
        "lga" to lga,
        "profilePhotoUrl" to profilePhotoUrl,
        "fcmToken" to fcmToken,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class BuyerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val shopName: String = "",
    val phone: String = "",
    val email: String = "",
    val shopAddress: String = "",
    val state: String = "",
    val lga: String = "",
    val savedAddresses: List<String> = emptyList(),
    val profilePhotoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "fullName" to fullName,
        "shopName" to shopName,
        "phone" to phone,
        "email" to email,
        "shopAddress" to shopAddress,
        "state" to state,
        "lga" to lga,
        "savedAddresses" to savedAddresses.take(10),
        "profilePhotoUrl" to profilePhotoUrl,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class SellerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val businessName: String = "",
    val phone: String = "",
    val email: String = "",
    val storeAddress: String = "",
    val marketLocation: String = "",
    val state: String = "",
    val lga: String = "",
    val businessIdInfo: String = "",
    val profilePhotoUrl: String? = null,
    val storePhotoUrl: String? = null,
    val approvalStatus: String = ApprovalStatus.PENDING.name,
    val subscriptionPlan: String = SubscriptionPlan.BASIC.name,
    val totalSalesNaira: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun approvalEnum(): ApprovalStatus = ApprovalStatus.from(approvalStatus)
    fun planEnum(): SubscriptionPlan = SubscriptionPlan.from(subscriptionPlan)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "fullName" to fullName,
        "businessName" to businessName,
        "phone" to phone,
        "email" to email,
        "storeAddress" to storeAddress,
        "marketLocation" to marketLocation,
        "state" to state,
        "lga" to lga,
        "businessIdInfo" to businessIdInfo,
        "profilePhotoUrl" to profilePhotoUrl,
        "storePhotoUrl" to storePhotoUrl,
        "approvalStatus" to approvalStatus,
        "subscriptionPlan" to subscriptionPlan,
        "totalSalesNaira" to totalSalesNaira,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Storefront(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val storeName: String = "",
    val marketLocation: String = "",
    val state: String = "",
    val lga: String = "",
    val storePhotoUrl: String? = null,
    val featured: Boolean = false,
    val active: Boolean = false,
    val subscriptionPlan: String = SubscriptionPlan.BASIC.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "storeName" to storeName,
        "marketLocation" to marketLocation,
        "state" to state,
        "lga" to lga,
        "storePhotoUrl" to storePhotoUrl,
        "featured" to featured,
        "active" to active,
        "subscriptionPlan" to subscriptionPlan,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val residentialAddress: String = "",
    val state: String = "",
    val lga: String = "",
    val vehicleType: String = "",
    val vehiclePlateNumber: String = "",
    val idDocumentInfo: String = "",
    val profilePhotoUrl: String? = null,
    val approvalStatus: String = ApprovalStatus.PENDING.name,
    val available: Boolean = true,
    val completedDeliveries: Long = 0L,
    val totalEarningsNaira: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun approvalEnum(): ApprovalStatus = ApprovalStatus.from(approvalStatus)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "fullName" to fullName,
        "phone" to phone,
        "email" to email,
        "residentialAddress" to residentialAddress,
        "state" to state,
        "lga" to lga,
        "vehicleType" to vehicleType,
        "vehiclePlateNumber" to vehiclePlateNumber,
        "idDocumentInfo" to idDocumentInfo,
        "profilePhotoUrl" to profilePhotoUrl,
        "approvalStatus" to approvalStatus,
        "available" to available,
        "completedDeliveries" to completedDeliveries,
        "totalEarningsNaira" to totalEarningsNaira,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val iconName: String = "inventory",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val name: String = "",
    val description: String = "",
    val unit: String = "",
    val wholesalePriceNaira: Double = 0.0,
    val officialMarketPriceNaira: Double = 0.0,
    val minOrderQuantity: Long = 1L,
    val stockQuantity: Long = 0L,
    val imageUrl: String? = null,
    val active: Boolean = true,
    val featured: Boolean = false,
    val priceApprovalStatus: String = "APPROVED",
    val proposedPriceNaira: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketPrice(
    @DocumentId val id: String = "",
    val productName: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val unit: String = "",
    val officialPriceNaira: Double = 0.0,
    val minIndicativePriceNaira: Double = 0.0,
    val maxIndicativePriceNaira: Double = 0.0,
    val previousPriceNaira: Double = 0.0,
    val effectiveDateText: String = "",
    val notes: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val productName: String = "",
    val unit: String = "",
    val unitPriceNaira: Double = 0.0,
    val minOrderQuantity: Long = 1L,
    val quantity: Long = 1L,
    val imageUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val lineTotalNaira: Double get() = unitPriceNaira * quantity
}

@Keep
@IgnoreExtraProperties
data class FavoriteProduct(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val wholesalePriceNaira: Double = 0.0,
    val unit: String = "",
    val imageUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val orderRef: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val buyerShopName: String = "",
    val buyerPhone: String = "",
    val deliveryAddress: String = "",
    val deliveryState: String = "",
    val deliveryLga: String = "",
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val goodsSubtotalNaira: Double = 0.0,
    val deliveryFeeNaira: Double = 5000.0,
    val platformChargesNaira: Double = 0.0,
    val totalAmountNaira: Double = 0.0,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val paymentMethod: String = "PAYSTACK",
    val paymentReference: String = "",
    val orderStatus: String = OrderStatus.PLACED.name,
    val sellerIds: List<String> = emptyList(),
    val itemCount: Long = 0L,
    val itemsSummary: List<Map<String, Any>> = emptyList(),
    val multiSellerConfirmed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun paymentStatusEnum(): PaymentStatus = PaymentStatus.from(paymentStatus)
    fun orderStatusEnum(): OrderStatus = OrderStatus.from(orderStatus)
}

@Keep
@IgnoreExtraProperties
data class SellerOrder(
    @DocumentId val id: String = "",
    val parentOrderId: String = "",
    val orderRef: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val buyerShopName: String = "",
    val buyerPhone: String = "",
    val deliveryAddress: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val storeAddress: String = "",
    val driverId: String? = null,
    val driverName: String? = null,
    val items: List<Map<String, Any>> = emptyList(),
    val goodsSubtotalNaira: Double = 0.0,
    val commissionRatePercent: Double = 2.0,
    val commissionAmountNaira: Double = 0.0,
    val sellerNetSettlementNaira: Double = 0.0,
    val fulfillmentStatus: String = FulfillmentStatus.AWAITING_PAYMENT.name,
    val settlementStatus: String = "PENDING",
    val paymentStatus: String = PaymentStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun fulfillmentEnum(): FulfillmentStatus = FulfillmentStatus.from(fulfillmentStatus)
}

@Keep
@IgnoreExtraProperties
data class Delivery(
    @DocumentId val id: String = "",
    val deliveryRef: String = "",
    val parentOrderId: String = "",
    val sellerOrderId: String = "",
    val orderRef: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val pickupAddress: String = "",
    val pickupLat: Double? = null,
    val pickupLng: Double? = null,
    val buyerId: String = "",
    val buyerName: String = "",
    val buyerPhone: String = "",
    val deliveryAddress: String = "",
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val driverId: String? = null,
    val driverName: String? = null,
    val driverPhone: String? = null,
    val itemsSummary: String = "",
    val deliveryFeeNaira: Double = 5000.0,
    val driverAllocationNaira: Double = 4000.0,
    val platformDeliveryCommissionNaira: Double = 1000.0,
    val status: String = DeliveryStatus.UNASSIGNED.name,
    val proofOfCollectionUrl: String? = null,
    val proofOfDeliveryUrl: String? = null,
    val driverSignatureName: String? = null,
    val estimatedDistanceKm: Double? = null,
    val driverCurrentLat: Double? = null,
    val driverCurrentLng: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): DeliveryStatus = DeliveryStatus.from(status)
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val transactionRef: String = "",
    val orderId: String = "",
    val orderRef: String = "",
    val userId: String = "",
    val userRole: String = UserRole.BUYER.name,
    val paymentType: String = "ORDER",
    val gateway: String = "PAYSTACK",
    val amountNaira: Double = 0.0,
    val gatewayFeeNaira: Double = 0.0,
    val status: String = "INITIALIZED",
    val authorizationUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommissionRecord(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val sellerOrderId: String = "",
    val sellerId: String = "",
    val type: String = "GOODS_COMMISSION",
    val grossAmountNaira: Double = 0.0,
    val ratePercent: Double = 2.0,
    val commissionAmountNaira: Double = 0.0,
    val status: String = "RECORDED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SettlementRecord(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val recipientType: String = "SELLER",
    val recipientName: String = "",
    val orderRef: String = "",
    val grossAmountNaira: Double = 0.0,
    val deductionNaira: Double = 0.0,
    val netPayoutNaira: Double = 0.0,
    val status: String = "PENDING",
    val payoutReference: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val plan: String = SubscriptionPlan.BASIC.name,
    val priceNaira: Double = 0.0,
    val status: String = "ACTIVE",
    val paymentRef: String = "",
    val durationDays: Long = 30L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdvertisementRecord(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val storeName: String = "",
    val adType: String = AdType.FEATURED_PRODUCT.name,
    val targetId: String = "",
    val targetTitle: String = "",
    val priceNaira: Double = 2000.0,
    val durationDays: Long = 7L,
    val status: String = "PENDING_PAYMENT",
    val paymentRef: String = "",
    val impressions: Long = 0L,
    val clicks: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReceiptRecord(
    @DocumentId val id: String = "",
    val receiptNumber: String = "",
    val receiptType: String = ReceiptType.BUYER_PURCHASE.name,
    val ownerId: String = "",
    val orderId: String = "",
    val orderRef: String = "",
    val partyName: String = "",
    val businessName: String = "",
    val phone: String = "",
    val transactionRef: String = "",
    val paymentMethod: String = "PAYSTACK",
    val paymentStatus: String = "PAID",
    val goodsSubtotalNaira: Double = 0.0,
    val deliveryFeeNaira: Double = 0.0,
    val otherChargesNaira: Double = 0.0,
    val commissionNaira: Double = 0.0,
    val netAmountNaira: Double = 0.0,
    val totalPaidNaira: Double = 0.0,
    val pickupAddress: String = "",
    val deliveryAddress: String = "",
    val lineItemsSummary: String = "",
    val issuedAtText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationRecord(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val targetRole: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "GENERAL",
    val referenceId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userRole: String = "",
    val category: String = TicketCategory.FEEDBACK.name,
    val orderRef: String = "",
    val subject: String = "",
    val description: String = "",
    val status: String = "OPEN",
    val adminResponse: String? = null,
    val resolutionDecision: String? = null,
    val refundRequested: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RefundRecord(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val orderRef: String = "",
    val buyerId: String = "",
    val sellerId: String = "",
    val amountNaira: Double = 0.0,
    val commissionReversedNaira: Double = 0.0,
    val reason: String = "",
    val status: String = "PENDING",
    val processedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminSettings(
    @DocumentId val id: String = "",
    val goodsCommissionPercent: Double = 2.0,
    val deliveryFeeNaira: Double = 5000.0,
    val driverAllocationNaira: Double = 4000.0,
    val platformDeliveryCommissionNaira: Double = 1000.0,
    val proSubscriptionNaira: Double = 5000.0,
    val premiumSubscriptionNaira: Double = 10000.0,
    val featuredProductWeeklyNaira: Double = 2000.0,
    val featuredStoreMonthlyNaira: Double = 5000.0,
    val sponsoredCategoryMonthlyNaira: Double = 10000.0,
    val autoAssignDriver: Boolean = false,
    val paymentGatewayProvider: String = "PAYSTACK",
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "",
    val amountNaira: Double = 0.0,
    val notes: String? = null,
    val recordedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
