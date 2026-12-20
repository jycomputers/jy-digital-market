package com.example.data

import android.content.Context
import com.example.R
import com.example.core.FirebaseEnvironment
import com.example.core.MarketplaceConstants
import com.example.core.OperationType
import com.example.core.estimateDistanceKm
import com.example.core.generateReference
import com.example.core.handleFirestoreError
import com.example.model.AdminSettings
import com.example.model.CartItem
import com.example.model.Delivery
import com.example.model.DeliveryStatus
import com.example.model.DriverProfile
import com.example.model.FulfillmentStatus
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.SellerOrder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OrderRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseEnvironment.auth()
) {
    constructor(context: Context) : this(
        FirebaseEnvironment.firestore(context)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    companion object {
        fun normalizeReceiptPhone(primary: String?, fallback: String? = null): String {
            val first = primary?.trim().orEmpty()
            if (first.length >= 3) return first.take(30)
            val second = fallback?.trim().orEmpty()
            if (second.length >= 3) return second.take(30)
            return "N/A"
        }
    }

    suspend fun findBuyerOrderByPaymentRef(buyerId: String, paymentReference: String): Order? {
        return try {
            val snap = db.collection("orders")
                .whereEqualTo("buyerId", buyerId)
                .whereEqualTo("paymentReference", paymentReference)
                .limit(1)
                .get()
                .await()
            snap.documents.firstOrNull()
                ?.toObject(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun observeCart(uid: String): Flow<List<CartItem>> =
        db.collection("carts").document(uid).collection("items")
            .snapshots()
            .map { it.toObjects(CartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeBuyerOrders(uid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("buyerId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeBuyerDeliveries(uid: String): Flow<List<Delivery>> =
        db.collection("deliveries")
            .whereEqualTo("buyerId", uid)
            .snapshots()
            .map { it.toObjects(Delivery::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeSellerOrders(sellerId: String): Flow<List<SellerOrder>> =
        db.collection("seller_orders")
            .whereEqualTo("sellerId", sellerId)
            .snapshots()
            .map { snap ->
                snap.toObjects(SellerOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeDriverDeliveries(driverId: String): Flow<List<Delivery>> =
        db.collection("deliveries")
            .whereEqualTo("driverId", driverId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Delivery::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeAllOrdersForAdmin(): Flow<List<Order>> =
        db.collection("orders").snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeAllSellerOrdersForAdmin(): Flow<List<SellerOrder>> =
        db.collection("seller_orders").snapshots()
            .map { snap ->
                snap.toObjects(SellerOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeAllDeliveriesForAdmin(): Flow<List<Delivery>> =
        db.collection("deliveries").snapshots()
            .map { snap ->
                snap.toObjects(Delivery::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun addToCart(product: Product, quantity: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeQty = quantity.coerceAtLeast(product.minOrderQuantity)
        return try {
            val docRef = db.collection("carts").document(uid).collection("items").document(product.id)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val currentQty = (existing.getLong("quantity") ?: 0L)
                docRef.update(
                    mapOf(
                        "quantity" to (currentQty + safeQty),
                        "unitPriceNaira" to product.wholesalePriceNaira,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "productId" to product.id,
                    "sellerId" to product.sellerId,
                    "storeName" to product.storeName,
                    "productName" to product.name,
                    "unit" to product.unit,
                    "unitPriceNaira" to product.wholesalePriceNaira,
                    "minOrderQuantity" to product.minOrderQuantity,
                    "quantity" to safeQty,
                    "imageUrl" to product.imageUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "carts/$uid/items")
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(productId: String, newQty: Long, minQty: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val docRef = db.collection("carts").document(uid).collection("items").document(productId)
            if (newQty <= 0L) {
                docRef.delete().await()
            } else {
                docRef.update(
                    mapOf(
                        "quantity" to newQty.coerceAtLeast(minQty),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "carts/$uid/items/$productId")
            Result.failure(e)
        }
    }

    suspend fun removeFromCart(productId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("carts").document(uid).collection("items").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "carts/$uid/items/$productId")
            Result.failure(e)
        }
    }

    /**
     * Multi-seller checkout: creates one parent Order (PENDING payment), splits into SellerOrders,
     * creates unassigned Delivery records, initializes a PaymentRecord, and clears the cart.
     */
    suspend fun placeMultiSellerOrder(
        buyerName: String,
        buyerShopName: String,
        buyerPhone: String,
        deliveryAddress: String,
        deliveryState: String,
        deliveryLga: String,
        deliveryLat: Double?,
        deliveryLng: Double?,
        cartItems: List<CartItem>,
        settings: AdminSettings,
        paymentGateway: String,
        multiSellerConfirmed: Boolean
    ): Result<Order> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (cartItems.isEmpty()) return Result.failure(IllegalStateException("Shopping cart is empty"))

        return try {
            val orderRef = generateReference("JYW")
            val paymentRef = generateReference("PSK")
            val orderDoc = db.collection("orders").document()
            val goodsSubtotal = cartItems.sumOf { it.lineTotalNaira }
            val sellerGroups = cartItems.groupBy { it.sellerId }
            val deliveryFee = settings.deliveryFeeNaira
            val totalPayable = goodsSubtotal + deliveryFee
            val commissionRate = settings.goodsCommissionPercent

            val summaryList = cartItems.take(50).map {
                mapOf(
                    "productId" to it.productId,
                    "productName" to it.productName,
                    "storeName" to it.storeName,
                    "unit" to it.unit,
                    "quantity" to it.quantity,
                    "unitPriceNaira" to it.unitPriceNaira,
                    "totalNaira" to it.lineTotalNaira
                )
            }

            val batch = db.batch()
            val parentOrderMap = mutableMapOf<String, Any>(
                "orderRef" to orderRef,
                "buyerId" to uid,
                "buyerName" to buyerName.trim(),
                "buyerShopName" to buyerShopName.trim(),
                "buyerPhone" to buyerPhone.trim(),
                "deliveryAddress" to deliveryAddress.trim(),
                "deliveryState" to deliveryState.trim(),
                "deliveryLga" to deliveryLga.trim(),
                "goodsSubtotalNaira" to goodsSubtotal,
                "deliveryFeeNaira" to deliveryFee,
                "platformChargesNaira" to 0.0,
                "totalAmountNaira" to totalPayable,
                "paymentStatus" to PaymentStatus.PENDING.name,
                "paymentMethod" to paymentGateway,
                "paymentReference" to paymentRef,
                "orderStatus" to OrderStatus.PLACED.name,
                "sellerIds" to sellerGroups.keys.toList().take(20),
                "itemCount" to cartItems.sumOf { it.quantity },
                "itemsSummary" to summaryList,
                "multiSellerConfirmed" to multiSellerConfirmed,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (deliveryLat != null) parentOrderMap["deliveryLat"] = deliveryLat
            if (deliveryLng != null) parentOrderMap["deliveryLng"] = deliveryLng
            batch.set(orderDoc, parentOrderMap)

            // Split into SellerOrders and unassigned Deliveries
            val sellerCount = sellerGroups.size.coerceAtLeast(1)
            val perSellerDeliveryFee = deliveryFee / sellerCount
            val perSellerDriverPay = settings.driverAllocationNaira / sellerCount
            val perSellerDeliveryComm = settings.platformDeliveryCommissionNaira / sellerCount

            sellerGroups.forEach { (sellerId, items) ->
                val sellerSubtotal = items.sumOf { it.lineTotalNaira }
                val commissionAmt = (sellerSubtotal * commissionRate) / 100.0
                val netSettlement = sellerSubtotal - commissionAmt
                val storeName = items.firstOrNull()?.storeName ?: "Wholesale Store"
                val sellerOrderDoc = db.collection("seller_orders").document()

                val sellerItems = items.map {
                    mapOf(
                        "productId" to it.productId,
                        "productName" to it.productName,
                        "unit" to it.unit,
                        "quantity" to it.quantity,
                        "unitPriceNaira" to it.unitPriceNaira,
                        "totalNaira" to it.lineTotalNaira
                    )
                }

                batch.set(
                    sellerOrderDoc,
                    mapOf(
                        "parentOrderId" to orderDoc.id,
                        "orderRef" to orderRef,
                        "buyerId" to uid,
                        "buyerName" to buyerName.trim(),
                        "buyerShopName" to buyerShopName.trim(),
                        "buyerPhone" to buyerPhone.trim(),
                        "deliveryAddress" to "${deliveryAddress.trim()}, $deliveryLga, $deliveryState",
                        "sellerId" to sellerId,
                        "storeName" to storeName,
                        "storeAddress" to "Verified Wholesale Store ($storeName)",
                        "items" to sellerItems,
                        "goodsSubtotalNaira" to sellerSubtotal,
                        "commissionRatePercent" to commissionRate,
                        "commissionAmountNaira" to commissionAmt,
                        "sellerNetSettlementNaira" to netSettlement,
                        "fulfillmentStatus" to FulfillmentStatus.AWAITING_PAYMENT.name,
                        "settlementStatus" to "PENDING",
                        "paymentStatus" to PaymentStatus.PENDING.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val deliveryDoc = db.collection("deliveries").document()
                val deliveryMap = mutableMapOf<String, Any>(
                    "deliveryRef" to generateReference("DEL"),
                    "parentOrderId" to orderDoc.id,
                    "sellerOrderId" to sellerOrderDoc.id,
                    "orderRef" to orderRef,
                    "sellerId" to sellerId,
                    "storeName" to storeName,
                    "pickupAddress" to "Wholesale Store: $storeName",
                    "buyerId" to uid,
                    "buyerName" to buyerName.trim(),
                    "buyerPhone" to buyerPhone.trim(),
                    "deliveryAddress" to "${deliveryAddress.trim()}, $deliveryLga, $deliveryState",
                    "itemsSummary" to items.joinToString(", ") { "${it.quantity}x ${it.productName}" }.take(580),
                    "deliveryFeeNaira" to perSellerDeliveryFee,
                    "driverAllocationNaira" to perSellerDriverPay,
                    "platformDeliveryCommissionNaira" to perSellerDeliveryComm,
                    "status" to DeliveryStatus.UNASSIGNED.name,
                    "estimatedDistanceKm" to estimateDistanceKm(6.5244, 3.3792, deliveryLat ?: 6.4541, deliveryLng ?: 3.3947),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (deliveryLat != null) deliveryMap["deliveryLat"] = deliveryLat
                if (deliveryLng != null) deliveryMap["deliveryLng"] = deliveryLng
                batch.set(deliveryDoc, deliveryMap)
            }

            // Initialize PaymentRecord (server-side Cloud Function will verify payment)
            val paymentDoc = db.collection("payments").document()
            batch.set(
                paymentDoc,
                mapOf(
                    "transactionRef" to paymentRef,
                    "orderId" to orderDoc.id,
                    "orderRef" to orderRef,
                    "userId" to uid,
                    "userRole" to "BUYER",
                    "paymentType" to "ORDER",
                    "gateway" to paymentGateway,
                    "amountNaira" to totalPayable,
                    "gatewayFeeNaira" to (totalPayable * 0.015).coerceAtMost(2000.0),
                    "status" to "INITIALIZED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Notification to buyer
            batch.set(
                db.collection("notifications").document(),
                mapOf(
                    "recipientId" to uid,
                    "targetRole" to "BUYER",
                    "title" to "Order Placed: $orderRef",
                    "body" to "Complete your ${paymentGateway} payment of ₦${totalPayable.toLong()} to confirm fulfillment.",
                    "type" to "ORDER_PLACED",
                    "referenceId" to orderDoc.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Clear cart
            cartItems.forEach { item ->
                batch.delete(db.collection("carts").document(uid).collection("items").document(item.id))
            }

            batch.commit().await()

            Result.success(
                Order(
                    id = orderDoc.id,
                    orderRef = orderRef,
                    buyerId = uid,
                    buyerName = buyerName,
                    buyerShopName = buyerShopName,
                    buyerPhone = buyerPhone,
                    deliveryAddress = deliveryAddress,
                    deliveryState = deliveryState,
                    deliveryLga = deliveryLga,
                    goodsSubtotalNaira = goodsSubtotal,
                    deliveryFeeNaira = deliveryFee,
                    totalAmountNaira = totalPayable,
                    paymentStatus = PaymentStatus.PENDING.name,
                    paymentMethod = paymentGateway,
                    paymentReference = paymentRef,
                    orderStatus = OrderStatus.PLACED.name,
                    sellerIds = sellerGroups.keys.toList(),
                    itemCount = cartItems.sumOf { it.quantity },
                    itemsSummary = summaryList,
                    multiSellerConfirmed = multiSellerConfirmed
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "orders")
            Result.failure(e)
        }
    }

    suspend fun cancelUnpaidOrder(orderId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to OrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "orders/$orderId")
            Result.failure(e)
        }
    }

    suspend fun sellerUpdateFulfillment(sellerOrderId: String, newStatus: FulfillmentStatus): Result<Unit> {
        return try {
            requireUserId()
            db.collection("seller_orders").document(sellerOrderId).update(
                mapOf(
                    "fulfillmentStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "seller_orders/$sellerOrderId")
            Result.failure(e)
        }
    }

    suspend fun driverUpdateDeliveryStatus(
        deliveryId: String,
        newStatus: DeliveryStatus,
        proofUrl: String? = null,
        signatureName: String? = null,
        lat: Double? = null,
        lng: Double? = null
    ): Result<Unit> {
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!proofUrl.isNullOrBlank()) {
                if (newStatus == DeliveryStatus.GOODS_COLLECTED) {
                    updates["proofOfCollectionUrl"] = proofUrl
                } else {
                    updates["proofOfDeliveryUrl"] = proofUrl
                }
            }
            if (!signatureName.isNullOrBlank()) updates["driverSignatureName"] = signatureName.trim()
            if (lat != null) updates["driverCurrentLat"] = lat
            if (lng != null) updates["driverCurrentLng"] = lng

            db.collection("deliveries").document(deliveryId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "deliveries/$deliveryId")
            Result.failure(e)
        }
    }

    suspend fun adminAssignDriver(
        delivery: Delivery,
        driver: DriverProfile
    ): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val batch = db.batch()
            batch.update(
                db.collection("deliveries").document(delivery.id),
                mapOf(
                    "driverId" to driver.userId,
                    "driverName" to driver.fullName,
                    "driverPhone" to driver.phone,
                    "status" to DeliveryStatus.ASSIGNED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("seller_orders").document(delivery.sellerOrderId),
                mapOf(
                    "driverId" to driver.userId,
                    "driverName" to driver.fullName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("notifications").document(),
                mapOf(
                    "recipientId" to driver.userId,
                    "targetRole" to "DRIVER",
                    "title" to "New Delivery Assigned: ${delivery.deliveryRef}",
                    "body" to "Collect from ${delivery.storeName} (${delivery.pickupAddress}) and deliver to ${delivery.buyerName}.",
                    "type" to "DELIVERY_ASSIGNED",
                    "referenceId" to delivery.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorId" to admin.uid,
                    "actorEmail" to admin.email.orEmpty(),
                    "action" to "ASSIGN_DRIVER",
                    "targetCollection" to "deliveries",
                    "targetId" to delivery.id,
                    "details" to "Assigned driver ${driver.fullName} to ${delivery.deliveryRef}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "deliveries/${delivery.id}")
            Result.failure(e)
        }
    }

    suspend fun adminCompleteOrderDeliverySettlement(delivery: Delivery): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val batch = db.batch()
            val nowText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

            batch.update(
                db.collection("deliveries").document(delivery.id),
                mapOf("status" to DeliveryStatus.DELIVERED.name, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("seller_orders").document(delivery.sellerOrderId),
                mapOf(
                    "fulfillmentStatus" to FulfillmentStatus.DELIVERED.name,
                    "settlementStatus" to "APPROVED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("orders").document(delivery.parentOrderId),
                mapOf("orderStatus" to OrderStatus.DELIVERED.name, "updatedAt" to FieldValue.serverTimestamp())
            )

            // Driver settlement + delivery commission ledger
            if (!delivery.driverId.isNullOrBlank()) {
                batch.set(
                    db.collection("settlements").document(),
                    mapOf(
                        "recipientId" to delivery.driverId,
                        "recipientType" to "DRIVER",
                        "recipientName" to (delivery.driverName ?: "Delivery Driver"),
                        "orderRef" to delivery.orderRef,
                        "grossAmountNaira" to delivery.deliveryFeeNaira,
                        "deductionNaira" to delivery.platformDeliveryCommissionNaira,
                        "netPayoutNaira" to delivery.driverAllocationNaira,
                        "status" to "APPROVED",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("receipts").document(),
                    mapOf(
                        "receiptNumber" to generateReference("RCP-DRV"),
                        "receiptType" to "DELIVERY_DRIVER",
                        "ownerId" to delivery.driverId,
                        "orderId" to delivery.parentOrderId,
                        "orderRef" to delivery.orderRef,
                        "partyName" to (delivery.driverName ?: "Driver"),
                        "businessName" to MarketplaceConstants.APP_BRAND_NAME,
                        "phone" to normalizeReceiptPhone(delivery.driverPhone, delivery.buyerPhone),
                        "transactionRef" to delivery.deliveryRef,
                        "paymentMethod" to "PLATFORM_SETTLEMENT",
                        "paymentStatus" to "APPROVED",
                        "goodsSubtotalNaira" to 0.0,
                        "deliveryFeeNaira" to delivery.deliveryFeeNaira,
                        "otherChargesNaira" to 0.0,
                        "commissionNaira" to delivery.platformDeliveryCommissionNaira,
                        "netAmountNaira" to delivery.driverAllocationNaira,
                        "totalPaidNaira" to delivery.driverAllocationNaira,
                        "pickupAddress" to delivery.pickupAddress,
                        "deliveryAddress" to delivery.deliveryAddress,
                        "lineItemsSummary" to delivery.itemsSummary,
                        "issuedAtText" to nowText,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "deliveries/${delivery.id}")
            Result.failure(e)
        }
    }
}
