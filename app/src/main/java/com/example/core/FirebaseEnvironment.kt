package com.example.core

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.model.Product
import com.example.model.ReceiptRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.concurrent.atomic.AtomicBoolean

enum class ProductSortOption(val label: String) {
    FEATURED("Featured"),
    PRICE_LOW_HIGH("Lowest Price"),
    PRICE_HIGH_LOW("Highest Price")
}

data class PlatformServiceDiagnostics(
    val projectId: String,
    val projectNumber: String,
    val databaseId: String,
    val isEmulatorMode: Boolean,
    val functionsBaseUrl: String,
    val sparkActiveCapabilities: List<String>,
    val blazeRequiredCapabilities: List<String>
)

object FirebaseEnvironment {
    const val PROJECT_ID = "gen-lang-client-0290305203"
    const val PROJECT_NUMBER = "81493005103"
    const val DATABASE_ID = "ai-studio-android-jywholes-15334bd5-3fec-4a0c-a198-dbc86bfbe9ac"
    const val EMULATOR_HOST = "10.0.2.2"
    const val FIRESTORE_EMULATOR_PORT = 8085
    const val AUTH_EMULATOR_PORT = 9099
    const val FUNCTIONS_EMULATOR_PORT = 5001

    private val authEmulatorConfigured = AtomicBoolean(false)
    private val firestoreEmulatorConfigured = AtomicBoolean(false)

    fun isEmulatorEnabled(): Boolean {
        if (!BuildConfig.DEBUG) return false
        val configured = readBuildConfigString("USE_FIREBASE_EMULATOR")
        return configured.equals("true", ignoreCase = true)
    }

    fun auth(): FirebaseAuth {
        val instance = Firebase.auth
        if (isEmulatorEnabled() && authEmulatorConfigured.compareAndSet(false, true)) {
            runCatching { instance.useEmulator(EMULATOR_HOST, AUTH_EMULATOR_PORT) }
        }
        return instance
    }

    fun firestore(context: Context): FirebaseFirestore {
        val dbId = runCatching {
            context.applicationContext.getString(R.string.firestore_database_id)
        }.getOrDefault(DATABASE_ID)
        val instance = FirebaseFirestore.getInstance(dbId)
        if (isEmulatorEnabled() && firestoreEmulatorConfigured.compareAndSet(false, true)) {
            runCatching { instance.useEmulator(EMULATOR_HOST, FIRESTORE_EMULATOR_PORT) }
        }
        return instance
    }

    fun resolveFunctionsBaseUrl(): String {
        val configured = readBuildConfigString("CLOUD_FUNCTIONS_BASE_URL")
        if (!configured.isNullOrBlank()) return configured.trimEnd('/')
        if (isEmulatorEnabled()) {
            return "http://$EMULATOR_HOST:$FUNCTIONS_EMULATOR_PORT/$PROJECT_ID/us-central1"
        }
        return "https://us-central1-$PROJECT_ID.cloudfunctions.net"
    }

    fun diagnostics(context: Context? = null): PlatformServiceDiagnostics {
        val dbId = context?.let {
            runCatching { it.applicationContext.getString(R.string.firestore_database_id) }.getOrNull()
        } ?: DATABASE_ID
        val emulator = isEmulatorEnabled()
        return PlatformServiceDiagnostics(
            projectId = PROJECT_ID,
            projectNumber = PROJECT_NUMBER,
            databaseId = dbId,
            isEmulatorMode = emulator,
            functionsBaseUrl = resolveFunctionsBaseUrl(),
            sparkActiveCapabilities = listOf(
                "Google Sign-In & role-scoped sessions",
                "Cloud Firestore real-time catalogue, carts & orders",
                "Firestore security rules & multi-vendor order splitting",
                "PDF/A4 receipts, CSV/PDF reports & 58mm/80mm BT printing",
                "In-app notifications center & support disputes"
            ),
            blazeRequiredCapabilities = listOf(
                "Cloud Functions v2 (initializePayment / verifyPayment)",
                "Live Paystack & Flutterwave gateway callbacks & webhooks",
                "Server-triggered FCM push notifications",
                "Admin custom-claim Cloud Function (assignAdminClaim)"
            )
        )
    }

    private fun readBuildConfigString(fieldName: String): String? = runCatching {
        BuildConfig::class.java.getField(fieldName).get(null) as? String
    }.getOrNull()
}

fun filterAndSortProducts(
    products: List<Product>,
    searchQuery: String,
    selectedCategoryId: String,
    maxPriceFilter: Double?,
    inStockOnly: Boolean,
    sortOption: ProductSortOption
): List<Product> {
    val trimmed = searchQuery.trim()
    val filtered = products.filter { prod ->
        val matchesSearch = trimmed.isBlank() ||
            prod.name.contains(trimmed, ignoreCase = true) ||
            prod.storeName.contains(trimmed, ignoreCase = true) ||
            prod.categoryName.contains(trimmed, ignoreCase = true) ||
            prod.unit.contains(trimmed, ignoreCase = true)
        val matchesCat = selectedCategoryId == "ALL" || prod.categoryId == selectedCategoryId
        val matchesPrice = maxPriceFilter == null || prod.wholesalePriceNaira <= maxPriceFilter
        val matchesStock = !inStockOnly || prod.stockQuantity >= prod.minOrderQuantity.coerceAtLeast(1L)
        matchesSearch && matchesCat && matchesPrice && matchesStock
    }
    return when (sortOption) {
        ProductSortOption.FEATURED -> filtered.sortedWith(
            compareByDescending<Product> { it.featured }.thenBy { it.wholesalePriceNaira }
        )
        ProductSortOption.PRICE_LOW_HIGH -> filtered.sortedBy { it.wholesalePriceNaira }
        ProductSortOption.PRICE_HIGH_LOW -> filtered.sortedByDescending { it.wholesalePriceNaira }
    }
}

fun filterReceipts(
    receipts: List<ReceiptRecord>,
    searchQuery: String,
    selectedType: String
): List<ReceiptRecord> {
    val trimmed = searchQuery.trim()
    return receipts.filter { receipt ->
        val matchesType = selectedType == "ALL" || receipt.receiptType == selectedType
        val matchesSearch = trimmed.isBlank() ||
            receipt.receiptNumber.contains(trimmed, ignoreCase = true) ||
            receipt.orderRef.contains(trimmed, ignoreCase = true) ||
            receipt.businessName.contains(trimmed, ignoreCase = true) ||
            receipt.transactionRef.contains(trimmed, ignoreCase = true)
        matchesType && matchesSearch
    }
}
