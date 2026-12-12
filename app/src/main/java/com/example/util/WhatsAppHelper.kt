package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.model.Bill
import com.example.model.CustomerKhata
import com.example.model.PaymentMode
import com.example.model.StoreConfig
import java.net.URLEncoder

object WhatsAppHelper {

    fun buildBillParchiMessage(bill: Bill, store: StoreConfig): String {
        val mode = PaymentMode.fromWire(bill.paymentMode)
        val sb = StringBuilder()
        sb.appendLine("*${store.storeName}*")
        sb.appendLine("${store.storeLocation}")
        sb.appendLine("--------------------------------")
        sb.appendLine("*Digital Parchi:* ${bill.billNumber}")
        sb.appendLine("*Date:* ${FormatUtils.formatDateTime(bill.billDateMillis)}")
        sb.appendLine("*Customer:* ${bill.customerName} (${bill.customerMobile})")
        sb.appendLine("--------------------------------")
        bill.items.forEachIndexed { idx, item ->
            val qtyStr = "${FormatUtils.formatQty(item.qty)} ${item.unit}"
            sb.appendLine("${idx + 1}. ${item.name} ($qtyStr x ${FormatUtils.formatInr(item.rate)}) = *${FormatUtils.formatInr(item.lineTotal)}*")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("Bill Total: *${FormatUtils.formatInr(bill.billTotal)}*")
        sb.appendLine("Mode: ${mode.label} (${mode.hindiLabel})")
        if (bill.amountPaid > 0.0) {
            sb.appendLine("Jama / Paid: ${FormatUtils.formatInr(bill.amountPaid)}")
        }
        sb.appendLine("Previous Baki: ${FormatUtils.formatInr(bill.previousBalance)}")
        sb.appendLine("*New Closing Baki: ${FormatUtils.formatInr(bill.closingBalance)}*")
        if (bill.closingBalance > 0.0 && store.upiId.isNotBlank()) {
            sb.appendLine("UPI Pay: ${store.upiId}")
        }
        sb.appendLine("Dhanyawad! Fir padharein.")
        return sb.toString().trim()
    }

    fun buildUdhaarReminderMessage(customer: CustomerKhata, store: StoreConfig): String {
        val balanceText = FormatUtils.formatInr(customer.pendingBalance)
        return buildString {
            appendLine("Namaste ${customer.name} ji,")
            appendLine()
            appendLine("*${store.storeName} (${store.storeLocation})* ki taraf se vinamra nivedan hai ki aapka kul *Udhaar / Baki Khata* balance *$balanceText* hai.")
            appendLine()
            appendLine("Kripya suvidha anusar iska bhugtan (Jama) karne ki kripa karein.")
            if (store.upiId.isNotBlank()) {
                appendLine("UPI ID: *${store.upiId}*")
            }
            if (store.ownerMobile.isNotBlank()) {
                appendLine("Sampark: +91 ${store.ownerMobile}")
            }
            appendLine()
            appendLine("Dhanyawad!")
        }.trim()
    }

    fun buildStatementSummaryMessage(
        customerName: String,
        periodLabel: String,
        openingBalance: Double,
        totalPurchases: Double,
        totalPaid: Double,
        closingBalance: Double,
        store: StoreConfig
    ): String {
        return buildString {
            appendLine("*${store.storeName}* - ${store.storeLocation}")
            appendLine("*Khata Statement ($periodLabel)*")
            appendLine("Customer: $customerName")
            appendLine("--------------------------------")
            appendLine("Opening Baki: ${FormatUtils.formatInr(openingBalance)}")
            appendLine("Total Purchases: ${FormatUtils.formatInr(totalPurchases)}")
            appendLine("Total Jama (Paid): ${FormatUtils.formatInr(totalPaid)}")
            appendLine("*Closing Baki: ${FormatUtils.formatInr(closingBalance)}*")
            if (closingBalance > 0.0 && store.upiId.isNotBlank()) {
                appendLine("UPI ID: ${store.upiId}")
            }
        }.trim()
    }

    fun buildLoginPinShareMessage(
        customerName: String,
        mobile10Digits: String,
        pin4Digits: String,
        store: StoreConfig
    ): String {
        return buildString {
            appendLine("Namaste $customerName ji,")
            appendLine()
            appendLine("Ab aap *${store.storeName} (${store.storeLocation})* app par apna Khata, Bills (Parchi) aur Baki balance live dekh sakte hain.")
            appendLine()
            appendLine("*App Login Details:*")
            appendLine("Mobile Number: *+91 $mobile10Digits*")
            appendLine("4-Digit PIN: *$pin4Digits*")
            appendLine()
            appendLine("App khol kar upar diye Mobile Number aur PIN se login karein. Aap Settings mein ja kar apna PIN kabhi bhi badal sakte hain.")
        }.trim()
    }

    fun openWhatsApp(context: Context, mobile10Digits: String, message: String) {
        val cleanMobile = FormatUtils.normalizeIndianMobile(mobile10Digits)
        if (!FormatUtils.isValidIndianMobile(cleanMobile)) {
            Toast.makeText(context, "Valid 10-digit mobile required for WhatsApp", Toast.LENGTH_SHORT).show()
            return
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val url = "https://wa.me/91$cleanMobile?text=$encoded"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Parchi"))
        }
    }
}
