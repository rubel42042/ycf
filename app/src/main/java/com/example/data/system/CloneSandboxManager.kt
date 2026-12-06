package com.example.data.system

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom

data class VirtualDeviceSpec(
    val deviceName: String,
    val buildModel: String,
    val osVersion: String,
    val userAgent: String,
    val cpuCores: Int,
    val ramGb: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val pixelRatio: Float,
    val timezone: String,
    val locale: String,
    val gpuVendor: String,
    val gpuRenderer: String,
    val canvasSeed: Int,
)

class CloneSandboxManager(private val context: Context) {

    private val random = SecureRandom()

    private val rootClonesDir: File
        get() = File(context.filesDir, "clones").apply { if (!exists()) mkdirs() }

    private data class DeviceTemplate(
        val name: String,
        val model: String,
        val osVersion: String,
        val chromeMajor: Int,
        val cpuCores: Int,
        val ramGb: Int,
        val width: Int,
        val height: Int,
        val dpr: Float,
        val gpuVendor: String,
        val gpuRenderer: String,
    )

    private val templates = listOf(
        DeviceTemplate("Pixel 9 Pro", "Pixel 9 Pro", "15", 131, 8, 12, 412, 915, 3.0f, "ARM", "Mali-G715 Immortalis MC10"),
        DeviceTemplate("Galaxy S25 Ultra", "SM-S938B", "15", 132, 8, 12, 412, 892, 3.5f, "Qualcomm", "Adreno (TM) 830"),
        DeviceTemplate("OnePlus 13", "CPH2653", "15", 131, 8, 12, 424, 940, 3.0f, "Qualcomm", "Adreno (TM) 830"),
        DeviceTemplate("Xiaomi 15 Pro", "2410DPN6CC", "15", 130, 8, 12, 412, 916, 3.0f, "Qualcomm", "Adreno (TM) 750"),
        DeviceTemplate("Galaxy A55 5G", "SM-A556E", "14", 129, 8, 8, 384, 854, 2.8125f, "Samsung Electronics", "Xclipse 530"),
        DeviceTemplate("Nothing Phone (2a)", "A142", "14", 130, 8, 8, 412, 919, 2.625f, "ARM", "Mali-G610 MC4"),
        DeviceTemplate("Pixel 8a", "Pixel 8a", "15", 131, 8, 8, 412, 915, 2.625f, "ARM", "Mali-G715 MC7"),
        DeviceTemplate("OPPO Find X8", "CPH2651", "15", 131, 8, 12, 418, 926, 3.0f, "ARM", "Immortalis-G925 MC12"),
        DeviceTemplate("Vivo X200", "V2415A", "15", 130, 8, 12, 420, 932, 3.0f, "ARM", "Immortalis-G925"),
        DeviceTemplate("Motorola Edge 50", "XT2407-1", "14", 128, 8, 8, 393, 873, 2.75f, "Qualcomm", "Adreno (TM) 710"),
        DeviceTemplate("Sony Xperia 1 VI", "XQ-EC54", "14", 129, 8, 12, 390, 844, 3.0f, "Qualcomm", "Adreno (TM) 750"),
        DeviceTemplate("Redmi Note 14 Pro", "24090RA29G", "14", 130, 8, 8, 393, 873, 2.75f, "ARM", "Mali-G615 MC2"),
    )

    private val timezonesAndLocales = listOf(
        "America/New_York" to "en-US",
        "Europe/London" to "en-GB",
        "Asia/Singapore" to "en-SG",
        "America/Los_Angeles" to "en-US",
        "Europe/Berlin" to "de-DE",
        "Asia/Tokyo" to "ja-JP",
        "Australia/Sydney" to "en-AU",
        "Asia/Dubai" to "en-AE",
        "America/Toronto" to "en-CA",
        "Asia/Dhaka" to "en-BD",
    )

