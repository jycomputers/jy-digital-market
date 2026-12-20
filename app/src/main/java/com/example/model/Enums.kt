package com.example.model

enum class UserRole {
    BUYER, SELLER, DRIVER, ADMIN;

    companion object {
        fun from(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUYER
    }
}

enum class ApprovalStatus {
    APPROVED, PENDING, REJECTED, SUSPENDED;

    companion object {
        fun from(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class SubscriptionPlan(val title: String, val defaultPriceNaira: Double, val listingLimitLabel: String) {
    BASIC("Basic Seller", 0.0, "Up to 25 listings"),
    PROFESSIONAL("Professional Seller", 5000.0, "Up to 150 listings + Sales reports"),
    PREMIUM("Premium Seller", 10000.0, "Unlimited listings + Featured placement");

    companion object {
        fun from(raw: String?): SubscriptionPlan =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BASIC
    }
}

enum class PaymentStatus {
    PENDING, PAID, FAILED, REFUNDED, PARTIALLY_REFUNDED;

    companion object {
        fun from(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class OrderStatus {
    PLACED, CONFIRMED, PROCESSING, IN_TRANSIT, DELIVERED, CANCELLED, DISPUTED;

    companion object {
        fun from(raw: String?): OrderStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PLACED
    }
}

enum class FulfillmentStatus {
    AWAITING_PAYMENT, PENDING_ACCEPTANCE, ACCEPTED, PREPARING, READY_FOR_PICKUP, COLLECTED, DELIVERED, REJECTED, CANCELLED;

    companion object {
        fun from(raw: String?): FulfillmentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AWAITING_PAYMENT
    }
}

enum class DeliveryStatus(val label: String) {
    UNASSIGNED("Unassigned"),
    ASSIGNED("Assigned"),
    ACCEPTED("Accepted"),
    AWAITING_PICKUP("Awaiting Pickup"),
    GOODS_COLLECTED("Goods Collected"),
    IN_TRANSIT("In Transit"),
    DELIVERED("Delivered"),
    FAILED_DELIVERY("Failed Delivery"),
    CANCELLED("Cancelled");

    companion object {
        fun from(raw: String?): DeliveryStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNASSIGNED
    }
}

enum class ReceiptType(val label: String) {
    BUYER_PURCHASE("Buyer Purchase Receipt"),
    SELLER_SALES("Seller Sales Receipt"),
    DELIVERY_DRIVER("Delivery Driver Receipt");

    companion object {
        fun from(raw: String?): ReceiptType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUYER_PURCHASE
    }
}

enum class TicketCategory(val label: String) {
    DELIVERY_ISSUE("Delivery Issue"),
    WRONG_PRODUCT("Incorrect Product"),
    MISSING_GOODS("Missing Goods"),
    PAYMENT_ISSUE("Payment Issue"),
    FEEDBACK("Platform Feedback"),
    DISPUTE("Order Dispute");

    companion object {
        fun from(raw: String?): TicketCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FEEDBACK
    }
}

enum class AdType(val label: String, val defaultPriceNaira: Double, val durationDays: Int) {
    FEATURED_PRODUCT("Featured Product (Weekly)", 2000.0, 7),
    FEATURED_STORE("Featured Store (Monthly)", 5000.0, 30),
    SPONSORED_CATEGORY("Sponsored Category (Monthly)", 10000.0, 30);

    companion object {
        fun from(raw: String?): AdType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FEATURED_PRODUCT
    }
}

enum class FinancialPeriod(val label: String, val days: Int) {
    DAY("Today", 1),
    WEEK("7 Days", 7),
    MONTH("30 Days", 30),
    YEAR("1 Year", 365)
}
