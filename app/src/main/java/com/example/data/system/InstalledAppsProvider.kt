package com.example.data.system

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class InstalledAppsProvider(private val context: Context) {

    private val iconCache = LruCache<String, ImageBitmap>(180)
    private val bitmapCache = LruCache<String, Bitmap>(180)

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val apps = ArrayList<InstalledApp>(resolveInfos.size)

        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val appInfo = info.activityInfo.applicationInfo
            val label = info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() }
                ?: pkg

            val pkgInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
            }.getOrNull()

            val versionName = pkgInfo?.versionName ?: "1.0"
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo?.longVersionCode ?: 1L
            } else {
                @Suppress("DEPRECATION")
                (pkgInfo?.versionCode?.toLong() ?: 1L)
            }

            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

            val apkSize = runCatching {
                val src = appInfo.sourceDir
                if (src != null) File(src).length() else 0L
            }.getOrDefault(0L)

            val launchable = pm.getLaunchIntentForPackage(pkg) != null

            apps.add(
                InstalledApp(
                    packageName = pkg,
                    appName = label,
                    versionName = versionName,
                    versionCode = versionCode,
                    isSystemApp = isSystem,
                    apkSizeBytes = apkSize,
                    canLaunchNatively = launchable,
                    suggestedWebUrl = suggestWebUrlForPackage(pkg),
                )
            )
        }

        apps.sortedWith(compareBy<InstalledApp> { it.isSystemApp }.thenBy { it.appName.lowercase() })
    }

    suspend fun getAppIcon(packageName: String): ImageBitmap? = withContext(Dispatchers.IO) {
        iconCache.get(packageName)?.let { return@withContext it }
        val bmp = getAppBitmap(packageName) ?: return@withContext null
        val img = bmp.asImageBitmap()
        iconCache.put(packageName, img)
        img
    }

    private fun getAppBitmap(packageName: String): Bitmap? {
        bitmapCache.get(packageName)?.let { return it }
        val pm = context.packageManager
        val drawable = runCatching { pm.getApplicationIcon(packageName) }.getOrNull() ?: return null
        val bmp = drawableToBitmap(drawable, 144)
        bitmapCache.put(packageName, bmp)
        return bmp
    }

    fun launchPackageNatively(packageName: String): Boolean {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun isPinShortcutSupported(): Boolean {
        return ShortcutManagerCompat.isRequestPinShortcutSupported(context)
    }

    fun pinCloneShortcut(
        cloneId: Long,
        packageName: String,
        customLabel: String,
        cloneNumber: Int,
        badgeColorArgb: Int,
    ): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false

        val badgedBitmap = createBadgedIconBitmap(packageName, cloneNumber, badgeColorArgb)
        val iconCompat = if (badgedBitmap != null) {
            IconCompat.createWithBitmap(badgedBitmap)
        } else {
            IconCompat.createWithResource(context, com.example.R.mipmap.ic_launcher)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_CLONE_ID, cloneId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val shortcutInfo = ShortcutInfoCompat.Builder(context, "clone_${packageName}_$cloneId")
            .setShortLabel(customLabel.take(24))
            .setLongLabel(customLabel)
            .setIcon(iconCompat)
            .setIntent(launchIntent)
            .build()

        val callbackIntent = ShortcutManagerCompat.createShortcutResultIntent(context, shortcutInfo)
        val successCallback = PendingIntent.getBroadcast(
            context,
            cloneId.toInt(),
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return ShortcutManagerCompat.requestPinShortcut(
            context,
            shortcutInfo,
            successCallback.intentSender
        )
    }

    fun getDeviceCapabilities(totalApps: Int, workspaceUsedBytes: Long): DeviceCloneCapabilities {
        val hasManagedProfiles = context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_MANAGED_USERS
        )
        return DeviceCloneCapabilities(
            androidVersion = Build.VERSION.RELEASE ?: "15",
            sdkInt = Build.VERSION.SDK_INT,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            supportsPinnedShortcuts = ShortcutManagerCompat.isRequestPinShortcutSupported(context),
            supportsManagedProfiles = hasManagedProfiles,
            totalDiscoveredApps = totalApps,
            workspaceUsedBytes = workspaceUsedBytes,
        )
    }

    private fun createBadgedIconBitmap(
        packageName: String,
        cloneNumber: Int,
        badgeColorArgb: Int,
    ): Bitmap? {
        val base = getAppBitmap(packageName) ?: return null
        val size = 192
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val scaled = Bitmap.createScaledBitmap(base, size, size, true)
        canvas.drawBitmap(scaled, 0f, 0f, null)

        val badgeText = "#$cloneNumber"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = if (cloneNumber >= 100) 40f else 46f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val textWidth = textPaint.measureText(badgeText)
        val pillWidth = (textWidth + 32f).coerceAtLeast(68f)
        val pillHeight = 58f
        val rect = RectF(
            size - pillWidth - 4f,
            size - pillHeight - 4f,
            size - 4f,
            size - 4f
        )

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0B132B.toInt()
        }
        canvas.drawRoundRect(
            RectF(rect.left - 4f, rect.top - 4f, rect.right + 4f, rect.bottom + 4f),
            28f,
            28f,
            borderPaint
        )

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgeColorArgb
        }
        canvas.drawRoundRect(rect, 24f, 24f, badgePaint)

        val textY = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(badgeText, rect.centerX(), textY, textPaint)

        return output
    }

    private fun drawableToBitmap(drawable: Drawable, targetSize: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, targetSize, targetSize, true)
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: targetSize
        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: targetSize
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return if (width != targetSize || height != targetSize) {
            Bitmap.createScaledBitmap(bmp, targetSize, targetSize, true)
        } else {
            bmp
        }
    }

    private fun suggestWebUrlForPackage(pkg: String): String? = when {
        pkg.contains("whatsapp") -> "https://web.whatsapp.com"
        pkg.contains("instagram") -> "https://www.instagram.com"
        pkg.contains("facebook.katana") || pkg.contains("facebook.lite") -> "https://m.facebook.com"
        pkg.contains("facebook.orca") -> "https://www.messenger.com"
        pkg.contains("twitter") || pkg == "com.twitter.android" -> "https://x.com"
        pkg.contains("telegram") -> "https://web.telegram.org"
        pkg.contains("reddit") -> "https://www.reddit.com"
        pkg.contains("discord") -> "https://discord.com/app"
        pkg.contains("youtube") -> "https://m.youtube.com"
        pkg.contains("gmail") -> "https://mail.google.com"
        pkg.contains("tiktok") || pkg.contains("musically") -> "https://www.tiktok.com"
        pkg.contains("linkedin") -> "https://www.linkedin.com"
        pkg.contains("spotify") -> "https://open.spotify.com"
        else -> null
    }

    companion object {
        const val EXTRA_CLONE_ID = "extra_clone_id"
    }
}
