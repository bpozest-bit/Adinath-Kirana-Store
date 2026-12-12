package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.Bill
import com.example.model.Payment
import com.example.model.StoreConfig
import java.io.File
import java.io.FileOutputStream

sealed class StatementEntry(val dateMillis: Long) {
    class BillEntry(val bill: Bill) : StatementEntry(bill.billDateMillis)
    class PaymentEntry(val payment: Payment) : StatementEntry(payment.paymentDateMillis)
}

object PdfStatementGenerator {

    fun generateAndShareCustomerStatementPdf(
        context: Context,
        store: StoreConfig,
        customerName: String,
        customerMobile: String,
        periodLabel: String,
        openingBalance: Double,
        totalPurchases: Double,
        totalPaid: Double,
        closingBalance: Double,
        bills: List<Bill>,
        payments: List<Payment>
    ): Result<File> {
        return try {
            val doc = PdfDocument()
            val pageWidth = 595 // A4 width in PostScript points
            val pageHeight = 842

            val titlePaint = Paint().apply {
                color = Color.rgb(168, 56, 15)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply {
                color = Color.rgb(70, 60, 55)
                textSize = 11f
            }
            val headerPaint = Paint().apply {
                color = Color.BLACK
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(35, 25, 20)
                textSize = 10f
            }
            val linePaint = Paint().apply {
                color = Color.rgb(210, 198, 185)
                strokeWidth = 1f
            }

            val entries = (bills.map { StatementEntry.BillEntry(it) } +
                payments.map { StatementEntry.PaymentEntry(it) })
                .sortedBy { it.dateMillis }

            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas
            var y = 44f

            canvas.drawText(store.storeName, 36f, y, titlePaint)
            y += 16f
            canvas.drawText("${store.storeLocation}  |  UPI: ${store.upiId}", 36f, y, subPaint)
            y += 14f
            canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
            y += 20f

            canvas.drawText("Khata Statement — $periodLabel", 36f, y, headerPaint)
            y += 16f
            canvas.drawText("Customer: $customerName (+91 $customerMobile)", 36f, y, bodyPaint)
            y += 16f
            canvas.drawText(
                "Opening: ${FormatUtils.formatInr(openingBalance)}   |   Purchases: ${FormatUtils.formatInr(totalPurchases)}   |   Jama: ${FormatUtils.formatInr(totalPaid)}   |   Closing Baki: ${FormatUtils.formatInr(closingBalance)}",
                36f,
                y,
                headerPaint.apply { textSize = 10.5f }
            )
            y += 12f
            canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
            y += 18f

            // Table header
            canvas.drawText("Date", 36f, y, headerPaint)
            canvas.drawText("Ref / Particulars", 120f, y, headerPaint)
            canvas.drawText("Mode", 345f, y, headerPaint)
            canvas.drawText("Amount", 425f, y, headerPaint)
            canvas.drawText("Baki", 505f, y, headerPaint)
            y += 8f
            canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
            y += 16f

            if (entries.isEmpty()) {
                canvas.drawText("No transactions recorded in this period.", 36f, y, bodyPaint)
            } else {
                entries.forEach { entry ->
                    if (y > pageHeight - 50) {
                        doc.finishPage(page)
                        pageNumber++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                        canvas = page.canvas
                        y = 44f
                    }
                    when (entry) {
                        is StatementEntry.BillEntry -> {
                            val b = entry.bill
                            val date = FormatUtils.formatDateShort(b.billDateMillis)
                            val desc = "${b.billNumber} (${b.items.size} items)"
                            canvas.drawText(date, 36f, y, bodyPaint)
                            canvas.drawText(desc.take(36), 120f, y, bodyPaint)
                            canvas.drawText(b.paymentMode, 345f, y, bodyPaint)
                            canvas.drawText(FormatUtils.formatInr(b.billTotal), 425f, y, bodyPaint)
                            canvas.drawText(FormatUtils.formatInr(b.closingBalance), 505f, y, bodyPaint)
                        }
                        is StatementEntry.PaymentEntry -> {
                            val p = entry.payment
                            val date = FormatUtils.formatDateShort(p.paymentDateMillis)
                            val desc = "${p.receiptNumber} (Jama)"
                            canvas.drawText(date, 36f, y, bodyPaint)
                            canvas.drawText(desc.take(36), 120f, y, bodyPaint)
                            canvas.drawText(p.paymentMode, 345f, y, bodyPaint)
                            canvas.drawText("-${FormatUtils.formatInr(p.amount)}", 425f, y, bodyPaint)
                            canvas.drawText(FormatUtils.formatInr(p.closingBalance), 505f, y, bodyPaint)
                        }
                    }
                    y += 18f
                }
            }

            doc.finishPage(page)

            val outDir = File(context.cacheDir, "statements").apply { mkdirs() }
            val safeFileName = "Statement_${customerMobile}_${periodLabel.replace(" ", "_")}.pdf"
            val outFile = File(outDir, safeFileName)
            FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
            doc.close()

            sharePdfFile(context, outFile, "Share Khata Statement")
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateAndShareAdminBusinessPdf(
        context: Context,
        store: StoreConfig,
        periodLabel: String,
        grossSales: Double,
        cashUpiCollected: Double,
        newUdhaarGiven: Double,
        oldUdhaarRecovered: Double,
        totalMarketPending: Double
    ): Result<File> {
        return try {
            val doc = PdfDocument()
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(168, 56, 15)
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val headerPaint = Paint().apply {
                color = Color.BLACK
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(35, 25, 20)
                textSize = 12f
            }
            val linePaint = Paint().apply {
                color = Color.rgb(210, 198, 185)
                strokeWidth = 1f
            }

            var y = 50f
            canvas.drawText(store.storeName, 40f, y, titlePaint)
            y += 18f
            canvas.drawText("${store.storeLocation}  |  Business Financial Statement ($periodLabel)", 40f, y, bodyPaint)
            y += 14f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 28f

            val rows = listOf(
                "Total Gross Sales" to FormatUtils.formatInr(grossSales),
                "Cash / UPI Collections (Billing)" to FormatUtils.formatInr(cashUpiCollected),
                "New Udhaar Given (Credit Sales)" to FormatUtils.formatInr(newUdhaarGiven),
                "Old Udhaar Recovered (Jama)" to FormatUtils.formatInr(oldUdhaarRecovered),
                "Total Market Pending Udhaar (All Customers)" to FormatUtils.formatInr(totalMarketPending)
            )
            rows.forEach { (label, value) ->
                canvas.drawText(label, 40f, y, bodyPaint)
                canvas.drawText(value, 420f, y, headerPaint)
                y += 28f
            }

            doc.finishPage(page)

            val outDir = File(context.cacheDir, "statements").apply { mkdirs() }
            val outFile = File(outDir, "Store_Statement_${periodLabel.replace(" ", "_")}.pdf")
            FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
            doc.close()

            sharePdfFile(context, outFile, "Share Store Business Statement")
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sharePdfFile(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
