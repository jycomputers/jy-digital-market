package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.MarketplaceConstants
import com.example.core.formatNaira
import com.example.model.ReceiptRecord
import com.example.model.ReceiptType
import java.io.File
import java.io.FileOutputStream

object ReceiptPdfGenerator {

    private val BRAND_DEEP_NAVY = Color.rgb(3, 27, 113)      // #031B71
    private val BRAND_ROYAL_BLUE = Color.rgb(2, 34, 147)     // #022293
    private val BRAND_ORANGE = Color.rgb(253, 100, 5)        // #FD6405
    private val BRAND_ORANGE_LIGHT = Color.rgb(255, 224, 200)

    private fun decodeOfficialLogo(context: Context): Bitmap? = try {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeResource(context.resources, R.drawable.jy_official_logo, opts)
    } catch (_: Exception) {
        null
    }

    private fun drawBrandedHeader(
        context: Context,
        canvas: Canvas,
        headingText: String,
        subLine1: String,
        subLine2: String? = null
    ) {
        val headerHeight = 122f
        val headerBg = Paint().apply { color = BRAND_DEEP_NAVY }
        canvas.drawRect(0f, 0f, 595f, headerHeight, headerBg)

        val orangeStripe = Paint().apply { color = BRAND_ORANGE }
        canvas.drawRect(0f, headerHeight, 595f, headerHeight + 5f, orangeStripe)

        val logoBitmap = decodeOfficialLogo(context)
        if (logoBitmap != null) {
            val badgeRect = RectF(28f, 16f, 174f, 106f)
            val badgeFill = Paint().apply {
                color = Color.WHITE
                isAntiAlias = true
            }
            val badgeBorder = Paint().apply {
                color = BRAND_ORANGE
                style = Paint.Style.STROKE
                strokeWidth = 2f
                isAntiAlias = true
            }
            canvas.drawRoundRect(badgeRect, 10f, 10f, badgeFill)
            canvas.drawRoundRect(badgeRect, 10f, 10f, badgeBorder)

            val dstRect = Rect(36, 22, 166, 100)
            canvas.drawBitmap(logoBitmap, null, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
            logoBitmap.recycle()
        }

        val textLeft = if (logoBitmap != null) 192f else 36f
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = BRAND_ORANGE_LIGHT
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val metaPaint = Paint().apply {
            color = Color.WHITE
            textSize = 11.5f
            isAntiAlias = true
        }

        canvas.drawText(headingText, textLeft, 44f, titlePaint)
        canvas.drawText(subLine1, textLeft, 70f, subtitlePaint)
        if (!subLine2.isNullOrBlank()) {
            canvas.drawText(subLine2, textLeft, 92f, metaPaint)
        }
    }

    fun generateReceiptPdf(context: Context, receipt: ReceiptRecord): Result<File> = try {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        val file = File(dir, "${receipt.receiptNumber}.pdf")

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 72dpi
        val page = pdf.startPage(pageInfo)
        drawReceiptPage(context, page.canvas, receipt)
        pdf.finishPage(page)

        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()
        Result.success(file)
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun drawReceiptPage(context: Context, canvas: Canvas, receipt: ReceiptRecord) {
        drawBrandedHeader(
            context = context,
            canvas = canvas,
            headingText = MarketplaceConstants.APP_BRAND_NAME,
            subLine1 = ReceiptType.from(receipt.receiptType).label.uppercase(),
            subLine2 = "Receipt #: ${receipt.receiptNumber}"
        )

        val labelPaint = Paint().apply {
            color = BRAND_DEEP_NAVY
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 12f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(197, 208, 230)
            strokeWidth = 1f
        }

        var y = 160f
        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 36f, y, labelPaint)
            canvas.drawText(value, 220f, y, bodyPaint)
            y += 22f
        }

        drawRow("Order Reference:", receipt.orderRef)
        drawRow("Transaction Ref:", receipt.transactionRef)
        drawRow("Issued Date:", receipt.issuedAtText)
        drawRow("Party Name:", receipt.partyName)
        drawRow("Business / Store:", receipt.businessName)
        drawRow("Phone Number:", receipt.phone)
        drawRow("Payment Method:", receipt.paymentMethod)
        drawRow("Status:", receipt.paymentStatus)
        if (receipt.pickupAddress.isNotBlank()) drawRow("Pickup Address:", receipt.pickupAddress.take(55))
        if (receipt.deliveryAddress.isNotBlank()) drawRow("Delivery Address:", receipt.deliveryAddress.take(55))

        y += 8f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 24f

        canvas.drawText("ITEMIZED SUMMARY", 36f, y, labelPaint)
        y += 20f
        receipt.lineItemsSummary.split("\n").take(14).forEach { line ->
            canvas.drawText(line.take(78), 36f, y, bodyPaint)
            y += 18f
        }

        y += 12f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 24f

        if (receipt.goodsSubtotalNaira > 0) drawRow("Goods Subtotal:", formatNaira(receipt.goodsSubtotalNaira))
        if (receipt.deliveryFeeNaira > 0) drawRow("Delivery Fee:", formatNaira(receipt.deliveryFeeNaira))
        if (receipt.otherChargesNaira > 0) drawRow("Other Charges:", formatNaira(receipt.otherChargesNaira))
        if (receipt.commissionNaira > 0) drawRow("Platform Commission:", formatNaira(receipt.commissionNaira))
        if (receipt.netAmountNaira > 0) drawRow("Net Settlement:", formatNaira(receipt.netAmountNaira))

        y += 8f
        val totalBannerRect = RectF(36f, y - 18f, 559f, y + 14f)
        canvas.drawRoundRect(totalBannerRect, 8f, 8f, Paint().apply { color = Color.rgb(255, 237, 224) })
        val totalPaint = Paint().apply {
            color = BRAND_ROYAL_BLUE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val totalAmountPaint = Paint().apply {
            color = BRAND_ORANGE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("TOTAL AMOUNT:", 48f, y + 2f, totalPaint)
        canvas.drawText(formatNaira(receipt.totalPaidNaira), 220f, y + 2f, totalAmountPaint)

        val footerPaint = Paint().apply {
            color = BRAND_DEEP_NAVY
            textSize = 10f
            isAntiAlias = true
        }
        canvas.drawText(
            "${MarketplaceConstants.APP_BRAND_NAME} • ${MarketplaceConstants.APP_TAGLINE}",
            36f,
            804f,
            footerPaint
        )
    }

    fun printReceiptA4(context: Context, receipt: ReceiptRecord): Result<Unit> {
        val fileResult = generateReceiptPdf(context, receipt)
        val file = fileResult.getOrElse { return Result.failure(it) }
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return Result.failure(IllegalStateException("Print service unavailable on this device"))

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("${receipt.receiptNumber}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    file.inputStream().use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print("JY_Receipt_${receipt.receiptNumber}", adapter, PrintAttributes.Builder().build())
        return Result.success(Unit)
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun exportFinancialReportCsv(context: Context, filename: String, csvContent: String): Result<File> = try {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "$filename.csv")
        file.writeText(csvContent)
        Result.success(file)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun exportFinancialReportPdf(context: Context, filename: String, title: String, lines: List<String>): Result<File> = try {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "$filename.pdf")
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        drawBrandedHeader(
            context = context,
            canvas = canvas,
            headingText = MarketplaceConstants.APP_BRAND_NAME,
            subLine1 = title.uppercase(),
            subLine2 = MarketplaceConstants.APP_TAGLINE
        )

        val bodyPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 12f
            isAntiAlias = true
        }
        var y = 160f
        lines.take(34).forEach { line ->
            canvas.drawText(line.take(80), 36f, y, bodyPaint)
            y += 18f
        }
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        Result.success(file)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
