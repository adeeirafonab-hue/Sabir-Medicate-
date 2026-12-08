package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.prefs.OwnerSettings
import com.example.ui.theme.ClinicalRed
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.DeepEmeraldLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftMintCanvas
import java.io.File

@Composable
fun OwnerLockScreen(
    settings: OwnerSettings,
    isSyncing: Boolean,
    otpSent: Boolean,
    onVerifyPin: (String) -> Boolean,
    onRequestGmailOtp: () -> Unit,
    onVerifyOtpAndResetPin: (otp: String, newPin: String) -> Boolean
) {
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showOtpDialog by remember { mutableStateOf(false) }

    fun appendDigit(digit: String) {
        if (enteredPin.length >= 4) return
        errorMessage = null
        val updated = enteredPin + digit
        enteredPin = updated
        if (updated.length == 4) {
            if (!onVerifyPin(updated)) {
                errorMessage = "Incorrect Owner PIN. Try again."
                enteredPin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepEmeraldDark, DeepEmerald, SoftMintCanvas),
                    startY = 0f,
                    endY = 900f
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Owner Circular Avatar with Verified Badge
            Box(contentAlignment = Alignment.BottomEnd) {
                val photoFile = settings.ownerPhotoPath.takeIf { it.isNotBlank() }?.let { File(it) }
                if (photoFile != null && photoFile.exists()) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = "Proprietor Fayaz Ahmad Mir",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape)
                            .border(3.dp, PureWhite, CircleShape)
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.owner_photo),
                        contentDescription = "Proprietor Fayaz Ahmad Mir",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape)
                            .border(3.dp, PureWhite, CircleShape)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(PureWhite)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(MedicalTeal),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = "Owner Verified",
                        tint = PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Sabir Medicate",
                style = MaterialTheme.typography.headlineLarge,
                color = PureWhite,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Owner-Only Pharmacy Portal • Challyan",
                style = MaterialTheme.typography.bodyMedium,
                color = DeepEmeraldLight
            )

            Spacer(Modifier.height(22.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = DeepEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Enter 4-Digit Owner PIN",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (settings.isUsingDefaultPin) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Initial Default PIN: 1234 (Change anytime in Admin Settings)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // PIN Dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(4) { index ->
                            val filled = index < enteredPin.length
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) DeepEmerald else MaterialTheme.colorScheme.outlineVariant)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (filled) DeepEmerald else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }

                    AnimatedVisibility(visible = errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = ClinicalRed,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    // Numeric Keypad
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("CLR", "0", "DEL")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        rows.forEach { row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row.forEach { key ->
                                    Surface(
                                        shape = CircleShape,
                                        color = when (key) {
                                            "CLR", "DEL" -> MaterialTheme.colorScheme.surfaceVariant
                                            else -> MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(58.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                when (key) {
                                                    "CLR" -> {
                                                        enteredPin = ""
                                                        errorMessage = null
                                                    }
                                                    "DEL" -> {
                                                        if (enteredPin.isNotEmpty()) {
                                                            enteredPin = enteredPin.dropLast(1)
                                                        }
                                                    }
                                                    else -> appendDigit(key)
                                                }
                                            }
                                            .testTag("pin_key_$key")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (key == "DEL") {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                    contentDescription = "Backspace",
                                                    tint = MaterialTheme.colorScheme.onSurface
                                                )
                                            } else {
                                                Text(
                                                    text = key,
                                                    style = if (key == "CLR") {
                                                        MaterialTheme.typography.labelLarge
                                                    } else {
                                                        MaterialTheme.typography.headlineSmall.copy(
                                                            fontFamily = JetBrainsMonoFontFamily
                                                        )
                                                    },
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    OutlinedButton(
                        onClick = { showOtpDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gmail_otp_recovery_button")
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Forgot PIN? Verify via Gmail OTP")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Proprietor: Fayaz Ahmad Mir • 100% Offline-First (Zero Firebase)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showOtpDialog) {
        GmailOtpRecoveryDialog(
            ownerEmail = settings.ownerEmail,
            hasScriptUrl = settings.appsScriptUrl.isNotBlank(),
            isSyncing = isSyncing,
            otpSent = otpSent,
            onSendOtp = onRequestGmailOtp,
            onVerifyAndReset = { otp, newPin ->
                if (onVerifyOtpAndResetPin(otp, newPin)) {
                    showOtpDialog = false
                }
            },
            onDismiss = { showOtpDialog = false }
        )
    }
}

@Composable
private fun GmailOtpRecoveryDialog(
    ownerEmail: String,
    hasScriptUrl: Boolean,
    isSyncing: Boolean,
    otpSent: Boolean,
    onSendOtp: () -> Unit,
    onVerifyAndReset: (otp: String, newPin: String) -> Unit,
    onDismiss: () -> Unit
) {
    var otpInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Email, contentDescription = null, tint = MedicalTeal) },
        title = { Text("Gmail OTP Verification") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasScriptUrl || ownerEmail.isBlank()) {
                    Text(
                        text = "To receive Gmail OTPs without Firebase, first configure your Owner Gmail address and Google Apps Script Web App URL inside Admin Settings → Gmail Cloud Sync.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        text = "Send a 6-digit verification OTP to $ownerEmail via your personal Google Apps Script.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onSendOtp,
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (otpSent) "Resend Gmail OTP" else "Send 6-Digit OTP to Gmail")
                    }
                    if (otpSent) {
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { otpInput = it.filter { c -> c.isDigit() }.take(6) },
                            label = { Text("Enter 6-Digit Gmail OTP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPinInput,
                            onValueChange = { newPinInput = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Set New 4-Digit Owner PIN") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (otpSent) {
                Button(
                    onClick = { onVerifyAndReset(otpInput, newPinInput) },
                    enabled = otpInput.length == 6 && newPinInput.length == 4
                ) {
                    Text("Verify & Unlock")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
