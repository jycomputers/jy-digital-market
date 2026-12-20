package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.friendlyFirestoreMessage
import com.example.data.FinanceRepository
import com.example.data.UserRepository
import com.example.model.AdminSettings
import com.example.model.BuyerProfile
import com.example.model.DriverProfile
import com.example.model.NotificationRecord
import com.example.model.ReceiptRecord
import com.example.model.SellerProfile
import com.example.model.SupportTicket
import com.example.model.TicketCategory
import com.example.model.UserAccount
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val userRepo: UserRepository,
    private val financeRepo: FinanceRepository,
    val currentUserId: String
) : ViewModel() {

    val userState: StateFlow<UiState<UserAccount?>> = userRepo.observeCurrentUser(currentUserId)
        .asUiState("Failed to load user profile")

    val buyerProfile: StateFlow<BuyerProfile?> = userRepo.observeBuyerProfile(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val sellerProfile: StateFlow<SellerProfile?> = userRepo.observeSellerProfile(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val driverProfile: StateFlow<DriverProfile?> = userRepo.observeDriverProfile(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val adminSettings: StateFlow<AdminSettings> = financeRepo.observeAdminSettings()
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdminSettings())

    val notifications: StateFlow<List<NotificationRecord>> = financeRepo.observeUserNotifications(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val receipts: StateFlow<List<ReceiptRecord>> = financeRepo.observeUserReceipts(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val supportTickets: StateFlow<List<SupportTicket>> = financeRepo.observeUserSupportTickets(currentUserId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun registerBuyer(
        fullName: String,
        shopName: String,
        phone: String,
        address: String,
        state: String,
        lga: String,
        photoUrl: String?
    ) {
        launchAction("Buyer registration complete") {
            userRepo.registerBuyer(fullName, shopName, phone, address, state, lga, photoUrl)
        }
    }

    fun registerSeller(
        fullName: String,
        businessName: String,
        phone: String,
        storeAddress: String,
        marketLocation: String,
        state: String,
        lga: String,
        businessIdInfo: String,
        profilePhotoUrl: String?,
        storePhotoUrl: String?
    ) {
        launchAction("Seller application submitted for admin approval") {
            userRepo.registerSeller(
                fullName, businessName, phone, storeAddress, marketLocation,
                state, lga, businessIdInfo, profilePhotoUrl, storePhotoUrl
            )
        }
    }

    fun registerDriver(
        fullName: String,
        phone: String,
        residentialAddress: String,
        state: String,
        lga: String,
        vehicleType: String,
        vehiclePlateNumber: String,
        idDocumentInfo: String,
        profilePhotoUrl: String?
    ) {
        launchAction("Driver application submitted for admin approval") {
            userRepo.registerDriver(
                fullName, phone, residentialAddress, state, lga,
                vehicleType, vehiclePlateNumber, idDocumentInfo, profilePhotoUrl
            )
        }
    }

    fun bootstrapAdmin() {
        launchAction("Administrator access verified") {
            userRepo.bootstrapAdminAccount()
        }
    }

    fun updateProfile(
        fullName: String,
        phone: String,
        shopOrBusinessName: String,
        address: String,
        state: String,
        lga: String
    ) {
        launchAction("Profile updated") {
            userRepo.updateUserProfile(fullName, phone, shopOrBusinessName, address, state, lga)
        }
    }

    fun addDeliveryAddress(newAddress: String) {
        val current = buyerProfile.value?.savedAddresses ?: emptyList()
        launchAction("Delivery address saved") {
            userRepo.addBuyerAddress(newAddress, current)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { financeRepo.markNotificationRead(notificationId) }
    }

    fun markAllNotificationsRead(notificationIds: List<String>) {
        if (notificationIds.isEmpty()) return
        launchAction("All notifications marked as read") {
            financeRepo.markAllNotificationsRead(notificationIds)
        }
    }

    fun submitSupportTicket(
        userName: String,
        userRole: String,
        category: TicketCategory,
        orderRef: String,
        subject: String,
        description: String,
        refundRequested: Boolean
    ) {
        launchAction("Support ticket submitted") {
            financeRepo.submitSupportTicket(userName, userRole, category, orderRef, subject, description, refundRequested)
        }
    }

    private fun launchAction(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = block()
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { successMsg },
                onFailure = { friendlyFirestoreMessage(it, "Operation failed") }
            )
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error, fallbackError)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
}
