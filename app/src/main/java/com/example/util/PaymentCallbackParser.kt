package com.example.util

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class PaymentCallbackEvent(
    val reference: String,
    val gatewayStatus: String? = null,
    val transactionId: String? = null
)

object PaymentCallbackParser {
    private val validRefRegex = Regex("^[A-Za-z0-9_-]{4,120}$")

    fun parse(rawUri: String?): PaymentCallbackEvent? {
        if (rawUri.isNullOrBlank()) return null
        val uri = try {
            URI(rawUri.trim())
        } catch (_: Exception) {
            return null
        }

        if (!uri.scheme.equals("jywholesale", ignoreCase = true)) return null
        if (!uri.host.equals("payment-callback", ignoreCase = true)) return null

        val params = parseQueryParams(uri.rawQuery)
        val rawRef = params["reference"]
            ?: params["trxref"]
            ?: params["tx_ref"]
            ?: return null

        val trimmedRef = rawRef.trim()
        if (!isValidReference(trimmedRef)) return null

        return PaymentCallbackEvent(
            reference = trimmedRef,
            gatewayStatus = params["status"]?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
            transactionId = params["transaction_id"]?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    fun isValidReference(reference: String?): Boolean {
        return !reference.isNullOrBlank() && validRefRegex.matches(reference.trim())
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        // Normalize cases where a gateway appends another '?param=val' instead of '&param=val'
        val normalized = rawQuery.replace('?', '&')
        for (pair in normalized.split('&')) {
            if (pair.isBlank()) continue
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val key = URLDecoder.decode(pair.substring(0, eqIdx), StandardCharsets.UTF_8.name())
            val value = URLDecoder.decode(pair.substring(eqIdx + 1), StandardCharsets.UTF_8.name())
            if (key.isNotBlank() && value.isNotBlank()) {
                result[key] = value
            }
        }
        return result
    }
}
