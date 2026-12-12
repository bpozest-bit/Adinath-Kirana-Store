package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.Bill
import com.example.model.CustomerKhata
import com.example.model.Payment
import com.example.model.PaymentMode
import com.example.model.StoreConfig
import com.example.model.UiState
import com.example.ui.theme.MonoAmountStyle
import com.example.util.FormatUtils
import com.example.util.PdfStatementGenerator
import com.example.util.WhatsAppHelper
import com.example.viewmodel.AdminViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminKhataScreen(
    viewModel: AdminViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val billsState by viewModel.billsState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val storeConfig by viewModel.storeConfigState.collectAsStateWithLifecycle()
    val pinSharePrompt by viewModel.pinSharePrompt.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, PENDING, SETTLED
    var selectedCustomer by remember { mutableStateOf<CustomerKhata?>(null) }
    var jamaTargetCustomer by remember { mutableStateOf<CustomerKhata?>(null) }
    var resetPinCustomer by remember { mutableStateOf<CustomerKhata?>(null) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }

    val allBills = (billsState as? UiState.Success)?.data ?: emptyList()
    val allPayments = (paymentsState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = modifier.fillMaxSize()) {
        when (val state = customersState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val customers = state.data
                val totalMarketPending = remember(customers) { customers.sumOf { it.pendingBalance } }

                // Market Udhaar Summary Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Market Udhaar (Baki)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = FormatUtils.formatInr(totalMarketPending),
                                style = MaterialTheme.typography.headlineMedium.merge(MonoAmountStyle),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${customers.size} Khata Customers",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Button(
                            onClick = { showAddCustomerDialog = true },
                            modifier = Modifier.testTag("add_customer_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add")
                        }
                    }
                }

                // Search & Filters
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search customer name or mobile...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("All (${customers.size})") }
                    )
                    FilterChip(
                        selected = filterMode == "PENDING",
                        onClick = { filterMode = "PENDING" },
                        label = { Text("Pending Baki") }
                    )
                    FilterChip(
                        selected = filterMode == "SETTLED",
                        onClick = { filterMode = "SETTLED" },
                        label = { Text("Settled") }
                    )
                }

                val filtered = remember(customers, searchQuery, filterMode) {
                    customers.filter { cust ->
                        val matchesQuery = searchQuery.isBlank() ||
                            cust.name.contains(searchQuery, ignoreCase = true) ||
                            cust.mobile.contains(searchQuery)
                        val matchesMode = when (filterMode) {
                            "PENDING" -> cust.pendingBalance > 0.0
                            "SETTLED" -> cust.pendingBalance <= 0.0
                            else -> true
                        }
                        matchesQuery && matchesMode
                    }
                }

                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_khata_1797084839509),
                            contentDescription = "Empty Khata illustration",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(180.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No customers match this view", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Add a customer or create a counter bill to start their Bahi-Khata.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.mobile }) { cust ->
                            CustomerKhataCard(
                                customer = cust,
                                onClick = { selectedCustomer = cust },
                                onRecordJama = { jamaTargetCustomer = cust },
                                onSendReminder = {
                                    val msg = WhatsAppHelper.buildUdhaarReminderMessage(cust, storeConfig)
                                    WhatsAppHelper.openWhatsApp(context, cust.mobile, msg)
                                },
                                onSharePin = {
                                    if (cust.usingDefaultPin) {
                                        val msg = WhatsAppHelper.buildLoginPinShareMessage(
                                            customerName = cust.name,
                                            mobile10Digits = cust.mobile,
                                            pin4Digits = cust.mobile.takeLast(4),
                                            store = storeConfig
                                        )
                                        WhatsAppHelper.openWhatsApp(context, cust.mobile, msg)
                                    } else {
                                        resetPinCustomer = cust
                                    }
                                },
                                onResetPin = { resetPinCustomer = cust }
                            )
                        }
                    }
                }
            }
        }
    }

    // Record Jama Dialog
    jamaTargetCustomer?.let { cust ->
        RecordJamaDialog(
            customer = cust,
            onConfirm = { amount, mode, notes ->
                viewModel.recordJama(cust, amount, mode, notes)
                jamaTargetCustomer = null
            },
            onDismiss = { jamaTargetCustomer = null }
        )
    }

    // Add Customer Dialog (with 4-digit PIN option)
    if (showAddCustomerDialog) {
        AddCustomerDialog(
            onSave = { name, mobile, addr, customPin ->
                viewModel.saveCustomer(name, mobile, addr, customPin)
                showAddCustomerDialog = false
            },
            onDismiss = { showAddCustomerDialog = false }
        )
    }

    // Reset Customer PIN Dialog
    resetPinCustomer?.let { cust ->
        ResetCustomerPinDialog(
            customer = cust,
            onConfirm = { newPin ->
                viewModel.resetCustomerPin(cust, newPin)
                resetPinCustomer = null
            },
            onDismiss = { resetPinCustomer = null }
        )
    }

    // 1-Click Share Login PIN on WhatsApp Prompt
    pinSharePrompt?.let { (custName, custMobile, plainPin) ->
        PinShareWhatsAppDialog(
            customerName = custName,
            mobile = custMobile,
            pin = plainPin,
            onShareWhatsApp = {
                val msg = WhatsAppHelper.buildLoginPinShareMessage(
                    customerName = custName,
                    mobile10Digits = custMobile,
                    pin4Digits = plainPin,
                    store = storeConfig
                )
                WhatsAppHelper.openWhatsApp(context, custMobile, msg)
                viewModel.dismissPinSharePrompt()
            },
            onDismiss = { viewModel.dismissPinSharePrompt() }
        )
    }

    // Customer Detail Bottom Sheet (Bills + Jama + PIN + Statement PDF)
    selectedCustomer?.let { current ->
        val freshCustomer = ((customersState as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.mobile == current.mobile } ?: current
        val custBills = remember(allBills, freshCustomer.mobile) {
            allBills.filter { it.customerMobile == freshCustomer.mobile }
        }
        val custPayments = remember(allPayments, freshCustomer.mobile) {
            allPayments.filter { it.customerMobile == freshCustomer.mobile }
        }

        ModalBottomSheet(onDismissRequest = { selectedCustomer = null }) {
            CustomerLedgerDetailSheet(
                customer = freshCustomer,
                bills = custBills,
                payments = custPayments,
                onRecordJama = { jamaTargetCustomer = freshCustomer },
                onSendReminder = {
                    val msg = WhatsAppHelper.buildUdhaarReminderMessage(freshCustomer, storeConfig)
                    WhatsAppHelper.openWhatsApp(context, freshCustomer.mobile, msg)
                },
                onResetPin = { resetPinCustomer = freshCustomer },
                onSharePin = {
                    if (freshCustomer.usingDefaultPin) {
                        val msg = WhatsAppHelper.buildLoginPinShareMessage(
                            customerName = freshCustomer.name,
                            mobile10Digits = freshCustomer.mobile,
                            pin4Digits = freshCustomer.mobile.takeLast(4),
                            store = storeConfig
                        )
                        WhatsAppHelper.openWhatsApp(context, freshCustomer.mobile, msg)
                    } else {
                        resetPinCustomer = freshCustomer
                    }
                },
                onExportPdf = { monthKey ->
                    val monthBills = custBills.filter { it.monthKey == monthKey }
                    val monthPayments = custPayments.filter { it.monthKey == monthKey }
                    val events = (
                        monthBills.map { Triple(it.billDateMillis, it.previousBalance, it.closingBalance) } +
                            monthPayments.map { Triple(it.paymentDateMillis, it.previousBalance, it.closingBalance) }
                        ).sortedBy { it.first }
                    val openBal = events.firstOrNull()?.second ?: freshCustomer.pendingBalance
                    val closeBal = events.lastOrNull()?.third ?: openBal
                    val purchases = monthBills.sumOf { it.billTotal }
                    val paid = monthBills.sumOf { it.amountPaid } + monthPayments.sumOf { it.amount }
                    PdfStatementGenerator.generateAndShareCustomerStatementPdf(
                        context = context,
                        store = storeConfig,
                        customerName = freshCustomer.name,
                        customerMobile = freshCustomer.mobile,
                        periodLabel = FormatUtils.monthDisplayLabel(monthKey),
                        openingBalance = openBal,
                        totalPurchases = purchases,
                        totalPaid = paid,
                        closingBalance = closeBal,
                        bills = monthBills,
                        payments = monthPayments
                    )
                }
            )
        }
    }
}

