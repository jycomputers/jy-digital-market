package com.example.data

import android.content.Context
import com.example.R
import com.example.core.FirebaseEnvironment
import com.example.core.MarketplaceConstants
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.Category
import com.example.model.FavoriteProduct
import com.example.model.MarketPrice
import com.example.model.Product
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseEnvironment.auth()
) {
    constructor(context: Context) : this(
        FirebaseEnvironment.firestore(context)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeActiveCategories(): Flow<List<Category>> =
        db.collection("categories")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }

    fun observeAllCategoriesForAdmin(): Flow<List<Category>> =
        db.collection("categories").snapshots()
            .map { snap ->
                snap.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }

    fun observeActiveProducts(): Flow<List<Product>> =
        db.collection("products")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeSellerProducts(sellerId: String): Flow<List<Product>> =
        db.collection("products")
            .whereEqualTo("sellerId", sellerId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeAllProductsForAdmin(): Flow<List<Product>> =
        db.collection("products").snapshots()
            .map { snap ->
                snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeActiveMarketPrices(): Flow<List<MarketPrice>> =
        db.collection("market_prices")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(MarketPrice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeFavorites(userId: String): Flow<List<FavoriteProduct>> =
        db.collection("users").document(userId).collection("favorites")
            .snapshots()
            .map { snap ->
                snap.toObjects(FavoriteProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    suspend fun toggleFavorite(product: Product, currentlyFavorited: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/${product.id}"
        return try {
            val docRef = db.collection("users").document(uid).collection("favorites").document(product.id)
            if (currentlyFavorited) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "productId" to product.id,
                    "productName" to product.name,
                    "sellerId" to product.sellerId,
                    "storeName" to product.storeName,
                    "wholesalePriceNaira" to product.wholesalePriceNaira,
                    "unit" to product.unit,
                    "imageUrl" to product.imageUrl,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultCategoriesIfAdmin(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!AuthRepository.isAuthorizedAdmin(user)) {
            return Result.failure(IllegalStateException("Admin authorization required"))
        }
        return try {
            val batch = db.batch()
            MarketplaceConstants.DEFAULT_CATEGORIES.forEachIndexed { idx, (id, name, desc) ->
                val ref = db.collection("categories").document(id)
                batch.set(
                    ref,
                    mapOf(
                        "name" to name,
                        "description" to desc,
                        "iconName" to "category",
                        "sortOrder" to (idx + 1).toLong(),
                        "active" to true,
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
            handleFirestoreError(e, OperationType.WRITE, "categories")
            Result.failure(e)
        }
    }

    suspend fun createCategory(name: String, description: String, sortOrder: Long): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val docRef = db.collection("categories").document()
            docRef.set(
                mapOf(
                    "name" to name.trim(),
                    "description" to description.trim(),
                    "iconName" to "inventory_2",
                    "sortOrder" to sortOrder,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "categories")
            Result.failure(e)
        }
    }

    suspend fun createProduct(
        sellerId: String,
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
        imageUrl: String?,
        featured: Boolean = false
    ): Result<Unit> {
        return try {
            requireUserId()
            val docRef = db.collection("products").document()
            val payload = mapOf(
                "sellerId" to sellerId,
                "storeName" to storeName.trim(),
                "categoryId" to categoryId,
                "categoryName" to categoryName,
                "name" to name.trim(),
                "description" to description.trim(),
                "unit" to unit.trim(),
                "wholesalePriceNaira" to wholesalePriceNaira,
                "officialMarketPriceNaira" to officialMarketPriceNaira,
                "minOrderQuantity" to minOrderQuantity.coerceAtLeast(1L),
                "stockQuantity" to stockQuantity.coerceAtLeast(0L),
                "imageUrl" to imageUrl?.takeIf { it.isNotBlank() },
                "active" to true,
                "featured" to featured,
                "priceApprovalStatus" to "APPROVED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "products")
            Result.failure(e)
        }
    }

    suspend fun sellerUpdateProductInventory(
        productId: String,
        stockQuantity: Long,
        minOrderQuantity: Long,
        active: Boolean,
        proposedNewPriceNaira: Double?
    ): Result<Unit> {
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "stockQuantity" to stockQuantity.coerceAtLeast(0L),
                "minOrderQuantity" to minOrderQuantity.coerceAtLeast(1L),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (proposedNewPriceNaira != null && proposedNewPriceNaira > 0.0) {
                updates["proposedPriceNaira"] = proposedNewPriceNaira
                updates["priceApprovalStatus"] = "PENDING_REVIEW"
            }
            db.collection("products").document(productId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "products/$productId")
            Result.failure(e)
        }
    }

    suspend fun adminApproveProductPrice(productId: String, approvedPriceNaira: Double, featured: Boolean): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            db.collection("products").document(productId).update(
                mapOf(
                    "wholesalePriceNaira" to approvedPriceNaira,
                    "priceApprovalStatus" to "APPROVED",
                    "featured" to featured,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "products/$productId")
            Result.failure(e)
        }
    }

    suspend fun upsertMarketPrice(
        existingId: String?,
        productName: String,
        categoryId: String,
        categoryName: String,
        unit: String,
        officialPriceNaira: Double,
        minIndicativePriceNaira: Double,
        maxIndicativePriceNaira: Double,
        previousPriceNaira: Double,
        effectiveDateText: String,
        notes: String?
    ): Result<Unit> {
        return try {
            val admin = auth.currentUser ?: error("Not signed in")
            check(AuthRepository.isAuthorizedAdmin(admin)) { "Admin required" }
            val docRef = if (existingId.isNullOrBlank()) {
                db.collection("market_prices").document()
            } else {
                db.collection("market_prices").document(existingId)
            }
            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "productName" to productName.trim(),
                    "categoryId" to categoryId,
                    "categoryName" to categoryName,
                    "unit" to unit.trim(),
                    "officialPriceNaira" to officialPriceNaira,
                    "minIndicativePriceNaira" to minIndicativePriceNaira,
                    "maxIndicativePriceNaira" to maxIndicativePriceNaira,
                    "previousPriceNaira" to previousPriceNaira,
                    "effectiveDateText" to effectiveDateText.trim(),
                    "notes" to notes?.takeIf { it.isNotBlank() },
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "productName" to productName.trim(),
                    "categoryId" to categoryId,
                    "categoryName" to categoryName,
                    "unit" to unit.trim(),
                    "officialPriceNaira" to officialPriceNaira,
                    "minIndicativePriceNaira" to minIndicativePriceNaira,
                    "maxIndicativePriceNaira" to maxIndicativePriceNaira,
                    "previousPriceNaira" to previousPriceNaira,
                    "effectiveDateText" to effectiveDateText.trim(),
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!notes.isNullOrBlank()) updates["notes"] = notes.trim()
                docRef.update(updates).await()
            }
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorId" to admin.uid,
                    "actorEmail" to admin.email.orEmpty(),
                    "action" to "MARKET_PRICE_UPDATE",
                    "targetCollection" to "market_prices",
                    "targetId" to docRef.id,
                    "details" to "Updated $productName official price to ₦$officialPriceNaira (effective $effectiveDateText)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "market_prices")
            Result.failure(e)
        }
    }
}
