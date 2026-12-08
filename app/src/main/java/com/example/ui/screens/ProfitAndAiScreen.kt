package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ai.PrescriptionDecodeResult
import com.example.data.ai.SaltSubstituteResult
import com.example.data.db.BillEntity
import com.example.data.db.ExpenseEntity
import com.example.data.db.PaymentMode
import com.example.data.db.StoreEntity
import com.example.data.db.WholesalerDueEntity
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SectionDividerTitle
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertContainer
import com.example.ui.theme.ClinicalRed
import com.example.ui.theme.ClinicalRedContainer
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.DeepEmeraldLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.MedicalTealLight
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.AiTaskState
import com.example.util.Formatters
import com.example.util.SafeMath
import java.util.Calendar

@Composable
fun ProfitAndAiScreen(
    stores: List<StoreEntity>,
    selectedStoreId: Long,
    bills: List<BillEntity>,
    expenses: List<ExpenseEntity>,
    wholesalerDues: List<WholesalerDueEntity>,
    prescriptionState: AiTaskState<PrescriptionDecodeResult>,
    substituteState: AiTaskState<SaltSubstituteResult>,
    onAddExpense: (storeId: Long, title: String, category: String, amount: Double, notes: String) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    onAddWholesalerDue: (storeId: Long, name: String, phone: String, invoice: String, total: Double, paid: Double, dueDateMillis: Long, notes: String) -> Unit,
    onRecordWholesalerPayment: (WholesalerDueEntity, Double) -> Unit,
    onDeleteWholesalerDue: (WholesalerDueEntity) -> Unit,
    onDecodePrescription: (Bitmap) -> Unit,
    onClearPrescription: () -> Unit,
    onSearchSubstitutes: (String) -> Unit
) {
    var selectedSegment by remember { mutableIntStateOf(0) } // 0 = Profit Report, 1 = AI Assistant

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = selectedSegment == 0,
                onClick = { selectedSegment = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = { Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("segment_profit_report")
            ) {
                Text("Profit Report")
            }
            SegmentedButton(
                selected = selectedSegment == 1,
                onClick = { selectedSegment = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("segment_ai_assistant")
            ) {
                Text("AI Assistant")
            }
        }

        if (selectedSegment == 0) {
            ProfitDashboardContent(
                stores = stores,
                selectedStoreId = selectedStoreId,
                bills = bills,
                expenses = expenses,
                wholesalerDues = wholesalerDues,
                onAddExpense = onAddExpense,
                onDeleteExpense = onDeleteExpense,
                onAddWholesalerDue = onAddWholesalerDue,
                onRecordWholesalerPayment = onRecordWholesalerPayment,
                onDeleteWholesalerDue = onDeleteWholesalerDue
            )
        } else {
            AiPharmacyAssistantContent(
                prescriptionState = prescriptionState,
                substituteState = substituteState,
                onDecodePrescription = onDecodePrescription,
                onClearPrescription = onClearPrescription,
                onSearchSubstitutes = onSearchSubstitutes
            )
        }
    }
}

