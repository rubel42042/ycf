package com.example.data.repository

import com.example.data.local.BadgeStyle
import com.example.data.local.CloneDao
import com.example.data.local.CloneInstanceEntity
import com.example.data.local.LaunchMode
import com.example.data.system.CloneSandboxManager
import com.example.data.system.DeviceCloneCapabilities
import com.example.data.system.InstalledApp
import com.example.data.system.InstalledAppsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class AppCloneGroup(
    val packageName: String,
    val appName: String,
    val clones: List<CloneInstanceEntity>,
    val lastLaunchedAt: Long?,
    val totalLaunches: Int,
) {
    val count: Int get() = clones.size
    val remainingCapacity: Int get() = (CloneRepository.MAX_CLONES_PER_APP - count).coerceAtLeast(0)
}

data class BatchCloneRequest(
    val app: InstalledApp,
    val count: Int,
    val labelTemplate: String,
    val badgeColorArgb: Long,
    val badgeStyle: BadgeStyle,
    val randomizeIdentity: Boolean,
    val isolateStorage: Boolean,
    val blockWebRtc: Boolean = true,
    val blockSensors: Boolean = true,
    val launchMode: LaunchMode,
    val webSandboxUrl: String,
    val desktopMode: Boolean = false,
)

data class BatchCloneResult(
    val createdCount: Int,
    val totalForApp: Int,
    val cappedByLimit: Boolean,
)

