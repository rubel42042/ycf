package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BadgeStyle
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun InstalledAppIcon(
    packageName: String,
    appName: String,
    loadIcon: suspend (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    cornerRadius: Dp = 14.dp,
) {
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = loadIcon(packageName)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = appName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = appName,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
fun ClonedAppIcon(
    packageName: String,
    appName: String,
    cloneNumber: Int,
    badgeColorArgb: Long,
    badgeStyleName: String,
    loadIcon: suspend (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    val badgeColor = Color(badgeColorArgb)
    val badgeTextColor = if (badgeColor.luminance() > 0.52f) Color(0xFF09101D) else Color.White
    val badgeStyle = BadgeStyle.entries.firstOrNull { it.name == badgeStyleName } ?: BadgeStyle.PILL

    Box(
        modifier = modifier.size(size + 6.dp),
        contentAlignment = Alignment.Center
    ) {
        val iconModifier = if (badgeStyle == BadgeStyle.RING) {
            Modifier.border(2.5.dp, badgeColor, RoundedCornerShape(16.dp))
        } else {
            Modifier
        }

        InstalledAppIcon(
            packageName = packageName,
            appName = appName,
            loadIcon = loadIcon,
            size = size,
            cornerRadius = 15.dp,
            modifier = iconModifier
        )

        when (badgeStyle) {
            BadgeStyle.PILL, BadgeStyle.RING -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#$cloneNumber",
                        color = badgeTextColor,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (cloneNumber >= 100) 9.sp else 10.sp,
                        lineHeight = 12.sp
                    )
                }
            }

            BadgeStyle.CORNER -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(1.5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$cloneNumber",
                        color = badgeTextColor,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        lineHeight = 12.sp
                    )
                }
            }
        }
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.toInt().coerceAtLeast(1)} KB"
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format("%.2f GB", gb)
}

fun formatRelativeTime(timestamp: Long?): String {
    if (timestamp == null) return "Never launched"
    val diff = System.currentTimeMillis() - timestamp
    val mins = diff / 60_000L
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        mins < 1440 -> "${mins / 60}h ago"
        else -> "${mins / 1440}d ago"
    }
}
