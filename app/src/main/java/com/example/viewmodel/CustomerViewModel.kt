package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KiranaRepository
import com.example.model.Bill
import com.example.model.CustomerKhata
import com.example.model.Payment
import com.example.model.StoreConfig
import com.example.model.UiState
import com.example.util.FormatUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomerPortalData(
    val customer: CustomerKhata?,
    val bills: List<Bill>,
    val payments: List<Payment>,
    val storeConfig: StoreConfig
)

data class CustomerStatementSummary(
    val periodLabel: String,
    val openingBalance: Double,
    val totalPurchases: Double,
    val totalPaid: Double,
    val closingBalance: Double,
    val periodBills: List<Bill>,
    val periodPayments: List<Payment>
)

class CustomerViewModel(
    private val repository: KiranaRepository,
    private val customerMobile: String
) : ViewModel() {

    val portalState: StateFlow<UiState<CustomerPortalData>> = combine(
        repository.observeCustomerByMobile(customerMobile),
        repository.observeCustomerBills(customerMobile),
        repository.observeCustomerPayments(customerMobile),
        repository.observeStoreConfig().map { it ?: StoreConfig() }
    ) { customer, bills, payments, store ->
        UiState.Success(
            CustomerPortalData(
                customer = customer,
                bills = bills,
                payments = payments,
                storeConfig = store
            )
        ) as UiState<CustomerPortalData>
    }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).localizedMessage ?: "Failed to load your Khata"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _isChangingPin = MutableStateFlow(false)
    val isChangingPin: StateFlow<Boolean> = _isChangingPin.asStateFlow()

    private val _pinMessage = MutableStateFlow<String?>(null)
    val pinMessage: StateFlow<String?> = _pinMessage.asStateFlow()

    fun changeCustomerPin(currentPin: String, newPin: String) {
        viewModelScope.launch {
            _isChangingPin.value = true
            val res = repository.changeMyPin(currentPin, newPin)
            _isChangingPin.value = false
            res.onSuccess {
                _pinMessage.value = "PIN updated successfully!"
            }.onFailure { err ->
                _pinMessage.value = err.localizedMessage ?: "Failed to update PIN"
            }
        }
    }

    fun clearPinMessage() {
        _pinMessage.value = null
    }

    fun computeCustomerStatement(
        data: CustomerPortalData,
        isMonthly: Boolean,
        monthKey: String,
        yearKey: String
    ): CustomerStatementSummary {
        val periodBills = if (isMonthly) {
            data.bills.filter { it.monthKey == monthKey }
        } else {
            data.bills.filter { it.yearKey == yearKey }
        }
        val periodPayments = if (isMonthly) {
            data.payments.filter { it.monthKey == monthKey }
        } else {
            data.payments.filter { it.yearKey == yearKey }
        }

        val allOrderedEvents = (
            data.bills.map { Triple(it.billDateMillis, it.previousBalance, it.closingBalance) } +
                data.payments.map { Triple(it.paymentDateMillis, it.previousBalance, it.closingBalance) }
            ).sortedBy { it.first }

        val periodEvents = (
            periodBills.map { Triple(it.billDateMillis, it.previousBalance, it.closingBalance) } +
                periodPayments.map { Triple(it.paymentDateMillis, it.previousBalance, it.closingBalance) }
            ).sortedBy { it.first }

        val openingBalance = when {
            periodEvents.isNotEmpty() -> periodEvents.first().second
            allOrderedEvents.isNotEmpty() -> data.customer?.pendingBalance ?: allOrderedEvents.last().third
            else -> 0.0
        }

        val totalPurchases = periodBills.sumOf { it.billTotal }
        val totalPaid = periodBills.sumOf { it.amountPaid } + periodPayments.sumOf { it.amount }
        val closingBalance = if (periodEvents.isNotEmpty()) {
            periodEvents.last().third
        } else {
            openingBalance
        }

        val periodLabel = if (isMonthly) FormatUtils.monthDisplayLabel(monthKey) else "Year $yearKey"
        return CustomerStatementSummary(
            periodLabel = periodLabel,
            openingBalance = openingBalance,
            totalPurchases = totalPurchases,
            totalPaid = totalPaid,
            closingBalance = closingBalance,
            periodBills = periodBills,
            periodPayments = periodPayments
        )
    }
}