@Composable
private fun ProfitDashboardContent(
    stores: List<StoreEntity>,
    selectedStoreId: Long,
    bills: List<BillEntity>,
    expenses: List<ExpenseEntity>,
    wholesalerDues: List<WholesalerDueEntity>,
    onAddExpense: (storeId: Long, title: String, category: String, amount: Double, notes: String) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    onAddWholesalerDue: (storeId: Long, name: String, phone: String, invoice: String, total: Double, paid: Double, dueDateMillis: Long, notes: String) -> Unit,
    onRecordWholesalerPayment: (WholesalerDueEntity, Double) -> Unit,
    onDeleteWholesalerDue: (WholesalerDueEntity) -> Unit
) {
    var showAddExpense by remember { mutableStateOf(false) }
    var showAddWholesaler by remember { mutableStateOf(false) }
    var payingDue by remember { mutableStateOf<WholesalerDueEntity?>(null) }

    val startToday = remember { Formatters.startOfTodayMillis() }
    val defaultStoreId = if (selectedStoreId != -1L) selectedStoreId else stores.firstOrNull()?.id ?: 1L

    val scopedTodayBills = remember(bills, selectedStoreId) {
        bills.filter { (selectedStoreId == -1L || it.storeId == selectedStoreId) && it.createdAt >= startToday }
    }
    val scopedExpenses = remember(expenses, selectedStoreId) {
        expenses.filter { selectedStoreId == -1L || it.storeId == selectedStoreId }
    }
    val todayExpenses = remember(scopedExpenses) {
        scopedExpenses.filter { it.createdAt >= startToday }
    }
    val scopedDues = remember(wholesalerDues, selectedStoreId) {
        wholesalerDues.filter { selectedStoreId == -1L || it.storeId == selectedStoreId }
    }

    val todayTotalSale = scopedTodayBills.sumOf { it.grandTotal }
    val todayCash = scopedTodayBills.filter { it.paymentMode == PaymentMode.CASH.name }.sumOf { it.grandTotal }
    val todayUpi = scopedTodayBills.filter { it.paymentMode == PaymentMode.UPI.name }.sumOf { it.grandTotal }
    val todayUdhaar = scopedTodayBills.filter { it.paymentMode == PaymentMode.UDHAAR.name }.sumOf { it.grandTotal }
    val todayGrossProfit = scopedTodayBills.sumOf { it.totalProfit }
    val todayExpenseSum = todayExpenses.sumOf { it.amount }
    val todayNetProfit = SafeMath.round2(todayGrossProfit - todayExpenseSum)
    val totalWholesalerPending = scopedDues.sumOf { it.pendingAmount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Net Profit Hero Card
        item(key = "net_profit_hero") {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepEmeraldDark),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Today's Estimated Net Profit",
                        style = MaterialTheme.typography.titleSmall,
                        color = DeepEmeraldLight
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = Formatters.rupee(todayNetProfit),
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Today's Sale: ${Formatters.rupee(todayTotalSale)} (${scopedTodayBills.size} bills) • Expenses: ${Formatters.rupee(todayExpenseSum)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepEmeraldLight
                    )
                }
            }
        }

        // KPI Row
        item(key = "kpi_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricStatCard(
                    label = "Today's Sale",
                    value = Formatters.rupee(todayTotalSale),
                    subtitle = "${scopedTodayBills.size} bills today",
                    accentColor = DeepEmerald,
                    icon = Icons.Filled.CurrencyRupee,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = "Wholesaler Dues",
                    value = Formatters.rupee(totalWholesalerPending),
                    subtitle = "${scopedDues.count { it.pendingAmount > 0 }} pending bills",
                    accentColor = ClinicalRed,
                    icon = Icons.Filled.LocalShipping,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Cash vs UPI vs Udhaar Split Card
        item(key = "payment_split_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Today's Payment Split (Cash vs UPI vs Udhaar)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val totalDiv = if (todayTotalSale > 0.0) todayTotalSale else 1.0
                    SplitBarRow("Cash Counter", todayCash, (todayCash / totalDiv).toFloat(), DeepEmerald)
                    SplitBarRow("UPI / Online", todayUpi, (todayUpi / totalDiv).toFloat(), MedicalTeal)
                    SplitBarRow("Udhaar / Credit", todayUdhaar, (todayUdhaar / totalDiv).toFloat(), AmberAlert)
                }
            }
        }

        // Store Expenses Section
        item(key = "expenses_header") {
            SectionDividerTitle(
                title = "Store Expenses (${scopedExpenses.size})",
                trailing = {
                    Button(
                        onClick = { showAddExpense = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("add_expense_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log Expense", style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
        }

        if (scopedExpenses.isEmpty()) {
            item(key = "no_expenses") {
                Text(
                    text = "Log daily rent, electricity, staff, or counter expenses here to track exact net profit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(scopedExpenses.take(10), key = { "exp_${it.id}" }) { exp ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Receipt, contentDescription = null, tint = AmberAlert)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${exp.category} • ${Formatters.dateShort(exp.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "-${Formatters.rupee(exp.amount)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ClinicalRed,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { onDeleteExpense(exp) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete expense", tint = ClinicalRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Wholesaler / Distributor Pending Bills Section
        item(key = "wholesaler_header") {
            SectionDividerTitle(
                title = "Wholesaler / Distributor Bills (${scopedDues.size})",
                trailing = {
                    OutlinedButton(
                        onClick = { showAddWholesaler = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("add_wholesaler_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Bill", style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
        }

        if (scopedDues.isEmpty()) {
            item(key = "no_wholesalers") {
                Text(
                    text = "Track distributor invoices, due dates, and partial payments cleanly here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(scopedDues, key = { "due_${it.id}" }) { due ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                Text(due.wholesalerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Inv: ${due.invoiceNo.ifBlank { "—" }} • Due: ${Formatters.dateShort(due.dueDateMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.rupee(due.pendingAmount),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (due.pendingAmount > 0.0) ClinicalRed else SuccessGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "of ${Formatters.rupee(due.totalAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (due.pendingAmount > 0.0) {
                                Button(
                                    onClick = { payingDue = due },
                                    colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Record Payment", style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                StatusPill("Paid in Full", SuccessGreenContainer, SuccessGreen)
                            }
                            IconButton(onClick = { onDeleteWholesalerDue(due) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete bill", tint = ClinicalRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddExpense) {
        AddExpenseDialog(
            storeId = defaultStoreId,
            onSave = { title, cat, amt, notes ->
                onAddExpense(defaultStoreId, title, cat, amt, notes)
                showAddExpense = false
            },
            onDismiss = { showAddExpense = false }
        )
    }

    if (showAddWholesaler) {
        AddWholesalerDueDialog(
            onSave = { name, phone, inv, total, paid, dueMillis, notes ->
                onAddWholesalerDue(defaultStoreId, name, phone, inv, total, paid, dueMillis, notes)
                showAddWholesaler = false
            },
            onDismiss = { showAddWholesaler = false }
        )
    }

    payingDue?.let { due ->
        var payText by remember { mutableStateOf(due.pendingAmount.toString()) }
        AlertDialog(
            onDismissRequest = { payingDue = null },
            title = { Text("Pay ${due.wholesalerName}") },
            text = {
                OutlinedTextField(
                    value = payText,
                    onValueChange = { payText = it },
                    label = { Text("Payment Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRecordWholesalerPayment(due, SafeMath.parseDouble(payText, 0.0))
                    payingDue = null
                }) { Text("Save Payment") }
            },
            dismissButton = {
                TextButton(onClick = { payingDue = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SplitBarRow(
    label: String,
    amount: Double,
    progress: Float,
    color: androidx.compose.ui.graphics.Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                Formatters.rupee(amount),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = color.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPharmacyAssistantContent(
    prescriptionState: AiTaskState<PrescriptionDecodeResult>,
    substituteState: AiTaskState<SaltSubstituteResult>,
    onDecodePrescription: (Bitmap) -> Unit,
    onClearPrescription: () -> Unit,
    onSearchSubstitutes: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var brandQuery by remember { mutableStateOf("") }

    val prescriptionPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()?.let { bmp ->
                selectedBitmap = bmp
                onDecodePrescription(bmp)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Card 1: Handwritten Prescription Photo Decoder
        item(key = "rx_decoder_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.5.dp, DeepEmerald.copy(alpha = 0.4f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = null, tint = DeepEmerald)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "AI Prescription Decoder",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Decode handwritten doctor prescriptions from a photo using Gemini AI",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    selectedBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Selected prescription photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                prescriptionPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                            modifier = Modifier.weight(1f).testTag("pick_prescription_photo")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (selectedBitmap == null) "Pick Prescription Photo" else "Pick Another Photo")
                        }
                        if (selectedBitmap != null) {
                            OutlinedButton(onClick = {
                                selectedBitmap = null
                                onClearPrescription()
                            }) {
                                Text("Clear")
                            }
                        }
                    }

                    when (prescriptionState) {
                        AiTaskState.Idle -> Unit
                        AiTaskState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 6.dp)
                            ) {
                                CircularProgressIndicator(color = DeepEmerald, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                                Text("Decoding handwriting & checking your stock...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is AiTaskState.Error -> {
                            Surface(
                                color = ClinicalRedContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = prescriptionState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ClinicalRed,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is AiTaskState.Success -> {
                            val res = prescriptionState.data
                            HorizontalDivider()
                            Text(
                                text = "Doctor / Clinic: ${res.doctorOrClinic}",
                                style = MaterialTheme.typography.labelLarge,
                                color = DeepEmerald
                            )
                            Text(res.patientSummary, style = MaterialTheme.typography.bodySmall)
                            res.medicines.forEach { item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(item.prescribedName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (item.genericSalt.isNotBlank()) {
                                            Text("Salt: ${item.genericSalt}", style = MaterialTheme.typography.bodySmall, color = MedicalTeal)
                                        }
                                        Text(
                                            "Dosage: ${item.dosage} • ${item.frequency} • ${item.duration}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (item.pharmacistNote.isNotBlank()) {
                                            Text("Note: ${item.pharmacistNote}", style = MaterialTheme.typography.labelSmall, color = AmberAlert)
                                        }
                                        if (item.matchingInStock.isNotEmpty()) {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                item.matchingInStock.forEach { m ->
                                                    StatusPill(
                                                        text = "In Stock: ${m.name} (${m.quantityStrips})",
                                                        containerColor = SuccessGreenContainer,
                                                        contentColor = SuccessGreen
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (res.safetyWarnings.isNotEmpty()) {
                                Surface(
                                    color = AmberAlertContainer,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberAlert, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Pharmacist Verification Warnings", style = MaterialTheme.typography.labelLarge, color = AmberAlert)
                                        }
                                        res.safetyWarnings.forEach { w ->
                                            Text("• $w", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 2: Same-Salt Substitute Lookup
        item(key = "salt_lookup_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.5.dp, MedicalTeal.copy(alpha = 0.45f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Medication, contentDescription = null, tint = MedicalTeal)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Same-Salt Substitute Lookup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Find exact generic salt & Indian substitute brands when a brand is out of stock",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = brandQuery,
                        onValueChange = { brandQuery = it },
                        label = { Text("Enter Brand or Molecule Name") },
                        placeholder = { Text("e.g. Augmentin 625, Pan-D, Azithral 500") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MedicalTeal) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("salt_lookup_input")
                    )

                    Button(
                        onClick = { onSearchSubstitutes(brandQuery) },
                        enabled = brandQuery.isNotBlank() && substituteState !is AiTaskState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                        modifier = Modifier.fillMaxWidth().testTag("salt_lookup_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Find Same-Salt Substitutes")
                    }

                    when (substituteState) {
                        AiTaskState.Idle -> Unit
                        AiTaskState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = MedicalTeal, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                                Text("Looking up generic salt & checking store stock...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is AiTaskState.Error -> {
                            Surface(color = ClinicalRedContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = substituteState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ClinicalRed,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is AiTaskState.Success -> {
                            val res = substituteState.data
                            HorizontalDivider()
                            Text(
                                text = "Exact Generic Salt",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = res.genericSalt,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DeepEmerald
                            )
                            Text(
                                text = "${res.therapeuticClass} • Strengths: ${res.commonStrengths}",
                                style = MaterialTheme.typography.bodySmall
                            )

                            if (res.inStockMatches.isNotEmpty()) {
                                Surface(
                                    color = SuccessGreenContainer,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Available in Your Store Right Now:",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = DeepEmerald
                                        )
                                        res.inStockMatches.forEach { m ->
                                            Text(
                                                text = "• ${m.name} (${m.quantityStrips} strips • ${Formatters.rupee(m.mrp)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            Text("Equivalent Indian Market Brands:", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                res.marketSubstitutes.forEach { sub ->
                                    StatusPill(
                                        text = sub,
                                        containerColor = MedicalTealLight,
                                        contentColor = MedicalTeal
                                    )
                                }
                            }

                            Surface(
                                color = AmberAlertContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Pharmacist Note: ${res.pharmacistAdvice}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddExpenseDialog(
    storeId: Long,
    onSave: (title: String, category: String, amount: Double, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val categories = listOf("Rent", "Electricity", "Staff", "Supplies", "Transport", "Other")
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Supplies") }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Store Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Expense Title *") },
                    placeholder = { Text("e.g. Monthly Electricity Bill") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(3).forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepEmerald,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.drop(3).forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepEmerald,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amt = SafeMath.parseDouble(amountText, 0.0)
            Button(
                onClick = { onSave(title, selectedCategory, amt, notes) },
                enabled = title.isNotBlank() && amt > 0.0
            ) { Text("Save Expense") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddWholesalerDueDialog(
    onSave: (name: String, phone: String, invoice: String, total: Double, paid: Double, dueDateMillis: Long, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var invoice by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    var paidText by remember { mutableStateOf("0") }
    var dueDateText by remember {
        mutableStateOf(
            Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 15) }.let {
                "%02d/%02d/%04d".format(it.get(Calendar.DAY_OF_MONTH), it.get(Calendar.MONTH) + 1, it.get(Calendar.YEAR))
            }
        )
    }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Wholesaler / Distributor Bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Wholesaler / Distributor Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = invoice,
                    onValueChange = { invoice = it },
                    label = { Text("Invoice Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = totalText,
                        onValueChange = { totalText = it },
                        label = { Text("Bill Total ₹ *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = { Text("Paid Now ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = dueDateText,
                    onValueChange = { dueDateText = it },
                    label = { Text("Due Date (DD/MM/YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Distributor Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val total = SafeMath.parseDouble(totalText, 0.0)
            Button(
                onClick = {
                    val dueMillis = Formatters.parseMonthYearOrDate(dueDateText)
                        ?: Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 15) }.timeInMillis
                    onSave(name, phone, invoice, total, SafeMath.parseDouble(paidText, 0.0), dueMillis, notes)
                },
                enabled = name.isNotBlank() && total > 0.0
            ) { Text("Save Bill") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
