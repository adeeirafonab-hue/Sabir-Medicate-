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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.ExpirySeverity
import com.example.data.db.MedicineEntity
import com.example.data.db.StoreEntity
import com.example.ui.components.EmptyHealthcareState
import com.example.ui.components.MetricStatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StockTransferDialog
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
import java.util.Calendar

private enum class StockFilter(val label: String) {
    ALL("All Stock"),
    EXPIRY_30("≤30d / Expired"),
    EXPIRY_60("31–60d Alert"),
    LOW_STOCK("Order Soon")
}

@Composable
fun StockExpiryScreen(
    stores: List<StoreEntity>,
    selectedStoreId: Long,
    medicines: List<MedicineEntity>,
    onSaveMedicine: (
        id: Long, storeId: Long, name: String, salt: String, manufacturer: String,
        batchNo: String, expiryMillis: Long, qty: Int, lowThreshold: Int,
        purchaseRate: Double, mrp: Double, gstPercent: Double, rack: String
    ) -> Unit,
    onAdjustStock: (Long, Int) -> Unit,
    onDeleteMedicine: (MedicineEntity) -> Unit,
    onTransferStock: (sourceMedId: Long, targetStoreId: Long, qty: Int, notes: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(StockFilter.ALL) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMedicine by remember { mutableStateOf<MedicineEntity?>(null) }
    var transferMedicine by remember { mutableStateOf<MedicineEntity?>(null) }

    val storeMap = remember(stores) { stores.associateBy { it.id } }
    val scopedMeds = remember(medicines, selectedStoreId) {
        if (selectedStoreId == -1L) medicines else medicines.filter { it.storeId == selectedStoreId }
    }

    val redCount = remember(scopedMeds) {
        scopedMeds.count {
            val s = it.expirySeverity()
            s == ExpirySeverity.EXPIRED || s == ExpirySeverity.CRITICAL_30_DAYS
        }
    }
    val amberCount = remember(scopedMeds) {
        scopedMeds.count { it.expirySeverity() == ExpirySeverity.WARNING_60_DAYS }
    }
    val lowStockCount = remember(scopedMeds) { scopedMeds.count { it.isLowStock } }

    val filteredMeds = remember(scopedMeds, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        scopedMeds.filter { med ->
            val matchesSearch = q.isBlank() ||
                med.name.lowercase().contains(q) ||
                med.saltComposition.lowercase().contains(q) ||
                med.batchNo.lowercase().contains(q)
            val matchesFilter = when (activeFilter) {
                StockFilter.ALL -> true
                StockFilter.EXPIRY_30 -> {
                    val s = med.expirySeverity()
                    s == ExpirySeverity.EXPIRED || s == ExpirySeverity.CRITICAL_30_DAYS
                }
                StockFilter.EXPIRY_60 -> med.expirySeverity() == ExpirySeverity.WARNING_60_DAYS
                StockFilter.LOW_STOCK -> med.isLowStock
            }
            matchesSearch && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Stock & Expiry Radar",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${scopedMeds.size} SKUs • ${scopedMeds.sumOf { it.quantityStrips }} total strips",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                    modifier = Modifier.testTag("add_medicine_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Stock")
                }
            }
        }

        // Expiry & Low Stock Radar KPI Cards
        item(key = "radar_kpis") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricStatCard(
                    label = "≤30d / Expired",
                    value = "$redCount",
                    subtitle = "Urgent Return",
                    accentColor = ClinicalRed,
                    icon = Icons.Filled.Warning,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = "31–60d Watch",
                    value = "$amberCount",
                    subtitle = "Amber Alert",
                    accentColor = AmberAlert,
                    icon = Icons.Filled.Medication,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = "Order Soon",
                    value = "$lowStockCount",
                    subtitle = "Low Stock",
                    accentColor = MedicalTeal,
                    icon = Icons.Filled.Inventory2,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Search
        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search brand, salt composition, or batch...") },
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
                modifier = Modifier.fillMaxWidth().testTag("stock_search_input")
            )
        }

        // Filter Chips
        item(key = "filter_chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StockFilter.entries) { filter ->
                    val count = when (filter) {
                        StockFilter.ALL -> scopedMeds.size
                        StockFilter.EXPIRY_30 -> redCount
                        StockFilter.EXPIRY_60 -> amberCount
                        StockFilter.LOW_STOCK -> lowStockCount
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text("${filter.label} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = when (filter) {
                                StockFilter.EXPIRY_30 -> ClinicalRed
                                StockFilter.EXPIRY_60 -> AmberAlert
                                else -> DeepEmerald
                            },
                            selectedLabelColor = PureWhite
                        ),
                        modifier = Modifier.testTag("stock_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (filteredMeds.isEmpty()) {
            item(key = "empty_meds") {
                EmptyHealthcareState(
                    icon = Icons.Filled.Inventory2,
                    title = if (scopedMeds.isEmpty()) "Stock Ledger is Empty" else "No Matching Medicines",
                    message = if (scopedMeds.isEmpty()) {
                        "Add medicines with Batch No., Purchase Rate, MRP, and Expiry to activate 30/60-day expiry alerts and profit tracking."
                    } else {
                        "No medicines match this filter or search query."
                    },
                    actionLabel = if (scopedMeds.isEmpty()) "Add First Medicine" else null,
                    onAction = if (scopedMeds.isEmpty()) { { showAddDialog = true } } else null
                )
            }
        } else {
            items(filteredMeds, key = { it.id }) { med ->
                val severity = med.expirySeverity()
                val daysLeft = Formatters.daysUntil(med.expiryDateMillis)
                val marginPct = SafeMath.profitMarginPercent(med.purchaseRate, med.mrp)
                val branchName = storeMap[med.storeId]?.name ?: "Main Branch"

                val borderCol = when (severity) {
                    ExpirySeverity.EXPIRED, ExpirySeverity.CRITICAL_30_DAYS -> ClinicalRed.copy(alpha = 0.7f)
                    ExpirySeverity.WARNING_60_DAYS -> AmberAlert.copy(alpha = 0.7f)
                    ExpirySeverity.SAFE -> MaterialTheme.colorScheme.outlineVariant
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(if (severity != ExpirySeverity.SAFE) 1.5.dp else 1.dp, borderCol),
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
                                Text(
                                    text = med.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (med.saltComposition.isNotBlank()) {
                                    Text(
                                        text = med.saltComposition,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MedicalTeal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "$branchName • Batch ${med.batchNo.ifBlank { "—" }}${if (med.rackLocation.isNotBlank()) " • Rack ${med.rackLocation}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { editingMedicine = med },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit medicine", tint = MedicalTeal, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteMedicine(med) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete medicine", tint = ClinicalRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Alert Badges Row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val (expText, expBg, expFg) = when (severity) {
                                ExpirySeverity.EXPIRED -> Triple("EXPIRED (${Formatters.monthYear(med.expiryDateMillis)})", ClinicalRedContainer, ClinicalRed)
                                ExpirySeverity.CRITICAL_30_DAYS -> Triple("Exp in ${daysLeft}d (${Formatters.monthYear(med.expiryDateMillis)})", ClinicalRedContainer, ClinicalRed)
                                ExpirySeverity.WARNING_60_DAYS -> Triple("Exp in ${daysLeft}d (${Formatters.monthYear(med.expiryDateMillis)})", AmberAlertContainer, AmberAlert)
                                ExpirySeverity.SAFE -> Triple("Exp ${Formatters.monthYear(med.expiryDateMillis)}", SuccessGreenContainer, SuccessGreen)
                            }
                            StatusPill(text = expText, containerColor = expBg, contentColor = expFg)

                            if (med.isLowStock) {
                                StatusPill(
                                    text = "Order Soon",
                                    containerColor = ClinicalRedContainer,
                                    contentColor = ClinicalRed
                                )
                            }

                            StatusPill(
                                text = "Margin ${marginPct}%",
                                containerColor = DeepEmeraldLight,
                                contentColor = DeepEmerald
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))

                        // Rates + Stock Steppers + Transfer
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Buy: ${Formatters.rupee(med.purchaseRate)}  •  MRP: ${Formatters.rupee(med.mrp)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "GST: ${med.gstPercent}% • Alert ≤ ${med.lowStockThreshold} strips",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onAdjustStock(med.id, -1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease stock")
                                }
                                Text(
                                    text = "${med.quantityStrips}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = if (med.isLowStock) ClinicalRed else DeepEmerald,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = { onAdjustStock(med.id, 1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Restock +1")
                                }
                            }
                        }

                        if (stores.size >= 2 && med.quantityStrips > 0) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { transferMedicine = med },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Transfer Strips to Another Branch", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingMedicine != null) {
        MedicineEditDialog(
            stores = stores,
            defaultStoreId = if (selectedStoreId != -1L) selectedStoreId else stores.firstOrNull()?.id ?: 1L,
            initial = editingMedicine,
            onSave = onSaveMedicine,
            onDismiss = {
                showAddDialog = false
                editingMedicine = null
            }
        )
    }

    if (transferMedicine != null) {
        StockTransferDialog(
            stores = stores,
            medicines = medicines,
            preselectedMedicine = transferMedicine,
            onTransfer = onTransferStock,
            onDismiss = { transferMedicine = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicineEditDialog(
    stores: List<StoreEntity>,
    defaultStoreId: Long,
    initial: MedicineEntity?,
    onSave: (
        id: Long, storeId: Long, name: String, salt: String, manufacturer: String,
        batchNo: String, expiryMillis: Long, qty: Int, lowThreshold: Int,
        purchaseRate: Double, mrp: Double, gstPercent: Double, rack: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedStoreId by remember { mutableStateOf(initial?.storeId ?: defaultStoreId) }
    var storeMenuExpanded by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var salt by remember { mutableStateOf(initial?.saltComposition ?: "") }
    var manufacturer by remember { mutableStateOf(initial?.manufacturer ?: "") }
    var batchNo by remember { mutableStateOf(initial?.batchNo ?: "") }

    val defaultExpStr = remember(initial) {
        val millis = initial?.expiryDateMillis ?: Calendar.getInstance().apply {
            add(Calendar.MONTH, 12)
        }.timeInMillis
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        "%02d/%04d".format(cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR))
    }
    var expiryText by remember { mutableStateOf(defaultExpStr) }
    var qtyText by remember { mutableStateOf((initial?.quantityStrips ?: 20).toString()) }
    var lowThresholdText by remember { mutableStateOf((initial?.lowStockThreshold ?: 10).toString()) }
    var purchaseRateText by remember { mutableStateOf(initial?.purchaseRate?.toString() ?: "") }
    var mrpText by remember { mutableStateOf(initial?.mrp?.toString() ?: "") }
    var gstText by remember { mutableStateOf((initial?.gstPercent ?: 12.0).toString()) }
    var rack by remember { mutableStateOf(initial?.rackLocation ?: "") }

    val parsedBuy = SafeMath.parseDouble(purchaseRateText, 0.0)
    val parsedMrp = SafeMath.parseDouble(mrpText, 0.0)
    val previewMargin = SafeMath.profitMarginPercent(parsedBuy, parsedMrp)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Medicine to Stock" else "Edit Medicine") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (stores.size > 1) {
                    ExposedDropdownMenuBox(
                        expanded = storeMenuExpanded,
                        onExpandedChange = { storeMenuExpanded = it }
                    ) {
                        val curStore = stores.firstOrNull { it.id == selectedStoreId }
                        OutlinedTextField(
                            value = curStore?.name ?: "Select Branch",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Branch") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(storeMenuExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = storeMenuExpanded,
                            onDismissRequest = { storeMenuExpanded = false }
                        ) {
                            stores.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.name) },
                                    onClick = {
                                        selectedStoreId = st.id
                                        storeMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Medicine Brand Name *") },
                    placeholder = { Text("e.g. Dolo 650, Augmentin 625") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("med_name_input")
                )
                OutlinedTextField(
                    value = salt,
                    onValueChange = { salt = it },
                    label = { Text("Salt Composition") },
                    placeholder = { Text("e.g. Paracetamol 650mg") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = batchNo,
                        onValueChange = { batchNo = it },
                        label = { Text("Batch No.") },
                        placeholder = { Text("B2604A") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = expiryText,
                        onValueChange = { expiryText = it },
                        label = { Text("Expiry (MM/YYYY)") },
                        placeholder = { Text("08/2027") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchaseRateText,
                        onValueChange = { purchaseRateText = it },
                        label = { Text("Purchase ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { mrpText = it },
                        label = { Text("MRP / Sell ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (parsedBuy > 0.0 && parsedMrp > 0.0) {
                    Text(
                        text = "Calculated Profit Margin: ${previewMargin}% (${Formatters.rupee(parsedMrp - parsedBuy)} / strip)",
                        style = MaterialTheme.typography.labelMedium,
                        color = DeepEmerald
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { c -> c.isDigit() } },
                        label = { Text("Strips in Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lowThresholdText,
                        onValueChange = { lowThresholdText = it.filter { c -> c.isDigit() } },
                        label = { Text("Low Alert At") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = gstText,
                        onValueChange = { gstText = it },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rack,
                        onValueChange = { rack = it },
                        label = { Text("Rack / Shelf") },
                        placeholder = { Text("A-3") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = manufacturer,
                    onValueChange = { manufacturer = it },
                    label = { Text("Manufacturer / Company") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val expiryMillis = Formatters.parseMonthYearOrDate(expiryText)
                        ?: Calendar.getInstance().apply { add(Calendar.MONTH, 12) }.timeInMillis
                    onSave(
                        initial?.id ?: 0L,
                        selectedStoreId,
                        name,
                        salt,
                        manufacturer,
                        batchNo,
                        expiryMillis,
                        SafeMath.parseInt(qtyText, 0),
                        SafeMath.parseInt(lowThresholdText, 10, min = 1),
                        SafeMath.parseDouble(purchaseRateText, 0.0),
                        SafeMath.parseDouble(mrpText, 0.0),
                        SafeMath.parseDouble(gstText, 12.0, 0.0, 28.0),
                        rack
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_medicine_button")
            ) {
                Text("Save Stock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
