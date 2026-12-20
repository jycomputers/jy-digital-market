package com.example.core

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object MarketplaceConstants {
    const val APP_BRAND_NAME = "JY DIGITAL MARKET"
    const val APP_TAGLINE = "Shop Smart • Buy Wholesale • Grow More"
    const val AUTHORIZED_ADMIN_EMAIL = "jycomputers2019@gmail.com"
    const val CURRENCY_SYMBOL = "₦"

    const val DEFAULT_DELIVERY_FEE_NAIRA = 5000.0
    const val DEFAULT_DRIVER_ALLOCATION_NAIRA = 4000.0
    const val DEFAULT_DELIVERY_COMMISSION_NAIRA = 1000.0
    const val DEFAULT_GOODS_COMMISSION_PERCENT = 2.0

    const val PRO_SUBSCRIPTION_MONTHLY_NAIRA = 5000.0
    const val PREMIUM_SUBSCRIPTION_MONTHLY_NAIRA = 10000.0

    const val AD_FEATURED_PRODUCT_WEEKLY_NAIRA = 2000.0
    const val AD_FEATURED_STORE_MONTHLY_NAIRA = 5000.0
    const val AD_SPONSORED_CATEGORY_MONTHLY_NAIRA = 10000.0

    val DEFAULT_CATEGORIES = listOf(
        Triple("cat_rice_grains", "Rice and Grains", "Wholesale bags of rice, beans, maize, and garri"),
        Triple("cat_vegetable_oil", "Vegetable Oil and Cooking Ingredients", "Kegs and cartons of palm oil, groundnut oil, and seasonings"),
        Triple("cat_beverages", "Beverages", "Packs and crates of soft drinks, water, malt, and juices"),
        Triple("cat_noodles_pasta", "Noodles and Pasta", "Cartons of instant noodles, spaghetti, and macaroni"),
        Triple("cat_sugar_sweeteners", "Sugar and Sweeteners", "Wholesale sugar bags, honey, and sweeteners"),
        Triple("cat_flour_baking", "Flour and Baking Ingredients", "50kg baking flour, yeast, butter, and semovita"),
        Triple("cat_canned_foods", "Canned Foods", "Tomato paste cartons, sardines, corned beef, and milk"),
        Triple("cat_household", "Household Products", "Detergents, disinfectants, soaps, and cleaning supplies"),
        Triple("cat_toiletries", "Toiletries", "Tissue bales, toothpaste, body care, and diapers"),
        Triple("cat_provisions", "Provisions and Groceries", "Biscuits, cereals, tea, coffee, and everyday provisions"),
        Triple("cat_other", "Other Wholesale Merchandise", "General wholesale trade goods and bulk supplies")
    )

    val NIGERIAN_STATES = listOf(
        "Lagos", "Abuja FCT", "Kano", "Rivers", "Oyo", "Ogun", "Anambra",
        "Abia", "Delta", "Edo", "Enugu", "Kaduna", "Katsina", "Ondo", "Osun", "Kwara", "Plateau"
    )

    val VEHICLE_TYPES = listOf(
        "Delivery Van", "Box Truck (3-Ton)", "Pickup Truck", "Cargo Tricycle (Keke)", "Dispatch Motorcycle", "Mini Bus"
    )
}

fun formatNaira(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        maximumFractionDigits = 2
    }
    return "${MarketplaceConstants.CURRENCY_SYMBOL}${formatter.format(amount)}"
}

fun formatTimestamp(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "Just now"
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return sdf.format(date)
}

fun generateReference(prefix: String): String {
    val stamp = SimpleDateFormat("yyMMddHHmmss", Locale.US).format(java.util.Date())
    val suffix = (100..999).random()
    return "$prefix-$stamp-$suffix"
}

fun estimateDistanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    if (lat1 == 0.0 && lng1 == 0.0 || lat2 == 0.0 && lng2 == 0.0) return 12.5
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return ((earthRadiusKm * c) * 10.0).toInt() / 10.0
}
