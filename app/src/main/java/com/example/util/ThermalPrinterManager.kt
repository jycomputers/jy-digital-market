package com.example.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.core.MarketplaceConstants
import com.example.core.formatNaira
import com.example.model.ReceiptRecord
import com.example.model.ReceiptType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

enum class ThermalPaperWidth(val label: String, val charsPerLine: Int) {
    MM_58("58mm Thermal", 32),
    MM_80("80mm Thermal", 48)
}

data class PairedPrinter(
    val name: String,
    val address: String,
    val device: BluetoothDevice
)

object ThermalPrinterManager {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(context: Context): Result<List<PairedPrinter>> {
        if (!hasBluetoothConnectPermission(context)) {
            return Result.failure(SecurityException("Bluetooth permission is required to list paired thermal printers."))
        }
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
            ?: return Result.failure(IllegalStateException("Bluetooth adapter unavailable on this device."))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Please enable Bluetooth to connect to a 58mm or 80mm thermal printer."))
        }
        val devices = adapter.bondedDevices.orEmpty().map { dev ->
            PairedPrinter(
                name = dev.name ?: "Bluetooth Printer",
                address = dev.address ?: "",
                device = dev
            )
        }
        return Result.success(devices)
    }

    fun formatEscPosText(receipt: ReceiptRecord, width: ThermalPaperWidth): String {
        val cols = width.charsPerLine
        val divider = "-".repeat(cols)
        val sb = StringBuilder()

        fun center(text: String): String {
            val trimmed = text.take(cols)
            val pad = ((cols - trimmed.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + trimmed
        }

        fun kv(k: String, v: String): String {
            val left = k.take(cols / 2)
            val right = v.take(cols - left.length - 1)
            val space = (cols - left.length - right.length).coerceAtLeast(1)
            return left + " ".repeat(space) + right
        }

        val thickDivider = "=".repeat(cols)
        sb.appendLine(thickDivider)
        sb.appendLine(center(MarketplaceConstants.APP_BRAND_NAME.uppercase()))
        sb.appendLine(center("Shop Smart * Buy Wholesale"))
        sb.appendLine(center(ReceiptType.from(receipt.receiptType).label))
        sb.appendLine(thickDivider)
        sb.appendLine(kv("Receipt:", receipt.receiptNumber))
        sb.appendLine(kv("Order Ref:", receipt.orderRef))
        sb.appendLine(kv("Tx Ref:", receipt.transactionRef))
        sb.appendLine(kv("Date:", receipt.issuedAtText))
        sb.appendLine(kv("Party:", receipt.partyName))
        sb.appendLine(kv("Business:", receipt.businessName))
        sb.appendLine(kv("Phone:", receipt.phone))
        sb.appendLine(divider)
        receipt.lineItemsSummary.split("\n").forEach { item ->
            item.chunked(cols).forEach { chunk -> sb.appendLine(chunk) }
        }
        sb.appendLine(divider)
        if (receipt.goodsSubtotalNaira > 0) sb.appendLine(kv("Subtotal:", formatNaira(receipt.goodsSubtotalNaira)))
        if (receipt.deliveryFeeNaira > 0) sb.appendLine(kv("Delivery:", formatNaira(receipt.deliveryFeeNaira)))
        if (receipt.commissionNaira > 0) sb.appendLine(kv("Commission:", formatNaira(receipt.commissionNaira)))
        if (receipt.netAmountNaira > 0) sb.appendLine(kv("Net Amount:", formatNaira(receipt.netAmountNaira)))
        sb.appendLine(kv("TOTAL:", formatNaira(receipt.totalPaidNaira)))
        sb.appendLine(kv("Status:", receipt.paymentStatus))
        sb.appendLine(thickDivider)
        sb.appendLine(center("Thank you for trading with JY!"))
        sb.appendLine("\n\n\n")
        return sb.toString()
    }

    @SuppressLint("MissingPermission")
    suspend fun printOverBluetooth(
        context: Context,
        printer: PairedPrinter,
        receipt: ReceiptRecord,
        width: ThermalPaperWidth
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasBluetoothConnectPermission(context)) {
            return@withContext Result.failure(SecurityException("Bluetooth permission denied"))
        }
        try {
            val socket = printer.device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            socket.outputStream.use { out ->
                val initPrinter = byteArrayOf(0x1B, 0x40) // ESC @
                val textBytes = formatEscPosText(receipt, width).toByteArray(Charsets.UTF_8)
                val cutPaper = byteArrayOf(0x1D, 0x56, 0x00) // GS V 0
                out.write(initPrinter)
                out.write(textBytes)
                out.write(cutPaper)
                out.flush()
            }
            socket.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Thermal print failed: ${e.localizedMessage}"))
        }
    }
}
