package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.provider.Settings
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.system.DeviceCloneCapabilities
import com.example.ui.components.formatFileSize
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    capabilities: DeviceCloneCapabilities?,
    totalClonesCount: Int,
    onThemeChange: (ThemeMode) -> Unit,
    onDefaultBatchCountChange: (Int) -> Unit,
    onShowSystemAppsChange: (Boolean) -> Unit,
    onRandomizeIdentityChange: (Boolean) -> Unit,
    onClearAllClones: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showConfirmClear by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Column {
                    Text("Engine & Settings", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Configure batch defaults, workspace isolation, and diagnostics",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "appearance_and_defaults") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Batch & App Defaults", style = MaterialTheme.typography.titleMedium)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Theme Mode", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = preferences.themeMode == mode,
                                        onClick = { onThemeChange(mode) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Default Batch Clone Count", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${preferences.defaultBatchCount}x",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = preferences.defaultBatchCount.toFloat(),
                                onValueChange = { onDefaultBatchCountChange(it.roundToInt().coerceIn(1, 100)) },
                                valueRange = 1f..100f
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Show System Apps in All Apps", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Allow cloning pre-installed system apps too",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.showSystemApps,
                                onCheckedChange = onShowSystemAppsChange
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Randomize Virtual ID by Default", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Generate unique Virtual Android ID per clone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.randomizeIdentityByDefault,
                                onCheckedChange = onRandomizeIdentityChange
                            )
                        }
                    }
                }
            }

            if (capabilities != null) {
                item(key = "diagnostics") {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Devices, null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Text("Device Clone Engine", style = MaterialTheme.typography.titleMedium)
                            }
                            DiagnosticRow("Device", capabilities.deviceModel)
                            DiagnosticRow("Android OS", "Android ${capabilities.androidVersion} (API ${capabilities.sdkInt})")
                            DiagnosticRow("Pinned Shortcuts", if (capabilities.supportsPinnedShortcuts) "Supported" else "Launcher Restricted")
                            DiagnosticRow("Managed Profiles", if (capabilities.supportsManagedProfiles) "Hardware Supported" else "Standard Mode")
                            DiagnosticRow("Discovered Apps", "${capabilities.totalDiscoveredApps} packages")
                            DiagnosticRow("Active Clones", "$totalClonesCount instances (max 100/app)")
                            DiagnosticRow("Workspace Storage", formatFileSize(capabilities.workspaceUsedBytes))
                        }
                    }
                }
            }

            item(key = "architecture_note") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Sandbox & OS Isolation", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "In Isolated Sandbox mode, MultiClone uses dedicated Chromium storage profiles and document-start anti-fingerprinting (spoofing Device Model, GPU, Screen, CPU/RAM, Battery, Timezone, Canvas, Audio, and blocking WebRTC/GPS/Sensors). For native apps, you can also open your phone's built-in System Settings / Multi-User Cloner below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = {
                                    val userIntent = Intent("android.settings.USER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    val pm = context.packageManager
                                    if (userIntent.resolveActivity(pm) != null) {
                                        context.startActivity(userIntent)
                                    } else {
                                        context.startActivity(fallback)
                                    }
                                }
                            ) {
                                Text("Open Android Multi-User / System Settings")
                            }
                        }
                    }
                }
            }

            if (totalClonesCount > 0) {
                item(key = "danger_zone") {
                    Button(
                        onClick = { showConfirmClear = true },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("clear_all_clones_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete All Clones ($totalClonesCount)")
                    }
                }
            }
        }
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text("Delete All Clones?") },
            text = {
                Text("This permanently removes all $totalClonesCount clone instances and their isolated sandbox directories.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmClear = false
                        onClearAllClones()
                    }
                ) {
                    Text("Delete All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClear = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily
        )
    }
}
