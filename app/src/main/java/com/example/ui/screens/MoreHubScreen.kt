package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.prefs.OwnerSettings
import com.example.ui.components.SectionDividerTitle
import com.example.ui.components.StatusPill
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldLight
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.MedicalTealLight
import com.example.ui.theme.PureWhite
import com.example.util.Formatters
import java.io.File

@Composable
fun MoreHubScreen(
    settings: OwnerSettings,
    storeCount: Int,
    transferCount: Int,
    onOpenOwnerProfile: () -> Unit,
    onOpenDeveloperProfile: () -> Unit,
    onOpenMultiStore: () -> Unit,
    onOpenAdminSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "hub_title") {
            Column {
                Text(
                    text = "Owner Control & Profiles",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Separate Owner & Developer profiles, Multi-Store setup & Gmail Cloud Sync",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // OPERATIONS & ADMIN
        item(key = "ops_header") {
            SectionDividerTitle("Store Operations & Backup")
        }

        item(key = "multistore_card") {
            HubNavCard(
                title = "Multi-Store & Stock Transfers",
                subtitle = "$storeCount active branch(es) • $transferCount transfer log(s)",
                badge = "BRANCHES",
                accentColor = DeepEmerald,
                badgeBg = DeepEmeraldLight,
                icon = Icons.Filled.Store,
                testTag = "hub_multistore_card",
                onClick = onOpenMultiStore
            )
        }

        item(key = "admin_card") {
            HubNavCard(
                title = "Protected Admin & Gmail Sync",
                subtitle = if (settings.appsScriptUrl.isNotBlank()) {
                    "Last sync: ${Formatters.dateTimeShort(settings.lastSyncTimeMillis)}"
                } else {
                    "PIN-protected • Google Sheets backup, Export/Restore & Safe Recovery"
                },
                badge = "PIN LOCKED",
                accentColor = MedicalTeal,
                badgeBg = MedicalTealLight,
                icon = Icons.Filled.AdminPanelSettings,
                testTag = "hub_admin_card",
                onClick = onOpenAdminSettings
            )
        }

        // STRICTLY SEPARATED PROFILES (SECTION A vs SECTION B)
        item(key = "profiles_header") {
            SectionDividerTitle("Separate Profiles (Owner vs. Developer)")
        }

        // Section A — Owner Profile Entry Card
        item(key = "owner_profile_entry") {
            Card(
                onClick = onOpenOwnerProfile,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.5.dp, DeepEmerald.copy(alpha = 0.4f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().testTag("hub_owner_profile_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        val file = settings.ownerPhotoPath.takeIf { it.isNotBlank() }?.let { File(it) }
                        if (file != null && file.exists()) {
                            AsyncImage(
                                model = file,
                                contentDescription = "Owner Fayaz Ahmad Mir",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, DeepEmerald, CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.owner_photo),
                                contentDescription = "Owner Fayaz Ahmad Mir",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, DeepEmerald, CircleShape)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(PureWhite)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(DeepEmerald),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Verified, contentDescription = null, tint = PureWhite, modifier = Modifier.size(13.dp))
                        }
                    }

                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill("SECTION A • OWNER", DeepEmeraldLight, DeepEmerald)
                        Spacer(Modifier.height(4.dp))
                        Text("Fayaz Ahmad Mir", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Founder & Proprietor, Sabir Medicate • Challyan",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open Owner Profile", tint = DeepEmerald)
                }
            }
        }

        // Section B — Developer Profile Entry Card (Completely Separate)
        item(key = "developer_profile_entry") {
            Card(
                onClick = onOpenDeveloperProfile,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.5.dp, MedicalTeal.copy(alpha = 0.45f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().testTag("hub_developer_profile_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val file = settings.developerPhotoPath.takeIf { it.isNotBlank() }?.let { File(it) }
                    if (file != null && file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = "Developer Profile Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(2.dp, MedicalTeal, RoundedCornerShape(16.dp))
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.developer_photo),
                            contentDescription = "Developer Profile Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(2.dp, MedicalTeal, RoundedCornerShape(16.dp))
                        )
                    }

                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill("SECTION B • DEVELOPER", MedicalTealLight, MedicalTeal)
                        Spacer(Modifier.height(4.dp))
                        Text("About Developer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Lead App Architect & Full-Stack Developer • Support",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open Developer Profile", tint = MedicalTeal)
                }
            }
        }

        // Zero-Firebase Architecture Info Footer
        item(key = "zero_firebase_badge") {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepEmeraldLight.copy(alpha = 0.45f)),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.CloudSync, contentDescription = null, tint = DeepEmerald)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Zero-Firebase Offline-First Architecture",
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepEmerald
                        )
                        Text(
                            text = "Instant on-device SQLite storage paired with 100% free personal Google Sheets & Gmail backups.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubNavCard(
    title: String,
    subtitle: String,
    badge: String,
    accentColor: Color,
    badgeBg: Color,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                StatusPill(badge, badgeBg, accentColor)
                Spacer(Modifier.height(4.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open $title", tint = accentColor)
        }
    }
}
