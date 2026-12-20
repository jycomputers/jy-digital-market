package com.example.data

import android.content.Context
import com.example.core.FirebaseEnvironment
import com.example.core.MarketplaceConstants
import com.example.core.OperationType
import com.example.core.generateReference
import com.example.core.handleFirestoreError
import com.example.model.AdType
import com.example.model.AdminSettings
import com.example.model.AdvertisementRecord
import com.example.model.AuditLog
import com.example.model.CommissionRecord
import com.example.model.ExpenseRecord
import com.example.model.NotificationRecord
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.ReceiptRecord
import com.example.model.RefundRecord
import com.example.model.SellerOrder
import com.example.model.SettlementRecord
import com.example.model.SubscriptionPlan
import com.example.model.SubscriptionRecord
import com.example.model.SupportTicket
import com.example.model.TicketCategory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PaymentInitializationResult(
    val authorizationUrl: String,
    val reference: String,
    val gateway: String
)

enum class PaymentVerificationStatus {
    VERIFIED_PAID,
    PENDING,
    FAILED
}

data class PaymentVerificationResult(
    val status: PaymentVerificationStatus,
    val message: String,
    val alreadyPaid: Boolean = false
)

class PaymentBackendUnavailableException(message: String) : IllegalStateException(message)

data class RefundInput(
    val orderId: String,
    val orderRef: String,
    val buyerId: String,
    val sellerId: String,
    val amountNaira: Double,
    val commissionReversedNaira: Double,
    val reason: String
)

