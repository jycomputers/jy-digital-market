package com.example

import com.example.core.maskEmailForDiagnostics
import com.example.data.OrderRepository
import com.example.data.RefundInput
import com.example.data.validateRefundInput
import com.example.service.FcmTokenManager
import com.example.util.PaymentCallbackParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3UnitTest {

    @Test
    fun paymentCallbackParser_parsesPaystackAndFlutterwaveDeepLinks() {
        val psk = PaymentCallbackParser.parse(
            "jywholesale://payment-callback?trxref=PSK-88412&reference=PSK-88412"
        )
        assertNotNull(psk)
        assertEquals("PSK-88412", psk?.reference)
        assertNull(psk?.gatewayStatus)

        val flw = PaymentCallbackParser.parse(
            "jywholesale://payment-callback?status=successful&tx_ref=FLW-99201&transaction_id=7712345"
        )
        assertNotNull(flw)
        assertEquals("FLW-99201", flw?.reference)
        assertEquals("successful", flw?.gatewayStatus)
        assertEquals("7712345", flw?.transactionId)

        // Gateway double-question-mark tolerance
        val doubledQuery = PaymentCallbackParser.parse(
            "jywholesale://payment-callback?reference=PSK-1002?trxref=PSK-1002&status=cancelled"
        )
        assertNotNull(doubledQuery)
        assertEquals("PSK-1002", doubledQuery?.reference)
        assertEquals("cancelled", doubledQuery?.gatewayStatus)
    }

    @Test
    fun paymentCallbackParser_rejectsInvalidSchemesHostsOrReferences() {
        assertNull(PaymentCallbackParser.parse(null))
        assertNull(PaymentCallbackParser.parse(""))
        assertNull(PaymentCallbackParser.parse("https://evil.com/payment-callback?reference=PSK-12345"))
        assertNull(PaymentCallbackParser.parse("jywholesale://other-host?reference=PSK-12345"))
        assertNull(PaymentCallbackParser.parse("jywholesale://payment-callback?reference=ab"))
        assertNull(PaymentCallbackParser.parse("jywholesale://payment-callback?reference=bad/ref\$"))
    }

    @Test
    fun fcmNotificationFilter_enforcesSignedInSessionAndTargetRole() {
        assertFalse(
            FcmTokenManager.shouldDisplayNotification(
                currentAuthUid = null,
                cachedUid = "u1",
                cachedRole = "BUYER",
                payloadRecipientId = "u1",
                payloadTargetRole = "BUYER"
            )
        )
        assertFalse(
            FcmTokenManager.shouldDisplayNotification(
                currentAuthUid = "u1",
                cachedUid = "u1",
                cachedRole = "BUYER",
                payloadRecipientId = "u2",
                payloadTargetRole = "BUYER"
            )
        )
        assertFalse(
            FcmTokenManager.shouldDisplayNotification(
                currentAuthUid = "u1",
                cachedUid = "u1",
                cachedRole = "BUYER",
                payloadRecipientId = "u1",
                payloadTargetRole = "SELLER"
            )
        )
        assertTrue(
            FcmTokenManager.shouldDisplayNotification(
                currentAuthUid = "driver_1",
                cachedUid = "driver_1",
                cachedRole = "DRIVER",
                payloadRecipientId = "driver_1",
                payloadTargetRole = "DRIVER"
            )
        )
    }

    @Test
    fun validateRefundInput_rejectsPlatformSellerAndInvalidAmounts() {
        val platformSeller = RefundInput(
            orderId = "ord_1",
            orderRef = "JYW-2026-001",
            buyerId = "buyer_1",
            sellerId = "PLATFORM",
            amountNaira = 2500.0,
            commissionReversedNaira = 50.0,
            reason = "Damaged goods"
        )
        assertTrue(validateRefundInput(platformSeller).isFailure)

        val zeroAmount = platformSeller.copy(sellerId = "seller_1", amountNaira = 0.0)
        assertTrue(validateRefundInput(zeroAmount).isFailure)

        val excessiveCommission = platformSeller.copy(sellerId = "seller_1", commissionReversedNaira = 5000.0)
        assertTrue(validateRefundInput(excessiveCommission).isFailure)

        val validRefund = platformSeller.copy(sellerId = "seller_1")
        assertTrue(validateRefundInput(validRefund).isSuccess)
    }

    @Test
    fun driverReceiptPhoneNormalization_guaranteesMinimumLengthForFirestoreRules() {
        assertEquals("N/A", OrderRepository.normalizeReceiptPhone(null, ""))
        assertEquals("N/A", OrderRepository.normalizeReceiptPhone(" ", "12"))
        assertEquals("+2348011112222", OrderRepository.normalizeReceiptPhone("", " +2348011112222 "))
        assertEquals("+2348099998888", OrderRepository.normalizeReceiptPhone("+2348099998888", "+2348011112222"))
    }

    @Test
    fun maskEmailForDiagnostics_redactsLocalPartPii() {
        assertNull(maskEmailForDiagnostics(null))
        assertNull(maskEmailForDiagnostics(" "))
        assertEquals("j***@gmail.com", maskEmailForDiagnostics("jycomputers2019@gmail.com"))
        assertEquals("***", maskEmailForDiagnostics("a@b.com"))
    }
}