    fun generateVirtualAndroidId(): String {
        val bytes = ByteArray(8)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateVirtualDeviceSpec(seedIndex: Int): VirtualDeviceSpec {
        val base = templates[(seedIndex - 1).coerceAtLeast(0) % templates.size]
        val tzPair = timezonesAndLocales[(seedIndex - 1 + random.nextInt(timezonesAndLocales.size)) % timezonesAndLocales.size]
        val widthJitter = random.nextInt(5) - 2 // -2..+2 px variance so each of 100 clones has unique screen metrics
        val heightJitter = random.nextInt(9) - 4
        val coreChoices = listOf(4, 6, 8, 8)
        val ramChoices = listOf(4, 6, 8, 12)
        val cpu = if (seedIndex % 3 == 0) coreChoices[random.nextInt(coreChoices.size)] else base.cpuCores
        val ram = if (seedIndex % 2 == 0) ramChoices[random.nextInt(ramChoices.size)] else base.ramGb
        val buildTag = "${'A' + random.nextInt(20)}P3A.${240100 + random.nextInt(9999)}.00${1 + random.nextInt(9)}"
        val ua = "Mozilla/5.0 (Linux; Android ${base.osVersion}; ${base.model} Build/$buildTag) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/${base.chromeMajor}.0.${6500 + random.nextInt(400)}.${40 + random.nextInt(150)} Mobile Safari/537.36"

        return VirtualDeviceSpec(
            deviceName = base.name,
            buildModel = base.model,
            osVersion = base.osVersion,
            userAgent = ua,
            cpuCores = cpu,
            ramGb = ram,
            screenWidth = (base.width + widthJitter).coerceAtLeast(360),
            screenHeight = (base.height + heightJitter).coerceAtLeast(720),
            pixelRatio = base.dpr,
            timezone = tzPair.first,
            locale = tzPair.second,
            gpuVendor = base.gpuVendor,
            gpuRenderer = base.gpuRenderer,
            canvasSeed = 10_000 + random.nextInt(900_000),
        )
    }

    fun buildSandboxDirRelativePath(packageName: String, cloneNumber: Int): String {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val padded = cloneNumber.toString().padStart(3, '0')
        return "clones/$safePkg/clone_$padded"
    }

    suspend fun provisionSandboxDir(
        relativePath: String,
        sourcePackage: String,
        cloneNumber: Int,
        customLabel: String,
        virtualAndroidId: String,
        spec: VirtualDeviceSpec,
    ) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, relativePath)
        if (!dir.exists()) dir.mkdirs()

        val dataDir = File(dir, "app_data")
        if (!dataDir.exists()) dataDir.mkdirs()