class CloneRepository(
    private val cloneDao: CloneDao,
    private val appsProvider: InstalledAppsProvider,
    private val sandboxManager: CloneSandboxManager,
) {
    val allClones: Flow<List<CloneInstanceEntity>> = cloneDao.observeAllClones()

    val cloneGroups: Flow<List<AppCloneGroup>> = allClones.map { list ->
        list.groupBy { it.sourcePackageName }
            .map { (pkg, clones) ->
                val sorted = clones.sortedBy { it.cloneNumber }
                AppCloneGroup(
                    packageName = pkg,
                    appName = sorted.first().sourceAppName,
                    clones = sorted,
                    lastLaunchedAt = sorted.mapNotNull { it.lastLaunchedAt }.maxOrNull(),
                    totalLaunches = sorted.sumOf { it.launchCount },
                )
            }
            .sortedByDescending { it.lastLaunchedAt ?: it.clones.maxOf { c -> c.createdAt } }
    }

    fun observeClonesForPackage(packageName: String): Flow<List<CloneInstanceEntity>> =
        cloneDao.observeClonesForPackage(packageName)

    fun observeCloneById(cloneId: Long): Flow<CloneInstanceEntity?> =
        cloneDao.observeCloneById(cloneId)

    suspend fun getCloneById(cloneId: Long): CloneInstanceEntity? =
        cloneDao.getCloneById(cloneId)

    suspend fun loadInstalledApps(): List<InstalledApp> =
        appsProvider.loadInstalledApps()

    suspend fun getAppIcon(packageName: String) =
        appsProvider.getAppIcon(packageName)

    suspend fun getDeviceCapabilities(totalApps: Int): DeviceCloneCapabilities {
        val used = sandboxManager.getTotalWorkspaceSizeBytes()
        return appsProvider.getDeviceCapabilities(totalApps, used)
    }

    suspend fun batchCreateClones(
        request: BatchCloneRequest,
        onProgress: (created: Int, total: Int) -> Unit,
    ): BatchCloneResult = withContext(Dispatchers.IO) {
        val existingCount = cloneDao.getCountForPackage(request.app.packageName)
        val available = (MAX_CLONES_PER_APP - existingCount).coerceAtLeast(0)
        val targetCount = request.count.coerceIn(1, MAX_CLONES_PER_APP).coerceAtMost(available)

        if (targetCount == 0) {
            return@withContext BatchCloneResult(
                createdCount = 0,
                totalForApp = existingCount,
                cappedByLimit = true
            )
        }

        val maxNumber = cloneDao.getMaxCloneNumberForPackage(request.app.packageName) ?: 0
        val newClones = ArrayList<CloneInstanceEntity>(targetCount)
        val now = System.currentTimeMillis()
        val palette = listOf(
            0xFF00D4FFL, 0xFF2DE1C2L, 0xFF6C8CFFL, 0xFFFF6B8BL,
            0xFFFFB020L, 0xFFA855F7L, 0xFF38BDF8L, 0xFF4ADE80L
        )

        for (i in 1..targetCount) {
            val number = maxNumber + i
            val resolvedLabel = formatCloneLabel(
                template = request.labelTemplate,
                appName = request.app.appName,
                number = number
            )
            val virtualId = sandboxManager.generateVirtualAndroidId()
            val spec = sandboxManager.generateVirtualDeviceSpec(
                seedIndex = if (request.randomizeIdentity) number else 1
            )

            val dirRel = sandboxManager.buildSandboxDirRelativePath(request.app.packageName, number)
            if (request.isolateStorage) {
                sandboxManager.provisionSandboxDir(
                    relativePath = dirRel,
                    sourcePackage = request.app.packageName,
                    cloneNumber = number,
                    customLabel = resolvedLabel,
                    virtualAndroidId = virtualId,
                    spec = spec,
                )
            }

            val color = if (request.badgeColorArgb == AUTO_ROTATE_COLOR) {
                palette[(number - 1) % palette.size]
            } else {
                request.badgeColorArgb
            }

            val resolvedWebUrl = request.webSandboxUrl.ifBlank {
                request.app.suggestedWebUrl
                    ?: "https://www.google.com/search?q=${java.net.URLEncoder.encode(request.app.appName, "UTF-8")}+web"
            }

            newClones.add(
                CloneInstanceEntity(
                    sourcePackageName = request.app.packageName,
                    sourceAppName = request.app.appName,
                    cloneNumber = number,
                    customLabel = resolvedLabel,
                    badgeColorArgb = color,
                    badgeStyle = request.badgeStyle.name,
                    virtualAndroidId = virtualId,
                    virtualDeviceProfile = spec.deviceName,
                    virtualOsVersion = spec.osVersion,
                    virtualUserAgent = spec.userAgent,
                    virtualCpuCores = spec.cpuCores,
                    virtualRamGb = spec.ramGb,
                    virtualScreenWidth = spec.screenWidth,
                    virtualScreenHeight = spec.screenHeight,
                    virtualPixelRatio = spec.pixelRatio,
                    virtualTimezone = spec.timezone,
                    virtualLocale = spec.locale,
                    virtualGpuVendor = spec.gpuVendor,
                    virtualGpuRenderer = spec.gpuRenderer,
                    virtualCanvasSeed = spec.canvasSeed,
                    antiFingerprintEnabled = request.randomizeIdentity,
                    blockWebRtc = request.blockWebRtc,
                    blockSensors = request.blockSensors,
                    isolateStorage = request.isolateStorage,
                    sandboxDirName = dirRel,
                    webSandboxUrl = resolvedWebUrl,
                    desktopMode = request.desktopMode,
                    launchMode = request.launchMode.name,
                    createdAt = now + i,
                )
            )
            if (i % 5 == 0 || i == targetCount) {
                onProgress(i, targetCount)
            }
        }

        cloneDao.insertClones(newClones)

        BatchCloneResult(
            createdCount = targetCount,
            totalForApp = existingCount + targetCount,
            cappedByLimit = targetCount < request.count
        )
    }

    suspend fun recordCloneLaunch(clone: CloneInstanceEntity) {
        cloneDao.updateClone(
            clone.copy(
                launchCount = clone.launchCount + 1,
                lastLaunchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateClone(clone: CloneInstanceEntity) {
        cloneDao.updateClone(clone)
    }

    suspend fun regenerateCloneIdentity(clone: CloneInstanceEntity): CloneInstanceEntity {
        val spec = sandboxManager.generateVirtualDeviceSpec(
            seedIndex = clone.cloneNumber + clone.launchCount + (System.currentTimeMillis() % 100).toInt()
        )
        val updated = clone.copy(
            virtualAndroidId = sandboxManager.generateVirtualAndroidId(),
            virtualDeviceProfile = spec.deviceName,
            virtualOsVersion = spec.osVersion,
            virtualUserAgent = spec.userAgent,
            virtualCpuCores = spec.cpuCores,
            virtualRamGb = spec.ramGb,
            virtualScreenWidth = spec.screenWidth,
            virtualScreenHeight = spec.screenHeight,
            virtualPixelRatio = spec.pixelRatio,
            virtualTimezone = spec.timezone,
            virtualLocale = spec.locale,
            virtualGpuVendor = spec.gpuVendor,
            virtualGpuRenderer = spec.gpuRenderer,
            virtualCanvasSeed = spec.canvasSeed,
            antiFingerprintEnabled = true,
        )
        cloneDao.updateClone(updated)
        if (updated.isolateStorage) {
            sandboxManager.provisionSandboxDir(
                relativePath = updated.sandboxDirName,
                sourcePackage = updated.sourcePackageName,
                cloneNumber = updated.cloneNumber,
                customLabel = updated.customLabel,
                virtualAndroidId = updated.virtualAndroidId,
                spec = spec,
            )
        }
        return updated
    }

    suspend fun getSandboxSizeBytes(clone: CloneInstanceEntity): Long =
        sandboxManager.getSandboxSizeBytes(clone.sandboxDirName)

    suspend fun clearCloneCache(clone: CloneInstanceEntity) {
        sandboxManager.clearSandboxCache(clone.sandboxDirName)
        sandboxManager.deleteWebViewProfile(clone.id)
    }

    suspend fun saveSandboxCookies(clone: CloneInstanceEntity, url: String, cookies: String?) {
        sandboxManager.saveSandboxCookies(clone.sandboxDirName, url, cookies)
    }

    suspend fun loadSandboxCookies(clone: CloneInstanceEntity): Map<String, String> =
        sandboxManager.loadSandboxCookies(clone.sandboxDirName)

    suspend fun saveSandboxLocalStorage(clone: CloneInstanceEntity, origin: String, json: String) {
        sandboxManager.saveSandboxLocalStorage(clone.sandboxDirName, origin, json)
    }

    suspend fun loadSandboxLocalStorage(clone: CloneInstanceEntity, origin: String): String? =
        sandboxManager.loadSandboxLocalStorage(clone.sandboxDirName, origin)

    suspend fun loadAllSandboxLocalStorage(clone: CloneInstanceEntity): Map<String, String> =
        sandboxManager.loadAllSandboxLocalStorage(clone.sandboxDirName)

    suspend fun deleteClone(clone: CloneInstanceEntity) {
        cloneDao.deleteCloneById(clone.id)
        sandboxManager.deleteSandboxDir(clone.sandboxDirName)
        sandboxManager.deleteWebViewProfile(clone.id)
    }

    suspend fun deleteClones(clones: List<CloneInstanceEntity>) {
        if (clones.isEmpty()) return
        cloneDao.deleteClonesByIds(clones.map { it.id })
        for (clone in clones) {
            sandboxManager.deleteSandboxDir(clone.sandboxDirName)
            sandboxManager.deleteWebViewProfile(clone.id)
        }
    }

    suspend fun deleteAllForPackage(packageName: String) {
        val clones = cloneDao.getClonesForPackageOnce(packageName)
        cloneDao.deleteAllForPackage(packageName)
        for (clone in clones) {
            sandboxManager.deleteSandboxDir(clone.sandboxDirName)
            sandboxManager.deleteWebViewProfile(clone.id)
        }
    }

    suspend fun deleteAllClones() {
        cloneDao.deleteAllClones()
        sandboxManager.deleteAllSandboxes()
    }

    fun launchNative(packageName: String): Boolean =
        appsProvider.launchPackageNatively(packageName)

    fun pinShortcut(clone: CloneInstanceEntity): Boolean =
        appsProvider.pinCloneShortcut(
            cloneId = clone.id,
            packageName = clone.sourcePackageName,
            customLabel = clone.customLabel,
            cloneNumber = clone.cloneNumber,
            badgeColorArgb = clone.badgeColorArgb.toInt(),
        )

    private fun formatCloneLabel(template: String, appName: String, number: Int): String {
        val clean = template.trim().ifEmpty { "{App} #{N}" }
        return clean
            .replace("{App}", appName)
            .replace("{app}", appName)
            .replace("{N}", number.toString())
            .replace("{NNN}", number.toString().padStart(3, '0'))
    }

    companion object {
        const val MAX_CLONES_PER_APP = 100
        const val AUTO_ROTATE_COLOR = -1L
    }
}
