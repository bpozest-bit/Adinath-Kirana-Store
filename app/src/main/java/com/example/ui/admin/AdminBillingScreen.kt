package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Bill
import com.example.model.CustomerKhata
import com.example.model.PaymentMode
import com.example.model.Product
import com.example.model.StoreConfig
import com.example.model.UiState
import com.example.ui.theme.MonoAmountStyle
import com.example.util.FormatUtils
import com.example.util.WhatsAppHelper
import com.example.viewmodel.AdminViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminBillingScreen(
    viewModel: AdminViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val billingMobile by viewModel.billingMobile.collectAsStateWithLifecycle()
    val billingName by viewModel.billingName.collectAsStateWithLifecycle()
    val paymentMode by viewModel.paymentMode.collectAsStateWithLifecycle()
    val lastSavedBill by viewModel.lastSavedBill.collectAsStateWithLifecycle()
    val storeConfig by viewModel.storeConfigState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showLooseItemDialog by remember { mutableStateOf(false) }
    var showCartSheet by remember { mutableStateOf(false) }
    var billNotes by remember { mutableStateOf("") }

    val customers = (customersState as? UiState.Success)?.data ?: emptyList()
    val matchedCustomer = remember(customers, billingMobile) {
        customers.firstOrNull { it.mobile == billingMobile }
    }
    val cartTotal = remember(cartItems) { cartItems.sumOf { it.lineTotal } }

    Column(modifier = modifier.fillMaxSize()) {
        // Customer Counter Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Customer Details (Parchi)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = { showCustomerPicker = true },
                        modifier = Modifier.testTag("pick_customer_button")
                    ) {
                        Icon(Icons.Filled.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Khata")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = billingMobile,
                        onValueChange = { viewModel.updateBillingMobile(it) },
                        label = { Text("Mobile (+91)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("billing_mobile_input")
                    )
                    OutlinedTextField(
                        value = billingName,
                        onValueChange = { viewModel.updateBillingName(it) },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("billing_name_input")
                    )
                }
                if (matchedCustomer != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = if (matchedCustomer.pendingBalance > 0) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Existing Khata Baki: ${FormatUtils.formatInr(matchedCustomer.pendingBalance)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (matchedCustomer.pendingBalance > 0) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else if (billingMobile.length == 10) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "New customer — Khata account will auto-create on bill save",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // Search + Loose Item Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Atta, Dal, Oil, Tea...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { showLooseItemDialog = true },
                modifier = Modifier
                    .height(54.dp)
                    .testTag("custom_loose_item_button")
            ) {
                Icon(Icons.Filled.Scale, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Loose")
            }
        }

        // Category Chips
        val categories = listOf("All", "Atta", "Dal", "Oil", "Sugar", "Tea", "Spices", "FMCG")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
        }

        // Quick-Tap Product Grid
        Box(modifier = Modifier.weight(1f)) {
            when (val state = productsState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp)
                    )
                }
                is UiState.Success -> {
                    val filtered = remember(state.data, searchQuery, selectedCategory) {
                        state.data.filter { prod ->
                            val matchesCat = selectedCategory == "All" || prod.category.equals(selectedCategory, ignoreCase = true)
                            val matchesSearch = searchQuery.isBlank() ||
                                prod.name.contains(searchQuery, ignoreCase = true) ||
                                prod.hindiLabel.contains(searchQuery, ignoreCase = true)
                            matchesCat && matchesSearch
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            val qtyInCart = cartItems.firstOrNull { it.productId == product.id }?.qty ?: 0.0
                            ProductQuickTapCard(
                                product = product,
                                qtyInCart = qtyInCart,
                                onAdd = { viewModel.addProductToCart(product, 1.0) }
                            )
                        }
                    }
                }
            }
        }

        // Sticky Bottom Counter Checkout Bar
        Surface(
            tonalElevation = 8.dp,
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PaymentMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = paymentMode == mode,
                            onClick = { viewModel.setPaymentMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, PaymentMode.entries.size)
                        ) {
                            Text(
                                text = when (mode) {
                                    PaymentMode.CASH -> "Cash"
                                    PaymentMode.UPI -> "UPI"
                                    PaymentMode.UDHAAR -> "Udhaar"
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showCartSheet = true },
                        enabled = cartItems.isNotEmpty(),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text("${cartItems.size} items", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = FormatUtils.formatInr(cartTotal),
                                style = MonoAmountStyle
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.saveBill(billNotes.takeIf { it.isNotBlank() }) },
                        enabled = !isSaving && cartItems.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (paymentMode == PaymentMode.UDHAAR) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.secondary
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("save_bill_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (paymentMode == PaymentMode.UDHAAR) "Save Udhaar Bill" else "Save Paid Bill",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }

    // Cart Bottom Sheet
    if (showCartSheet) {
        ModalBottomSheet(onDismissRequest = { showCartSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Current Parchi (${cartItems.size} items)", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { viewModel.clearCart(); showCartSheet = false }) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    itemsIndexed(cartItems) { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${FormatUtils.formatQty(item.qty)} ${item.unit} × ${FormatUtils.formatInr(item.rate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.changeCartItemQty(idx, -1.0) }) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                            }
                            Text(FormatUtils.formatQty(item.qty), style = MonoAmountStyle)
                            IconButton(onClick = { viewModel.changeCartItemQty(idx, 1.0) }) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase")
                            }
                            Text(
                                text = FormatUtils.formatInr(item.lineTotal),
                                style = MonoAmountStyle,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                            IconButton(onClick = { viewModel.removeCartItem(idx) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = billNotes,
                    onValueChange = { billNotes = it },
                    label = { Text("Bill Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Customer Picker Sheet
    if (showCustomerPicker) {
        CustomerPickerDialog(
            customers = customers,
            onSelect = { cust ->
                viewModel.selectCustomerForBilling(cust)
                showCustomerPicker = false
            },
            onDismiss = { showCustomerPicker = false }
        )
    }

    // Custom Loose Weight / Price Dialog
    if (showLooseItemDialog) {
        LooseItemDialog(
            onAdd = { name, qty, unit, total ->
                viewModel.addCustomLooseItem(name, qty, unit, total)
                showLooseItemDialog = false
            },
            onDismiss = { showLooseItemDialog = false }
        )
    }

    // Post-Bill Saved WhatsApp Parchi Dialog
    lastSavedBill?.let { savedBill ->
        BillSavedWhatsAppDialog(
            bill = savedBill,
            storeConfig = storeConfig,
            onSendWhatsApp = {
                val msg = WhatsAppHelper.buildBillParchiMessage(savedBill, storeConfig)
                WhatsAppHelper.openWhatsApp(context, savedBill.customerMobile, msg)
            },
            onDismiss = {
                billNotes = ""
                viewModel.dismissLastSavedBill()
            }
        )
    }
}

@Composable
private fun ProductQuickTapCard(
    product: Product,
    qtyInCart: Double,
    onAdd: () -> Unit
) {
    Card(
        onClick = onAdd,
        colors = CardDefaults.cardColors(
            containerColor = if (qtyInCart > 0) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (qtyInCart > 0) 1.5.dp else 1.dp,
            color = if (qtyInCart > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${product.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = product.category,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (qtyInCart > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${FormatUtils.formatQty(qtyInCart)}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (product.hindiLabel.isNotBlank()) {
                Text(
                    text = product.hindiLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${FormatUtils.formatInr(product.price)} / ${product.unit}",
                    style = MonoAmountStyle,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Filled.AddShoppingCart,
                    contentDescription = "Add ${product.name}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CustomerPickerDialog(
    customers: List<CustomerKhata>,
    onSelect: (CustomerKhata) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(customers, query) {
        customers.filter {
            query.isBlank() || it.name.contains(query, ignoreCase = true) || it.mobile.contains(query)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Khata Customer") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search name or mobile...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(filtered, key = { it.mobile }) { cust ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(cust) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cust.name, style = MaterialTheme.typography.titleSmall)
                                Text("+91 ${cust.mobile}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = FormatUtils.formatInr(cust.pendingBalance),
                                style = MonoAmountStyle,
                                color = if (cust.pendingBalance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun LooseItemDialog(
    onAdd: (name: String, qty: Double, unit: String, totalAmount: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("kg") }
    var total by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Loose / Custom Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name (e.g., Loose Sugar / Rice)") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Qty / Wt") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = total,
                    onValueChange = { total = it },
                    label = { Text("Total Price (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            val qtyVal = qty.toDoubleOrNull() ?: 0.0
            val totalVal = total.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onAdd(name, qtyVal, unit, totalVal) },
                enabled = name.isNotBlank() && qtyVal > 0 && totalVal > 0
            ) {
                Text("Add to Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BillSavedWhatsAppDialog(
    bill: Bill,
    storeConfig: StoreConfig,
    onSendWhatsApp: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(40.dp)
            )
        },
        title = { Text("Parchi ${bill.billNumber} Saved") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${bill.customerName} (+91 ${bill.customerMobile})", fontWeight = FontWeight.SemiBold)
                Text("Bill Total: ${FormatUtils.formatInr(bill.billTotal)}")
                Text("Previous Baki: ${FormatUtils.formatInr(bill.previousBalance)}")
                Text(
                    text = "New Closing Baki: ${FormatUtils.formatInr(bill.closingBalance)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (bill.closingBalance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Send formatted digital Parchi directly to customer on WhatsApp.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSendWhatsApp()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.testTag("whatsapp_parchi_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send WhatsApp Parchi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
