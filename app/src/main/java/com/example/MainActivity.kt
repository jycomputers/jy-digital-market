package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.JYWholesaleTheme
import com.example.util.PaymentCallbackEvent
import com.example.util.PaymentCallbackParser

class MainActivity : ComponentActivity() {
    private val pendingPaymentCallback = mutableStateOf<PaymentCallbackEvent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingPaymentCallback.value = PaymentCallbackParser.parse(intent?.dataString)

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by rememberSaveable { mutableStateOf(systemDark) }

            JYWholesaleTheme(darkTheme = isDarkTheme) {
                AppNavigation(
                    isDarkTheme = isDarkTheme,
                    onToggleDarkTheme = { isDarkTheme = it },
                    pendingPaymentCallback = pendingPaymentCallback.value,
                    onConsumePaymentCallback = { pendingPaymentCallback.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        PaymentCallbackParser.parse(intent.dataString)?.let { event ->
            pendingPaymentCallback.value = event
        }
    }
}
