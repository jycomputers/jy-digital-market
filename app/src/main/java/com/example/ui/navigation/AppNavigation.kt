package com.example.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.MarketplaceConstants
import com.example.core.UiState
import com.example.data.AuthRepository
import com.example.data.CatalogRepository
import com.example.data.FinanceRepository
import com.example.data.OrderRepository
import com.example.data.UserRepository
import com.example.data.authStateFlow
import com.example.model.ApprovalStatus
import com.example.model.UserAccount
import com.example.model.UserRole
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import com.example.service.FcmTokenManager
import com.example.util.PaymentCallbackEvent
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JYOfficialLogoBanner
import com.example.ui.components.JYTopBar
import com.example.ui.theme.BrandDeepNavy
import com.example.ui.theme.BrandOrange
import kotlinx.coroutines.launch
import com.example.ui.screens.AdminCatalogTab
import com.example.ui.screens.AdminDashboardTab
import com.example.ui.screens.AdminFinanceTab
import com.example.ui.screens.AdminOperationsTab
import com.example.ui.screens.AdminUsersTab
import com.example.ui.screens.ApprovalGateScreen
import com.example.ui.screens.AuthAndOnboardingScreen
import com.example.ui.screens.BuyerCartAndCheckoutTab
import com.example.ui.screens.BuyerFavoritesScreen
import com.example.ui.screens.BuyerMarketPricesScreen
import com.example.ui.screens.BuyerMarketplaceTab
import com.example.ui.screens.BuyerOrdersTab
import com.example.ui.screens.DriverDashboardTab
import com.example.ui.screens.DriverDeliveriesTab
import com.example.ui.screens.DriverEarningsTab
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.screens.ReceiptsScreen
import com.example.ui.screens.RoleSelectionAndRegistrationScreen
import com.example.ui.screens.SellerBusinessTab
import com.example.ui.screens.SellerDashboardTab
import com.example.ui.screens.SellerOrdersTab
import com.example.ui.screens.SellerProductsTab
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SupportTicketsScreen
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.BuyerViewModel
import com.example.viewmodel.DriverViewModel
import com.example.viewmodel.PaymentVerificationUiState
import com.example.viewmodel.SellerViewModel
import com.example.viewmodel.SessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private enum class OverlayPage {
    NONE, NOTIFICATIONS, RECEIPTS, SUPPORT, MARKET_PRICES, FAVORITES
}

private data class NavTab(
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val testTag: String
)

@Composable
fun AppNavigation(
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    pendingPaymentCallback: PaymentCallbackEvent? = null,
    onConsumePaymentCallback: () -> Unit = {}
) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val firebaseUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return
    }

    val currentUser = firebaseUser
    if (currentUser == null) {
        AuthAndOnboardingScreen(onAuthSuccess = {})
        return
    }

    key(currentUser.uid) {
        AuthenticatedAppHost(
            firebaseUser = currentUser,
            isDarkTheme = isDarkTheme,
            onToggleDarkTheme = onToggleDarkTheme,
            pendingPaymentCallback = pendingPaymentCallback,
            onConsumePaymentCallback = onConsumePaymentCallback
        )
    }
}

