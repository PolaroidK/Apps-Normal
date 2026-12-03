package de.solvex.store.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.solvex.store.domain.repository.DownloadStatus
import de.solvex.store.domain.repository.TransferStatus
import de.solvex.store.ui.admin.AdminUserManagementScreen
import de.solvex.store.ui.admin.AdminViewModel
import de.solvex.store.ui.auth.AuthViewModel
import de.solvex.store.ui.detail.AppDetailScreen
import de.solvex.store.ui.settings.SettingsScreen
import de.solvex.store.ui.store.StoreScreen
import de.solvex.store.ui.store.StoreViewModel
import de.solvex.store.data.ThemeMode

@Composable
fun AppNavGraph(
    currentDestination: MainDestination,
    storeViewModel: StoreViewModel,
    authViewModel: AuthViewModel,
    adminViewModel: AdminViewModel,
    isAdmin: Boolean,
    hasWatch: Boolean,
    themeMode: ThemeMode,
    onNavigate: (MainDestination) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val catalogState by storeViewModel.uiState.collectAsState()
    val greetingName = authViewModel.currentUserGreetingName
    val savedScreens = rememberSaveableStateHolder()
    BackHandler(enabled = currentDestination is MainDestination.AppDetail || currentDestination == MainDestination.Admin) {
        onNavigate(if (currentDestination is MainDestination.AppDetail) currentDestination.origin else MainDestination.Settings)
    }
    AnimatedContent(
        targetState = currentDestination,
        transitionSpec = {
            val forward = targetState.navigationOrder() >= initialState.navigationOrder()
            val offset = if (forward) 56 else -56

            (fadeIn(animationSpec = tween(180, delayMillis = 40)) +
                slideInHorizontally(
                    animationSpec = tween(260),
                    initialOffsetX = { offset }
                ))
                .togetherWith(
                    fadeOut(animationSpec = tween(140)) +
                        slideOutHorizontally(
                            animationSpec = tween(220),
                            targetOffsetX = { -offset / 2 }
                        )
                )
                .using(SizeTransform(clip = false))
        },
        label = "NavTransition"
    ) { targetDest ->
        savedScreens.SaveableStateProvider(targetDest.toString()) {
        when (val dest = targetDest) {
            MainDestination.Store, MainDestination.Installed, MainDestination.Updates, MainDestination.WatchApps -> {
                val watchCatalog = dest == MainDestination.WatchApps
                if (watchCatalog && !hasWatch) return@SaveableStateProvider

                val apps by when (dest) {
                    MainDestination.Installed -> storeViewModel.installedApps
                    MainDestination.Updates -> storeViewModel.updatesAvailable
                    MainDestination.WatchApps -> storeViewModel.watchCatalog
                    else -> storeViewModel.discoverApps
                }.collectAsStateWithLifecycle()
                val isRefreshing by storeViewModel.isRefreshing.collectAsState()
                val downloadStatuses by storeViewModel.downloadStatuses.collectAsState()
                val watchStatus by storeViewModel.watchStatus.collectAsState()

                val watchTransfers by storeViewModel.watchTransferStatuses.collectAsState()

                StoreScreen(
                    destination = dest,
                    uiState = filteredCatalogState(catalogState, apps, isRefreshing),
                    downloadStatuses = downloadStatuses,
                    isRefreshing = isRefreshing,
                    hasWatch = hasWatch,
                    watchStatus = watchStatus,
                    greetingName = greetingName,
                    onRefresh = { storeViewModel.refresh() },
                    onAppClick = { app -> onNavigate(MainDestination.AppDetail(app.id, dest)) },
                    onInstallClick = { app ->
                        val entry = apps.firstOrNull { it.app.id == app.id }
                        if (entry != null) {
                            if (entry.usesWatchAction(dest, hasWatch)) {
                                storeViewModel.installOnWatch(app)
                            } else {
                                handlePhoneInstallClick(entry, downloadStatuses, storeViewModel)
                            }
                        }
                    },
                    onUpdateAllClick = storeViewModel::updateAll,
                    watchTransfers = watchTransfers
                )
            }
            is MainDestination.AppDetail -> {
                val allApps by storeViewModel.allApps.collectAsState()
                val downloadStatuses by storeViewModel.downloadStatuses.collectAsState()
                val appWithStatus = allApps.find { it.app.id == dest.appId }

                val watchDetails = dest.origin.topLevelDestination() == MainDestination.WatchApps ||
                    appWithStatus?.isWatchOnlyApp == true ||
                    appWithStatus?.usesWatchAction(dest.origin, hasWatch) == true
                if (watchDetails && !hasWatch) return@SaveableStateProvider

                if (appWithStatus != null) {
                    val watchTransferStatuses by storeViewModel.watchTransferStatuses.collectAsState()
                    val watchStatus by storeViewModel.watchStatus.collectAsState()
                    
                    AppDetailScreen(
                        app = appWithStatus.app,
                        downloadStatus = if (watchDetails) DownloadStatus.Idle else downloadStatuses[appWithStatus.app.packageName] ?: DownloadStatus.Idle,
                        isInstalled = if (watchDetails) appWithStatus.isWatchInstalled else appWithStatus.isInstalled,
                        hasUpdate = if (watchDetails) appWithStatus.hasWatchUpdate else appWithStatus.hasUpdate,
                        watchDetails = watchDetails,
                        hasWatch = hasWatch,
                        isWatchInstalled = appWithStatus.isWatchInstalled,
                        hasWatchUpdate = appWithStatus.hasWatchUpdate,
                        watchTransferStatus = watchTransferStatuses[appWithStatus.app.packageName] ?: TransferStatus.Idle,
                        watchStatus = watchStatus,
                        onBackClick = { onNavigate(dest.origin) },
                        onInstallClick = { handlePhoneInstallClick(appWithStatus, downloadStatuses, storeViewModel) },
                        onWatchInstallClick = { app ->
                            storeViewModel.installOnWatch(app)
                        },
                        onRateClick = { appId, ratingInput ->
                            storeViewModel.rateApp(
                                appId = appId,
                                rating = ratingInput.rating,
                                improvementText = ratingInput.improvementText,
                                displayName = ratingInput.displayName,
                                email = ratingInput.email
                            )
                        }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("App nicht gefunden")
                    }
                }
            }
            MainDestination.Admin -> {
                if (isAdmin) {
                    val adminUiState by adminViewModel.uiState.collectAsState()
                    val watchStatus by storeViewModel.watchStatus.collectAsState()
                    AdminUserManagementScreen(
                        uiState = adminUiState,
                        greetingName = greetingName,
                        hasWatch = hasWatch,
                        watchStatus = watchStatus,
                        onCreateUser = adminViewModel::createUser,
                        onResetState = { adminViewModel.resetState() },
                        onBackClick = { onNavigate(MainDestination.Settings) }
                    )
                } else {
                    onNavigate(MainDestination.Settings)
                }
            }
            MainDestination.Settings -> {
                val selfUpdateState by storeViewModel.selfUpdateState.collectAsState()
                val downloadStatuses by storeViewModel.downloadStatuses.collectAsState()
                val changePasswordState by authViewModel.changePasswordState.collectAsState()
                val watchStatus by storeViewModel.watchStatus.collectAsState()
                SettingsScreen(
                    userEmail = authViewModel.currentUserEmail,
                    greetingName = greetingName,
                    selfUpdateState = selfUpdateState,
                    selfDownloadStatus = downloadStatuses[de.solvex.store.BuildConfig.APPLICATION_ID] ?: DownloadStatus.Idle,
                    onCheckSelfUpdate = storeViewModel::checkSelfUpdate,
                    onInstallSelfUpdate = storeViewModel::startSelfUpdate,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    changePasswordState = changePasswordState,
                    onChangePasswordClick = { currentPassword, newPassword, confirmPassword ->
                        authViewModel.changePassword(currentPassword, newPassword, confirmPassword)
                    },
                    onPasswordStateShown = { authViewModel.resetChangePasswordState() },
                    isAdmin = isAdmin,
                    hasWatch = hasWatch,
                    watchStatus = watchStatus,
                    onAdminClick = { onNavigate(MainDestination.Admin) },
                    onLogoutClick = { authViewModel.logout() }
                )
            }
        }
    }
    }
}

