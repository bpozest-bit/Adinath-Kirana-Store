package com.example.ui.admin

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UiState
import com.example.ui.theme.MonoAmountStyle
import com.example.util.FormatUtils
import com.example.util.PdfStatementGenerator
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminStatementsScreen(
    viewModel: AdminViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val billsState by viewModel.billsState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val storeConfig by viewModel.storeConfigState.collectAsStateWithLifecycle()

    var isMonthly by remember { mutableStateOf(true) }
    val monthOptions = remember { FormatUtils.recentMonthKeys(12) }
    val yearOptions = remember { FormatUtils.recentYearKeys() }
    var selectedMonth by remember { mutableStateOf(monthOptions.first()) }
    var selectedYear by remember { mutableStateOf(yearOptions.first()) }

    val bills = (billsState as? UiState.Success)?.data
    val payments = (paymentsState as? UiState.Success)?.data
    val customers = (customersState as? UiState.Success)?.data

    if (bills == null || payments == null || customers == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val summary = remember(bills, payments, customers, isMonthly, selectedMonth, selectedYear) {
        viewModel.computeBusinessSummary(bills, payments, customers, isMonthly, selectedMonth, selectedYear)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = isMonthly,
                    onClick = { isMonthly = true },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Monthly Statement") }
                SegmentedButton(
                    selected = !isMonthly,
                    onClick = { isMonthly = false },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Annual Statement") }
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

        // Financial Summary Cards
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Total Gross Sales (${summary.periodLabel})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = FormatUtils.formatInr(summary.grossSales),
                        style = MaterialTheme.typography.displaySmall.merge(MonoAmountStyle),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${summary.periodBills.size} Bills · ${summary.periodPayments.size} Jama Receipts",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FinancialMetricCard(
                    title = "Cash / UPI Collected",
                    amount = summary.cashUpiCollected,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                FinancialMetricCard(
                    title = "New Udhaar Given",
                    amount = summary.newUdhaarGiven,
                    accent = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FinancialMetricCard(
                    title = "Old Udhaar Recovered",
                    amount = summary.oldUdhaarRecovered,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                FinancialMetricCard(
                    title = "Market Pending Udhaar",
                    amount = summary.totalMarketPending,
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Button(
                onClick = {
                    PdfStatementGenerator.generateAndShareAdminBusinessPdf(
                        context = context,
                        store = storeConfig,
                        periodLabel = summary.periodLabel,
                        grossSales = summary.grossSales,
                        cashUpiCollected = summary.cashUpiCollected,
                        newUdhaarGiven = summary.newUdhaarGiven,
                        oldUdhaarRecovered = summary.oldUdhaarRecovered,
                        totalMarketPending = summary.totalMarketPending
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_admin_pdf_button")
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Download / Share Business PDF")
            }
        }

        item {
            Text(
                text = "Bills in ${summary.periodLabel}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            HorizontalDivider()
        }

        if (summary.periodBills.isEmpty()) {
            item {
                Text(
                    text = "No bills recorded for ${summary.periodLabel}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(summary.periodBills, key = { it.id }) { bill ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${bill.billNumber} · ${bill.customerName}", fontWeight = FontWeight.SemiBold)
                            Text(
                                "${FormatUtils.formatDateTime(bill.billDateMillis)} · ${bill.paymentMode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = FormatUtils.formatInr(bill.billTotal),
                            style = MonoAmountStyle,
                            color = if (bill.paymentMode == "UDHAAR") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancialMetricCard(
    title: String,
    amount: Double,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = FormatUtils.formatInr(amount),
                style = MaterialTheme.typography.titleLarge.merge(MonoAmountStyle),
                color = accent
            )
        }
    }
}