@Composable
private fun AuthenticatedAppHost(
    firebaseUser: FirebaseUser,
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    pendingPaymentCallback: PaymentCallbackEvent?,
    onConsumePaymentCallback: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val activityContext = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }

    val userRepo = remember { UserRepository(context) }
    val catalogRepo = remember { CatalogRepository(context) }
    val orderRepo = remember { OrderRepository(context) }
    val financeRepo = remember { FinanceRepository(context) }

    val sessionVm: SessionViewModel = viewModel(
        key = "session_${firebaseUser.uid}",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SessionViewModel(userRepo, financeRepo, firebaseUser.uid) as T
        }
    )

    val userState by sessionVm.userState.collectAsStateWithLifecycle()
    val isSubmitting by sessionVm.isSubmitting.collectAsStateWithLifecycle()
    val actionMessage by sessionVm.actionMessage.collectAsStateWithLifecycle()
    var showSupportOnGate by remember { mutableStateOf(false) }

    val signOutAction = {
        AuthRepository.signOut(credentialManager = credentialManager, scope = scope, context = context)
    }

    when (val state = userState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 460.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.Person,
                        title = "Account Load Error",
                        description = state.message
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = signOutAction) { Text("Sign Out & Retry") }
                }
            }
        }
        is UiState.Success -> {
            val account = state.data
            if (account == null) {
                RoleSelectionAndRegistrationScreen(
                    firebaseUser = firebaseUser,
                    isSubmitting = isSubmitting,
                    actionMessage = actionMessage,
                    onRegisterBuyer = sessionVm::registerBuyer,
                    onRegisterSeller = sessionVm::registerSeller,
                    onRegisterDriver = sessionVm::registerDriver,
                    onBootstrapAdmin = sessionVm::bootstrapAdmin,
                    onSignOut = signOutAction
                )
            } else {
                val role = account.roleEnum()
                if (role == UserRole.ADMIN && !AuthRepository.isAuthorizedAdmin(firebaseUser)) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 460.dp)) {
                            EmptyStateCard(
                                icon = Icons.Default.AdminPanelSettings,
                                title = "Administrator Access Restricted",
                                description = "Administrator privileges are strictly limited to ${MarketplaceConstants.AUTHORIZED_ADMIN_EMAIL}."
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(onClick = signOutAction) { Text("Sign Out") }
                        }
                    }
                    return
                }

                if (role in listOf(UserRole.SELLER, UserRole.DRIVER) && account.approvalEnum() != ApprovalStatus.APPROVED) {
                    if (showSupportOnGate) {
                        val tickets by sessionVm.supportTickets.collectAsStateWithLifecycle()
                        Scaffold(
                            contentWindowInsets = WindowInsets.safeDrawing,
                            topBar = {
                                JYTopBar(
                                    title = "Customer Support",
                                    canNavigateBack = true,
                                    onNavigateBack = { showSupportOnGate = false }
                                )
                            }
                        ) { pad ->
                            Box(Modifier.padding(pad)) {
                                SupportTicketsScreen(
                                    account = account,
                                    tickets = tickets,
                                    onSubmitTicket = sessionVm::submitSupportTicket,
                                    onBack = { showSupportOnGate = false }
                                )
                            }
                        }
                    } else {
                        ApprovalGateScreen(
                            account = account,
                            onOpenSupport = { showSupportOnGate = true },
                            onSignOut = signOutAction
                        )
                    }
                    return
                }

                RoleShellRouter(
                    account = account,
                    sessionVm = sessionVm,
                    userRepo = userRepo,
                    catalogRepo = catalogRepo,
                    orderRepo = orderRepo,
                    financeRepo = financeRepo,
                    isDarkTheme = isDarkTheme,
                    onToggleDarkTheme = onToggleDarkTheme,
                    pendingPaymentCallback = pendingPaymentCallback,
                    onConsumePaymentCallback = onConsumePaymentCallback,
                    onSignOut = signOutAction
                )
            }
        }
    }
}