        val cacheDir = File(dir, "cache")
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val manifestFile = File(dir, "clone_manifest.json")
        val json = JSONObject().apply {
            put("sourcePackage", sourcePackage)
            put("cloneNumber", cloneNumber)
            put("customLabel", customLabel)
            put("virtualAndroidId", virtualAndroidId)
            put("virtualDeviceProfile", spec.deviceName)
            put("virtualBuildModel", spec.buildModel)
            put("virtualOsVersion", spec.osVersion)
            put("virtualUserAgent", spec.userAgent)
            put("virtualCpuCores", spec.cpuCores)
            put("virtualRamGb", spec.ramGb)
            put("virtualScreen", "${spec.screenWidth}x${spec.screenHeight}@${spec.pixelRatio}x")
            put("virtualTimezone", spec.timezone)
            put("virtualLocale", spec.locale)
            put("virtualGpu", "${spec.gpuVendor} / ${spec.gpuRenderer}")
            put("virtualCanvasSeed", spec.canvasSeed)
            put("createdAt", System.currentTimeMillis())
        }
        manifestFile.writeText(json.toString(2))
    }

    suspend fun saveSandboxCookies(
        relativePath: String,
        url: String,
        cookieHeader: String?,
    ) = withContext(Dispatchers.IO) {
        if (cookieHeader.isNullOrBlank()) return@withContext
        val dir = File(context.filesDir, relativePath)
        if (!dir.exists()) dir.mkdirs()
        val cookieFile = File(dir, "cookies_vault.json")
        val existing = readJsonMap(cookieFile)
        existing.put(url, cookieHeader)
        cookieFile.writeText(existing.toString())
    }

    suspend fun loadSandboxCookies(relativePath: String): Map<String, String> =
        withContext(Dispatchers.IO) {
            val cookieFile = File(File(context.filesDir, relativePath), "cookies_vault.json")
            if (!cookieFile.exists()) return@withContext emptyMap()
            val json = readJsonMap(cookieFile)
            val result = LinkedHashMap<String, String>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                result[key] = json.optString(key)
            }
            result
        }

    suspend fun saveSandboxLocalStorage(
        relativePath: String,
        origin: String,
        storageJson: String,
    ) = withContext(Dispatchers.IO) {
        if (origin.isBlank() || storageJson.isBlank() || storageJson == "{}") return@withContext
        val dir = File(context.filesDir, relativePath)
        if (!dir.exists()) dir.mkdirs()
        val storageFile = File(dir, "localstorage_vault.json")
        val existing = readJsonMap(storageFile)
        existing.put(origin, storageJson)
        storageFile.writeText(existing.toString())
    }

    suspend fun loadSandboxLocalStorage(
        relativePath: String,
        origin: String,
    ): String? = withContext(Dispatchers.IO) {
        if (origin.isBlank()) return@withContext null
        val storageFile = File(File(context.filesDir, relativePath), "localstorage_vault.json")
        if (!storageFile.exists()) return@withContext null
        val existing = readJsonMap(storageFile)
        existing.optString(origin).takeIf { it.isNotBlank() }
    }

    suspend fun loadAllSandboxLocalStorage(
        relativePath: String,
    ): Map<String, String> = withContext(Dispatchers.IO) {
        val storageFile = File(File(context.filesDir, relativePath), "localstorage_vault.json")
        if (!storageFile.exists()) return@withContext emptyMap()
        val json = readJsonMap(storageFile)
        val out = LinkedHashMap<String, String>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = json.optString(k)
            if (v.isNotBlank()) out[k] = v
        }
        out
    }

    suspend fun getSandboxSizeBytes(relativePath: String): Long = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, relativePath)
        if (!dir.exists()) return@withContext 0L
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun getTotalWorkspaceSizeBytes(): Long = withContext(Dispatchers.IO) {
        if (!rootClonesDir.exists()) return@withContext 0L
        rootClonesDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearSandboxCache(relativePath: String) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, relativePath)
        File(dir, "cache").deleteRecursively()
        File(dir, "cache").mkdirs()
        File(dir, "cookies_vault.json").delete()
        File(dir, "localstorage_vault.json").delete()
    }

    suspend fun deleteSandboxDir(relativePath: String) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, relativePath)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    suspend fun deleteWebViewProfile(cloneId: Long) = withContext(Dispatchers.Main) {
        runCatching {
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.MULTI_PROFILE)) {
                androidx.webkit.ProfileStore.getInstance().deleteProfile("multiclone_$cloneId")
            }
        }
    }

    suspend fun deleteAllSandboxes() = withContext(Dispatchers.IO) {
        if (rootClonesDir.exists()) {
            rootClonesDir.deleteRecursively()
            rootClonesDir.mkdirs()
        }
        withContext(Dispatchers.Main) {
            runCatching {
                if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.MULTI_PROFILE)) {
                    val store = androidx.webkit.ProfileStore.getInstance()
                    store.allProfileNames.filter { it.startsWith("multiclone_") }.forEach {
                        store.deleteProfile(it)
                    }
                }
            }
        }
    }

    private fun readJsonMap(file: File): JSONObject {
        if (!file.exists()) return JSONObject()
        return runCatching { JSONObject(file.readText()) }.getOrElse { JSONObject() }
    }

    companion object {
        private val DESKTOP_RESOLUTIONS = listOf(
            1280 to 800,
            1366 to 768,
            1440 to 900,
            1536 to 864,
        )

        fun extractChromeMajor(ua: String): String {
            val match = Regex("""Chrome/(\d+)""").find(ua)
            return match?.groupValues?.getOrNull(1) ?: "132"
        }

        fun buildDesktopUserAgent(mobileUa: String, seed: Int): String {
            val major = extractChromeMajor(mobileUa)
            val build = 6500 + (kotlin.math.abs(seed) % 400)
            val patch = 40 + (kotlin.math.abs(seed / 7) % 150)
            return when (kotlin.math.abs(seed) % 3) {
                0 -> "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.$build.$patch Safari/537.36"
                1 -> "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.$build.$patch Safari/537.36"
                else -> "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.$build.$patch Safari/537.36"
            }
        }

        fun desktopPlatformLabel(seed: Int): String = when (kotlin.math.abs(seed) % 3) {
            0 -> "Win32"
            1 -> "MacIntel"
            else -> "Linux x86_64"
        }

        fun desktopUaDataPlatform(seed: Int): String = when (kotlin.math.abs(seed) % 3) {
            0 -> "Windows"
            1 -> "macOS"
            else -> "Linux"
        }

        fun desktopScreenSize(seed: Int): Pair<Int, Int> {
            return DESKTOP_RESOLUTIONS[kotlin.math.abs(seed) % DESKTOP_RESOLUTIONS.size]
        }
    }
}
