package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.prefs.OwnerSettings
import com.example.data.sync.AppsScriptSyncService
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
import com.example.util.Formatters

@Composable
fun AdminSettingsScreen(
    settings: OwnerSettings,
    isAdminUnlocked: Boolean,
    isSyncing: Boolean,
    onVerifyAdminPin: (String) -> Boolean,
    onSaveCloudConfig: (email: String, scriptUrl: String, autoSync: Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onRestoreFromSheets: () -> Unit,
    onExportJson: () -> Unit,
    onExportExcelCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onRestoreJsonUri: (Uri) -> Unit,
    onChangePin: (currentPin: String, newPin: String) -> Boolean,
    onTogglePinLock: (Boolean) -> Unit,
    onSafeCacheRepair: () -> Unit,
    onFactoryReset: () -> Unit,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copiedSnippet by remember { mutableStateOf(false) }

    var emailInput by remember(settings.ownerEmail) { mutableStateOf(settings.ownerEmail) }
    var scriptUrlInput by remember(settings.appsScriptUrl) { mutableStateOf(settings.appsScriptUrl) }
    var autoSyncToggle by remember(settings.autoSyncAfterBill) { mutableStateOf(settings.autoSyncAfterBill) }

    var currentPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    var showFactoryResetConfirm by remember { mutableStateOf(false) }

    val jsonPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreJsonUri(uri)
    }

    // Protected Admin Gate
    if (!isAdminUnlocked) {
        var gatePin by remember { mutableStateOf("") }
        var gateError by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Protected Admin Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.5.dp, DeepEmerald.copy(alpha = 0.4f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = DeepEmerald, modifier = Modifier.size(44.dp))
                    Text("Owner PIN Required", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Enter your 4-digit Owner PIN to access Gmail Cloud Sync, Backup/Restore, PIN Change, and Safe Recovery Mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = gatePin,
                        onValueChange = {
                            gatePin = it.filter { c -> c.isDigit() }.take(4)
                            gateError = false
                        },
                        label = { Text("4-Digit Owner PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        isError = gateError,
                        modifier = Modifier.fillMaxWidth().testTag("admin_gate_pin_input")
                    )
                    if (gateError) {
                        Text("Incorrect Owner PIN.", style = MaterialTheme.typography.bodySmall, color = ClinicalRed)
                    }
                    Button(
                        onClick = {
                            if (!onVerifyAdminPin(gatePin)) {
                                gateError = true
                                gatePin = ""
                            }
                        },
                        enabled = gatePin.length == 4,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                        modifier = Modifier.fillMaxWidth().testTag("unlock_admin_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock Admin Panel")
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "admin_top") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Protected Admin Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Zero-Firebase Gmail Sync, Export/Restore & Safe Recovery",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 1. FREE GMAIL & GOOGLE SHEETS CLOUD SYNC (NO FIREBASE)
        item(key = "gmail_cloud_sync") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.5.dp, MedicalTeal.copy(alpha = 0.45f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gmail Cloud Sync (No Firebase)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Last sync: ${Formatters.dateTimeShort(settings.lastSyncTimeMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill("100% FREE", MedicalTealLight, MedicalTeal)
                    }

                    Text(
                        text = "Status: ${settings.lastSyncStatus}",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepEmerald
                    )

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Owner Gmail Address (for daily summaries & OTP)") },
                        placeholder = { Text("owner@gmail.com") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sync_owner_email_input")
                    )

                    OutlinedTextField(
                        value = scriptUrlInput,
                        onValueChange = { scriptUrlInput = it },
                        label = { Text("Google Apps Script Web App URL") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sync_script_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Backup After Each Bill", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Silently appends snapshot to Google Sheet", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = autoSyncToggle, onCheckedChange = { autoSyncToggle = it })
                    }

                    Button(
                        onClick = { onSaveCloudConfig(emailInput, scriptUrlInput, autoSyncToggle) },
                        colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                        modifier = Modifier.fillMaxWidth().testTag("save_cloud_sync_button")
                    ) {
                        Text("Save Gmail Sync Settings")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                            modifier = Modifier.weight(1f).testTag("sync_now_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Backup Now", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onRestoreFromSheets,
                            enabled = !isSyncing,
                            modifier = Modifier.weight(1f).testTag("restore_cloud_button")
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cloud Restore", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    HorizontalDivider()

                    // 3-Minute Setup Steps + Copyable Apps Script Snippet
                    Text("3-Minute Free Setup Guide:", style = MaterialTheme.typography.labelLarge, color = DeepEmerald)
                    Text(
                        text = "1. Open Google Drive and create a Google Sheet named Sabir_Medicate_Backup.\n" +
                            "2. Click Extensions → Apps Script, paste the code below, and click Deploy → New Deployment → Web App (Execute as: Me, Who has access: Anyone).\n" +
                            "3. Copy the Web App URL and paste it above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = AppsScriptSyncService.GOOGLE_APPS_SCRIPT_SNIPPET,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(AppsScriptSyncService.GOOGLE_APPS_SCRIPT_SNIPPET))
                            copiedSnippet = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("copy_apps_script_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (copiedSnippet) "Copied Google Apps Script!" else "Copy Built-In Google Apps Script")
                    }
                }
            }
        }

        // 2. ONE-CLICK JSON / EXCEL / PDF EXPORT & RESTORE
        item(key = "export_restore_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("One-Click Export & Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Save or share complete offline snapshots in JSON, Excel-compatible CSV, or branded PDF business reports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onExportJson,
                            modifier = Modifier.weight(1f).testTag("export_json_button")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onExportExcelCsv,
                            modifier = Modifier.weight(1f).testTag("export_excel_button")
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onExportPdf,
                            modifier = Modifier.weight(1f).testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = { jsonPicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepEmerald),
                        modifier = Modifier.fillMaxWidth().testTag("restore_json_file_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Restore Database from JSON Backup File")
                    }
                }
            }
        }

        // 3. OWNER PIN & SECURITY
        item(key = "pin_security_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Owner PIN Security", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Require 4-Digit Owner PIN on Launch", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.isPinLockEnabled, onCheckedChange = onTogglePinLock)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = currentPinInput,
                            onValueChange = { currentPinInput = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Current PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newPinInput,
                            onValueChange = { newPinInput = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("New 4-Digit PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            if (onChangePin(currentPinInput, newPinInput)) {
                                currentPinInput = ""
                                newPinInput = ""
                            }
                        },
                        enabled = currentPinInput.length == 4 && newPinInput.length == 4,
                        modifier = Modifier.fillMaxWidth().testTag("change_pin_button")
                    ) {
                        Text("Update Owner PIN")
                    }
                }
            }
        }

        // 4. SAFE RECOVERY MODE
        item(key = "safe_recovery_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = AmberAlertContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, AmberAlert),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Healing, contentDescription = null, tint = AmberAlert)
                        Spacer(Modifier.width(8.dp))
                        Text("Safe Recovery Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Use Safe Recovery if drafts ever freeze or if you want a fresh reset after exporting a backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = onSafeCacheRepair,
                        modifier = Modifier.fillMaxWidth().testTag("safe_cache_repair_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Auto-Saved Drafts & Repair State")
                    }
                    Button(
                        onClick = { showFactoryResetConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ClinicalRed),
                        modifier = Modifier.fillMaxWidth().testTag("factory_reset_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reset Local Storage (Factory Clean)")
                    }
                }
            }
        }
    }

    if (showFactoryResetConfirm) {
        AlertDialog(
            onDismissRequest = { showFactoryResetConfirm = false },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = ClinicalRed) },
            title = { Text("Confirm Safe Storage Reset?") },
            text = {
                Text(
                    "This clears all local medicines, bills, Udhaar accounts, and expenses on this device and restores a fresh Main Branch (Challyan). Export a JSON backup first if you need your records!"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFactoryReset()
                        showFactoryResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ClinicalRed)
                ) {
                    Text("Yes, Reset Storage")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFactoryResetConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
