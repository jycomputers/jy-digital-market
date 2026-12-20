package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.formatNaira
import com.example.core.formatTimestamp
import com.example.model.Delivery
import com.example.model.DeliveryStatus
import com.example.model.DriverProfile
import com.example.model.SettlementRecord
import com.example.model.UserAccount
import com.example.ui.components.BrandHeroBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.PhotoPickerField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColors
import com.example.util.LocationHelper
import kotlinx.coroutines.launch

@Composable
fun DriverDashboardTab(
    account: UserAccount,
    driverProfile: DriverProfile?,
    deliveries: List<Delivery>,
    onToggleAvailability: (Boolean) -> Unit,
    onOpenDeliveries: () -> Unit,
    onOpenReceipts: () -> Unit
) {
    val active = deliveries.filter { it.statusEnum() !in listOf(DeliveryStatus.DELIVERED, DeliveryStatus.FAILED_DELIVERY, DeliveryStatus.CANCELLED) }
    val pendingPickups = deliveries.count { it.statusEnum() in listOf(DeliveryStatus.ASSIGNED, DeliveryStatus.ACCEPTED, DeliveryStatus.AWAITING_PICKUP) }
    val inTransit = deliveries.count { it.statusEnum() in listOf(DeliveryStatus.GOODS_COLLECTED, DeliveryStatus.IN_TRANSIT) }
    val completed = deliveries.count { it.statusEnum() == DeliveryStatus.DELIVERED }
    val earnings = deliveries.filter { it.statusEnum() == DeliveryStatus.DELIVERED }.sumOf { it.driverAllocationNaira }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            BrandHeroBanner(
                title = driverProfile?.fullName ?: account.fullName,
                subtitle = "${driverProfile?.vehicleType.orEmpty()} • Plate: ${driverProfile?.vehiclePlateNumber.orEmpty()}",
                badgeText = "LOGISTICS DRIVER PORTAL"
            )
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Driver Dispatch Availability", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (driverProfile?.available == true) "Online — Eligible for new pickup assignments" else "Offline — Paused for dispatch",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = driverProfile?.available ?: true,
                        onCheckedChange = onToggleAvailability,
                        modifier = Modifier.testTag("driver_availability_switch")
                    )
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricKpiCard(
                    title = "Trip Earnings",
                    value = formatNaira(earnings),
                    icon = Icons.Default.MonetizationOn,
                    subtitle = "$completed delivered",
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Pending Pickups",
                    value = "$pendingPickups",
                    icon = Icons.Default.PendingActions,
                    subtitle = "$inTransit in transit",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpenDeliveries, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("My Deliveries (${active.size})")
                }
                OutlinedButton(onClick = onOpenReceipts, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Driver Receipts")
                }
            }
        }

        item {
            SectionHeader(title = "Active Assignments (${active.size})")
        }

        if (active.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.CheckCircle,
                    title = "No active deliveries assigned",
                    description = "Keep your availability switch online to receive wholesale store pickup assignments from administration."
                )
            }
        } else {
            items(active, key = { it.id }) { del ->
                val (bg, fg) = statusColors(del.status)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${del.deliveryRef} (${del.orderRef})", fontWeight = FontWeight.Bold)
                            StatusPill(del.status, bg, fg)
                        }
                        Text("Pickup: ${del.storeName} — ${del.pickupAddress}", style = MaterialTheme.typography.bodySmall)
                        Text("Drop-off: ${del.buyerName} — ${del.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
                        Text("Allocation: ${formatNaira(del.driverAllocationNaira)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
fun DriverDeliveriesTab(
    deliveries: List<Delivery>,
    onUpdateStatus: (String, DeliveryStatus, String?, String?, Double?, Double?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("ACTIVE") }
    var proofDialogDelivery by remember { mutableStateOf<Pair<Delivery, DeliveryStatus>?>(null) }
    var proofUri by remember { mutableStateOf<String?>(null) }
    var signatureName by remember { mutableStateOf("") }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val filtered = deliveries.filter { d ->
        when (filter) {
            "ACTIVE" -> d.statusEnum() !in listOf(DeliveryStatus.DELIVERED, DeliveryStatus.FAILED_DELIVERY, DeliveryStatus.CANCELLED)
            "DELIVERED" -> d.statusEnum() == DeliveryStatus.DELIVERED
            "FAILED" -> d.statusEnum() == DeliveryStatus.FAILED_DELIVERY
            else -> true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Assigned Deliveries (${deliveries.size})")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ACTIVE" to "Active", "DELIVERED" to "Delivered", "FAILED" to "Failed", "ALL" to "All").forEach { (k, label) ->
                    item(key = k) {
                        FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(label) })
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.LocalShipping,
                    title = "No deliveries in this filter",
                    description = "Assigned store pickups and buyer drop-offs appear here."
                )
            }
        } else {
            items(filtered, key = { it.id }) { del ->
                val status = del.statusEnum()
                val (bg, fg) = statusColors(del.status)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${del.deliveryRef} • ${del.orderRef}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            StatusPill(del.status, bg, fg)
                        }
                        Text("Items: ${del.itemsSummary}", style = MaterialTheme.typography.bodySmall)
                        Text("Pickup: ${del.storeName} (${del.pickupAddress})", style = MaterialTheme.typography.bodySmall)
                        Text("Buyer: ${del.buyerName} (${del.buyerPhone})", style = MaterialTheme.typography.bodySmall)
                        Text("Destination: ${del.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
                        Text("Driver Allocation: ${formatNaira(del.driverAllocationNaira)} • Distance: ${del.estimatedDistanceKm ?: 10.0} km", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { LocationHelper.openGoogleMapsNavigation(context, del.pickupAddress, del.pickupLat, del.pickupLng) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pickup Map", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { LocationHelper.openGoogleMapsNavigation(context, del.deliveryAddress, del.deliveryLat, del.deliveryLng) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Drop-off Map", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { LocationHelper.dialPhoneNumber(context, del.buyerPhone) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = "Call Buyer", modifier = Modifier.size(18.dp))
                            }
                        }

                        HorizontalDivider()

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            when (status) {
                                DeliveryStatus.ASSIGNED -> {
                                    Button(
                                        onClick = { onUpdateStatus(del.id, DeliveryStatus.ACCEPTED, null, null, null, null) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Accept Trip") }
                                }
                                DeliveryStatus.ACCEPTED -> {
                                    Button(
                                        onClick = { onUpdateStatus(del.id, DeliveryStatus.AWAITING_PICKUP, null, null, null, null) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("At Seller Store") }
                                }
                                DeliveryStatus.AWAITING_PICKUP -> {
                                    Button(
                                        onClick = {
                                            if (!LocationHelper.hasLocationPermission(context)) {
                                                locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                            }
                                            proofUri = null
                                            proofDialogDelivery = del to DeliveryStatus.GOODS_COLLECTED
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Confirm Goods Collected") }
                                }
                                DeliveryStatus.GOODS_COLLECTED -> {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val coords = LocationHelper.getLastKnownCoordinates(context)
                                                onUpdateStatus(del.id, DeliveryStatus.IN_TRANSIT, null, null, coords?.first, coords?.second)
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Start Transit to Buyer") }
                                }
                                DeliveryStatus.IN_TRANSIT -> {
                                    Button(
                                        onClick = {
                                            proofUri = null
                                            signatureName = ""
                                            proofDialogDelivery = del to DeliveryStatus.DELIVERED
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Complete Delivery") }
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(del.id, DeliveryStatus.FAILED_DELIVERY, null, "Buyer unavailable", null, null) },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Failed") }
                                }
                                else -> {}
                            }
                        }
                    }
                }
            }
        }
    }

    if (proofDialogDelivery != null) {
        val (targetDelivery, targetStatus) = proofDialogDelivery!!
        AlertDialog(
            onDismissRequest = { proofDialogDelivery = null },
            title = {
                Text(
                    if (targetStatus == DeliveryStatus.GOODS_COLLECTED) "Confirm Pickup Collection"
                    else "Complete Delivery & Proof"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PhotoPickerField("Upload Photo Proof (Optional)", proofUri, { proofUri = it })
                    if (targetStatus == DeliveryStatus.DELIVERED) {
                        OutlinedTextField(
                            value = signatureName,
                            onValueChange = { signatureName = it },
                            label = { Text("Recipient / Driver Signature Name *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val coords = LocationHelper.getLastKnownCoordinates(context)
                            onUpdateStatus(
                                targetDelivery.id,
                                targetStatus,
                                proofUri,
                                signatureName.ifBlank { "Signed by Driver" },
                                coords?.first,
                                coords?.second
                            )
                            proofDialogDelivery = null
                        }
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { proofDialogDelivery = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun DriverEarningsTab(
    deliveries: List<Delivery>,
    settlements: List<SettlementRecord>,
    onOpenReceipts: () -> Unit
) {
    val delivered = deliveries.filter { it.statusEnum() == DeliveryStatus.DELIVERED }
    val totalEarned = delivered.sumOf { it.driverAllocationNaira }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BrandHeroBanner(
                title = formatNaira(totalEarned),
                subtitle = "${delivered.size} completed wholesale deliveries • Standard allocation ₦4,000/delivery",
                badgeText = "DRIVER EARNINGS LEDGER"
            )
        }
        item {
            Button(onClick = onOpenReceipts, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("View & Print Delivery Receipts")
            }
        }
        item {
            SectionHeader(title = "Settlement History (${settlements.size})")
        }
        if (settlements.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.MonetizationOn,
                    title = "No driver settlements recorded yet",
                    description = "Completed deliveries confirmed by platform administration automatically generate settlements and receipts."
                )
            }
        } else {
            items(settlements, key = { it.id }) { stl ->
                val (bg, fg) = statusColors(stl.status)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Order ${stl.orderRef}", fontWeight = FontWeight.Bold)
                            StatusPill(stl.status, bg, fg)
                        }
                        Text("Fee: ${formatNaira(stl.grossAmountNaira)} • Platform Cut: ${formatNaira(stl.deductionNaira)} • Driver Payout: ${formatNaira(stl.netPayoutNaira)}", style = MaterialTheme.typography.bodySmall)
                        Text(formatTimestamp(stl.createdAt), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
