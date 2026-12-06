package com.example.data.system

import androidx.compose.ui.graphics.ImageBitmap

data class InstalledApp(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val apkSizeBytes: Long,
    val canLaunchNatively: Boolean,
    val suggestedWebUrl: String?,
)

data class DeviceCloneCapabilities(
    val androidVersion: String,
    val sdkInt: Int,
    val deviceModel: String,
    val supportsPinnedShortcuts: Boolean,
    val supportsManagedProfiles: Boolean,
    val totalDiscoveredApps: Int,
    val workspaceUsedBytes: Long,
)
