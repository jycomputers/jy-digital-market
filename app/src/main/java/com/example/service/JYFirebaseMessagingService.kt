package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.MarketplaceConstants
import com.example.data.UserRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

object FcmTokenManager {
    private const val TAG = "FcmTokenManager"
    private const val PREFS_NAME = "jy_fcm_session_prefs"
    private const val KEY_ACTIVE_UID = "active_uid"
    private const val KEY_ACTIVE_ROLE = "active_role"
    const val CHANNEL_ID = "jy_marketplace_updates"

    fun updateCachedSession(context: Context, uid: String?, role: String?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (uid.isNullOrBlank() || role.isNullOrBlank()) {
                remove(KEY_ACTIVE_UID)
                remove(KEY_ACTIVE_ROLE)
            } else {
                putString(KEY_ACTIVE_UID, uid)
                putString(KEY_ACTIVE_ROLE, role.uppercase())
            }
            apply()
        }
    }

    fun clearCachedSession(context: Context) {
        updateCachedSession(context, null, null)
    }

    fun shouldDisplayNotification(
        currentAuthUid: String?,
        cachedUid: String?,
        cachedRole: String?,
        payloadRecipientId: String?,
        payloadTargetRole: String?
    ): Boolean {
        if (currentAuthUid.isNullOrBlank()) return false
        if (!payloadRecipientId.isNullOrBlank() && payloadRecipientId != currentAuthUid) return false
        if (!cachedUid.isNullOrBlank() && cachedUid != currentAuthUid) return false
        if (!payloadTargetRole.isNullOrBlank()) {
            if (cachedRole.isNullOrBlank()) return false
            if (!payloadTargetRole.equals(cachedRole, ignoreCase = true)) return false
        }
        return true
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Marketplace Orders & Dispatch",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Order confirmations, payment updates, and delivery dispatch alerts."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    suspend fun fetchAndSyncToken(context: Context, userRepository: UserRepository, currentStoredToken: String?) {
        val currentUser = Firebase.auth.currentUser ?: return
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotBlank() && token != currentStoredToken && token.length <= 400) {
                userRepository.syncFcmToken(currentUser.uid, token)
            }
        } catch (e: Exception) {
            Log.w(TAG, "FCM token sync deferred: ${e.javaClass.simpleName}")
        }
    }
}

class JYFirebaseMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (token.isBlank() || token.length > 400) return
        val repo = UserRepository(applicationContext)
        serviceScope.launch {
            repo.syncFcmToken(uid, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val currentUid = Firebase.auth.currentUser?.uid
        val prefs = applicationContext.getSharedPreferences("jy_fcm_session_prefs", Context.MODE_PRIVATE)
        val cachedUid = prefs.getString("active_uid", null)
        val cachedRole = prefs.getString("active_role", null)

        val payloadRecipientId = message.data["recipientId"]
        val payloadTargetRole = message.data["targetRole"]

        if (!FcmTokenManager.shouldDisplayNotification(
                currentAuthUid = currentUid,
                cachedUid = cachedUid,
                cachedRole = cachedRole,
                payloadRecipientId = payloadRecipientId,
                payloadTargetRole = payloadTargetRole
            )
        ) {
            return
        }

        if (!FcmTokenManager.hasNotificationPermission(applicationContext)) {
            return
        }

        val title = message.notification?.title
            ?: message.data["title"]
            ?: MarketplaceConstants.APP_BRAND_NAME
        val body = message.notification?.body
            ?: message.data["body"]
            ?: return

        FcmTokenManager.ensureNotificationChannel(applicationContext)

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            message.messageId?.hashCode() ?: System.currentTimeMillis().toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, FcmTokenManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.jy_brand_symbol)
            .setColor(ContextCompat.getColor(applicationContext, R.color.jy_vibrant_orange))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(applicationContext).notify(
                (message.data["referenceId"] ?: message.messageId ?: "jy_notif").hashCode(),
                notification
            )
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS denied or revoked at runtime
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
