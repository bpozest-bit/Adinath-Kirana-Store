package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KiranaRepository
import com.example.model.Bill
import com.example.model.BillItem
import com.example.model.CustomerKhata
import com.example.model.Payment
import com.example.model.PaymentMode
import com.example.model.Product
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminBusinessSummary(
    val periodLabel: String,
    val grossSales: Double,
    val cashUpiCollected: Double,
    val newUdhaarGiven: Double,
    val oldUdhaarRecovered: Double,
    val totalMarketPending: Double,
    val periodBills: List<Bill>,
    val periodPayments: List<Payment>
)

class AdminViewModel(
    private val repository: KiranaRepository,
    private val currentUserId: String
) : ViewModel() {

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error -> emit(mapFlowError(error, "Failed to load products")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val customersState: StateFlow<UiState<List<CustomerKhata>>> = repository.observeAllCustomers()
        .map<List<CustomerKhata>, UiState<List<CustomerKhata>>> { UiState.Success(it) }
        .catch { error -> emit(mapFlowError(error, "Failed to load customer Khata")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val billsState: StateFlow<UiState<List<Bill>>> = repository.observeAllBills()
        .map<List<Bill>, UiState<List<Bill>>> { UiState.Success(it) }
        .catch { error -> emit(mapFlowError(error, "Failed to load bills")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val paymentsState: StateFlow<UiState<List<Payment>>> = repository.observeAllPayments()
        .map<List<Payment>, UiState<List<Payment>>> { UiState.Success(it) }
        .catch { error -> emit(mapFlowError(error, "Failed to load payments")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val storeConfigState: StateFlow<StoreConfig> = repository.observeStoreConfig()
        .map { it ?: StoreConfig() }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(StoreConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StoreConfig())

    // Fast Counter Billing Cart State
    private val _cartItems = MutableStateFlow<List<BillItem>>(emptyList())
    val cartItems: StateFlow<List<BillItem>> = _cartItems.asStateFlow()

    private val _billingMobile = MutableStateFlow("")
    val billingMobile: StateFlow<String> = _billingMobile.asStateFlow()

    private val _billingName = MutableStateFlow("")
    val billingName: StateFlow<String> = _billingName.asStateFlow()

    private val _paymentMode = MutableStateFlow(PaymentMode.CASH)
    val paymentMode: StateFlow<PaymentMode> = _paymentMode.asStateFlow()

    private val _lastSavedBill = MutableStateFlow<Bill?>(null)
    val lastSavedBill: StateFlow<Bill?> = _lastSavedBill.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Triple(customerName, mobile10Digits, plain4DigitPin)
    private val _pinSharePrompt = MutableStateFlow<Triple<String, String, String>?>(null)
    val pinSharePrompt: StateFlow<Triple<String, String, String>?> = _pinSharePrompt.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultProductsIfEmpty()
        }
    }

    private fun <T> mapFlowError(error: Throwable, fallback: String): UiState<T> {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        return UiState.Error((fsErr ?: error).localizedMessage ?: fallback)
    }

    fun selectCustomerForBilling(customer: CustomerKhata) {
        _billingMobile.value = customer.mobile
        _billingName.value = customer.name
    }

    fun updateBillingMobile(raw: String) {
        val clean = raw.filter { it.isDigit() }.take(10)
        _billingMobile.value = clean
        val customers = (customersState.value as? UiState.Success)?.data ?: emptyList()
        val matched = customers.firstOrNull { it.mobile == clean }
        if (matched != null) {
            _billingName.value = matched.name
        }
    }

    fun updateBillingName(name: String) {
        _billingName.value = name
    }

    fun setPaymentMode(mode: PaymentMode) {
        _paymentMode.value = mode
    }

    fun addProductToCart(product: Product, qty: Double = 1.0) {
        val current = _cartItems.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.productId == product.id && product.id.isNotBlank() }
        if (existingIdx >= 0) {
            val old = current[existingIdx]
            val newQty = Math.round((old.qty + qty) * 100.0) / 100.0
            val newTotal = Math.round(newQty * old.rate * 100.0) / 100.0
            current[existingIdx] = old.copy(qty = newQty, lineTotal = newTotal)
        } else {
            val lineTotal = Math.round(qty * product.price * 100.0) / 100.0
            current.add(
                BillItem(
                    productId = product.id,
                    name = product.name,
                    unit = product.unit,
                    qty = qty,
                    rate = product.price,
                    lineTotal = lineTotal
                )
            )
        }
        _cartItems.value = current
    }

    fun addCustomLooseItem(name: String, qty: Double, unit: String, totalAmount: Double) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || qty <= 0.0 || totalAmount <= 0.0) return
        val rate = Math.round((totalAmount / qty) * 100.0) / 100.0
        val current = _cartItems.value.toMutableList()
        current.add(
            BillItem(
                productId = "loose_${System.currentTimeMillis()}",
                name = cleanName,
                unit = unit.ifBlank { "kg" },
                qty = qty,
                rate = rate,
                lineTotal = Math.round(totalAmount * 100.0) / 100.0
            )
        )
        _cartItems.value = current
    }

    fun changeCartItemQty(index: Int, delta: Double) {
        val current = _cartItems.value.toMutableList()
        if (index !in current.indices) return
        val item = current[index]
        val nextQty = Math.round((item.qty + delta) * 100.0) / 100.0
        if (nextQty <= 0.0) {
            current.removeAt(index)
        } else {
            val nextTotal = Math.round(nextQty * item.rate * 100.0) / 100.0
            current[index] = item.copy(qty = nextQty, lineTotal = nextTotal)
        }
        _cartItems.value = current
    }

    fun removeCartItem(index: Int) {
        val current = _cartItems.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _cartItems.value = current
        }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    fun saveBill(notes: String? = null) {
        val mobile = FormatUtils.normalizeIndianMobile(_billingMobile.value)
        val name = _billingName.value.trim()
        val items = _cartItems.value
        if (!FormatUtils.isValidIndianMobile(mobile)) {
            _toastMessage.value = "Enter a valid 10-digit customer mobile number"
            return
        }
        if (name.isBlank()) {
            _toastMessage.value = "Enter customer name"
            return
        }
        if (items.isEmpty()) {
            _toastMessage.value = "Add at least one item to bill"
            return
        }

        val customers = (customersState.value as? UiState.Success)?.data ?: emptyList()
        val existingCustomer = customers.firstOrNull { it.mobile == mobile }

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createBillAndSyncKhata(
                customerMobileRaw = mobile,
                customerNameRaw = name,
                existingCustomer = existingCustomer,
                cartItems = items,
                paymentMode = _paymentMode.value,
                notes = notes
            )
            _isSaving.value = false
            result.onSuccess { bill ->
                _lastSavedBill.value = bill
                _cartItems.value = emptyList()
                _toastMessage.value = "Bill ${bill.billNumber} saved!"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to save bill"
            }
        }
    }

    fun dismissLastSavedBill() {
        _lastSavedBill.value = null
    }

    fun recordJama(customer: CustomerKhata, amount: Double, mode: PaymentMode, notes: String?) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.recordJamaPayment(customer, amount, mode, notes)
            _isSaving.value = false
            res.onSuccess { pay ->
                _toastMessage.value = "Jama ${FormatUtils.formatInr(pay.amount)} recorded for ${customer.name}"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to record Jama"
            }
        }
    }

    fun saveProduct(product: Product) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveProduct(product)
            _isSaving.value = false
            res.onSuccess {
                _toastMessage.value = "Product saved"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to save product"
            }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            val res = repository.deleteProduct(productId)
            res.onSuccess {
                _toastMessage.value = "Product removed"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to delete product"
            }
        }
    }

    fun saveCustomer(name: String, mobile: String, address: String?, customPin: String? = null) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveCustomer(name, mobile, address, customPin)
            _isSaving.value = false
            res.onSuccess { (cust, assignedPin) ->
                _toastMessage.value = "Customer ${cust.name} saved (PIN: $assignedPin)"
                _pinSharePrompt.value = Triple(cust.name, cust.mobile, assignedPin)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to save customer"
            }
        }
    }

    fun resetCustomerPin(customer: CustomerKhata, customPin: String? = null) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.resetCustomerPin(customer.mobile, customPin)
            _isSaving.value = false
            res.onSuccess { newPin ->
                _toastMessage.value = "PIN reset to $newPin for ${customer.name}"
                _pinSharePrompt.value = Triple(customer.name, customer.mobile, newPin)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to reset PIN"
            }
        }
    }

    fun changeAdminPin(currentPin: String, newPin: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.changeMyPin(currentPin, newPin)
            _isSaving.value = false
            res.onSuccess {
                _toastMessage.value = "Admin PIN updated successfully!"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update Admin PIN"
            }
        }
    }

    fun dismissPinSharePrompt() {
        _pinSharePrompt.value = null
    }

    fun updateStoreSettings(upiId: String, ownerMobile: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateStoreConfig(upiId, ownerMobile)
            _isSaving.value = false
            res.onSuccess {
                _toastMessage.value = "Store UPI & contact updated"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to update settings"
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun computeBusinessSummary(
        bills: List<Bill>,
        payments: List<Payment>,
        customers: List<CustomerKhata>,
        isMonthly: Boolean,
        monthKey: String,
        yearKey: String
    ): AdminBusinessSummary {
        val periodBills = if (isMonthly) {
            bills.filter { it.monthKey == monthKey }
        } else {
            bills.filter { it.yearKey == yearKey }
        }
        val periodPayments = if (isMonthly) {
            payments.filter { it.monthKey == monthKey }
        } else {
            payments.filter { it.yearKey == yearKey }
        }

        val grossSales = periodBills.sumOf { it.billTotal }
        val cashUpiCollected = periodBills.sumOf { it.amountPaid }
        val newUdhaarGiven = periodBills.sumOf { (it.billTotal - it.amountPaid).coerceAtLeast(0.0) }
        val oldUdhaarRecovered = periodPayments.sumOf { it.amount }
        val totalMarketPending = customers.sumOf { it.pendingBalance }

        val periodLabel = if (isMonthly) FormatUtils.monthDisplayLabel(monthKey) else "Year $yearKey"
        return AdminBusinessSummary(
            periodLabel = periodLabel,
            grossSales = grossSales,
            cashUpiCollected = cashUpiCollected,
            newUdhaarGiven = newUdhaarGiven,
            oldUdhaarRecovered = oldUdhaarRecovered,
            totalMarketPending = totalMarketPending,
            periodBills = periodBills,
            periodPayments = periodPayments
        )
    }
}
