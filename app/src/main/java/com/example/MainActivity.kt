package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.ThemeMode
import com.example.data.system.InstalledAppsProvider
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.screens.AppClonesDetailScreen
import com.example.ui.screens.AppsCatalogScreen
import com.example.ui.screens.BatchCloneSheet
import com.example.ui.screens.CloneConfigSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.WebSandboxScreen
import com.example.ui.theme.MultiCloneTheme

private object Routes {
    const val VAULT = "vault"
    const val APPS = "apps"
    const val SETTINGS = "settings"
    const val CLONE_GROUP = "clones/{packageName}"
    const val WEB_SANDBOX = "sandbox/{cloneId}"

    fun cloneGroup(packageName: String) = "clones/${Uri.encode(packageName)}"
    fun webSandbox(cloneId: Long) = "sandbox/$cloneId"
}

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

class MainActivity : ComponentActivity() {

    private val shortcutCloneIdState = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShortcutIntent(intent)

        setContent {
            val viewModel: MainViewModel = viewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val useDarkTheme = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            val pendingCloneId = shortcutCloneIdState.value
            LaunchedEffect(pendingCloneId) {
                if (pendingCloneId != null) {
                    viewModel.launchCloneByIdFromShortcut(pendingCloneId)
                    shortcutCloneIdState.value = null
                }
            }

            MultiCloneTheme(darkTheme = useDarkTheme) {
                MultiCloneAppShell(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val cloneId = intent?.getLongExtra(InstalledAppsProvider.EXTRA_CLONE_ID, -1L) ?: -1L
        if (cloneId > 0L) {
            shortcutCloneIdState.value = cloneId
        }
    }
}

@Composable
private fun MultiCloneAppShell(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val cloneGroups by viewModel.cloneGroups.collectAsStateWithLifecycle()
    val allClones by viewModel.allClones.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val searchQuery by viewModel.appSearchQuery.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.appCategoryFilter.collectAsStateWithLifecycle()
    val batchDialog by viewModel.batchDialog.collectAsStateWithLifecycle()
    val configClone by viewModel.configClone.collectAsStateWithLifecycle()
    val configDiskBytes by viewModel.configCloneDiskBytes.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.OpenAppGroup -> {
                    navController.navigate(Routes.cloneGroup(event.packageName)) {
                        launchSingleTop = true
                    }
                }
                is UiEvent.OpenWebSandbox -> {
                    navController.navigate(Routes.webSandbox(event.cloneId)) {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    val topDestinations = remember {
        listOf(
            TopLevelDestination(
                route = Routes.VAULT,
                labelRes = R.string.nav_vault,
                selectedIcon = Icons.Rounded.Layers,
                unselectedIcon = Icons.Outlined.Layers,
                testTag = "nav_vault"
            ),
            TopLevelDestination(
                route = Routes.APPS,
                labelRes = R.string.nav_apps,
                selectedIcon = Icons.Rounded.Apps,
                unselectedIcon = Icons.Outlined.Apps,
                testTag = "nav_apps"
            ),
            TopLevelDestination(
                route = Routes.SETTINGS,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showTopLevelNav = currentDestination?.route in setOf(Routes.VAULT, Routes.APPS, Routes.SETTINGS)

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavRail) {
                    NavigationBar {
                        topDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail {
                        topDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.VAULT,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.VAULT) {
                        VaultScreen(
                            cloneGroups = cloneGroups,
                            installedAppCount = installedApps.size,
                            loadIcon = viewModel::loadAppIcon,
                            onBrowseApps = { navigateTopLevel(Routes.APPS) },
                            onOpenGroup = { pkg -> navController.navigate(Routes.cloneGroup(pkg)) },
                            onAddMoreClones = { pkg -> viewModel.openBatchCloneByPackage(pkg) },
                            onLaunchClone = viewModel::launchClone,
                            onDeleteGroup = { group ->
                                viewModel.deleteAllForPackage(group.packageName, group.appName)
                            }
                        )
                    }

                    composable(Routes.APPS) {
                        val userCount = remember(installedApps) { installedApps.count { !it.isSystemApp } }
                        val systemCount = remember(installedApps) { installedApps.count { it.isSystemApp } }
                        AppsCatalogScreen(
                            apps = filteredApps,
                            allInstalledCount = installedApps.size,
                            userAppsCount = userCount,
                            systemAppsCount = systemCount,
                            isLoading = isLoadingApps,
                            searchQuery = searchQuery,
                            categoryFilter = categoryFilter,
                            allClones = allClones,
                            loadIcon = viewModel::loadAppIcon,
                            onSearchChange = viewModel::updateAppSearch,
                            onFilterChange = viewModel::updateAppFilter,
                            onRefresh = viewModel::refreshInstalledApps,
                            onCloneApp = viewModel::openBatchCloneForApp
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            preferences = preferences,
                            capabilities = capabilities,
                            totalClonesCount = allClones.size,
                            onThemeChange = viewModel::setThemeMode,
                            onDefaultBatchCountChange = viewModel::setDefaultBatchCount,
                            onShowSystemAppsChange = viewModel::setShowSystemApps,
                            onRandomizeIdentityChange = viewModel::setRandomizeIdentityByDefault,
                            onClearAllClones = viewModel::deleteAllClones
                        )
                    }

                    composable(
                        route = Routes.CLONE_GROUP,
                        arguments = listOf(navArgument("packageName") { type = NavType.StringType })
                    ) { entry ->
                        val pkg = Uri.decode(entry.arguments?.getString("packageName").orEmpty())
                        val clonesFlow = remember(pkg) { viewModel.observeClonesForPackage(pkg) }
                        val clonesForApp by clonesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

                        AppClonesDetailScreen(
                            packageName = pkg,
                            clones = clonesForApp,
                            loadIcon = viewModel::loadAppIcon,
                            onBack = { navController.popBackStack() },
                            onAddMore = { viewModel.openBatchCloneByPackage(pkg) },
                            onLaunchClone = viewModel::launchClone,
                            onConfigureClone = viewModel::openCloneConfig,
                            onPinShortcut = viewModel::pinCloneShortcut,
                            onDeleteSelected = viewModel::deleteSelectedClones
                        )
                    }

                    composable(
                        route = Routes.WEB_SANDBOX,
                        arguments = listOf(navArgument("cloneId") { type = NavType.LongType })
                    ) { entry ->
                        val cloneId = entry.arguments?.getLong("cloneId") ?: -1L
                        val cloneFlow = remember(cloneId) { viewModel.observeCloneById(cloneId) }
                        val clone by cloneFlow.collectAsStateWithLifecycle(initialValue = null)
                        val activeClone = clone
                        if (activeClone != null) {
                            WebSandboxScreen(
                                clone = activeClone,
                                loadCookies = { viewModel.loadSandboxCookies(activeClone) },
                                saveCookies = { url, cookies ->
                                    viewModel.saveSandboxCookies(activeClone, url, cookies)
                                },
                                loadAllLocalStorage = {
                                    viewModel.loadAllSandboxLocalStorage(activeClone)
                                },
                                saveLocalStorage = { origin, json ->
                                    viewModel.saveSandboxLocalStorage(activeClone, origin, json)
                                },
                                onToggleDesktopMode = { enabled ->
                                    viewModel.setCloneDesktopMode(activeClone, enabled)
                                },
                                onClose = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    val activeBatchDialog = batchDialog
    if (activeBatchDialog != null) {
        BatchCloneSheet(
            state = activeBatchDialog,
            loadIcon = viewModel::loadAppIcon,
            onUpdate = viewModel::updateBatchDialog,
            onDismiss = viewModel::dismissBatchDialog,
            onConfirmCreate = viewModel::executeBatchClone
        )
    }

    val activeConfigClone = configClone
    if (activeConfigClone != null) {
        CloneConfigSheet(
            clone = activeConfigClone,
            diskBytes = configDiskBytes,
            loadIcon = viewModel::loadAppIcon,
            onDismiss = viewModel::dismissCloneConfig,
            onSave = viewModel::saveCloneConfig,
            onLaunch = viewModel::launchClone,
            onPinShortcut = viewModel::pinCloneShortcut,
            onRegenerateId = viewModel::regenerateVirtualIdentity,
            onClearCache = viewModel::clearCloneSandboxCache,
            onDelete = viewModel::deleteClone
        )
    }
}
