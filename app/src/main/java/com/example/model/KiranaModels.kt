package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PortalRole(val wireValue: String) {
    NONE("none"),
    ADMIN("admin"),
    CUSTOMER("customer");

    companion object {
        fun fromWire(value: String?): PortalRole =
            entries.firstOrNull { it.wireValue == value } ?: NONE
    }
}

enum class PaymentMode(val label: String, val hindiLabel: String) {
    CASH("Cash", "नकद"),
    UPI("UPI", "ऑनलाइन"),
    UDHAAR("Udhaar (Credit)", "उधार खाता");

    companion object {
        fun fromWire(value: String?): PaymentMode =
            entries.firstOrNull { it.name == value } ?: CASH
    }
}

@Keep
@IgnoreExtraProperties
data class PinAuthRecord(
    @DocumentId val id: String = "",
    val mobile: String = "",
    val pinHash: String = "",
    val role: String = "customer",
    val usingDefaultPin: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoreConfig(
    @DocumentId val id: String = "",
    val storeName: String = "Adinathi Kirana Store",
    val storeLocation: String = "Katisour, Dungarpur (Raj.)",
    val upiId: String = "adinathikirana@upi",
    val ownerUid: String = "",
    val ownerMobile: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminCredential(
    @DocumentId val id: String = "",
    val uid: String = "",
    val mobile: String = "",
    val pinHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserLink(
    @DocumentId val id: String = "",
    val uid: String = "",
    val mobile: String = "",
    val pinHash: String = "",
    val role: String = "customer",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerKhata(
    @DocumentId val id: String = "",
    val name: String = "",
    val mobile: String = "",
    val address: String? = null,
    val usingDefaultPin: Boolean = true,
    val totalPurchases: Double = 0.0,
    val totalJama: Double = 0.0,
    val pendingBalance: Double = 0.0,
    val createdByUid: String = "",
    @ServerTimestamp val lastActivityAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val hindiLabel: String = "",
    val category: String = "Grocery",
    val unit: String = "kg",
    val price: Double = 0.0,
    val stockQty: Double = 0.0,
    val looseItem: Boolean = false,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillItem(
    val productId: String = "",
    val name: String = "",
    val unit: String = "kg",
    val qty: Double = 1.0,
    val rate: Double = 0.0,
    val lineTotal: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class Bill(
    @DocumentId val id: String = "",
    val billNumber: String = "",
    val customerMobile: String = "",
    val customerName: String = "",
    val items: List<BillItem> = emptyList(),
    val billTotal: Double = 0.0,
    val paymentMode: String = PaymentMode.CASH.name,
    val amountPaid: Double = 0.0,
    val previousBalance: Double = 0.0,
    val closingBalance: Double = 0.0,
    val billDateMillis: Long = 0L,
    val monthKey: String = "",
    val yearKey: String = "",
    val notes: String? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val receiptNumber: String = "",
    val customerMobile: String = "",
    val customerName: String = "",
    val amount: Double = 0.0,
    val paymentMode: String = PaymentMode.CASH.name,
    val previousBalance: Double = 0.0,
    val closingBalance: Double = 0.0,
    val paymentDateMillis: Long = 0L,
    val monthKey: String = "",
    val yearKey: String = "",
    val notes: String? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
