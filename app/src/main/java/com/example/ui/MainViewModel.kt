package com.example.ui

import android.app.Application
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.BadgeStyle
import com.example.data.local.CloneInstanceEntity
import com.example.data.local.LaunchMode
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.AppCloneGroup
import com.example.data.repository.BatchCloneRequest
import com.example.data.repository.CloneRepository
import com.example.data.system.CloneSandboxManager
import com.example.data.system.DeviceCloneCapabilities
import com.example.data.system.InstalledApp
import com.example.data.system.InstalledAppsProvider
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppCategoryFilter(val label: String) {
    ALL("All"),
    USER("User Apps"),
    SYSTEM("System"),
}

data class BatchCloneDialogState(
    val app: InstalledApp,
    val existingCount: Int,
    val maxAddable: Int,
    val requestedCount: Int,
    val labelTemplate: String = "{App} #{N}",
    val badgeColorArgb: Long = CloneRepository.AUTO_ROTATE_COLOR,
    val badgeStyle: BadgeStyle = BadgeStyle.PILL,
    val randomizeIdentity: Boolean = true,
    val isolateStorage: Boolean = true,
    val blockWebRtc: Boolean = true,
    val blockSensors: Boolean = true,
    val launchMode: LaunchMode = LaunchMode.WEB_SANDBOX,
    val webSandboxUrl: String = app.suggestedWebUrl.orEmpty(),
    val desktopMode: Boolean = false,
    val isCreating: Boolean = false,
    val createdProgress: Int = 0,
    val totalProgress: Int = 0,
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class OpenAppGroup(val packageName: String) : UiEvent
    data class OpenWebSandbox(val cloneId: Long) : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val appsProvider = InstalledAppsProvider(application)
    private val sandboxManager = CloneSandboxManager(application)
    private val repository = CloneRepository(database.cloneDao(), appsProvider, sandboxManager)
    private val prefsRepo = UserPreferencesRepository(application)

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    val allClones: StateFlow<List<CloneInstanceEntity>> = repository.allClones.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val cloneGroups: StateFlow<List<AppCloneGroup>> = repository.cloneGroups.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _appSearchQuery = MutableStateFlow("")
    val appSearchQuery: StateFlow<String> = _appSearchQuery.asStateFlow()

    private val _appCategoryFilter = MutableStateFlow(AppCategoryFilter.ALL)
    val appCategoryFilter: StateFlow<AppCategoryFilter> = _appCategoryFilter.asStateFlow()

    val filteredApps: StateFlow<List<InstalledApp>> = combine(
        _installedApps,
        _appSearchQuery,
        _appCategoryFilter,
        preferences
    ) { apps, query, filter, prefs ->
        val q = query.trim().lowercase()
        apps.filter { app ->
            val matchesFilter = when (filter) {
                AppCategoryFilter.ALL -> prefs.showSystemApps || !app.isSystemApp
                AppCategoryFilter.USER -> !app.isSystemApp
                AppCategoryFilter.SYSTEM -> app.isSystemApp
            }
            val matchesQuery = q.isEmpty() ||
                app.appName.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _batchDialog = MutableStateFlow<BatchCloneDialogState?>(null)
    val batchDialog: StateFlow<BatchCloneDialogState?> = _batchDialog.asStateFlow()

    private val _configClone = MutableStateFlow<CloneInstanceEntity?>(null)
    val configClone: StateFlow<CloneInstanceEntity?> = _configClone.asStateFlow()

    private val _configCloneDiskBytes = MutableStateFlow(0L)
    val configCloneDiskBytes: StateFlow<Long> = _configCloneDiskBytes.asStateFlow()

    private val _capabilities = MutableStateFlow<DeviceCloneCapabilities?>(null)
    val capabilities: StateFlow<DeviceCloneCapabilities?> = _capabilities.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        refreshInstalledApps()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            val apps = repository.loadInstalledApps()
            _installedApps.value = apps
            _capabilities.value = repository.getDeviceCapabilities(apps.size)
            _isLoadingApps.value = false
        }
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            _capabilities.value = repository.getDeviceCapabilities(_installedApps.value.size)
        }
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        return repository.getAppIcon(packageName)
    }

    fun updateAppSearch(query: String) {
        _appSearchQuery.value = query
    }

    fun updateAppFilter(filter: AppCategoryFilter) {
        _appCategoryFilter.value = filter
    }

    fun openBatchCloneForApp(app: InstalledApp) {
        val existingCount = allClones.value.count { it.sourcePackageName == app.packageName }
        val maxAddable = (CloneRepository.MAX_CLONES_PER_APP - existingCount).coerceAtLeast(0)
        if (maxAddable == 0) {
            _events.tryEmit(
                UiEvent.ShowMessage("${app.appName} already reached the 100-clone maximum.")
            )
            return
        }
        val defaultCount = preferences.value.defaultBatchCount.coerceIn(1, maxAddable)
        _batchDialog.value = BatchCloneDialogState(
            app = app,
            existingCount = existingCount,
            maxAddable = maxAddable,
            requestedCount = defaultCount,
            randomizeIdentity = preferences.value.randomizeIdentityByDefault,
        )
    }

    fun openBatchCloneByPackage(packageName: String) {
        val app = _installedApps.value.firstOrNull { it.packageName == packageName }
        if (app != null) {
            openBatchCloneForApp(app)
        } else {
            _events.tryEmit(UiEvent.ShowMessage("App package not found on device."))
        }
    }

    fun updateBatchDialog(transform: (BatchCloneDialogState) -> BatchCloneDialogState) {
        _batchDialog.update { current -> current?.let(transform) }
    }

    fun dismissBatchDialog() {
        if (_batchDialog.value?.isCreating == true) return
        _batchDialog.value = null
    }

    fun executeBatchClone() {
        val state = _batchDialog.value ?: return
        if (state.isCreating) return

        viewModelScope.launch {
            _batchDialog.update {
                it?.copy(
                    isCreating = true,
                    createdProgress = 0,
                    totalProgress = state.requestedCount
                )
            }
            val result = repository.batchCreateClones(
                request = BatchCloneRequest(
                    app = state.app,
                    count = state.requestedCount,
                    labelTemplate = state.labelTemplate,
                    badgeColorArgb = state.badgeColorArgb,
                    badgeStyle = state.badgeStyle,
                    randomizeIdentity = state.randomizeIdentity,
                    isolateStorage = state.isolateStorage,
                    blockWebRtc = state.blockWebRtc,
                    blockSensors = state.blockSensors,
                    launchMode = state.launchMode,
                    webSandboxUrl = state.webSandboxUrl,
                    desktopMode = state.desktopMode,
                ),
                onProgress = { created, total ->
                    _batchDialog.update {
                        it?.copy(createdProgress = created, totalProgress = total)
                    }
                }
            )
            _batchDialog.value = null
            refreshCapabilities()
            if (result.createdCount > 0) {
                val msg = "Created ${result.createdCount} clones for ${state.app.appName} (${result.totalForApp}/100)"
                _events.emit(UiEvent.ShowMessage(msg))
                _events.emit(UiEvent.OpenAppGroup(state.app.packageName))
            } else {
                _events.emit(UiEvent.ShowMessage("${state.app.appName} is already at 100/100 clones."))
            }
        }
    }

    fun observeClonesForPackage(packageName: String) =
        repository.observeClonesForPackage(packageName)

    fun observeCloneById(cloneId: Long) =
        repository.observeCloneById(cloneId)

    fun launchClone(clone: CloneInstanceEntity) {
        viewModelScope.launch {
            repository.recordCloneLaunch(clone)
            if (clone.launchMode == LaunchMode.WEB_SANDBOX.name && clone.webSandboxUrl.isNotBlank()) {
                _events.emit(UiEvent.OpenWebSandbox(clone.id))
            } else {
                val launched = repository.launchNative(clone.sourcePackageName)
                if (!launched) {
                    _events.emit(
                        UiEvent.ShowMessage("Could not launch ${clone.sourceAppName}. Try Web Sandbox mode in Configure.")
                    )
                }
            }
        }
    }

    fun launchCloneByIdFromShortcut(cloneId: Long) {
        if (cloneId <= 0L) return
        viewModelScope.launch {
            val clone = repository.getCloneById(cloneId)
            if (clone != null) {
                launchClone(clone)
            } else {
                _events.emit(UiEvent.ShowMessage("Clone shortcut target no longer exists."))
            }
        }
    }

    fun pinCloneShortcut(clone: CloneInstanceEntity) {
        val ok = repository.pinShortcut(clone)
        _events.tryEmit(
            UiEvent.ShowMessage(
                if (ok) "Requested Home Screen shortcut for ${clone.customLabel}"
                else "Pinned shortcuts are not supported by this launcher."
            )
        )
    }

    fun openCloneConfig(clone: CloneInstanceEntity) {
        _configClone.value = clone
        viewModelScope.launch {
            _configCloneDiskBytes.value = repository.getSandboxSizeBytes(clone)
        }
    }

    fun dismissCloneConfig() {
        _configClone.value = null
    }

    fun saveCloneConfig(updated: CloneInstanceEntity) {
        viewModelScope.launch {
            repository.updateClone(updated)
            _configClone.value = null
            _events.emit(UiEvent.ShowMessage("Updated ${updated.customLabel}"))
        }
    }

    fun setCloneDesktopMode(clone: CloneInstanceEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateClone(clone.copy(desktopMode = enabled))
        }
    }

    fun regenerateVirtualIdentity(clone: CloneInstanceEntity) {
        viewModelScope.launch {
            val updated = repository.regenerateCloneIdentity(clone)
            _configClone.value = updated
            _configCloneDiskBytes.value = repository.getSandboxSizeBytes(updated)
            _events.emit(UiEvent.ShowMessage("Regenerated Virtual ID for ${updated.customLabel}"))
        }
    }

    fun clearCloneSandboxCache(clone: CloneInstanceEntity) {
        viewModelScope.launch {
            repository.clearCloneCache(clone)
            _configCloneDiskBytes.value = repository.getSandboxSizeBytes(clone)
            refreshCapabilities()
            _events.emit(UiEvent.ShowMessage("Cleared sandbox cache for ${clone.customLabel}"))
        }
    }

    fun deleteClone(clone: CloneInstanceEntity) {
        viewModelScope.launch {
            repository.deleteClone(clone)
            if (_configClone.value?.id == clone.id) {
                _configClone.value = null
            }
            refreshCapabilities()
            _events.emit(UiEvent.ShowMessage("Deleted ${clone.customLabel}"))
        }
    }

    fun deleteSelectedClones(clones: List<CloneInstanceEntity>) {
        viewModelScope.launch {
            repository.deleteClones(clones)
            refreshCapabilities()
            _events.emit(UiEvent.ShowMessage("Deleted ${clones.size} clone instances"))
        }
    }

    fun deleteAllForPackage(packageName: String, appName: String) {
        viewModelScope.launch {
            repository.deleteAllForPackage(packageName)
            refreshCapabilities()
            _events.emit(UiEvent.ShowMessage("Removed all clones of $appName"))
        }
    }

    fun deleteAllClones() {
        viewModelScope.launch {
            repository.deleteAllClones()
            refreshCapabilities()
            _events.emit(UiEvent.ShowMessage("Cleared all clone instances and sandboxes"))
        }
    }

    suspend fun loadSandboxCookies(clone: CloneInstanceEntity): Map<String, String> =
        repository.loadSandboxCookies(clone)

    suspend fun saveSandboxCookies(clone: CloneInstanceEntity, url: String, cookies: String?) {
        repository.saveSandboxCookies(clone, url, cookies)
    }

    suspend fun loadSandboxLocalStorage(clone: CloneInstanceEntity, origin: String): String? =
        repository.loadSandboxLocalStorage(clone, origin)

    suspend fun saveSandboxLocalStorage(clone: CloneInstanceEntity, origin: String, json: String) {
        repository.saveSandboxLocalStorage(clone, origin, json)
    }

    suspend fun loadAllSandboxLocalStorage(clone: CloneInstanceEntity): Map<String, String> =
        repository.loadAllSandboxLocalStorage(clone)

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDefaultBatchCount(count: Int) {
        viewModelScope.launch { prefsRepo.setDefaultBatchCount(count) }
    }

    fun setShowSystemApps(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowSystemApps(show) }
    }

    fun setRandomizeIdentityByDefault(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setRandomizeIdentityByDefault(enabled) }
    }
}
