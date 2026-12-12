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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Product
import com.example.model.StoreConfig
import com.example.model.UiState
import com.example.ui.auth.ChangePinDialog
import com.example.ui.theme.MonoAmountStyle
import com.example.util.FormatUtils
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminProductsScreen(
    viewModel: AdminViewModel,
    modifier: Modifier = Modifier
) {
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val storeConfig by viewModel.storeConfigState.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showStoreSettings by remember { mutableStateOf(false) }
    var showChangeAdminPin by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Store UPI & Admin Account Settings Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Store UPI & Account", style = MaterialTheme.typography.titleSmall)
                        Text("UPI: ${storeConfig.upiId}", style = MaterialTheme.typography.bodySmall)
                        Text("Owner: +91 ${storeConfig.ownerMobile}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { showStoreSettings = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { showChangeAdminPin = true },
                    modifier = Modifier.fillMaxWidth().testTag("admin_change_pin_button")
                ) {
                    Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Change My Admin 4-Digit PIN")
                }
            }
        }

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
                placeholder = { Text("Search catalog...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .height(54.dp)
                    .testTag("add_product_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Item")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (val state = productsState) {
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
                val filtered = remember(state.data, searchQuery) {
                    state.data.filter {
                        searchQuery.isBlank() ||
                            it.name.contains(searchQuery, ignoreCase = true) ||
                            it.hindiLabel.contains(searchQuery, ignoreCase = true) ||
                            it.category.contains(searchQuery, ignoreCase = true)
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.id }) { prod ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.name, style = MaterialTheme.typography.titleSmall)
                                    if (prod.hindiLabel.isNotBlank()) {
                                        Text(
                                            prod.hindiLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(
                                                prod.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (prod.looseItem) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                shape = MaterialTheme.shapes.small
                                            ) {
                                                Text(
                                                    "Loose",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "${FormatUtils.formatInr(prod.price)}/${prod.unit}",
                                    style = MonoAmountStyle,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(onClick = { editingProduct = prod }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${prod.name}")
                                }
                                IconButton(onClick = { viewModel.deleteProduct(prod.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete ${prod.name}", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ProductEditorDialog(
            initial = Product(),
            onSave = {
                viewModel.saveProduct(it)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    editingProduct?.let { prod ->
        ProductEditorDialog(
            initial = prod,
            onSave = {
                viewModel.saveProduct(it)
                editingProduct = null
            },
            onDismiss = { editingProduct = null }
        )
    }

    if (showStoreSettings) {
        StoreSettingsDialog(
            storeConfig = storeConfig,
            onSave = { upi, mobile ->
                viewModel.updateStoreSettings(upi, mobile)
                showStoreSettings = false
            },
            onDismiss = { showStoreSettings = false }
        )
    }

    if (showChangeAdminPin) {
        ChangePinDialog(
            title = "Change My Admin 4-Digit PIN",
            onConfirm = { currentPin, newPin ->
                viewModel.changeAdminPin(currentPin, newPin)
                showChangeAdminPin = false
            },
            onDismiss = { showChangeAdminPin = false }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    initial: Product,
    onSave: (Product) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var hindiLabel by remember { mutableStateOf(initial.hindiLabel) }
    var category by remember { mutableStateOf(initial.category) }
    var unit by remember { mutableStateOf(initial.unit) }
    var priceStr by remember { mutableStateOf(if (initial.price > 0) initial.price.toString() else "") }
    var stockStr by remember { mutableStateOf(initial.stockQty.toString()) }
    var looseItem by remember { mutableStateOf(initial.looseItem) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Product" else "Edit Product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item Name") }, singleLine = true)
                OutlinedTextField(value = hindiLabel, onValueChange = { hindiLabel = it }, label = { Text("Hindi Label (e.g., गेहूं आटा)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceStr,
                        onValueChange = { priceStr = it },
                        label = { Text("Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stockStr,
                        onValueChange = { stockStr = it },
                        label = { Text("Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = looseItem, onCheckedChange = { looseItem = it })
                    Text("Sold by loose weight / custom price")
                }
            }
        },
        confirmButton = {
            val price = priceStr.toDoubleOrNull() ?: -1.0
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name,
                            hindiLabel = hindiLabel,
                            category = category,
                            unit = unit,
                            price = price,
                            stockQty = stockStr.toDoubleOrNull() ?: 0.0,
                            looseItem = looseItem
                        )
                    )
                },
                enabled = name.isNotBlank() && price >= 0.0
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StoreSettingsDialog(
    storeConfig: StoreConfig,
    onSave: (upiId: String, ownerMobile: String) -> Unit,
    onDismiss: () -> Unit
) {
    var upiId by remember { mutableStateOf(storeConfig.upiId) }
    var mobile by remember { mutableStateOf(storeConfig.ownerMobile) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Store UPI & Contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("Store UPI ID") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.filter { c -> c.isDigit() }.take(10) },
                    label = { Text("Owner Mobile (+91)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(upiId, mobile) },
                enabled = upiId.trim().length >= 3 && mobile.length == 10
            ) {
                Text("Save Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