@Composable
private fun RoleShellRouter(
    account: UserAccount,
    sessionVm: SessionViewModel,
    userRepo: UserRepository,
    catalogRepo: CatalogRepository,
    orderRepo: OrderRepository,
    financeRepo: FinanceRepository,
    isDarkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit,
    pendingPaymentCallback: PaymentCallbackEvent?,
    onConsumePaymentCallback: () -> Unit,
    onSignOut: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext
    val role = account.roleEnum()
    val settings by sessionVm.adminSettings.collectAsStateWithLifecycle()
    val notifications by sessionVm.notifications.collectAsStateWithLifecycle()
    val receipts by sessionVm.receipts.collectAsStateWithLifecycle()
    val supportTickets by sessionVm.supportTickets.collectAsStateWithLifecycle()
    val sessionMessage by sessionVm.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var overlay by rememberSaveable { mutableStateOf(OverlayPage.NONE) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var requestedNotificationPerm by rememberSaveable(account.userId) { mutableStateOf(false) }
    val unreadCount = notifications.count { !it.read }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(account.userId, account.role) {
        FcmTokenManager.updateCachedSession(appContext, account.userId, account.role)
        FcmTokenManager.ensureNotificationChannel(appContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !requestedNotificationPerm &&
            !FcmTokenManager.hasNotificationPermission(appContext)
        ) {
            requestedNotificationPerm = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        FcmTokenManager.fetchAndSyncToken(appContext, userRepo, account.fcmToken)
    }

    LaunchedEffect(sessionMessage) {
        sessionMessage?.let {
            snackbarHostState.showSnackbar(it)
            sessionVm.clearActionMessage()
        }
    }

    when (role) {
        UserRole.BUYER -> {
            val buyerVm: BuyerViewModel = viewModel(
                key = "buyer_${account.userId}",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        BuyerViewModel(catalogRepo, orderRepo, financeRepo, userRepo, account.userId) as T
                }
            )
            val buyerProfile by sessionVm.buyerProfile.collectAsStateWithLifecycle()
            val categories by buyerVm.categories.collectAsStateWithLifecycle()
            val productsState by buyerVm.productsState.collectAsStateWithLifecycle()
            val marketPrices by buyerVm.marketPrices.collectAsStateWithLifecycle()
            val activeAds by buyerVm.activeAds.collectAsStateWithLifecycle()
            val favorites by buyerVm.favorites.collectAsStateWithLifecycle()
            val cartItems by buyerVm.cartItems.collectAsStateWithLifecycle()
            val orders by buyerVm.buyerOrders.collectAsStateWithLifecycle()
            val deliveries by buyerVm.buyerDeliveries.collectAsStateWithLifecycle()
            val paymentInit by buyerVm.paymentInitResult.collectAsStateWithLifecycle()
            val pendingOrder by buyerVm.pendingPaymentOrder.collectAsStateWithLifecycle()
            val verificationState by buyerVm.verificationState.collectAsStateWithLifecycle()
            val testPreview by buyerVm.testCheckoutPreview.collectAsStateWithLifecycle()
            val isBusy by buyerVm.isBusy.collectAsStateWithLifecycle()
            val buyerMsg by buyerVm.message.collectAsStateWithLifecycle()

            LaunchedEffect(pendingPaymentCallback) {
                pendingPaymentCallback?.let { cb ->
                    overlay = OverlayPage.NONE
                    selectedTab = 2
                    buyerVm.handlePaymentCallback(cb)
                    onConsumePaymentCallback()
                }
            }

            LaunchedEffect(buyerMsg) {
                buyerMsg?.let {
                    snackbarHostState.showSnackbar(it)
                    buyerVm.clearMessage()
                }
            }

            when (val vs = verificationState) {
                is PaymentVerificationUiState.Verifying -> {
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text("Verifying Payment") },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                Text("Confirming transaction for ${vs.orderRef} with payment gateway...")
                            }
                        },
                        confirmButton = {}
                    )
                }
                is PaymentVerificationUiState.Success -> {
                    AlertDialog(
                        onDismissRequest = buyerVm::dismissPaymentVerificationState,
                        title = { Text("Payment Confirmed") },
                        text = { Text("Order ${vs.orderRef}: ${vs.message}") },
                        confirmButton = {
                            Button(onClick = buyerVm::dismissPaymentVerificationState) {
                                Text("Done")
                            }
                        }
                    )
                }
                is PaymentVerificationUiState.Pending -> {
                    AlertDialog(
                        onDismissRequest = buyerVm::dismissPaymentVerificationState,
                        title = { Text("Payment Pending Confirmation") },
                        text = { Text("Order ${vs.orderRef}: ${vs.message}") },
                        confirmButton = {
                            if (pendingOrder != null) {
                                Button(onClick = { buyerVm.verifyOrderPayment(pendingOrder!!) }) {
                                    Text("Verify Now")
                                }
                            } else {
                                Button(onClick = buyerVm::dismissPaymentVerificationState) {
                                    Text("OK")
                                }
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = buyerVm::dismissPaymentVerificationState) {
                                Text("Close")
                            }
                        }
                    )
                }
                is PaymentVerificationUiState.Failed -> {
                    AlertDialog(
                        onDismissRequest = buyerVm::dismissPaymentVerificationState,
                        title = { Text("Payment Verification Failed") },
                        text = { Text("Order ${vs.orderRef}: ${vs.message}") },
                        confirmButton = {
                            if (pendingOrder != null) {
                                Button(onClick = { buyerVm.verifyOrderPayment(pendingOrder!!) }) {
                                    Text("Retry Verification")
                                }
                            } else {
                                Button(onClick = buyerVm::dismissPaymentVerificationState) {
                                    Text("Close")
                                }
                            }
                        },
                        dismissButton = {
                            if (pendingOrder != null) {
                                TextButton(onClick = buyerVm::dismissPaymentVerificationState) {
                                    Text("Close")
                                }
                            }
                        }
                    )
                }
                PaymentVerificationUiState.Idle -> Unit
            }

            val tabs = listOf(
                NavTab("Market", Icons.Default.Storefront, testTag = "nav_buyer_market"),
                NavTab("Cart", Icons.Default.ShoppingCart, badgeCount = cartItems.size, testTag = "nav_buyer_cart"),
                NavTab("Orders", Icons.Default.ShoppingBag, testTag = "nav_buyer_orders"),
                NavTab("Receipts", Icons.AutoMirrored.Filled.ReceiptLong, testTag = "nav_buyer_receipts"),
                NavTab("Profile", Icons.Default.Person, testTag = "nav_buyer_profile")
            )

            AdaptiveRoleScaffold(
                account = account,
                title = when (overlay) {
                    OverlayPage.NOTIFICATIONS -> "Notifications"
                    OverlayPage.RECEIPTS -> "My Receipts"
                    OverlayPage.SUPPORT -> "Customer Support"
                    OverlayPage.MARKET_PRICES -> "Official Market Prices"
                    OverlayPage.FAVORITES -> "Saved Favourites"
                    OverlayPage.NONE -> tabs[selectedTab].label
                },
                subtitle = account.shopOrBusinessName,
                canNavigateBack = overlay != OverlayPage.NONE,
                onNavigateBack = { overlay = OverlayPage.NONE },
                unreadNotifications = unreadCount,
                onNotificationsClick = { overlay = OverlayPage.NOTIFICATIONS },
                onOpenSupport = { overlay = OverlayPage.SUPPORT },
                onSignOut = onSignOut,
                tabs = tabs,
                selectedTab = selectedTab,
                onSelectTab = {
                    overlay = OverlayPage.NONE
                    selectedTab = it
                },
                snackbarHostState = snackbarHostState
            ) {
                val activeProducts = (productsState as? UiState.Success)?.data.orEmpty()
                when (overlay) {
                    OverlayPage.NOTIFICATIONS -> NotificationsScreen(notifications, sessionVm::markNotificationRead, sessionVm::markAllNotificationsRead) { overlay = OverlayPage.NONE }
                    OverlayPage.RECEIPTS -> ReceiptsScreen(receipts) { overlay = OverlayPage.NONE }
                    OverlayPage.SUPPORT -> SupportTicketsScreen(account, supportTickets, sessionVm::submitSupportTicket) { overlay = OverlayPage.NONE }
                    OverlayPage.MARKET_PRICES -> BuyerMarketPricesScreen(marketPrices) { overlay = OverlayPage.NONE }
                    OverlayPage.FAVORITES -> BuyerFavoritesScreen(
                        favorites = favorites,
                        products = activeProducts,
                        onAddToCart = { buyerVm.addToCart(it, it.minOrderQuantity) },
                        onRemoveFavorite = { buyerVm.toggleFavorite(it, true) },
                        onBack = { overlay = OverlayPage.NONE }
                    )
                    OverlayPage.NONE -> when (selectedTab) {
                        0 -> BuyerMarketplaceTab(
                            account = account,
                            categories = categories,
                            productsState = productsState,
                            marketPrices = marketPrices,
                            activeAds = activeAds,
                            favorites = favorites,
                            onAddToCart = buyerVm::addToCart,
                            onToggleFavorite = buyerVm::toggleFavorite,
                            onOpenMarketPrices = { overlay = OverlayPage.MARKET_PRICES },
                            onOpenReceipts = { selectedTab = 3 },
                            onOpenFavorites = { overlay = OverlayPage.FAVORITES }
                        )
                        1 -> BuyerCartAndCheckoutTab(
                            account = account,
                            buyerProfile = buyerProfile,
                            cartItems = cartItems,
                            settings = settings,
                            isBusy = isBusy,
                            paymentInitResult = paymentInit,
                            pendingPaymentOrder = pendingOrder,
                            testCheckoutPreview = testPreview,
                            onUpdateQuantity = buyerVm::updateCartQuantity,
                            onRemoveItem = buyerVm::removeFromCart,
                            onSaveNewAddress = sessionVm::addDeliveryAddress,
                            onPlaceOrderAndPay = { bName, bShop, bPhone, dAddr, dState, dLga, dLat, dLng, gw, confirmed ->
                                buyerVm.placeOrderAndInitializePayment(
                                    bName, bShop, bPhone, dAddr, dState, dLga, dLat, dLng, settings, gw, confirmed
                                ) {}
                            },
                            onVerifyOrderPayment = buyerVm::verifyOrderPayment,
                            onRetryPaymentInit = buyerVm::initializeOnlinePayment,
                            onDismissTestPreview = buyerVm::dismissTestCheckoutPreview,
                            onClearPaymentSession = buyerVm::clearPaymentSession
                        )
                        2 -> BuyerOrdersTab(
                            orders = orders,
                            deliveries = deliveries,
                            products = activeProducts,
                            onPayOrder = buyerVm::initializeOnlinePayment,
                            onVerifyPayment = buyerVm::verifyOrderPayment,
                            onCancelUnpaidOrder = buyerVm::cancelUnpaidOrder,
                            onReorder = buyerVm::reorderItems
                        )
                        3 -> ReceiptsScreen(receipts)
                        else -> ProfileAndSettingsScreen(
                            account = account,
                            isDarkTheme = isDarkTheme,
                            onToggleDarkTheme = onToggleDarkTheme,
                            onUpdateProfile = sessionVm::updateProfile,
                            onOpenSupport = { overlay = OverlayPage.SUPPORT },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }

        UserRole.SELLER -> {
            val sellerVm: SellerViewModel = viewModel(
                key = "seller_${account.userId}",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        SellerViewModel(catalogRepo, orderRepo, financeRepo, userRepo, account.userId) as T
                }
            )
            val sellerProfile by sessionVm.sellerProfile.collectAsStateWithLifecycle()
            val categories by sellerVm.categories.collectAsStateWithLifecycle()
            val products by sellerVm.sellerProducts.collectAsStateWithLifecycle()
            val sellerOrders by sellerVm.sellerOrders.collectAsStateWithLifecycle()
            val settlements by sellerVm.settlements.collectAsStateWithLifecycle()
            val subscriptions by sellerVm.subscriptions.collectAsStateWithLifecycle()
            val ads by sellerVm.advertisements.collectAsStateWithLifecycle()
            val marketPrices by sellerVm.marketPrices.collectAsStateWithLifecycle()
            val sellerMsg by sellerVm.message.collectAsStateWithLifecycle()

            LaunchedEffect(sellerMsg) {
                sellerMsg?.let {
                    snackbarHostState.showSnackbar(it)
                    sellerVm.clearMessage()
                }
            }

            val tabs = listOf(
                NavTab("Dashboard", Icons.Default.Dashboard, testTag = "nav_seller_home"),
                NavTab("Products", Icons.Default.Inventory2, testTag = "nav_seller_products"),
                NavTab("Orders", Icons.Default.ShoppingBag, badgeCount = sellerOrders.count { it.fulfillmentStatus == "PENDING_ACCEPTANCE" }, testTag = "nav_seller_orders"),
                NavTab("Store", Icons.Default.Storefront, testTag = "nav_seller_store"),
                NavTab("Profile", Icons.Default.Person, testTag = "nav_seller_profile")
            )

            AdaptiveRoleScaffold(
                account = account,
                title = when (overlay) {
                    OverlayPage.NOTIFICATIONS -> "Notifications"
                    OverlayPage.RECEIPTS -> "Sales Receipts"
                    OverlayPage.SUPPORT -> "Support & Disputes"
                    else -> tabs[selectedTab].label
                },
                subtitle = sellerProfile?.businessName ?: account.shopOrBusinessName,
                canNavigateBack = overlay != OverlayPage.NONE,
                onNavigateBack = { overlay = OverlayPage.NONE },
                unreadNotifications = unreadCount,
                onNotificationsClick = { overlay = OverlayPage.NOTIFICATIONS },
                onOpenSupport = { overlay = OverlayPage.SUPPORT },
                onSignOut = onSignOut,
                tabs = tabs,
                selectedTab = selectedTab,
                onSelectTab = {
                    overlay = OverlayPage.NONE
                    selectedTab = it
                },
                snackbarHostState = snackbarHostState
            ) {
                when (overlay) {
                    OverlayPage.NOTIFICATIONS -> NotificationsScreen(notifications, sessionVm::markNotificationRead, sessionVm::markAllNotificationsRead) { overlay = OverlayPage.NONE }
                    OverlayPage.RECEIPTS -> ReceiptsScreen(receipts) { overlay = OverlayPage.NONE }
                    OverlayPage.SUPPORT -> SupportTicketsScreen(account, supportTickets, sessionVm::submitSupportTicket) { overlay = OverlayPage.NONE }
                    else -> when (selectedTab) {
                        0 -> SellerDashboardTab(
                            account = account,
                            sellerProfile = sellerProfile,
                            products = products,
                            sellerOrders = sellerOrders,
                            settlements = settlements,
                            onOpenProducts = { selectedTab = 1 },
                            onOpenOrders = { selectedTab = 2 },
                            onOpenReceipts = { overlay = OverlayPage.RECEIPTS }
                        )
                        1 -> SellerProductsTab(
                            storeName = sellerProfile?.businessName ?: account.shopOrBusinessName,
                            categories = categories,
                            products = products,
                            marketPrices = marketPrices,
                            onAddProduct = sellerVm::addProduct,
                            onUpdateInventory = sellerVm::updateInventoryAndProposePrice
                        )
                        2 -> SellerOrdersTab(
                            sellerOrders = sellerOrders,
                            onUpdateFulfillment = sellerVm::updateOrderFulfillment
                        )
                        3 -> SellerBusinessTab(
                            sellerProfile = sellerProfile,
                            products = products,
                            categories = categories,
                            settlements = settlements,
                            subscriptions = subscriptions,
                            advertisements = ads,
                            settings = settings,
                            onUpdateStore = sellerVm::updateStoreInfo,
                            onRequestSubscription = { sName, plan -> sellerVm.requestSubscription(sName, plan, settings) },
                            onRequestAd = { sName, adType, tId, tTitle -> sellerVm.requestAdvertisement(sName, adType, tId, tTitle, settings) }
                        )
                        else -> ProfileAndSettingsScreen(
                            account = account,
                            isDarkTheme = isDarkTheme,
                            onToggleDarkTheme = onToggleDarkTheme,
                            onUpdateProfile = sessionVm::updateProfile,
                            onOpenSupport = { overlay = OverlayPage.SUPPORT },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }

        UserRole.DRIVER -> {
            val driverVm: DriverViewModel = viewModel(
                key = "driver_${account.userId}",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        DriverViewModel(orderRepo, userRepo, financeRepo, account.userId) as T
                }
            )
            val driverProfile by sessionVm.driverProfile.collectAsStateWithLifecycle()
            val deliveries by driverVm.deliveries.collectAsStateWithLifecycle()
            val settlements by driverVm.settlements.collectAsStateWithLifecycle()
            val driverMsg by driverVm.message.collectAsStateWithLifecycle()

            LaunchedEffect(driverMsg) {
                driverMsg?.let {
                    snackbarHostState.showSnackbar(it)
                    driverVm.clearMessage()
                }
            }

            val tabs = listOf(
                NavTab("Dashboard", Icons.Default.Dashboard, testTag = "nav_driver_home"),
                NavTab("Deliveries", Icons.Default.LocalShipping, badgeCount = deliveries.count { it.status == "ASSIGNED" }, testTag = "nav_driver_deliveries"),
                NavTab("Earnings", Icons.Default.MonetizationOn, testTag = "nav_driver_earnings"),
                NavTab("Receipts", Icons.AutoMirrored.Filled.ReceiptLong, testTag = "nav_driver_receipts"),
                NavTab("Profile", Icons.Default.Person, testTag = "nav_driver_profile")
            )

            AdaptiveRoleScaffold(
                account = account,
                title = when (overlay) {
                    OverlayPage.NOTIFICATIONS -> "Notifications"
                    OverlayPage.SUPPORT -> "Driver Support"
                    else -> tabs[selectedTab].label
                },
                subtitle = driverProfile?.vehiclePlateNumber ?: account.fullName,
                canNavigateBack = overlay != OverlayPage.NONE,
                onNavigateBack = { overlay = OverlayPage.NONE },
                unreadNotifications = unreadCount,
                onNotificationsClick = { overlay = OverlayPage.NOTIFICATIONS },
                onOpenSupport = { overlay = OverlayPage.SUPPORT },
                onSignOut = onSignOut,
                tabs = tabs,
                selectedTab = selectedTab,
                onSelectTab = {
                    overlay = OverlayPage.NONE
                    selectedTab = it
                },
                snackbarHostState = snackbarHostState
            ) {
                when (overlay) {
                    OverlayPage.NOTIFICATIONS -> NotificationsScreen(notifications, sessionVm::markNotificationRead, sessionVm::markAllNotificationsRead) { overlay = OverlayPage.NONE }
                    OverlayPage.SUPPORT -> SupportTicketsScreen(account, supportTickets, sessionVm::submitSupportTicket) { overlay = OverlayPage.NONE }
                    else -> when (selectedTab) {
                        0 -> DriverDashboardTab(
                            account = account,
                            driverProfile = driverProfile,
                            deliveries = deliveries,
                            onToggleAvailability = driverVm::toggleAvailability,
                            onOpenDeliveries = { selectedTab = 1 },
                            onOpenReceipts = { selectedTab = 3 }
                        )
                        1 -> DriverDeliveriesTab(
                            deliveries = deliveries,
                            onUpdateStatus = driverVm::updateDeliveryStatus
                        )
                        2 -> DriverEarningsTab(
                            deliveries = deliveries,
                            settlements = settlements,
                            onOpenReceipts = { selectedTab = 3 }
                        )
                        3 -> ReceiptsScreen(receipts)
                        else -> ProfileAndSettingsScreen(
                            account = account,
                            isDarkTheme = isDarkTheme,
                            onToggleDarkTheme = onToggleDarkTheme,
                            onUpdateProfile = sessionVm::updateProfile,
                            onOpenSupport = { overlay = OverlayPage.SUPPORT },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }

        UserRole.ADMIN -> {
            val adminVm: AdminViewModel = viewModel(
                key = "admin_${account.userId}",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        AdminViewModel(userRepo, catalogRepo, orderRepo, financeRepo) as T
                }
            )
            val users by adminVm.users.collectAsStateWithLifecycle()
            val sellers by adminVm.sellers.collectAsStateWithLifecycle()
            val drivers by adminVm.drivers.collectAsStateWithLifecycle()
            val categories by adminVm.categories.collectAsStateWithLifecycle()
            val products by adminVm.products.collectAsStateWithLifecycle()
            val marketPrices by adminVm.marketPrices.collectAsStateWithLifecycle()
            val orders by adminVm.orders.collectAsStateWithLifecycle()
            val deliveries by adminVm.deliveries.collectAsStateWithLifecycle()
            val payments by adminVm.payments.collectAsStateWithLifecycle()
            val commissions by adminVm.commissions.collectAsStateWithLifecycle()
            val settlements by adminVm.settlements.collectAsStateWithLifecycle()
            val subscriptions by adminVm.subscriptions.collectAsStateWithLifecycle()
            val ads by adminVm.advertisements.collectAsStateWithLifecycle()
            val refunds by adminVm.refunds.collectAsStateWithLifecycle()
            val expenses by adminVm.expenses.collectAsStateWithLifecycle()
            val tickets by adminVm.supportTickets.collectAsStateWithLifecycle()
            val auditLogs by adminVm.auditLogs.collectAsStateWithLifecycle()
            val adminMsg by adminVm.message.collectAsStateWithLifecycle()

            LaunchedEffect(adminMsg) {
                adminMsg?.let {
                    snackbarHostState.showSnackbar(it)
                    adminVm.clearMessage()
                }
            }

            var adminFinanceSubSection by rememberSaveable { mutableStateOf("FINANCE") }

            val tabs = listOf(
                NavTab("Console", Icons.Default.AdminPanelSettings, testTag = "nav_admin_console"),
                NavTab("Users", Icons.Default.Group, badgeCount = users.count { it.approvalStatus == "PENDING" }, testTag = "nav_admin_users"),
                NavTab("Catalog", Icons.Default.Category, testTag = "nav_admin_catalog"),
                NavTab("Dispatch", Icons.Default.LocalShipping, badgeCount = deliveries.count { it.status == "UNASSIGNED" }, testTag = "nav_admin_dispatch"),
                NavTab("Finance", Icons.Default.AccountBalance, testTag = "nav_admin_finance"),
                NavTab("Profile", Icons.Default.Badge, testTag = "nav_admin_profile")
            )

            AdaptiveRoleScaffold(
                account = account,
                title = when (overlay) {
                    OverlayPage.NOTIFICATIONS -> "Notifications"
                    else -> tabs[selectedTab].label
                },
                subtitle = MarketplaceConstants.AUTHORIZED_ADMIN_EMAIL,
                canNavigateBack = overlay != OverlayPage.NONE,
                onNavigateBack = { overlay = OverlayPage.NONE },
                unreadNotifications = unreadCount,
                onNotificationsClick = { overlay = OverlayPage.NOTIFICATIONS },
                onOpenSupport = {
                    overlay = OverlayPage.NONE
                    adminFinanceSubSection = "SUPPORT"
                    selectedTab = 4
                },
                onSignOut = onSignOut,
                tabs = tabs,
                selectedTab = selectedTab,
                onSelectTab = {
                    overlay = OverlayPage.NONE
                    if (it == 4) adminFinanceSubSection = "FINANCE"
                    selectedTab = it
                },
                snackbarHostState = snackbarHostState
            ) {
                when (overlay) {
                    OverlayPage.NOTIFICATIONS -> NotificationsScreen(notifications, sessionVm::markNotificationRead, sessionVm::markAllNotificationsRead) { overlay = OverlayPage.NONE }
                    else -> when (selectedTab) {
                        0 -> AdminDashboardTab(
                            adminViewModel = adminVm,
                            users = users,
                            orders = orders,
                            deliveries = deliveries,
                            categories = categories,
                            commissions = commissions,
                            subscriptions = subscriptions,
                            advertisements = ads,
                            settings = settings,
                            onNavigateTab = { selectedTab = it }
                        )
                        1 -> AdminUsersTab(
                            users = users,
                            sellers = sellers,
                            drivers = drivers,
                            onUpdateStatus = adminVm::updateUserStatus
                        )
                        2 -> AdminCatalogTab(
                            categories = categories,
                            products = products,
                            marketPrices = marketPrices,
                            onSeedCategories = adminVm::seedDefaultCategories,
                            onCreateCategory = adminVm::createCategory,
                            onApproveProductPrice = adminVm::approveProductPrice,
                            onUpsertMarketPrice = adminVm::upsertMarketPrice
                        )
                        3 -> AdminOperationsTab(
                            adminViewModel = adminVm,
                            orders = orders,
                            deliveries = deliveries,
                            drivers = drivers,
                            subscriptions = subscriptions,
                            advertisements = ads
                        )
                        4 -> AdminFinanceTab(
                            adminViewModel = adminVm,
                            sellers = sellers,
                            orders = orders,
                            deliveries = deliveries,
                            payments = payments,
                            commissions = commissions,
                            settlements = settlements,
                            subscriptions = subscriptions,
                            advertisements = ads,
                            refunds = refunds,
                            expenses = expenses,
                            supportTickets = tickets,
                            auditLogs = auditLogs,
                            settings = settings,
                            initialSubSection = adminFinanceSubSection
                        )
                        else -> ProfileAndSettingsScreen(
                            account = account,
                            isDarkTheme = isDarkTheme,
                            onToggleDarkTheme = onToggleDarkTheme,
                            onUpdateProfile = sessionVm::updateProfile,
                            onOpenSupport = {
                                adminFinanceSubSection = "SUPPORT"
                                selectedTab = 4
                            },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdaptiveRoleScaffold(
    account: UserAccount,
    title: String,
    subtitle: String?,
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
    unreadNotifications: Int,
    onNotificationsClick: () -> Unit,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit,
    tabs: List<NavTab>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    snackbarHostState: SnackbarHostState,
    content: @Composable () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    if (canNavigateBack) {
        BackHandler(onBack = onNavigateBack)
    } else if (drawerState.isOpen) {
        BackHandler { drawerScope.launch { drawerState.close() } }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !canNavigateBack,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BrandDeepNavy)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JYOfficialLogoBanner()
                    Text(
                        text = account.shopOrBusinessName.ifBlank { account.fullName },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "${account.role} ACCOUNT • ${account.email}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFD8BD)
                    )
                }
                Spacer(Modifier.height(8.dp))
                tabs.forEachIndexed { idx, tab ->
                    NavigationDrawerItem(
                        label = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
                        selected = selectedTab == idx && !canNavigateBack,
                        onClick = {
                            onSelectTab(idx)
                            drawerScope.launch { drawerState.close() }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        badge = {
                            if (tab.badgeCount > 0) {
                                Badge(containerColor = BrandOrange, contentColor = Color.White) {
                                    Text(tab.badgeCount.coerceAtMost(99).toString())
                                }
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = { Text("Notifications") },
                    selected = false,
                    onClick = {
                        drawerScope.launch { drawerState.close() }
                        onNotificationsClick()
                    },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = "Notifications") },
                    badge = {
                        if (unreadNotifications > 0) {
                            Badge(containerColor = BrandOrange, contentColor = Color.White) {
                                Text(unreadNotifications.coerceAtMost(99).toString())
                            }
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Customer Support") },
                    selected = false,
                    onClick = {
                        drawerScope.launch { drawerState.close() }
                        onOpenSupport()
                    },
                    icon = { Icon(Icons.Default.SupportAgent, contentDescription = "Customer Support") },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Sign Out", color = MaterialTheme.colorScheme.error) },
                    selected = false,
                    onClick = {
                        drawerScope.launch { drawerState.close() }
                        onSignOut()
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out", tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    JYTopBar(
                        title = title,
                        subtitle = subtitle,
                        canNavigateBack = canNavigateBack,
                        onNavigateBack = onNavigateBack,
                        onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                        unreadNotifications = unreadNotifications,
                        onNotificationsClick = onNotificationsClick
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            tabs.forEachIndexed { idx, tab ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { onSelectTab(idx) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (tab.badgeCount > 0) {
                                                    Badge(containerColor = BrandOrange, contentColor = Color.White) {
                                                        Text(tab.badgeCount.coerceAtMost(99).toString())
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            header = {
                                Image(
                                    painter = painterResource(id = R.drawable.jy_brand_symbol),
                                    contentDescription = MarketplaceConstants.APP_BRAND_NAME,
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        ) {
                            Spacer(Modifier.height(10.dp))
                            tabs.forEachIndexed { idx, tab ->
                                NavigationRailItem(
                                    selected = selectedTab == idx,
                                    onClick = { onSelectTab(idx) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (tab.badgeCount > 0) {
                                                    Badge(containerColor = BrandOrange, contentColor = Color.White) {
                                                        Text(tab.badgeCount.coerceAtMost(99).toString())
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        content()
                    }
                }
            }
        }
    }
}
