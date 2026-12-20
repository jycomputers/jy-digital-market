package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.MarketplaceConstants
import com.example.data.AuthRepository
import com.example.model.ApprovalStatus
import com.example.model.UserAccount
import com.example.model.UserRole
import androidx.compose.foundation.border
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.JYBrandMark
import com.example.ui.components.JYOfficialLogoBanner
import com.example.ui.components.PhotoPickerField
import com.example.ui.theme.BrandDeepNavy
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandRoyalBlue
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(900)
        onFinished()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BrandDeepNavy, BrandRoyalBlue, Color(0xFF0A2A7A)))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(24.dp)
        ) {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 8.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.jy_official_logo),
                    contentDescription = MarketplaceConstants.APP_BRAND_NAME,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .border(2.dp, BrandOrange, RoundedCornerShape(22.dp))
                        .padding(14.dp),
                    contentScale = ContentScale.Fit
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = MarketplaceConstants.APP_BRAND_NAME,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = MarketplaceConstants.APP_TAGLINE,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFFFD8BD),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(color = BrandOrange, strokeWidth = 3.dp)
        }
    }
}

private data class OnboardingSlide(
    val title: String,
    val description: String,
    val imageRes: Int,
    val tag: String
)

@Composable
fun AuthAndOnboardingScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showOnboarding by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        AuthRepository.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    val slides = remember {
        listOf(
            OnboardingSlide(
                title = "Source Wholesale Stock Directly",
                description = "Compare verified wholesale prices across Nigerian markets, order from multiple suppliers in one cart, and eliminate market travel.",
                imageRes = R.drawable.img_hero_marketplace_1797501219453,
                tag = "FOR RETAIL SHOP OWNERS"
            ),
            OnboardingSlide(
                title = "Grow Your Wholesale Storefront",
                description = "List bulk products, track stock, receive verified paid orders, and get automated settlements directly to your store ledger.",
                imageRes = R.drawable.img_wholesale_provisions_1797501219479,
                tag = "FOR WHOLESALE SELLERS"
            ),
            OnboardingSlide(
                title = "Coordinated Store-to-Shop Delivery",
                description = "Approved logistics drivers collect verified wholesale orders and deliver straight to retail shops with live receipts and tracking.",
                imageRes = R.drawable.img_delivery_logistics_1797501219207,
                tag = "FOR DELIVERY DRIVERS"
            )
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    JYBrandMark(size = 42.dp, subtitle = "B2B Wholesale & Logistics")
                    if (showOnboarding) {
                        TextButton(onClick = { showOnboarding = false }) {
                            Text("Skip")
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                if (showOnboarding) {
                    val pagerState = rememberPagerState(pageCount = { slides.size })
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth()
                    ) { index ->
                        val slide = slides[index]
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column {
                                Image(
                                    painter = painterResource(id = slide.imageRes),
                                    contentDescription = slide.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp),
                                    contentScale = ContentScale.Crop
                                )
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = slide.tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = slide.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = slide.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        repeat(slides.size) { idx ->
                            val active = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .height(8.dp)
                                    .width(if (active) 22.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (pagerState.currentPage < slides.lastIndex) {
                            Button(
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Text("Next")
                            }
                        } else {
                            Button(
                                onClick = { showOnboarding = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("get_started_button")
                            ) {
                                Text("Continue to Sign In")
                            }
                        }
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            JYOfficialLogoBanner()
                            Spacer(Modifier.height(14.dp))
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_marketplace_1797501219453),
                                contentDescription = MarketplaceConstants.APP_BRAND_NAME,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(128.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Welcome to ${MarketplaceConstants.APP_BRAND_NAME}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Sign in securely with your Google Account to register or access your Buyer, Seller, Driver, or Platform Administrator dashboard.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            if (!errorMsg.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorMsg.orEmpty(),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            Button(
                                onClick = {
                                    errorMsg = null
                                    isLoading = true
                                    AuthRepository.onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isLoading = false
                                            onAuthSuccess()
                                        },
                                        onAuthError = { msg ->
                                            isLoading = false
                                            errorMsg = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = { isLoading = false }
                                    )
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("google_sign_in_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            TextButton(
                                onClick = { showOnboarding = true },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("View Marketplace Overview")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Currency: Nigerian Naira (₦) • Default Delivery Fee: ₦5,000",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun RoleSelectionAndRegistrationScreen(
    firebaseUser: FirebaseUser,
    isSubmitting: Boolean,
    actionMessage: String?,
    onRegisterBuyer: (String, String, String, String, String, String, String?) -> Unit,
    onRegisterSeller: (String, String, String, String, String, String, String, String, String?, String?) -> Unit,
    onRegisterDriver: (String, String, String, String, String, String, String, String, String?) -> Unit,
    onBootstrapAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val isAdminUser = AuthRepository.isAuthorizedAdmin(firebaseUser)
    var selectedRole by remember { mutableStateOf<UserRole?>(null) }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 600.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    JYBrandMark(size = 38.dp, subtitle = firebaseUser.email)
                    OutlinedButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }

                Spacer(Modifier.height(18.dp))

                if (!actionMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = actionMessage,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (selectedRole == null) {
                    JYOfficialLogoBanner(caption = "${MarketplaceConstants.APP_BRAND_NAME} • Official Account Onboarding")
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Choose Your Marketplace Account Role",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Each role has dedicated dashboards, permissions, and tools. Seller and Driver accounts require administrator verification before activation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))

                    RoleOptionCard(
                        title = "Buyer (Retail Shop Owner)",
                        description = "Browse wholesale products, compare seller prices, place multi-vendor orders, pay online, and track deliveries to your shop.",
                        icon = Icons.Default.ShoppingBag,
                        badge = "INSTANT ACCESS",
                        onClick = { selectedRole = UserRole.BUYER },
                        testTag = "select_role_buyer"
                    )
                    Spacer(Modifier.height(12.dp))
                    RoleOptionCard(
                        title = "Seller (Wholesale Store Owner)",
                        description = "Register your wholesale store, manage bulk products and inventory, fulfill orders, and manage subscriptions and ads.",
                        icon = Icons.Default.Storefront,
                        badge = "ADMIN APPROVAL",
                        onClick = { selectedRole = UserRole.SELLER },
                        testTag = "select_role_seller"
                    )
                    Spacer(Modifier.height(12.dp))
                    RoleOptionCard(
                        title = "Delivery Driver",
                        description = "Accept pickup assignments from wholesale stores, deliver to retail buyers, upload proof, and earn ₦4,000+ per trip.",
                        icon = Icons.Default.LocalShipping,
                        badge = "ADMIN APPROVAL",
                        onClick = { selectedRole = UserRole.DRIVER },
                        testTag = "select_role_driver"
                    )

                    if (isAdminUser) {
                        Spacer(Modifier.height(14.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Authorized Platform Owner Detected",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Verified account ${firebaseUser.email} matches the platform administrator.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = onBootstrapAdmin,
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("enter_admin_portal_button")
                                ) {
                                    Text("Activate Administrator Console")
                                }
                            }
                        }
                    }
                } else {
                    TextButton(onClick = { selectedRole = null }) {
                        Text("← Back to Role Selection")
                    }
                    when (selectedRole) {
                        UserRole.BUYER -> BuyerRegistrationForm(
                            defaultName = firebaseUser.displayName.orEmpty(),
                            email = firebaseUser.email.orEmpty(),
                            isSubmitting = isSubmitting,
                            onSubmit = onRegisterBuyer
                        )
                        UserRole.SELLER -> SellerRegistrationForm(
                            defaultName = firebaseUser.displayName.orEmpty(),
                            email = firebaseUser.email.orEmpty(),
                            isSubmitting = isSubmitting,
                            onSubmit = onRegisterSeller
                        )
                        UserRole.DRIVER -> DriverRegistrationForm(
                            defaultName = firebaseUser.displayName.orEmpty(),
                            email = firebaseUser.email.orEmpty(),
                            isSubmitting = isSubmitting,
                            onSubmit = onRegisterDriver
                        )
                        else -> {}
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    badge: String,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BuyerRegistrationForm(
    defaultName: String,
    email: String,
    isSubmitting: Boolean,
    onSubmit: (String, String, String, String, String, String, String?) -> Unit
) {
    var fullName by remember { mutableStateOf(defaultName) }
    var shopName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("Lagos") }
    var lga by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Buyer (Retail Shop) Registration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = email, onValueChange = {}, readOnly = true, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop / Business Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Shop Delivery Address *") }, modifier = Modifier.fillMaxWidth())
        DropdownSelectorField("State *", state, MarketplaceConstants.NIGERIAN_STATES, { state = it })
        OutlinedTextField(value = lga, onValueChange = { lga = it }, label = { Text("Local Government Area (LGA) *") }, modifier = Modifier.fillMaxWidth())
        PhotoPickerField("Profile Photograph (Optional)", photoUri, { photoUri = it })
        val valid = fullName.trim().length >= 2 && shopName.trim().length >= 2 && phone.trim().length >= 5 && address.trim().length >= 3 && lga.trim().length >= 2
        Button(
            onClick = { onSubmit(fullName, shopName, phone, address, state, lga, photoUri) },
            enabled = valid && !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_buyer_registration")
        ) {
            if (isSubmitting) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
            else Text("Complete Buyer Registration")
        }
    }
}

@Composable
private fun SellerRegistrationForm(
    defaultName: String,
    email: String,
    isSubmitting: Boolean,
    onSubmit: (String, String, String, String, String, String, String, String, String?, String?) -> Unit
) {
    var fullName by remember { mutableStateOf(defaultName) }
    var businessName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var storeAddress by remember { mutableStateOf("") }
    var marketLocation by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("Lagos") }
    var lga by remember { mutableStateOf("") }
    var businessIdInfo by remember { mutableStateOf("") }
    var profilePhoto by remember { mutableStateOf<String?>(null) }
    var storePhoto by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Wholesale Seller Registration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = email, onValueChange = {}, readOnly = true, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business / Store Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = storeAddress, onValueChange = { storeAddress = it }, label = { Text("Wholesale Store Address *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = marketLocation, onValueChange = { marketLocation = it }, label = { Text("Market Name / Location *") }, modifier = Modifier.fillMaxWidth())
        DropdownSelectorField("State *", state, MarketplaceConstants.NIGERIAN_STATES, { state = it })
        OutlinedTextField(value = lga, onValueChange = { lga = it }, label = { Text("Local Government Area (LGA) *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = businessIdInfo, onValueChange = { businessIdInfo = it }, label = { Text("Business ID / CAC Number *") }, modifier = Modifier.fillMaxWidth())
        PhotoPickerField("Profile Photograph", profilePhoto, { profilePhoto = it })
        PhotoPickerField("Store Photograph", storePhoto, { storePhoto = it })
        val valid = fullName.trim().length >= 2 && businessName.trim().length >= 2 && phone.trim().length >= 5 &&
            storeAddress.trim().length >= 3 && marketLocation.trim().length >= 2 && lga.trim().length >= 2 && businessIdInfo.trim().length >= 2
        Button(
            onClick = { onSubmit(fullName, businessName, phone, storeAddress, marketLocation, state, lga, businessIdInfo, profilePhoto, storePhoto) },
            enabled = valid && !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_seller_registration")
        ) {
            if (isSubmitting) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
            else Text("Submit Seller Application")
        }
    }
}

@Composable
private fun DriverRegistrationForm(
    defaultName: String,
    email: String,
    isSubmitting: Boolean,
    onSubmit: (String, String, String, String, String, String, String, String, String?) -> Unit
) {
    var fullName by remember { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("Lagos") }
    var lga by remember { mutableStateOf("") }
    var vehicleType by remember { mutableStateOf(MarketplaceConstants.VEHICLE_TYPES.first()) }
    var plateNumber by remember { mutableStateOf("") }
    var idDoc by remember { mutableStateOf("") }
    var profilePhoto by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Delivery Driver Registration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = email, onValueChange = {}, readOnly = true, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Residential Address *") }, modifier = Modifier.fillMaxWidth())
        DropdownSelectorField("State *", state, MarketplaceConstants.NIGERIAN_STATES, { state = it })
        OutlinedTextField(value = lga, onValueChange = { lga = it }, label = { Text("Local Government Area (LGA) *") }, modifier = Modifier.fillMaxWidth())
        DropdownSelectorField("Vehicle Type *", vehicleType, MarketplaceConstants.VEHICLE_TYPES, { vehicleType = it })
        OutlinedTextField(value = plateNumber, onValueChange = { plateNumber = it }, label = { Text("Vehicle Registration Number *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = idDoc, onValueChange = { idDoc = it }, label = { Text("Driver License / NIN Reference *") }, modifier = Modifier.fillMaxWidth())
        PhotoPickerField("Driver Profile Photograph", profilePhoto, { profilePhoto = it })
        val valid = fullName.trim().length >= 2 && phone.trim().length >= 5 && address.trim().length >= 3 &&
            lga.trim().length >= 2 && plateNumber.trim().length >= 3 && idDoc.trim().length >= 3
        Button(
            onClick = { onSubmit(fullName, phone, address, state, lga, vehicleType, plateNumber, idDoc, profilePhoto) },
            enabled = valid && !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_driver_registration")
        ) {
            if (isSubmitting) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
            else Text("Submit Driver Application")
        }
    }
}

@Composable
fun ApprovalGateScreen(
    account: UserAccount,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit
) {
    val status = account.approvalEnum()
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.widthIn(max = 480.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    JYBrandMark(
                        useFullLogo = true,
                        size = 76.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    Icon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = when (status) {
                            ApprovalStatus.PENDING -> "Account Pending Verification"
                            ApprovalStatus.REJECTED -> "Application Not Approved"
                            ApprovalStatus.SUSPENDED -> "Account Suspended"
                            else -> "Account Verification"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Role: ${account.role} • ${account.shopOrBusinessName}\n\n" +
                            when (status) {
                                ApprovalStatus.PENDING -> "Your registration is currently under review by the ${MarketplaceConstants.APP_BRAND_NAME} Administrator (${MarketplaceConstants.AUTHORIZED_ADMIN_EMAIL}). You will receive a notification once approved."
                                ApprovalStatus.REJECTED -> "Your registration was declined. Please contact Customer Support for clarification."
                                ApprovalStatus.SUSPENDED -> "Your account has been temporarily suspended by platform administration. Contact support to resolve."
                                else -> ""
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onOpenSupport, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Contact Customer Support")
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}