private fun MainDestination.navigationOrder(): Int = when (this) {
    MainDestination.Store -> 0
    MainDestination.Installed -> 1
    MainDestination.WatchApps -> 2
    MainDestination.Updates -> 3
    MainDestination.Settings, MainDestination.Admin -> 4
    is MainDestination.AppDetail -> 5
}

private fun handlePhoneInstallClick(
    entry: StoreViewModel.AppWithUpdateStatus,
    downloadStatuses: Map<String, DownloadStatus>,
    viewModel: StoreViewModel
) {
    val app = entry.app
    when {
        downloadStatuses[app.packageName] is DownloadStatus.Success -> viewModel.installApp(app.packageName)
        entry.hasUpdate || !entry.isInstalled -> viewModel.downloadApp(app)
        else -> viewModel.launchApp(app.packageName)
    }
}

internal fun StoreViewModel.AppWithUpdateStatus.usesWatchAction(
    destination: MainDestination,
    hasWatch: Boolean
): Boolean = hasWatch && (destination == MainDestination.WatchApps ||
    (destination == MainDestination.Updates && hasWatchUpdate && (isWatchOnlyApp || !hasUpdate)))

internal fun filteredCatalogState(
    catalog: StoreViewModel.StoreUiState,
    apps: List<StoreViewModel.AppWithUpdateStatus>,
    refreshing: Boolean
): StoreViewModel.StoreUiState = when {
    catalog is StoreViewModel.StoreUiState.Error -> catalog
    catalog is StoreViewModel.StoreUiState.Loading || (refreshing && apps.isEmpty()) -> StoreViewModel.StoreUiState.Loading
    else -> StoreViewModel.StoreUiState.Success(apps)
}
