package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BadgeStyle
import com.example.data.local.CloneInstanceEntity
import com.example.data.local.LaunchMode
import com.example.ui.components.ClonedAppIcon
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.CloneBadgeColors
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloneConfigSheet(
    clone: CloneInstanceEntity,
    diskBytes: Long,
    loadIcon: suspend (String) -> ImageBitmap?,
    onDismiss: () -> Unit,
    onSave: (CloneInstanceEntity) -> Unit,
    onLaunch: (CloneInstanceEntity) -> Unit,
    onPinShortcut: (CloneInstanceEntity) -> Unit,
    onRegenerateId: (CloneInstanceEntity) -> Unit,
    onClearCache: (CloneInstanceEntity) -> Unit,
    onDelete: (CloneInstanceEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var label by remember(clone.id) { mutableStateOf(clone.customLabel) }
    var note by remember(clone.id) { mutableStateOf(clone.accountNote) }
    var badgeColor by remember(clone.id) { mutableLongStateOf(clone.badgeColorArgb) }
    var badgeStyle by remember(clone.id) { mutableStateOf(clone.badgeStyle) }
    var launchMode by remember(clone.id) { mutableStateOf(clone.launchMode) }
    var webUrl by remember(clone.id) { mutableStateOf(clone.webSandboxUrl) }
    var desktopMode by remember(clone.id) { mutableStateOf(clone.desktopMode) }
    var antiFingerprint by remember(clone.id) { mutableStateOf(clone.antiFingerprintEnabled) }
    var blockWebRtc by remember(clone.id) { mutableStateOf(clone.blockWebRtc) }
    var blockSensors by remember(clone.id) { mutableStateOf(clone.blockSensors) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClonedAppIcon(
                    packageName = clone.sourcePackageName,
                    appName = clone.sourceAppName,
                    cloneNumber = clone.cloneNumber,
                    badgeColorArgb = badgeColor,
                    badgeStyleName = badgeStyle,
                    loadIcon = loadIcon,
                    size = 54.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label.ifBlank { clone.customLabel },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Clone #${clone.cloneNumber} • ${clone.launchCount} launches • ${formatRelativeTime(clone.lastLaunchedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close clone config")
                }
            }

            // Quick Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val updated = clone.copy(
                            customLabel = label.ifBlank { clone.customLabel },
                            accountNote = note,
                            badgeColorArgb = badgeColor,
                            badgeStyle = badgeStyle,
                            launchMode = launchMode,
                            webSandboxUrl = webUrl,
                            desktopMode = desktopMode,
                            antiFingerprintEnabled = antiFingerprint,
                            blockWebRtc = blockWebRtc,
                            blockSensors = blockSensors,
                        )
                        onSave(updated)
                        onLaunch(updated)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("config_launch_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Launch")
                }
                OutlinedButton(
                    onClick = { onPinShortcut(clone.copy(customLabel = label.ifBlank { clone.customLabel }, badgeColorArgb = badgeColor)) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("config_pin_button")
                ) {
                    Icon(Icons.Rounded.AddToHomeScreen, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Pin Icon")
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Clone Display Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("config_label_input")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Account Tag / Note (e.g. Store Account 4)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("config_note_input")
            )

            // Badge style & color
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                BadgeStyle.entries.forEach { style ->
                    FilterChip(
                        selected = badgeStyle == style.name,
                        onClick = { badgeStyle = style.name },
                        label = { Text(style.label) }
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                CloneBadgeColors.forEach { color ->
                    val argb = color.toArgb().toLong() and 0xFFFFFFFFL
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (badgeColor == argb) 3.dp else 0.dp,
                                color = if (badgeColor == argb) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { badgeColor = argb }
                    )
                }
            }

            // Launch mode
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = launchMode == LaunchMode.NATIVE.name,
                    onClick = { launchMode = LaunchMode.NATIVE.name },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, null, Modifier.size(18.dp)) },
                    label = { Text("Native App") }
                )
                FilterChip(
                    selected = launchMode == LaunchMode.WEB_SANDBOX.name,
                    onClick = { launchMode = LaunchMode.WEB_SANDBOX.name },
                    leadingIcon = { Icon(Icons.Rounded.Language, null, Modifier.size(18.dp)) },
                    label = { Text("Web Sandbox") }
                )
            }

            AnimatedVisibility(visible = launchMode == LaunchMode.WEB_SANDBOX.name) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = webUrl,
                        onValueChange = { webUrl = it },
                        label = { Text("Web Sandbox URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Desktop Mode (Full Page Fit)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Render full desktop site scaled to fit screen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = desktopMode, onCheckedChange = { desktopMode = it })
                    }
                }
            }

            // Virtual Identity & Sandbox Telemetry
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Spoofed Virtual Device Profile", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Model: ${clone.virtualDeviceProfile} (Android ${clone.virtualOsVersion})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Android ID: ${clone.virtualAndroidId} • Seed #${clone.virtualCanvasSeed}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Hardware: ${clone.virtualCpuCores} Cores • ${clone.virtualRamGb} GB RAM • ${clone.virtualScreenWidth}x${clone.virtualScreenHeight}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "GPU: ${clone.virtualGpuVendor} / ${clone.virtualGpuRenderer}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Timezone: ${clone.virtualTimezone} (${clone.virtualLocale})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Sandbox Storage: ${formatFileSize(diskBytes)} (${clone.sandboxDirName})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Anti-Fingerprint Shield", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = antiFingerprint, onCheckedChange = { antiFingerprint = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Block WebRTC IP Leak", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = blockWebRtc, onCheckedChange = { blockWebRtc = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Block GPS, Camera & Mic", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = blockSensors, onCheckedChange = { blockSensors = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onRegenerateId(clone) }) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Randomize Device")
                        }
                        TextButton(onClick = { onClearCache(clone) }) {
                            Icon(Icons.Rounded.CleaningServices, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear Sandbox")
                        }
                    }
                }
            }

            // Footer Save & Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onDelete(clone) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("config_delete_button")
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete clone",
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = {
                        onSave(
                            clone.copy(
                                customLabel = label.ifBlank { clone.customLabel },
                                accountNote = note,
                                badgeColorArgb = badgeColor,
                                badgeStyle = badgeStyle,
                                launchMode = launchMode,
                                webSandboxUrl = webUrl,
                                desktopMode = desktopMode,
                                antiFingerprintEnabled = antiFingerprint,
                                blockWebRtc = blockWebRtc,
                                blockSensors = blockSensors,
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("config_save_button")
                ) {
                    Text("Save Changes")
                }
            }
        }
    }
}
