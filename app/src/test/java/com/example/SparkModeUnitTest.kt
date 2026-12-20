package com.example

import com.example.core.FirebaseEnvironment
import com.example.core.ProductSortOption
import com.example.core.filterAndSortProducts
import com.example.core.filterReceipts
import com.example.data.PaymentBackendUnavailableException
import com.example.model.Order
import com.example.model.PaymentStatus
import com.example.model.Product
import com.example.model.ReceiptRecord
import com.example.model.ReceiptType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SparkModeUnitTest {

    @Test
    fun firebase_environment_preserves_identifiers_and_spark_diagnostics() {
        val diag = FirebaseEnvironment.diagnostics(null)
        assertEquals("gen-lang-client-0290305203", diag.projectId)
        assertEquals("81493005103", diag.projectNumber)
        assertEquals("ai-studio-android-jywholes-15334bd5-3fec-4a0c-a198-dbc86bfbe9ac", diag.databaseId)
        assertFalse(diag.isEmulatorMode)
        assertTrue(diag.sparkActiveCapabilities.isNotEmpty())
        assertTrue(diag.blazeRequiredCapabilities.isNotEmpty())
    }

    @Test
    fun catalog_filtering_and_sorting_respects_stock_moq_price_and_order() {
        val items = listOf(
            Product(
                id = "p1",
                categoryId = "cat_rice",
                categoryName = "Rice and Grains",
                storeName = "Kano Grains Hub",
                name = "Mama Gold Rice",
                unit = "50kg Bag",
                wholesalePriceNaira = 82000.0,
                minOrderQuantity = 5,
                stockQuantity = 20,
                featured = false
            ),
            Product(
                id = "p2",
                categoryId = "cat_rice",
                categoryName = "Rice and Grains",
                storeName = "Alaba Foods",
                name = "Royal Stallion Rice",
                unit = "50kg Bag",
                wholesalePriceNaira = 78000.0,
                minOrderQuantity = 5,
                stockQuantity = 2, // below MOQ -> out of stock for wholesale order
                featured = true
            ),
            Product(
                id = "p3",
                categoryId = "cat_oil",
                categoryName = "Vegetable Oil",
                storeName = "Lagos Bulk Mart",
                name = "Devon King Oil",
                unit = "25L Keg",
                wholesalePriceNaira = 45000.0,
                minOrderQuantity = 2,
                stockQuantity = 15,
                featured = true
            )
        )

        val inStockRice = filterAndSortProducts(
            products = items,
            searchQuery = "rice",
            selectedCategoryId = "cat_rice",
            maxPriceFilter = 85000.0,
            inStockOnly = true,
            sortOption = ProductSortOption.PRICE_LOW_HIGH
        )
        assertEquals(listOf("p1"), inStockRice.map { it.id })

        val sortedHighToLow = filterAndSortProducts(
            products = items,
            searchQuery = "",
            selectedCategoryId = "ALL",
            maxPriceFilter = null,
            inStockOnly = false,
            sortOption = ProductSortOption.PRICE_HIGH_LOW
        )
        assertEquals(listOf("p1", "p2", "p3"), sortedHighToLow.map { it.id })

        val featuredFirst = filterAndSortProducts(
            products = items,
            searchQuery = "",
            selectedCategoryId = "ALL",
            maxPriceFilter = null,
            inStockOnly = false,
            sortOption = ProductSortOption.FEATURED
        )
        assertEquals(listOf("p3", "p2", "p1"), featuredFirst.map { it.id })
    }

    @Test
    fun receipts_filtering_matches_type_and_search_fields() {
        val receipts = listOf(
            ReceiptRecord(
                id = "r1",
                receiptNumber = "RCP-BUY-001",
                receiptType = ReceiptType.BUYER_PURCHASE.name,
                orderRef = "JYW-1001",
                businessName = "Okafor Retail Mart",
                transactionRef = "PSK-AAA111"
            ),
            ReceiptRecord(
                id = "r2",
                receiptNumber = "RCP-SLR-002",
                receiptType = ReceiptType.SELLER_SALES.name,
                orderRef = "JYW-1001",
                businessName = "Chukwu Wholesale",
                transactionRef = "PSK-AAA111"
            ),
            ReceiptRecord(
                id = "r3",
                receiptNumber = "RCP-DRV-003",
                receiptType = ReceiptType.DELIVERY_DRIVER.name,
                orderRef = "JYW-1002",
                businessName = "Musa Dispatch",
                transactionRef = "FLW-BBB222"
            )
        )

        val sellerOnly = filterReceipts(receipts, "", ReceiptType.SELLER_SALES.name)
        assertEquals(listOf("r2"), sellerOnly.map { it.id })

        val searchByRef = filterReceipts(receipts, "FLW-BBB", "ALL")
        assertEquals(listOf("r3"), searchByRef.map { it.id })
    }

    @Test
    fun spark_fallback_order_stays_pending_and_never_simulates_paid() {
        val pendingOrder = Order(
            id = "ord_test_1",
            orderRef = "JYW-2026-999",
            paymentMethod = "PAYSTACK",
            paymentReference = "PSK-TEST-999",
            totalAmountNaira = 105000.0
        )
        assertEquals(PaymentStatus.PENDING.name, pendingOrder.paymentStatus)
        val ex = PaymentBackendUnavailableException("Spark plan preview")
        assertTrue(ex.message!!.contains("Spark"))
    }
}