fun validateRefundInput(input: RefundInput): Result<RefundInput> {
    if (input.sellerId.isBlank() || input.sellerId.equals("PLATFORM", ignoreCase = true)) {
        return Result.failure(IllegalArgumentException("A valid seller must be selected for refunds."))
    }
    if (!input.amountNaira.isFinite() || input.amountNaira <= 0.0) {
        return Result.failure(IllegalArgumentException("Refund amount must be greater than ₦0."))
    }
    if (!input.commissionReversedNaira.isFinite() || input.commissionReversedNaira < 0.0 || input.commissionReversedNaira > input.amountNaira) {
        return Result.failure(IllegalArgumentException("Reversed commission must be between ₦0 and the refund amount."))
    }
    if (input.orderId.isBlank() || input.orderRef.trim().length < 4) {
        return Result.failure(IllegalArgumentException("A valid order ID and reference are required."))
    }
    if (input.buyerId.isBlank()) {
        return Result.failure(IllegalArgumentException("Buyer ID is required for refund issuance."))
    }
    if (input.reason.trim().length < 3) {
        return Result.failure(IllegalArgumentException("Refund reason must be at least 3 characters."))
    }
    return Result.success(input)
}

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseEnvironment.auth()
) {
    constructor(context: Context) : this(
        FirebaseEnvironment.firestore(context)
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeAdminSettings(): Flow<AdminSettings> =
        db.collection("admin_settings")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.documents.firstOrNull()
                    ?.toObject(AdminSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: AdminSettings()
            }

    fun observeUserNotifications(uid: String): Flow<List<NotificationRecord>> =
        db.collection("notifications")
            .whereEqualTo("recipientId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(NotificationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeUserReceipts(uid: String): Flow<List<ReceiptRecord>> =
        db.collection("receipts")
            .whereEqualTo("ownerId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ReceiptRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeUserSupportTickets(uid: String): Flow<List<SupportTicket>> =
        db.collection("support_tickets")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeSellerSubscriptions(sellerId: String): Flow<List<SubscriptionRecord>> =
        db.collection("subscriptions")
            .whereEqualTo("sellerId", sellerId)
            .snapshots()
            .map { it.toObjects(SubscriptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeSellerAds(sellerId: String): Flow<List<AdvertisementRecord>> =
        db.collection("advertisements")
            .whereEqualTo("sellerId", sellerId)
            .snapshots()
            .map { it.toObjects(AdvertisementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeActiveAds(): Flow<List<AdvertisementRecord>> =
        db.collection("advertisements")
            .whereEqualTo("status", "ACTIVE")
            .snapshots()
            .map { it.toObjects(AdvertisementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeSellerSettlements(sellerId: String): Flow<List<SettlementRecord>> =
        db.collection("settlements")
            .whereEqualTo("recipientId", sellerId)
            .snapshots()
            .map { it.toObjects(SettlementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    // Admin Observations
    fun observeAllPaymentsForAdmin(): Flow<List<PaymentRecord>> =
        db.collection("payments").snapshots()
            .map { it.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllCommissionsForAdmin(): Flow<List<CommissionRecord>> =
        db.collection("commissions").snapshots()
            .map { it.toObjects(CommissionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllSettlementsForAdmin(): Flow<List<SettlementRecord>> =
        db.collection("settlements").snapshots()
            .map { it.toObjects(SettlementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllSubscriptionsForAdmin(): Flow<List<SubscriptionRecord>> =
        db.collection("subscriptions").snapshots()
            .map { it.toObjects(SubscriptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllAdsForAdmin(): Flow<List<AdvertisementRecord>> =
        db.collection("advertisements").snapshots()
            .map { it.toObjects(AdvertisementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllRefundsForAdmin(): Flow<List<RefundRecord>> =
        db.collection("refunds").snapshots()
            .map { it.toObjects(RefundRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllExpensesForAdmin(): Flow<List<ExpenseRecord>> =
        db.collection("expenses").snapshots()
            .map { it.toObjects(ExpenseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllSupportTicketsForAdmin(): Flow<List<SupportTicket>> =
        db.collection("support_tickets").snapshots()
            .map { it.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAuditLogsForAdmin(): Flow<List<AuditLog>> =
        db.collection("audit_logs").snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    /**
     * Calls deployed Firebase Cloud Function `initializePayment` to create a Paystack/Flutterwave
     * checkout URL using the server-side secret key (never stored in APK).
     * Note: Server reads authoritative order total directly from Firestore and ignores client amounts.
     */
    suspend fun initializeGatewayPayment(
        orderId: String,
        reference: String,
        gateway: String,
        paymentType: String = "ORDER"
    ): Result<PaymentInitializationResult> = withContext(Dispatchers.IO) {
        try {
            val user = auth.currentUser ?: error("User not signed in")
            val idToken = user.getIdToken(false).await().token ?: error("Unable to obtain Firebase ID token")
            val baseUrl = resolveFunctionsBaseUrl()
            val bodyJson = JSONObject().apply {
                put("orderId", orderId)
                put("reference", reference)
                put("email", user.email.orEmpty())
                put("gateway", gateway)
                put("paymentType", paymentType)
                put("callbackUrl", "jywholesale://payment-callback?reference=$reference")
            }.toString()

            val request = Request.Builder()
                .url("$baseUrl/initializePayment")
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsedErr = runCatching {
                        JSONObject(raw).optString("error", "")
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                    if (response.code == 404 || response.code == 502 || response.code == 503 || parsedErr == null) {
                        return@withContext Result.failure(
                            PaymentBackendUnavailableException(
                                parsedErr ?: "Cloud Functions payment gateway is not deployed on the Spark plan (HTTP ${response.code})."
                            )
                        )
                    }
                    return@withContext Result.failure(IllegalStateException(parsedErr))
                }
                val json = JSONObject(raw)
                val authUrl = json.getString("authorizationUrl")
                Result.success(PaymentInitializationResult(authUrl, reference, gateway))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                PaymentBackendUnavailableException(
                    "Payment Cloud Functions unreachable (${e.javaClass.simpleName}). Order saved locally/Spark as PENDING — Blaze deployment or local Functions Emulator required for gateway checkout."
                )
            )
        }
    }

    /**
     * Calls deployed Firebase Cloud Function `verifyPayment` to verify transaction with Paystack/Flutterwave
     * and atomically update Order -> PAID, SellerOrders, Commissions, Settlements, Stock, and Receipts on the backend.
     */
    suspend fun verifyGatewayPayment(
        orderId: String,
        reference: String,
        gateway: String
    ): PaymentVerificationResult = withContext(Dispatchers.IO) {
        try {
            val user = auth.currentUser ?: error("User not signed in")
            val idToken = user.getIdToken(false).await().token ?: error("Unable to obtain Firebase ID token")
            val baseUrl = resolveFunctionsBaseUrl()
            val bodyJson = JSONObject().apply {
                put("orderId", orderId)
                put("reference", reference)
                put("gateway", gateway)
            }.toString()

            val request = Request.Builder()
                .url("$baseUrl/verifyPayment")
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = try {
                        JSONObject(raw).optString("error", "Payment verification failed (${response.code})")
                    } catch (_: Exception) {
                        "Verification endpoint returned HTTP ${response.code}"
                    }
                    return@withContext if (response.code == 402) {
                        PaymentVerificationResult(
                            status = PaymentVerificationStatus.PENDING,
                            message = errMsg
                        )
                    } else {
                        PaymentVerificationResult(
                            status = PaymentVerificationStatus.FAILED,
                            message = errMsg
                        )
                    }
                }
                val json = JSONObject(raw)
                val statusStr = json.optString("status", "VERIFIED_PAID")
                val alreadyPaid = json.optBoolean("alreadyPaid", false)
                if (statusStr == "VERIFIED_PAID") {
                    PaymentVerificationResult(
                        status = PaymentVerificationStatus.VERIFIED_PAID,
                        message = if (alreadyPaid) "Payment already verified and confirmed." else "Payment verified and confirmed.",
                        alreadyPaid = alreadyPaid
                    )
                } else {
                    PaymentVerificationResult(
                        status = PaymentVerificationStatus.PENDING,
                        message = "Payment status: $statusStr"
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PaymentVerificationResult(
                status = PaymentVerificationStatus.PENDING,
                message = "Unable to verify payment right now (${e.javaClass.simpleName}). Tap Verify once connected."
            )
        }
    }

    private fun resolveFunctionsBaseUrl(): String =
        FirebaseEnvironment.resolveFunctionsBaseUrl()

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId).update(
                mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notificationIds: List<String>): Result<Unit> {
        if (notificationIds.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            notificationIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(
                        db.collection("notifications").document(id),
                        mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/batch_read")
            Result.failure(e)
        }
    }

    suspend fun submitSupportTicket(
        userName: String,
        userRole: String,
        category: TicketCategory,
        orderRef: String,
        subject: String,
        description: String,
        refundRequested: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("support_tickets").document().set(
                mapOf(
                    "userId" to uid,
                    "userName" to userName.trim(),
                    "userRole" to userRole,
                    "category" to category.name,
                    "orderRef" to orderRef.ifBlank { "GENERAL" },
                    "subject" to subject.trim(),
                    "description" to description.trim(),
                    "status" to "OPEN",
                    "refundRequested" to refundRequested,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "support_tickets")
            Result.failure(e)
        }
    }

    suspend fun sellerRequestSubscription(storeName: String, plan: SubscriptionPlan, settings: AdminSettings): Result<Unit> {
        return try {
            val uid = requireUserId()
            val price = when (plan) {
                SubscriptionPlan.BASIC -> 0.0
                SubscriptionPlan.PROFESSIONAL -> settings.proSubscriptionNaira
                SubscriptionPlan.PREMIUM -> settings.premiumSubscriptionNaira
            }
            val status = if (plan == SubscriptionPlan.BASIC) "ACTIVE" else "PENDING_PAYMENT"
            db.collection("subscriptions").document().set(
                mapOf(
                    "sellerId" to uid,
                    "storeName" to storeName,
                    "plan" to plan.name,
                    "priceNaira" to price,
                    "status" to status,
                    "paymentRef" to generateReference("SUB"),
                    "durationDays" to 30L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "subscriptions")
            Result.failure(e)
        }
    }

    suspend fun sellerRequestAdvertisement(
        storeName: String,
        adType: AdType,
        targetId: String,
        targetTitle: String,
        settings: AdminSettings
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val price = when (adType) {
                AdType.FEATURED_PRODUCT -> settings.featuredProductWeeklyNaira
                AdType.FEATURED_STORE -> settings.featuredStoreMonthlyNaira
                AdType.SPONSORED_CATEGORY -> settings.sponsoredCategoryMonthlyNaira
            }
            db.collection("advertisements").document().set(
                mapOf(
                    "sellerId" to uid,
                    "storeName" to storeName,
                    "adType" to adType.name,
                    "targetId" to targetId,
                    "targetTitle" to targetTitle,
                    "priceNaira" to price,
                    "durationDays" to adType.durationDays.toLong(),
                    "status" to "PENDING_PAYMENT",
                    "paymentRef" to generateReference("ADV"),
                    "impressions" to 0L,
                    "clicks" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "advertisements")
            Result.failure(e)
        }
    }

    suspend fun adminSavePlatformSettings(settings: AdminSettings): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val batch = db.batch()
            batch.set(
                db.collection("admin_settings").document("platform_config"),
                mapOf(
                    "goodsCommissionPercent" to settings.goodsCommissionPercent,
                    "deliveryFeeNaira" to settings.deliveryFeeNaira,
                    "driverAllocationNaira" to settings.driverAllocationNaira,
                    "platformDeliveryCommissionNaira" to settings.platformDeliveryCommissionNaira,
                    "proSubscriptionNaira" to settings.proSubscriptionNaira,
                    "premiumSubscriptionNaira" to settings.premiumSubscriptionNaira,
                    "featuredProductWeeklyNaira" to settings.featuredProductWeeklyNaira,
                    "featuredStoreMonthlyNaira" to settings.featuredStoreMonthlyNaira,
                    "sponsoredCategoryMonthlyNaira" to settings.sponsoredCategoryMonthlyNaira,
                    "autoAssignDriver" to settings.autoAssignDriver,
                    "paymentGatewayProvider" to settings.paymentGatewayProvider,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("delivery_settings").document("default"),
                mapOf(
                    "deliveryFeeNaira" to settings.deliveryFeeNaira,
                    "driverAllocationNaira" to settings.driverAllocationNaira,
                    "platformCommissionNaira" to settings.platformDeliveryCommissionNaira,
                    "autoAssignEnabled" to settings.autoAssignDriver,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorId" to admin.uid,
                    "actorEmail" to admin.email.orEmpty(),
                    "action" to "UPDATE_PLATFORM_SETTINGS",
                    "targetCollection" to "admin_settings",
                    "targetId" to "platform_config",
                    "details" to "Commission=${settings.goodsCommissionPercent}%, DeliveryFee=₦${settings.deliveryFeeNaira}, DriverPay=₦${settings.driverAllocationNaira}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admin_settings/platform_config")
            Result.failure(e)
        }
    }

    suspend fun adminVerifyAndMarkOrderPaid(order: Order, sellerOrders: List<SellerOrder>): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val nowText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            val batch = db.batch()

            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "paymentStatus" to PaymentStatus.PAID.name,
                    "orderStatus" to OrderStatus.CONFIRMED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            sellerOrders.filter { it.parentOrderId == order.id }.forEach { sOrder ->
                batch.update(
                    db.collection("seller_orders").document(sOrder.id),
                    mapOf(
                        "paymentStatus" to PaymentStatus.PAID.name,
                        "fulfillmentStatus" to "PENDING_ACCEPTANCE",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("commissions").document(),
                    mapOf(
                        "orderId" to order.id,
                        "sellerOrderId" to sOrder.id,
                        "sellerId" to sOrder.sellerId,
                        "type" to "GOODS_COMMISSION",
                        "grossAmountNaira" to sOrder.goodsSubtotalNaira,
                        "ratePercent" to sOrder.commissionRatePercent,
                        "commissionAmountNaira" to sOrder.commissionAmountNaira,
                        "status" to "RECORDED",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("settlements").document(),
                    mapOf(
                        "recipientId" to sOrder.sellerId,
                        "recipientType" to "SELLER",
                        "recipientName" to sOrder.storeName,
                        "orderRef" to order.orderRef,
                        "grossAmountNaira" to sOrder.goodsSubtotalNaira,
                        "deductionNaira" to sOrder.commissionAmountNaira,
                        "netPayoutNaira" to sOrder.sellerNetSettlementNaira,
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("receipts").document(),
                    mapOf(
                        "receiptNumber" to generateReference("RCP-SLR"),
                        "receiptType" to "SELLER_SALES",
                        "ownerId" to sOrder.sellerId,
                        "orderId" to order.id,
                        "orderRef" to order.orderRef,
                        "partyName" to order.buyerName,
                        "businessName" to sOrder.storeName,
                        "phone" to OrderRepository.normalizeReceiptPhone(order.buyerPhone),
                        "transactionRef" to order.paymentReference,
                        "paymentMethod" to order.paymentMethod,
                        "paymentStatus" to "PAID",
                        "goodsSubtotalNaira" to sOrder.goodsSubtotalNaira,
                        "deliveryFeeNaira" to 0.0,
                        "otherChargesNaira" to 0.0,
                        "commissionNaira" to sOrder.commissionAmountNaira,
                        "netAmountNaira" to sOrder.sellerNetSettlementNaira,
                        "totalPaidNaira" to sOrder.goodsSubtotalNaira,
                        "pickupAddress" to sOrder.storeAddress,
                        "deliveryAddress" to sOrder.deliveryAddress,
                        "lineItemsSummary" to sOrder.items.joinToString("\n") { "${it["quantity"]}x ${it["productName"]} @ ₦${it["unitPriceNaira"]}" },
                        "issuedAtText" to nowText,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Buyer purchase receipt
            batch.set(
                db.collection("receipts").document(),
                mapOf(
                    "receiptNumber" to generateReference("RCP-BUY"),
                    "receiptType" to "BUYER_PURCHASE",
                    "ownerId" to order.buyerId,
                    "orderId" to order.id,
                    "orderRef" to order.orderRef,
                    "partyName" to order.buyerName,
                    "businessName" to order.buyerShopName,
                    "phone" to OrderRepository.normalizeReceiptPhone(order.buyerPhone),
                    "transactionRef" to order.paymentReference,
                    "paymentMethod" to order.paymentMethod,
                    "paymentStatus" to "PAID",
                    "goodsSubtotalNaira" to order.goodsSubtotalNaira,
                    "deliveryFeeNaira" to order.deliveryFeeNaira,
                    "otherChargesNaira" to order.platformChargesNaira,
                    "commissionNaira" to 0.0,
                    "netAmountNaira" to order.totalAmountNaira,
                    "totalPaidNaira" to order.totalAmountNaira,
                    "pickupAddress" to MarketplaceConstants.APP_BRAND_NAME,
                    "deliveryAddress" to "${order.deliveryAddress}, ${order.deliveryLga}, ${order.deliveryState}",
                    "lineItemsSummary" to order.itemsSummary.joinToString("\n") { "${it["quantity"]}x ${it["productName"]} (${it["storeName"]}) = ₦${it["totalNaira"]}" },
                    "issuedAtText" to nowText,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "orders/${order.id}")
            Result.failure(e)
        }
    }

    suspend fun adminApproveSettlement(settlementId: String): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            db.collection("settlements").document(settlementId).update(
                mapOf(
                    "status" to "PAID",
                    "payoutReference" to generateReference("STL"),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "settlements/$settlementId")
            Result.failure(e)
        }
    }

    suspend fun adminApproveSubscription(sub: SubscriptionRecord): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val batch = db.batch()
            batch.update(
                db.collection("subscriptions").document(sub.id),
                mapOf("status" to "ACTIVE", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("sellers").document(sub.sellerId),
                mapOf("subscriptionPlan" to sub.plan, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("stores").document(sub.sellerId),
                mapOf(
                    "subscriptionPlan" to sub.plan,
                    "featured" to (sub.plan == SubscriptionPlan.PREMIUM.name),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "subscriptions/${sub.id}")
            Result.failure(e)
        }
    }

    suspend fun adminApproveAdvertisement(ad: AdvertisementRecord, approved: Boolean): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val batch = db.batch()
            batch.update(
                db.collection("advertisements").document(ad.id),
                mapOf("status" to if (approved) "ACTIVE" else "REJECTED", "updatedAt" to FieldValue.serverTimestamp())
            )
            if (approved && ad.adType == AdType.FEATURED_PRODUCT.name) {
                batch.update(
                    db.collection("products").document(ad.targetId),
                    mapOf("featured" to true, "updatedAt" to FieldValue.serverTimestamp())
                )
            } else if (approved && ad.adType == AdType.FEATURED_STORE.name) {
                batch.update(
                    db.collection("stores").document(ad.sellerId),
                    mapOf("featured" to true, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "advertisements/${ad.id}")
            Result.failure(e)
        }
    }

    suspend fun adminResolveSupportTicket(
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
    ): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }

            val validatedRefund = if (issueRefund) {
                val safeOrderRef = (refundOrderRef ?: ticket.orderRef).trim()
                val safeOrderId = (refundOrderId ?: safeOrderRef).trim()
                val candidate = RefundInput(
                    orderId = safeOrderId,
                    orderRef = safeOrderRef,
                    buyerId = (refundBuyerId ?: ticket.userId).trim(),
                    sellerId = refundSellerId.orEmpty().trim(),
                    amountNaira = refundAmountNaira ?: 0.0,
                    commissionReversedNaira = commissionReversedNaira ?: 0.0,
                    reason = decision.trim()
                )
                validateRefundInput(candidate).getOrThrow()
            } else null

            val batch = db.batch()
            batch.update(
                db.collection("support_tickets").document(ticket.id),
                mapOf(
                    "status" to "RESOLVED",
                    "adminResponse" to response.trim(),
                    "resolutionDecision" to decision.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (validatedRefund != null) {
                batch.set(
                    db.collection("refunds").document(),
                    mapOf(
                        "orderId" to validatedRefund.orderId,
                        "orderRef" to validatedRefund.orderRef,
                        "buyerId" to validatedRefund.buyerId,
                        "sellerId" to validatedRefund.sellerId,
                        "amountNaira" to validatedRefund.amountNaira,
                        "commissionReversedNaira" to validatedRefund.commissionReversedNaira,
                        "reason" to validatedRefund.reason,
                        "status" to "PROCESSED",
                        "processedBy" to admin.email.orEmpty(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                db.collection("notifications").document(),
                mapOf(
                    "recipientId" to ticket.userId,
                    "targetRole" to ticket.userRole,
                    "title" to "Support Ticket Resolved: ${ticket.subject}",
                    "body" to response.trim(),
                    "type" to "SUPPORT_RESOLVED",
                    "referenceId" to ticket.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "support_tickets/${ticket.id}")
            Result.failure(e)
        }
    }

    suspend fun adminAddExpense(title: String, category: String, amountNaira: Double, notes: String?): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val payload = mapOf(
                "title" to title.trim(),
                "category" to category.trim(),
                "amountNaira" to amountNaira,
                "notes" to notes?.takeIf { it.isNotBlank() },
                "recordedBy" to admin.email.orEmpty(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            db.collection("expenses").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "expenses")
            Result.failure(e)
        }
    }
}
