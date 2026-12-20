package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.friendlyFirestoreMessage
import com.example.data.FinanceRepository
import com.example.data.OrderRepository
import com.example.data.UserRepository
import com.example.model.Delivery
import com.example.model.DeliveryStatus
import com.example.model.SettlementRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DriverViewModel(
    private val orderRepo: OrderRepository,
    private val userRepo: UserRepository,
    private val financeRepo: FinanceRepository,
    val driverId: String
) : ViewModel() {

    val deliveries: StateFlow<List<Delivery>> = orderRepo.observeDriverDeliveries(driverId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settlements: StateFlow<List<SettlementRecord>> = financeRepo.observeSellerSettlements(driverId)
        .catch { if (it is CancellationException) throw it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun toggleAvailability(available: Boolean) {
        viewModelScope.launch {
            val res = userRepo.toggleDriverAvailability(available)
            _message.value = res.fold(
                onSuccess = { if (available) "Status: Available for deliveries" else "Status: Offline" },
                onFailure = { friendlyFirestoreMessage(it, "Failed to update availability") }
            )
        }
    }

    fun updateDeliveryStatus(
        deliveryId: String,
        newStatus: DeliveryStatus,
        proofUrl: String? = null,
        signatureName: String? = null,
        lat: Double? = null,
        lng: Double? = null
    ) {
        viewModelScope.launch {
            val res = orderRepo.driverUpdateDeliveryStatus(deliveryId, newStatus, proofUrl, signatureName, lat, lng)
            _message.value = res.fold(
                onSuccess = { "Delivery updated to ${newStatus.label}" },
                onFailure = { friendlyFirestoreMessage(it, "Failed to update delivery") }
            )
        }
    }
}
