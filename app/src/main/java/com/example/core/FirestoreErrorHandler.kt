package com.example.core

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

internal fun maskEmailForDiagnostics(email: String?): String? {
    if (email.isNullOrBlank()) return null
    val atIdx = email.indexOf('@')
    if (atIdx <= 1) return "***"
    return "${email.first()}***${email.substring(atIdx)}"
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = Firebase.auth.currentUser
    val errorInfoJson = JSONObject().apply {
        put("error", rootError.javaClass.simpleName + ": " + (rootError.message?.take(180) ?: "unknown"))
        put("operationType", operationType.value)
        put("path", path)
        put("authenticated", currentUser != null)
        put("emailVerified", currentUser?.isEmailVerified ?: false)
        if (BuildConfig.DEBUG) {
            put("maskedUser", maskEmailForDiagnostics(currentUser?.email))
        }
    }

    val jsonString = errorInfoJson.toString()
    if (BuildConfig.DEBUG) {
        Log.e("FirestoreError", "Firestore Error: $jsonString")
    } else {
        Log.e("FirestoreError", "Firestore ${operationType.value} failed on ${path ?: "unknown"}")
    }
    return jsonString
}

fun friendlyFirestoreMessage(error: Throwable, fallback: String): String {
    val root = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull() ?: error
    val msg = root.message.orEmpty()
    return when {
        msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
            "Access denied for this operation. Verify your account role and approval status."
        msg.contains("Quota exceeded", ignoreCase = true) ->
            "Daily Firestore free-tier quota exceeded. Please try again tomorrow or upgrade the project plan."
        msg.contains("UNAVAILABLE", ignoreCase = true) ->
            "Network unavailable. Changes will sync once connection is restored."
        else -> root.localizedMessage ?: fallback
    }
}
