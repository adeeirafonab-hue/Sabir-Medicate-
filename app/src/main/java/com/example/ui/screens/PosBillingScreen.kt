package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.BillEntity
import com.example.data.db.MedicineEntity
import com.example.data.db.PaymentMode
import com.example.data.db.PosDraftState
import com.example.data.db.StoreEntity
import com.example.data.db.UdhaarCustomerEntity
import com.example.data.export.ExportImportManager
import com.example.ui.components.EmptyHealthcareState
import com.example.ui.components.SectionDividerTitle
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertContainer
import com.example.ui.theme.ClinicalRed
import com.example.ui.theme.ClinicalRedContainer
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.MedicalTealLight
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.util.Formatters
import com.example.util.SafeMath

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosBillingScreen(
    activeStore: StoreEntity?,
    selectedStoreId: Long,
    medicines: List<MedicineEntity>,
    bills: List<BillEntity>,
    udhaarCustomers: List<UdhaarCustomerEntity>,
    draft: PosDraftState,
    lastCompletedBill: BillEntity?,
    onAddToCart: (MedicineEntity) -> Unit,
    onUpdateCartQty: (Long, Int) -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onCustomerPhoneChange: (String) -> Unit,
    onDiscountChange: (String) -> Unit,
    onGstIncludedChange: (Boolean) -> Unit,
    onGstPercentChange: (String) -> Unit,
    onPaymentModeChange: (PaymentMode) -> Unit,
    onSelectUdhaarCustomer: (UdhaarCustomerEntity?) -> Unit,
    onCheckout: () -> Unit,
    onClearCart: () -> Unit,
    onDismissCompletedBill: () -> Unit,
    onBuildReceiptText: (BillEntity) -> String,
    onNavigateToStock: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var udhaarDropdownExpanded by remember { mutableStateOf(false) }

    val scopedMedicines = remember(medicines, selectedStoreId) {
        if (selectedStoreId == -1L) medicines else medicines.filter { it.storeId == selectedStoreId }
    }
    val filteredMedicines = remember(scopedMedicines, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) scopedMedicines.take(8)
        else scopedMedicines.filter {
            it.name.lowercase().contains(q) ||
                it.saltComposition.lowercase().contains(q) ||
                it.batchNo.lowercase().contains(q)
        }.take(15)
    }
    val scopedBills = remember(bills, selectedStoreId) {
        val list = if (selectedStoreId == -1L) bills else bills.filter { it.storeId == selectedStoreId }
        list.take(10)
    }
    val scopedCustomers = remember(udhaarCustomers, selectedStoreId) {
        if (selectedStoreId == -1L) udhaarCustomers else udhaarCustomers.filter { it.storeId == selectedStoreId }
    }

    // Live safe calculations
    val subtotal = SafeMath.round2(draft.cartItems.sumOf { it.lineSubtotal })
    val discPct = SafeMath.parseDouble(draft.discountPercentText, 0.0, 0.0, 100.0)
    val discAmt = SafeMath.round2(subtotal * (discPct / 100.0))
    val taxable = (subtotal - discAmt).coerceAtLeast(0.0)
    val gstPct = if (draft.gstIncluded) SafeMath.parseDouble(draft.customGstPercentText, 12.0, 0.0, 28.0) else 0.0
    val gstAmt = SafeMath.round2(taxable * (gstPct / 100.0))
    val grandTotal = SafeMath.round2(taxable + gstAmt)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Completed Bill -> 1-Tap WhatsApp Receipt Banner
        if (lastCompletedBill != null) {
            item(key = "completed_banner") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SuccessGreenContainer),
                    border = BorderStroke(1.5.dp, SuccessGreen),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = DeepEmerald)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Bill ${lastCompletedBill.billNumber} Saved!",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DeepEmerald
                                    )
                                    Text(
                                        text = "${Formatters.rupee(lastCompletedBill.grandTotal)} • ${lastCompletedBill.paymentMode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            IconButton(onClick = onDismissCompletedBill) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val receipt = onBuildReceiptText(lastCompletedBill)
                                ExportImportManager.shareViaWhatsApp(
                                    context = context,
                                    message = receipt,
                                    phone = lastCompletedBill.customerPhone
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("whatsapp_receipt_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send 1-Tap WhatsApp Digital Receipt")
                        }
                    }
                }
            }
        }

        // Top POS Bar & Auto-Save indicator
        item(key = "pos_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fast Counter Billing",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Billing at: ${activeStore?.name ?: "Main Branch"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    text = if (draft.cartItems.isNotEmpty()) "Draft Auto-Saved" else "Ready",
                    containerColor = MedicalTealLight,
                    contentColor = MedicalTeal
                )
            }
        }

        // Medicine Search Bar
        item(key = "med_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search medicine, salt, or batch no...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DeepEmerald) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_medicine_search")
            )
        }

        // Quick Add Medicine Results
        if (scopedMedicines.isEmpty()) {
            item(key = "empty_stock_pos") {
                EmptyHealthcareState(
                    icon = Icons.Filled.Inventory2,
                    title = "No Medicines in Stock Yet",
                    message = "Add your pharmacy stock with Batch No., MRP, and Expiry to start instant counter billing.",
                    actionLabel = "Go to Stock & Add Medicine",
                    onAction = onNavigateToStock
                )
            }
        } else {
            item(key = "search_results_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (searchQuery.isBlank()) "Quick Counter Picks" else "Matching Medicines (${filteredMedicines.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepEmerald
                        )
                        Spacer(Modifier.height(8.dp))
                        if (filteredMedicines.isEmpty()) {
                            Text(
                                text = "No matching stock found for \"$searchQuery\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            filteredMedicines.forEachIndexed { idx, med ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = med.quantityStrips > 0) { onAddToCart(med) }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = med.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                if (med.saltComposition.isNotBlank()) append("${med.saltComposition} • ")
                                                append("Batch ${med.batchNo.ifBlank { "—" }} • ${med.quantityStrips} strips")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (med.quantityStrips <= 0) ClinicalRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = Formatters.rupee(med.mrp),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = DeepEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = if (med.quantityStrips > 0) DeepEmerald else MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = med.quantityStrips > 0) { onAddToCart(med) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = "Add ${med.name} to bill",
                                                tint = PureWhite,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                if (idx < filteredMedicines.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Current Bill Cart & Checkout
        item(key = "cart_section") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.5.dp, DeepEmerald.copy(alpha = 0.35f)),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PointOfSale, contentDescription = null, tint = DeepEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Current Bill (${draft.cartItems.sumOf { it.quantity }} strips)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (draft.cartItems.isNotEmpty()) {
                            TextButton(onClick = onClearCart) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear")
                            }
                        }
                    }

                    if (draft.cartItems.isEmpty()) {
                        Text(
                            text = "Tap + on any medicine above to build a counter bill.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        draft.cartItems.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.rupee(item.unitMrp)} × ${item.quantity} = ${Formatters.rupee(item.lineSubtotal)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = DeepEmerald
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onUpdateCartQty(item.medicineId, -1) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
                                    }
                                    Text(
                                        text = "${item.quantity}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                    IconButton(
                                        onClick = { onUpdateCartQty(item.medicineId, 1) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        // Customer details
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draft.customerName,
                                onValueChange = onCustomerNameChange,
                                label = { Text("Customer / Patient") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("pos_customer_name")
                            )
                            OutlinedTextField(
                                value = draft.customerPhone,
                                onValueChange = onCustomerPhoneChange,
                                label = { Text("WhatsApp Phone") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("pos_customer_phone")
                            )
                        }

                        // Discount & GST
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = draft.discountPercentText,
                                onValueChange = onDiscountChange,
                                label = { Text("Discount %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.customGstPercentText,
                                onValueChange = onGstPercentChange,
                                label = { Text("GST %") },
                                enabled = draft.gstIncluded,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Add GST", style = MaterialTheme.typography.labelSmall)
                                Switch(
                                    checked = draft.gstIncluded,
                                    onCheckedChange = onGstIncludedChange
                                )
                            }
                        }

                        // Payment Mode Tags
                        Text(
                            text = "Payment Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PaymentMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draft.paymentMode == mode,
                                    onClick = { onPaymentModeChange(mode) },
                                    label = {
                                        Text(
                                            text = when (mode) {
                                                PaymentMode.CASH -> "Cash"
                                                PaymentMode.UPI -> "UPI / Online"
                                                PaymentMode.UDHAAR -> "Udhaar"
                                            },
                                            maxLines = 1
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DeepEmerald,
                                        selectedLabelColor = PureWhite
                                    ),
                                    modifier = Modifier.weight(1f).testTag("payment_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        // Optional Udhaar Khata Customer Selector
                        AnimatedVisibility(visible = draft.paymentMode == PaymentMode.UDHAAR) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (scopedCustomers.isNotEmpty()) {
                                    ExposedDropdownMenuBox(
                                        expanded = udhaarDropdownExpanded,
                                        onExpandedChange = { udhaarDropdownExpanded = it }
                                    ) {
                                        val selectedCust = scopedCustomers.firstOrNull { it.id == draft.selectedUdhaarCustomerId }
                                        OutlinedTextField(
                                            value = selectedCust?.let { "${it.name} (Bal: ${Formatters.rupee(it.pendingBalance)})" }
                                                ?: "New / Walk-in Udhaar Account",
                                            onValueChange = {},
                                            readOnly = true,
                                            label = { Text("Link Existing Udhaar Account") },
                                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(udhaarDropdownExpanded) },
                                            modifier = Modifier.menuAnchor().fillMaxWidth()
                                        )
                                        ExposedDropdownMenu(
                                            expanded = udhaarDropdownExpanded,
                                            onDismissRequest = { udhaarDropdownExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Create New Udhaar Customer from Name above") },
                                                onClick = {
                                                    onSelectUdhaarCustomer(null)
                                                    udhaarDropdownExpanded = false
                                                }
                                            )
                                            scopedCustomers.forEach { c ->
                                                DropdownMenuItem(
                                                    text = { Text("${c.name} • ${Formatters.rupee(c.pendingBalance)} due") },
                                                    onClick = {
                                                        onSelectUdhaarCustomer(c)
                                                        udhaarDropdownExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "Bill total will be added automatically to Udhaar Khata ledger.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberAlert
                                )
                            }
                        }

                        // Totals Box
                        Surface(
                            color = DeepEmeraldLight.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TotalLine("Subtotal", Formatters.rupee(subtotal))
                                if (discAmt > 0.0) {
                                    TotalLine("Discount (${discPct}%)", "-${Formatters.rupee(discAmt)}")
                                }
                                if (gstAmt > 0.0) {
                                    TotalLine("GST (${gstPct}%)", "+${Formatters.rupee(gstAmt)}")
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Grand Total",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = DeepEmerald
                                    )
                                    Text(
                                        text = Formatters.rupee(grandTotal),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = DeepEmerald
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onCheckout,
                            colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("complete_bill_button")
                        ) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Complete Bill • ${Formatters.rupee(grandTotal)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Recent Bills History with 1-Tap WhatsApp Receipt
        item(key = "recent_bills_header") {
            SectionDividerTitle("Recent Counter Bills (${scopedBills.size})")
        }

        if (scopedBills.isEmpty()) {
            item(key = "no_bills") {
                Text(
                    text = "Completed bills will appear here for instant WhatsApp receipt re-sharing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(scopedBills, key = { it.id }) { bill ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = bill.billNumber,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
                                val badgeColors = when (bill.paymentMode) {
                                    PaymentMode.CASH.name -> SuccessGreenContainer to SuccessGreen
                                    PaymentMode.UPI.name -> MedicalTealLight to MedicalTeal
                                    else -> AmberAlertContainer to AmberAlert
                                }
                                StatusPill(
                                    text = bill.paymentMode,
                                    containerColor = badgeColors.first,
                                    contentColor = badgeColors.second
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${bill.customerName} • ${Formatters.dateTimeShort(bill.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = bill.storeName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.rupee(bill.grandTotal),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = DeepEmerald
                            )
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    ExportImportManager.shareViaWhatsApp(
                                        context = context,
                                        message = onBuildReceiptText(bill),
                                        phone = bill.customerPhone
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WhatsApp", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
