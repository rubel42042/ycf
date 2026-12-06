package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CloneInstanceEntity
import com.example.data.repository.AppCloneGroup
import com.example.data.repository.CloneRepository
import com.example.ui.components.ClonedAppIcon
import com.example.ui.components.InstalledAppIcon
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun VaultScreen(
    cloneGroups: List<AppCloneGroup>,
    installedAppCount: Int,
    loadIcon: suspend (String) -> ImageBitmap?,
    onBrowseApps: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onAddMoreClones: (String) -> Unit,
    onLaunchClone: (CloneInstanceEntity) -> Unit,
    onDeleteGroup: (AppCloneGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalClones = cloneGroups.sumOf { it.count }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "hero_banner") {
                VaultHeroBanner(
                    totalClones = totalClones,
                    clonedAppsCount = cloneGroups.size,
                    installedAppsCount = installedAppCount,
                    onBrowseApps = onBrowseApps
                )
            }

            if (cloneGroups.isEmpty()) {
                item(key = "empty_vault") {
                    EmptyVaultCard(onBrowseApps = onBrowseApps)
                }
            } else {
                item(key = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cloned App Workspaces",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${cloneGroups.size} apps • $totalClones instances",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                items(cloneGroups, key = { it.packageName }) { group ->
                    AppCloneGroupCard(
                        group = group,
                        loadIcon = loadIcon,
                        onOpenGroup = { onOpenGroup(group.packageName) },
                        onAddMore = { onAddMoreClones(group.packageName) },
                        onLaunchClone = onLaunchClone,
                        onDeleteGroup = { onDeleteGroup(group) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultHeroBanner(
    totalClones: Int,
    clonedAppsCount: Int,
    installedAppsCount: Int,
    onBrowseApps: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF0B132B))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_clone_vault_hero_1796446674263),
            contentDescription = "MultiClone workspace visualization",
            contentScale = ContentScale.Crop,
            alpha = 0.42f,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xCC09101F),
                            Color(0xEA0B132B),
                        )
                    )
                )
        )
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0x3300D4FF)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = Color(0xFF00D4FF),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "BATCH ENGINE • 100x CAP",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF00D4FF)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "MultiClone Vault",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Clone any installed app and run up to 100 isolated instances per app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatPill(
                    value = "$totalClones",
                    label = "Active Clones",
                    modifier = Modifier.weight(1f)
                )
                StatPill(
                    value = "$clonedAppsCount",
                    label = "Cloned Apps",
                    modifier = Modifier.weight(1f)
                )
                StatPill(
                    value = "$installedAppsCount",
                    label = "Device Apps",
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = onBrowseApps,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00D4FF),
                    contentColor = Color(0xFF00242E)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("hero_clone_new_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Clone Any Installed App (Up to 100x)",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun StatPill(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0x26FFFFFF),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyVaultCard(onBrowseApps: () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.empty_vault_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.empty_vault_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onBrowseApps,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("empty_vault_browse_button")
            ) {
                Icon(Icons.Rounded.Apps, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.empty_vault_cta))
            }
        }
    }
}

@Composable
private fun AppCloneGroupCard(
    group: AppCloneGroup,
    loadIcon: suspend (String) -> ImageBitmap?,
    onOpenGroup: () -> Unit,
    onAddMore: () -> Unit,
    onLaunchClone: (CloneInstanceEntity) -> Unit,
    onDeleteGroup: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenGroup)
            .testTag("vault_group_${group.packageName}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InstalledAppIcon(
                    packageName = group.packageName,
                    appName = group.appName,
                    loadIcon = loadIcon,
                    size = 48.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.appName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = group.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${group.count}/${CloneRepository.MAX_CLONES_PER_APP}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (group.count.toFloat() / CloneRepository.MAX_CLONES_PER_APP.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
            )

            // Quick launch horizontal strip of first clones
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(group.clones.take(12), key = { it.id }) { clone ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onLaunchClone(clone) }
                            .padding(vertical = 4.dp)
                    ) {
                        ClonedAppIcon(
                            packageName = clone.sourcePackageName,
                            appName = clone.customLabel,
                            cloneNumber = clone.cloneNumber,
                            badgeColorArgb = clone.badgeColorArgb,
                            badgeStyleName = clone.badgeStyle,
                            loadIcon = loadIcon,
                            size = 42.dp
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "#${clone.cloneNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
                if (group.clones.size > 12) {
                    item(key = "more_pill") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.clickable(onClick = onOpenGroup)
                        ) {
                            Text(
                                text = "+${group.clones.size - 12} more",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (group.remainingCapacity > 0) {
                        TextButton(
                            onClick = onAddMore,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add More")
                        }
                    }
                    IconButton(
                        onClick = onDeleteGroup,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = "Delete all clones for ${group.appName}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                TextButton(
                    onClick = onOpenGroup,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Manage All (${group.count})")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp))
                }
            }
        }
    }
}