@Composable
private fun CustomerKhataCard(
    customer: CustomerKhata,
    onClick: () -> Unit,
    onRecordJama: () -> Unit,
    onSendReminder: () -> Unit,
    onSharePin: () -> Unit,
    onResetPin: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("khata_card_${customer.mobile}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(customer.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "+91 ${customer.mobile}" + if (!customer.address.isNullOrBlank()) " · ${customer.address}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (customer.usingDefaultPin) {
                            "App PIN: ${customer.mobile.takeLast(4)} (Default)"
                        } else {
                            "App PIN: Custom set"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = FormatUtils.formatInr(customer.pendingBalance),
                        style = MaterialTheme.typography.titleLarge.merge(MonoAmountStyle),
                        color = if (customer.pendingBalance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (customer.pendingBalance > 0) "Udhaar Baki" else "Settled",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (customer.pendingBalance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Purchases: ${FormatUtils.formatInr(customer.totalPurchases)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Jama: ${FormatUtils.formatInr(customer.totalJama)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRecordJama,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("record_jama_button_${customer.mobile}")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Record Jama")
                }

                if (customer.pendingBalance > 0) {
                    OutlinedButton(
                        onClick = onSendReminder,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("whatsapp_reminder_${customer.mobile}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reminder")
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = onSharePin,
                    modifier = Modifier.weight(1f).testTag("share_pin_${customer.mobile}")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share PIN on WA")
                }
                TextButton(
                    onClick = onResetPin,
                    modifier = Modifier.weight(1f).testTag("reset_pin_${customer.mobile}")
                ) {
                    Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset PIN")
                }
            }
        }
    }
}

@Composable
private fun CustomerLedgerDetailSheet(
    customer: CustomerKhata,
    bills: List<Bill>,
    payments: List<Payment>,
    onRecordJama: () -> Unit,
    onSendReminder: () -> Unit,
    onResetPin: () -> Unit,
    onSharePin: () -> Unit,
    onExportPdf: (monthKey: String) -> Unit
) {
    val currentMonthKey = remember { FormatUtils.monthKeyFor() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(customer.name, style = MaterialTheme.typography.headlineSmall)
                Text("+91 ${customer.mobile}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row {
                TextButton(onClick = onSharePin) { Text("WA PIN") }
                TextButton(onClick = onResetPin) { Text("Reset PIN") }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Purchases", style = MaterialTheme.typography.labelSmall)
                    Text(FormatUtils.formatInr(customer.totalPurchases), style = MonoAmountStyle)
                }
                Column {
                    Text("Total Jama", style = MaterialTheme.typography.labelSmall)
                    Text(FormatUtils.formatInr(customer.totalJama), style = MonoAmountStyle, color = MaterialTheme.colorScheme.secondary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Net Baki", style = MaterialTheme.typography.labelSmall)
                    Text(
                        FormatUtils.formatInr(customer.pendingBalance),
                        style = MonoAmountStyle,
                        color = if (customer.pendingBalance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onRecordJama,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.weight(1f)
            ) {
                Text("+ Jama")
            }
            OutlinedButton(
                onClick = onSendReminder,
                modifier = Modifier.weight(1f)
            ) {
                Text("WA Reminder")
            }
            OutlinedButton(
                onClick = { onExportPdf(currentMonthKey) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("PDF")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Recent Ledger Entries", style = MaterialTheme.typography.titleSmall)
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

        val combined = remember(bills, payments) {
            (bills.map { it.billDateMillis to it as Any } + payments.map { it.paymentDateMillis to it as Any })
                .sortedByDescending { it.first }
        }

        LazyColumn(modifier = Modifier.height(250.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(combined) { (_, entry) ->
                when (entry) {
                    is Bill -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${entry.billNumber} · ${entry.paymentMode}", fontWeight = FontWeight.SemiBold)
                                    Text(FormatUtils.formatDateTime(entry.billDateMillis), style = MaterialTheme.typography.bodySmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(FormatUtils.formatInr(entry.billTotal), style = MonoAmountStyle)
                                    Text("Baki: ${FormatUtils.formatInr(entry.closingBalance)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    is Payment -> {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${entry.receiptNumber} · Jama (${entry.paymentMode})", fontWeight = FontWeight.SemiBold)
                                    Text(FormatUtils.formatDateTime(entry.paymentDateMillis), style = MaterialTheme.typography.bodySmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("-${FormatUtils.formatInr(entry.amount)}", style = MonoAmountStyle, color = MaterialTheme.colorScheme.secondary)
                                    Text("Baki: ${FormatUtils.formatInr(entry.closingBalance)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordJamaDialog(
    customer: CustomerKhata,
    onConfirm: (amount: Double, mode: PaymentMode, notes: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var amountStr by remember {
        mutableStateOf(if (customer.pendingBalance > 0) customer.pendingBalance.toInt().toString() else "")
    }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Jama — ${customer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current Pending Baki: ${FormatUtils.formatInr(customer.pendingBalance)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Jama Amount Received (₹)") },
                    leadingIcon = { Icon(Icons.Filled.CurrencyRupee, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.testTag("jama_amount_input")
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(PaymentMode.CASH, PaymentMode.UPI).forEachIndexed { idx, opt ->
                        SegmentedButton(
                            selected = mode == opt,
                            onClick = { mode = opt },
                            shape = SegmentedButtonDefaults.itemShape(idx, 2)
                        ) {
                            Text(opt.label)
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note (optional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            val amount = amountStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onConfirm(amount, mode, notes.takeIf { it.isNotBlank() }) },
                enabled = amount > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.testTag("confirm_jama_button")
            ) {
                Text("Save Jama")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddCustomerDialog(
    onSave: (name: String, mobile: String, address: String?, customPin: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var customPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Khata Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Full Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.filter { ch -> ch.isDigit() }.take(10) },
                    label = { Text("10-Digit Mobile (+91)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = customPin,
                    onValueChange = { customPin = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("4-Digit PIN (blank = last 4 of mobile)") },
                    placeholder = {
                        Text(if (mobile.length == 10) "Default: ${mobile.takeLast(4)}" else "Auto last 4 digits")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Mohalla / Village (optional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        mobile,
                        address.takeIf { it.isNotBlank() },
                        customPin.takeIf { it.length == 4 }
                    )
                },
                enabled = name.isNotBlank() && mobile.length == 10 && (customPin.isEmpty() || customPin.length == 4)
            ) {
                Text("Save Customer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ResetCustomerPinDialog(
    customer: CustomerKhata,
    onConfirm: (newPin: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var newPin by remember { mutableStateOf(customer.mobile.takeLast(4)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset PIN — ${customer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Set a fresh 4-digit login PIN for +91 ${customer.mobile} (defaults to last 4 digits ${customer.mobile.takeLast(4)}).",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(4) },
                    label = { Text("New 4-Digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(newPin.takeIf { it.length == 4 }) },
                enabled = newPin.length == 4
            ) {
                Text("Reset & Share")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PinShareWhatsAppDialog(
    customerName: String,
    mobile: String,
    pin: String,
    onShareWhatsApp: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customer App PIN Ready") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$customerName (+91 $mobile)", fontWeight = FontWeight.SemiBold)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("4-Digit Login PIN", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = pin,
                            style = MaterialTheme.typography.headlineMedium.merge(MonoAmountStyle),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = "Send these login details directly to the customer on WhatsApp.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onShareWhatsApp,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.testTag("whatsapp_share_pin_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share on WhatsApp")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

