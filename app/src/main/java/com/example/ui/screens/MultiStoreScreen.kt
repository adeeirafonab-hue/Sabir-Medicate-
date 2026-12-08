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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.MedicineEntity
import com.example.data.db.StockTransferEntity
import com.example.data.db.StoreEntity
import com.example.ui.components.SectionDividerTitle
import com.example.ui.components.StatusPill
import com.example.ui.components.StockTransferDialog
import com.example.ui.components.StoreEditDialog
import com.example.ui.theme.ClinicalRed
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.MedicalTealLight
import com.example.util.Formatters

@Composable
fun MultiStoreScreen(
    stores: List<StoreEntity>,
    medicines: List<MedicineEntity>,
    transfers: List<StockTransferEntity>,
    onSaveStore: (id: Long, name: String, address: String, manager: String, phone: String, dl: String, gstin: String, isMain: Boolean) -> Unit,
    onDeleteStore: (StoreEntity) -> Unit,
    onTransferStock: (sourceMedId: Long, targetStoreId: Long, qty: Int, notes: String) -> Unit,
    onBack: () -> Unit
) {
    var editingStore by remember { mutableStateOf<StoreEntity?>(null) }
    var showAddStoreDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Multi-Store & Transfers",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${stores.size} active Sabir Medicate branch(es)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "action_buttons") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { showAddStoreDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                    modifier = Modifier.weight(1f).testTag("multistore_add_branch")
                ) {
                    Icon(Icons.Filled.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Branch")
                }
                OutlinedButton(
                    onClick = { showTransferDialog = true },
                    modifier = Modifier.weight(1f).testTag("multistore_transfer_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Transfer Stock")
                }
            }
        }

        item(key = "branches_section") {
            SectionDividerTitle("Pharmacy Branches (${stores.size})")
        }

        items(stores, key = { it.id }) { store ->
            val skuCount = medicines.count { it.storeId == store.id }
            val totalStrips = medicines.filter { it.storeId == store.id }.sumOf { it.quantityStrips }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(
                    width = if (store.isMainBranch) 1.5.dp else 1.dp,
                    color = if (store.isMainBranch) DeepEmerald else MaterialTheme.colorScheme.outlineVariant
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Store, contentDescription = null, tint = DeepEmerald, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = store.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            StatusPill(
                                text = if (store.isMainBranch) "MAIN BRANCH • CHALLYAN HQ" else "BRANCH STORE",
                                containerColor = if (store.isMainBranch) DeepEmeraldLight else MedicalTealLight,
                                contentColor = if (store.isMainBranch) DeepEmerald else MedicalTeal
                            )
                        }
                        Row {
                            IconButton(onClick = { editingStore = store }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit branch", tint = MedicalTeal)
                            }
                            if (!store.isMainBranch) {
                                IconButton(onClick = { onDeleteStore(store) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete branch", tint = ClinicalRed)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    BranchDetailLine("Location", store.address.ifBlank { "Challyan" })
                    BranchDetailLine("Manager", store.managerName.ifBlank { "—" })
                    BranchDetailLine("Phone", store.phone.ifBlank { "—" })
                    BranchDetailLine("Drug License", store.drugLicenseNo.ifBlank { "Not entered" }, mono = true)
                    BranchDetailLine("GSTIN", store.gstin.ifBlank { "Not entered" }, mono = true)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Inventory: $skuCount medicines ($totalStrips strips in stock)",
                        style = MaterialTheme.typography.labelMedium,
                        color = DeepEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item(key = "transfers_section") {
            SectionDividerTitle("Inter-Store Stock Transfer Logs (${transfers.size})")
        }

        if (transfers.isEmpty()) {
            item(key = "empty_transfers") {
                Text(
                    text = "No stock transfers logged yet. Use 'Transfer Stock' above to move strips between branches with automatic stock balancing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(transfers, key = { it.id }) { tx ->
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
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${tx.medicineName} (Batch ${tx.batchNo})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(
                                text = "${tx.quantityStrips} strips",
                                containerColor = MedicalTealLight,
                                contentColor = MedicalTeal
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${tx.fromStoreName}  →  ${tx.toStoreName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = DeepEmerald,
                            fontWeight = FontWeight.Medium
                        )
                        if (tx.notes.isNotBlank()) {
                            Text(
                                text = "Note: ${tx.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.dateTimeShort(tx.transferredAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showAddStoreDialog || editingStore != null) {
        StoreEditDialog(
            initialStore = editingStore,
            onSave = onSaveStore,
            onDismiss = {
                showAddStoreDialog = false
                editingStore = null
            }
        )
    }

    if (showTransferDialog) {
        StockTransferDialog(
            stores = stores,
            medicines = medicines,
            onTransfer = onTransferStock,
            onDismiss = { showTransferDialog = false }
        )
    }
}

@Composable
private fun BranchDetailLine(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
            } else {
                MaterialTheme.typography.bodySmall
            },
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
