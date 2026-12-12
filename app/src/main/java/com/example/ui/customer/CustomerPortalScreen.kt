package com.example.ui.customer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Bill
import com.example.model.Payment
import com.example.model.UiState
import com.example.ui.auth.ChangePinDialog
import com.example.ui.theme.MonoAmountStyle
import com.example.util.FormatUtils
import com.example.util.PdfStatementGenerator
import com.example.util.WhatsAppHelper
import com.example.viewmodel.CustomerPortalData
import com.example.viewmodel.CustomerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerPortalScreen(
    viewModel: CustomerViewModel,
    customerMobile: String,
    onSwitchPortal: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val portalState by viewModel.portalState.collectAsStateWithLifecycle()
    val pinMessage by viewModel.pinMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Passbook, 1 = Statement
    var showChangePinDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pinMessage) {
        val msg = pinMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearPinMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Adinathi Kirana Store", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Khata: +91 $customerMobile",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showChangePinDialog = true },
                        modifier = Modifier.testTag("customer_change_pin_button")
                    ) {
                        Icon(Icons.Filled.LockReset, contentDescription = "Change My PIN")
                    }
                    IconButton(onClick = onSwitchPortal) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Switch Account")
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val state = portalState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(20.dp)
                    )
                }
                is UiState.Success -> {
                    val data = state.data
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .align(Alignment.TopCenter)
                            .fillMaxSize()
                    ) {
                        CustomerBalanceHeroCard(data = data, customerMobile = customerMobile)

                        TabRow(selectedTabIndex = selectedTab) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = { Text("Bills & Jama") }
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = { Text("Statement / PDF") }
                            )
                        }

                        if (selectedTab == 0) {
                            CustomerPassbookTab(data = data)
                        } else {
                            CustomerStatementTab(
                                viewModel = viewModel,
                                data = data,
                                customerMobile = customerMobile,
                                onShareWhatsApp = { msg ->
                                    val target = data.storeConfig.ownerMobile.ifBlank { customerMobile }
                                    WhatsAppHelper.openWhatsApp(context, target, msg)
                                },
                                onDownloadPdf = { periodLabel, openBal, purchases, paid, closeBal, bills, pays ->
                                    PdfStatementGenerator.generateAndShareCustomerStatementPdf(
                                        context = context,
                                        store = data.storeConfig,
                                        customerName = data.customer?.name ?: "Customer",
                                        customerMobile = customerMobile,
                                        periodLabel = periodLabel,
                                        openingBalance = openBal,
                                        totalPurchases = purchases,
                                        totalPaid = paid,
                                        closingBalance = closeBal,
                                        bills = bills,
                                        payments = pays
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showChangePinDialog) {
            ChangePinDialog(
                title = "Change My Khata PIN",
                onConfirm = { currentPin, newPin ->
                    viewModel.changeCustomerPin(currentPin, newPin)
                    showChangePinDialog = false
                },
                onDismiss = { showChangePinDialog = false }
            )
        }
    }
}

@Composable
private fun CustomerBalanceHeroCard(
    data: CustomerPortalData,
    customerMobile: String
) {
    val pending = data.customer?.pendingBalance ?: 0.0
    val purchases = data.customer?.totalPurchases ?: 0.0
    val jama = data.customer?.totalJama ?: 0.0
    val custName = data.customer?.name ?: "Namaste (+91 $customerMobile)"

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (pending > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(custName, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (pending > 0) "Pending Udhaar (Baki)" else "Account Clear (No Baki)",
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                text = FormatUtils.formatInr(pending),
                style = MaterialTheme.typography.displaySmall.merge(MonoAmountStyle),
                color = if (pending > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Purchases: ${FormatUtils.formatInr(purchases)}", style = MaterialTheme.typography.bodySmall)
                Text("Total Jama: ${FormatUtils.formatInr(jama)}", style = MaterialTheme.typography.bodySmall)
            }
            if (data.storeConfig.upiId.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Store UPI: ${data.storeConfig.upiId}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CustomerPassbookTab(data: CustomerPortalData) {
    val combined = remember(data.bills, data.payments) {
        (data.bills.map { it.billDateMillis to it as Any } + data.payments.map { it.paymentDateMillis to it as Any })
            .sortedByDescending { it.first }
    }

    if (combined.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "No bills or Jama receipts found yet for this mobile number.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(combined) { (_, entry) ->
            when (entry) {
                is Bill -> CustomerBillExpandableCard(bill = entry)
                is Payment -> CustomerPaymentCard(payment = entry)
            }
        }
    }
}

@Composable
private fun CustomerBillExpandableCard(bill: Bill) {
    var expanded by remember { mutableStateOf(false) }
    Card(
        onClick = { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${bill.billNumber} · ${bill.paymentMode}", fontWeight = FontWeight.SemiBold)
                    Text(
                        FormatUtils.formatDateTime(bill.billDateMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(FormatUtils.formatInr(bill.billTotal), style = MonoAmountStyle)
                        Text("Closing: ${FormatUtils.formatInr(bill.closingBalance)}", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Toggle items"
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))
                    bill.items.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${item.name} (${FormatUtils.formatQty(item.qty)} ${item.unit} × ${FormatUtils.formatInr(item.rate)})",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(FormatUtils.formatInr(item.lineTotal), style = MaterialTheme.typography.bodySmall.merge(MonoAmountStyle))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerPaymentCard(payment: Payment) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${payment.receiptNumber} · Jama (${payment.paymentMode})", fontWeight = FontWeight.SemiBold)
                Text(FormatUtils.formatDateTime(payment.paymentDateMillis), style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("-${FormatUtils.formatInr(payment.amount)}", style = MonoAmountStyle, color = MaterialTheme.colorScheme.secondary)
                Text("Closing: ${FormatUtils.formatInr(payment.closingBalance)}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun CustomerStatementTab(
    viewModel: CustomerViewModel,
    data: CustomerPortalData,
    customerMobile: String,
    onShareWhatsApp: (String) -> Unit,
    onDownloadPdf: (String, Double, Double, Double, Double, List<Bill>, List<Payment>) -> Unit
) {
    var isMonthly by remember { mutableStateOf(true) }
    val monthOptions = remember { FormatUtils.recentMonthKeys(12) }
    val yearOptions = remember { FormatUtils.recentYearKeys() }
    var selectedMonth by remember { mutableStateOf(monthOptions.first()) }
    var selectedYear by remember { mutableStateOf(yearOptions.first()) }

    val summary = remember(data, isMonthly, selectedMonth, selectedYear) {
        viewModel.computeCustomerStatement(data, isMonthly, selectedMonth, selectedYear)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = isMonthly,
                    onClick = { isMonthly = true },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Monthly") }
                SegmentedButton(
                    selected = !isMonthly,
                    onClick = { isMonthly = false },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Annual") }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isMonthly) {
                    items(monthOptions) { m ->
                        FilterChip(
                            selected = selectedMonth == m,
                            onClick = { selectedMonth = m },
                            label = { Text(FormatUtils.monthDisplayLabel(m)) }
                        )
                    }
                } else {
                    items(yearOptions) { y ->
                        FilterChip(
                            selected = selectedYear == y,
                            onClick = { selectedYear = y },
                            label = { Text(y) }
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Statement Summary (${summary.periodLabel})", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    SummaryRow("Opening Balance", FormatUtils.formatInr(summary.openingBalance))
                    SummaryRow("Total Purchases", FormatUtils.formatInr(summary.totalPurchases))
                    SummaryRow("Total Paid (Jama)", FormatUtils.formatInr(summary.totalPaid))
                    HorizontalDivider()
                    SummaryRow(
                        "Closing Balance",
                        FormatUtils.formatInr(summary.closingBalance),
                        bold = true
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val msg = WhatsAppHelper.buildStatementSummaryMessage(
                            customerName = data.customer?.name ?: customerMobile,
                            periodLabel = summary.periodLabel,
                            openingBalance = summary.openingBalance,
                            totalPurchases = summary.totalPurchases,
                            totalPaid = summary.totalPaid,
                            closingBalance = summary.closingBalance,
                            store = data.storeConfig
                        )
                        onShareWhatsApp(msg)
                    },
                    modifier = Modifier.weight(1f).height(50.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp")
                }

                Button(
                    onClick = {
                        onDownloadPdf(
                            summary.periodLabel,
                            summary.openingBalance,
                            summary.totalPurchases,
                            summary.totalPaid,
                            summary.closingBalance,
                            summary.periodBills,
                            summary.periodPayments
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("customer_download_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download PDF")
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium.merge(MonoAmountStyle) else MonoAmountStyle
        )
    }
}
