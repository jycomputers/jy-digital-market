package com.example

import com.example.core.MarketplaceConstants
import com.example.core.estimateDistanceKm
import com.example.core.formatNaira
import com.example.model.AdminSettings
import com.example.model.ReceiptRecord
import com.example.model.ReceiptType
import com.example.model.UserRole
import com.example.util.ThermalPaperWidth
import com.example.util.ThermalPrinterManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketplaceUnitTest {

    @Test
    fun naira_formatting_uses_currency_symbol() {
        assertEquals("₦5,000", formatNaira(5000.0))
        assertEquals("₦125,000", formatNaira(125000.0))
    }

    @Test
    fun default_commission_and_delivery_split_match_spec() {
        val settings = AdminSettings()
        assertEquals(2.0, settings.goodsCommissionPercent, 0.001)
        assertEquals(5000.0, settings.deliveryFeeNaira, 0.001)
        assertEquals(4000.0, settings.driverAllocationNaira, 0.001)
        assertEquals(1000.0, settings.platformDeliveryCommissionNaira, 0.001)
        assertEquals("jycomputers2019@gmail.com", MarketplaceConstants.AUTHORIZED_ADMIN_EMAIL)
    }

    @Test
    fun thermal_receipt_formats_within_column_limits() {
        val receipt = ReceiptRecord(
            receiptNumber = "RCP-BUY-1001",
            receiptType = ReceiptType.BUYER_PURCHASE.name,
            orderRef = "JYW-2026-001",
            partyName = "Chinedu Okafor",
            businessName = "Okafor Retail Mart",
            phone = "+2348012345678",
            transactionRef = "PSK-9901",
            paymentMethod = "PAYSTACK",
            paymentStatus = "PAID",
            goodsSubtotalNaira = 100000.0,
            deliveryFeeNaira = 5000.0,
            totalPaidNaira = 105000.0,
            lineItemsSummary = "2x Mama Gold 50kg Rice = ₦100,000",
            issuedAtText = "17 Dec 2026, 10:00 AM"
        )
        val text58 = ThermalPrinterManager.formatEscPosText(receipt, ThermalPaperWidth.MM_58)
        val text80 = ThermalPrinterManager.formatEscPosText(receipt, ThermalPaperWidth.MM_80)
        assertEquals("JY DIGITAL MARKET", MarketplaceConstants.APP_BRAND_NAME)
        assertTrue(text58.lines().all { it.length <= 32 })
        assertTrue(text80.lines().all { it.length <= 48 })
        assertTrue(text58.contains("JY DIGITAL MARKET"))
        assertTrue(text58.contains("RCP-BUY-1001"))
    }

    @Test
    fun haversine_distance_is_positive_between_lagos_points() {
        val dist = estimateDistanceKm(6.5244, 3.3792, 6.4541, 3.3947)
        assertTrue(dist > 5.0 && dist < 15.0)
    }

    @Test
    fun user_role_enum_parses_safely() {
        assertEquals(UserRole.ADMIN, UserRole.from("admin"))
        assertEquals(UserRole.BUYER, UserRole.from("unknown"))
    }
}
