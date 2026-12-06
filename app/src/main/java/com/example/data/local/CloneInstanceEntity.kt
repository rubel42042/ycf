package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clone_instances",
    indices = [
        Index(value = ["sourcePackageName"]),
        Index(value = ["sourcePackageName", "cloneNumber"], unique = true)
    ]
)
data class CloneInstanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourcePackageName: String,
    val sourceAppName: String,
    val cloneNumber: Int,
    val customLabel: String,
    val badgeColorArgb: Long,
    val badgeStyle: String = BadgeStyle.PILL.name,
    val virtualAndroidId: String,
    val virtualDeviceProfile: String,
    val virtualOsVersion: String = "15",
    val virtualUserAgent: String = "",
    val virtualCpuCores: Int = 8,
    val virtualRamGb: Int = 8,
    val virtualScreenWidth: Int = 412,
    val virtualScreenHeight: Int = 915,
    val virtualPixelRatio: Float = 2.625f,
    val virtualTimezone: String = "America/New_York",
    val virtualLocale: String = "en-US",
    val virtualGpuVendor: String = "ARM",
    val virtualGpuRenderer: String = "Mali-G715",
    val virtualCanvasSeed: Int = 1001,
    val antiFingerprintEnabled: Boolean = true,
    val blockWebRtc: Boolean = true,
    val blockSensors: Boolean = true,
    val isolateStorage: Boolean = true,
    val sandboxDirName: String,
    val webSandboxUrl: String = "",
    val desktopMode: Boolean = false,
    val accountNote: String = "",
    val launchMode: String = LaunchMode.NATIVE.name,
    val launchCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val lastLaunchedAt: Long? = null,
)

enum class BadgeStyle(val label: String) {
    PILL("Number Pill"),
    CORNER("Corner Tag"),
    RING("Glow Ring"),
}

enum class LaunchMode(val label: String) {
    NATIVE("Native App"),
    WEB_SANDBOX("Isolated Sandbox"),
}
