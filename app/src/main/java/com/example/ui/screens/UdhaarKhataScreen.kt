package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.data.db.StoreEntity
import com.example.data.db.UdhaarCustomerEntity
import com.example.data.db.UdhaarTransactionEntity
import com.example.data.export.ExportImportManager
import com.example.ui.components.EmptyHealthcareState
import com.example.ui.components.StatusPill
import com.example.ui.theme.ClinicalRed
import com.example.ui.theme.ClinicalRedContainer
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.DeepEmeraldLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.util.Formatters
import com.example.util.SafeMath

@Composable
fun UdhaarKhataScreen(
    stores: List<StoreEntity>,
    selectedStoreId: Long,
    customers: List<UdhaarCustomerEntity>,
    transactions: List<UdhaarTransactionEntity>,
    onAddCustomer: (storeId: Long, name: String, phone: String, address: String, openingBalance: Double) -> Unit,
    onRecordTransaction: (customerId: Long, amount: Double, isPaymentReceived: Boolean, note: String) -> Unit,
    onDeleteCustomer: (UdhaarCustomerEntity) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var txDialogState by remember { mutableStateOf<Pair<UdhaarCustomerEntity, Boolean>?>(null) } // customer to isPayment
    var historyCustomer by remember { mutableStateOf<UdhaarCustomerEntity?>(null) }

    val storeMap = remember(stores) { stores.associateBy { it.id } }
    val scopedCustomers = remember(customers, selectedStoreId) {
        if (selectedStoreId == -1L) customers else customers.filter { it.storeId == selectedStoreId }
    }
    val filteredCustomers = remember(scopedCustomers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) scopedCustomers
        else scopedCustomers.filter {
            it.name.lowercase().contains(q) || it.phone.contains(q)
        }
    }

    val totalPending = remember(scopedCustomers) { scopedCustomers.sumOf { it.pendingBalance } }
    val overdueCount = remember(scopedCustomers) {
        val now = System.currentTimeMillis()
        scopedCustomers.count {
            it.pendingBalance > 0.0 && (now - it.lastActivityAt) > 30L * 24 * 60 * 60 * 1000
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Receivable Card
        item(key = "udhaar_hero") {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepEmeraldDark),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Udhaar Khata Ledger",
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepEmeraldLight
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = Formatters.rupee(totalPending),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${scopedCustomers.count { it.pendingBalance > 0 }} active credit accounts${if (overdueCount > 0) " • $overdueCount overdue >30d" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = DeepEmeraldLight
                            )
                        }
                        Button(
                            onClick = { showAddCustomerDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PureWhite,
                                contentColor = DeepEmeraldDark
                            ),
                            modifier = Modifier.testTag("add_udhaar_customer_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add")
                        }
                    }
                }
            }
        }

        // Search
        item(key = "udhaar_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search customer name or phone...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DeepEmerald) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("udhaar_search_input")
            )
        }

        if (filteredCustomers.isEmpty()) {
            item(key = "empty_udhaar") {
                EmptyHealthcareState(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = "No Udhaar Accounts Yet",
                    message = "Track regular pharmacy customers' branch-wise credit balances and send polite 1-tap WhatsApp payment reminders.",
                    actionLabel = "Add First Customer",
                    onAction = { showAddCustomerDialog = true }
                )
            }
        } else {
            items(filteredCustomers, key = { it.id }) { customer ->
                val branchName = storeMap[customer.storeId]?.name ?: "Sabir Medicate"
                val isOverdue = customer.pendingBalance > 0.0 &&
                    (System.currentTimeMillis() - customer.lastActivityAt) > 30L * 24 * 60 * 60 * 1000

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(
                        width = if (isOverdue) 1.5.dp else 1.dp,
                        color = if (isOverdue) ClinicalRed else MaterialTheme.colorScheme.outlineVariant
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = customer.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isOverdue) {
                                        Spacer(Modifier.width(8.dp))
                                        StatusPill(
                                            text = "Overdue",
                                            containerColor = ClinicalRedContainer,
                                            contentColor = ClinicalRed
                                        )
                                    } else if (customer.pendingBalance <= 0.0) {
                                        Spacer(Modifier.width(8.dp))
                                        StatusPill(
                                            text = "Settled",
                                            containerColor = SuccessGreenContainer,
                                            contentColor = SuccessGreen
                                        )
                                    }
                                }
                                Text(
                                    text = "${customer.phone.ifBlank { "No phone saved" }} • $branchName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Last activity: ${Formatters.dateShort(customer.lastActivityAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.rupee(customer.pendingBalance),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = if (customer.pendingBalance > 0.0) ClinicalRed else SuccessGreen
                                )
                                Text(
                                    text = "Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { txDialogState = customer to false },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Give Credit", style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = { txDialogState = customer to true },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Got Payment", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { historyCustomer = customer }) {
                                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ledger History")
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (customer.pendingBalance > 0.0) {
                                    Button(
                                        onClick = {
                                            val reminder = Formatters.buildUdhaarReminder(
                                                storeName = branchName,
                                                customerName = customer.name,
                                                pendingAmount = customer.pendingBalance
                                            )
                                            ExportImportManager.shareViaWhatsApp(
                                                context = context,
                                                message = reminder,
                                                phone = customer.phone
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("whatsapp_reminder_${customer.id}")
                                    ) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("WhatsApp Reminder", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                IconButton(onClick = { onDeleteCustomer(customer) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete account", tint = ClinicalRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCustomerDialog) {
        AddUdhaarCustomerDialog(
            stores = stores,
            defaultStoreId = if (selectedStoreId != -1L) selectedStoreId else stores.firstOrNull()?.id ?: 1L,
            onAdd = onAddCustomer,
            onDismiss = { showAddCustomerDialog = false }
        )
    }

    txDialogState?.let { (customer, isPayment) ->
        UdhaarTransactionDialog(
            customer = customer,
            isPaymentReceived = isPayment,
            onSubmit = { amt, note ->
                onRecordTransaction(customer.id, amt, isPayment, note)
                txDialogState = null
            },
            onDismiss = { txDialogState = null }
        )
    }

    historyCustomer?.let { cust ->
        val custTxs = transactions.filter { it.customerId == cust.id }
        AlertDialog(
            onDismissRequest = { historyCustomer = null },
            title = { Text("${cust.name} — Ledger History") },
            text = {
                if (custTxs.isEmpty()) {
                    Text("No transactions logged yet.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().height(260.dp)
                    ) {
                        items(custTxs, key = { it.id }) { tx ->
                            val isPay = tx.type == "PAYMENT_RECEIVED"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.note, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        Formatters.dateTimeShort(tx.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${if (isPay) "-" else "+"}${Formatters.rupee(tx.amount)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (isPay) SuccessGreen else ClinicalRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyCustomer = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddUdhaarCustomerDialog(
    stores: List<StoreEntity>,
    defaultStoreId: Long,
    onAdd: (storeId: Long, name: String, phone: String, address: String, openingBalance: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var storeId by remember { mutableStateOf(defaultStoreId) }
    var storeExpanded by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var openingText by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Udhaar Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (stores.size > 1) {
                    ExposedDropdownMenuBox(
                        expanded = storeExpanded,
                        onExpandedChange = { storeExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = stores.firstOrNull { it.id == storeId }?.name ?: "Select Branch",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Branch") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(storeExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = storeExpanded,
                            onDismissRequest = { storeExpanded = false }
                        ) {
                            stores.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.name) },
                                    onClick = {
                                        storeId = st.id
                                        storeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("udhaar_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("WhatsApp Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Village / Locality") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("Opening Balance (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(storeId, name, phone, address, SafeMath.parseDouble(openingText, 0.0))
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_udhaar_customer_button")
            ) {
                Text("Save Account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun UdhaarTransactionDialog(
    customer: UdhaarCustomerEntity,
    isPaymentReceived: Boolean,
    onSubmit: (amount: Double, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isPaymentReceived) "Record Payment — ${customer.name}" else "Add Credit — ${customer.name}")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current Balance: ${Formatters.rupee(customer.pendingBalance)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = DeepEmerald
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (Optional)") },
                    placeholder = { Text(if (isPaymentReceived) "Cash / UPI received" else "Medicines taken on credit") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val parsed = SafeMath.parseDouble(amountText, 0.0)
            Button(
                onClick = { onSubmit(parsed, note) },
                enabled = parsed > 0.0
            ) {
                Text(if (isPaymentReceived) "Save Payment" else "Add Credit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
