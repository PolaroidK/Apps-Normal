package de.solvex.store.ui.store

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.model.withoutStoreApp
import de.solvex.store.BuildConfig
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import de.solvex.store.domain.repository.AppRepository
import de.solvex.store.domain.repository.DownloadRepository
import de.solvex.store.domain.repository.DownloadStatus
import de.solvex.store.domain.repository.InstallResult
import de.solvex.store.domain.repository.PackageRepository
import de.solvex.store.domain.repository.TransferStatus
import de.solvex.store.domain.repository.WearableRepository
import de.solvex.store.service.UpdateSubscriptionSync
import de.solvex.store.domain.repository.WatchAppInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StoreViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val downloadRepository: DownloadRepository,
    private val packageRepository: PackageRepository,
    private val wearableRepository: WearableRepository,
    private val updateNotificationSubscriptions: UpdateSubscriptionSync
) : ViewModel() {

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _downloadStatuses = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())
    val downloadStatuses: StateFlow<Map<String, DownloadStatus>> = _downloadStatuses.asStateFlow()

    private val _installedStateRefresh = MutableStateFlow(0)
    private val _watchAppsRefresh = MutableStateFlow(0)

    private val watchApps: StateFlow<List<WatchAppInfo>> = _watchAppsRefresh
        .flatMapLatest {
            wearableRepository.getWatchApps()
                .onStart { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasWatch: StateFlow<Boolean> = wearableRepository.hasConnectedWatch()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), false)

    private val _watchTransferStatuses = MutableStateFlow<Map<String, TransferStatus>>(emptyMap())
    val watchTransferStatuses: StateFlow<Map<String, TransferStatus>> = _watchTransferStatuses.asStateFlow()

    enum class WatchStatus { Idle, Checking, Ready, Offline }
    val watchStatus: StateFlow<WatchStatus> = wearableRepository.observeWatchStatus()
        .map { state ->
            when (state) {
                de.solvex.store.domain.repository.WatchState.Idle -> WatchStatus.Idle
                de.solvex.store.domain.repository.WatchState.Checking -> WatchStatus.Checking
                de.solvex.store.domain.repository.WatchState.Ready -> WatchStatus.Ready
                de.solvex.store.domain.repository.WatchState.Offline -> WatchStatus.Offline
            }
        }
        .onEach { if (it == WatchStatus.Ready) _watchAppsRefresh.update { value -> value + 1 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WatchStatus.Idle)

    private val catalogError = MutableStateFlow<String?>(null)
    private val refreshError = MutableStateFlow<String?>(null)
    private val catalogReady = MutableStateFlow(false)

    val allApps: StateFlow<List<AppWithUpdateStatus>> = combine(
        appRepository.getApps()
            .map { it.withoutStoreApp(BuildConfig.APPLICATION_ID) }
            .onEach {
                catalogError.value = null
                refreshError.value = null
                catalogReady.value = true
            }
            .retryWhen { cause, attempt ->
                if (cause is CancellationException) return@retryWhen false
                catalogError.value = "Der App-Katalog konnte nicht geladen werden. Die Verbindung wird erneut versucht."
                emit(emptyList())
                delay((1_000L shl attempt.coerceAtMost(6).toInt()))
                true
            },
        watchApps,
        _installedStateRefresh,
    ) { apps, watchApps, _ ->
        val installedWatchApps = watchApps.associateBy { it.packageName }
        apps.map { app ->
            val phoneInstalled = packageRepository.isAppInstalled(app.packageName)
            val phoneHasUpdate = phoneInstalled &&
                packageRepository.getInstalledVersionCode(app.packageName) < app.versionCode
            val watchApp = if (app.offersWatchInstallation) {
                app.watchPackageCandidates().firstNotNullOfOrNull { installedWatchApps[it] }
            } else null
            val watchInstalled = watchApp != null
            val watchHasUpdate = watchApp.hasUpdateFor(app)

            AppWithUpdateStatus(
                app = app,
                isInstalled = phoneInstalled,
                hasUpdate = phoneHasUpdate,
                isWatchInstalled = watchInstalled,
                hasWatchUpdate = watchHasUpdate,
                isWatchOnlyApp = app.isWatchOnlyApp
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<StoreUiState> = combine(allApps, catalogError, catalogReady, refreshError) { apps, error, ready, refreshFailure ->
        when {
            error != null -> StoreUiState.Error(error)
            refreshFailure != null && apps.isEmpty() -> StoreUiState.Error(refreshFailure)
            !ready -> StoreUiState.Loading
            apps.isEmpty() -> StoreUiState.Empty
            else -> StoreUiState.Success(apps)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StoreUiState.Loading)

    val updatesAvailable: StateFlow<List<AppWithUpdateStatus>> = combine(allApps, hasWatch) { apps, connected ->
        apps.filter { (!it.isWatchOnlyApp && it.hasUpdate) || (connected && it.hasWatchUpdate) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val discoverApps: StateFlow<List<AppWithUpdateStatus>> = allApps
        .map { apps -> apps.filter { !it.isWatchOnlyApp && !it.isInstalled } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val installedApps: StateFlow<List<AppWithUpdateStatus>> = allApps
        .map { apps -> apps.filter { !it.isWatchOnlyApp && it.isInstalled } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchCatalog: StateFlow<List<AppWithUpdateStatus>> = allApps
        .map { apps -> apps.filter { it.app.offersWatchInstallation } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val refreshPolicy = de.solvex.store.domain.model.RefreshPolicy()

    init {
        updateNotificationSubscriptions.start()
        downloadRepository.observeStatuses().onEach { statuses ->
            val finished = _downloadStatuses.value.keys - statuses.keys
            _downloadStatuses.value = statuses
            if (finished.isNotEmpty()) _installedStateRefresh.update { it + 1 }
        }.launchIn(viewModelScope)
        downloadRepository.resumePendingUpdates()
        refresh()
    }

    fun refresh(force: Boolean = true) {
        if (_isRefreshing.value) return
        if (!force && !refreshPolicy.isDue(android.os.SystemClock.elapsedRealtime())) return
        _isRefreshing.value = true
        viewModelScope.launch {
            try {
                withTimeout(20_000) { appRepository.refreshApps() }
                refreshError.value = null
                refreshPolicy.recordSuccess(android.os.SystemClock.elapsedRealtime())
                android.util.Log.d("StoreViewModel", "Refresh erfolgreich abgeschlossen.")
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                android.util.Log.e("StoreViewModel", "Fehler beim App-Refresh: ${e.message}", e)
                if (allApps.value.isEmpty()) {
                    refreshError.value = "Der App-Katalog konnte nicht aktualisiert werden. Prüfe deine Verbindung."
                }
            } finally {
                _isRefreshing.value = false
                _watchAppsRefresh.update { it + 1 }
                android.util.Log.d("StoreViewModel", "isRefreshing auf false gesetzt.")
            }
        }
    }

    fun refreshStoreState() {
        updateNotificationSubscriptions.refresh()
        _installedStateRefresh.update { it + 1 }
        _watchAppsRefresh.update { it + 1 }
        refresh(force = false)
    }

    fun refreshInstalledState(packageName: String? = null, installFailed: Boolean = false) {
        updateNotificationSubscriptions.refresh()
        if (packageName != null) {
            if (installFailed) {
                _downloadStatuses.update { it - packageName }
                _installedStateRefresh.update { it + 1 }
                refresh()
                return
            }
            viewModelScope.launch {
                waitForInstalledPackage(packageName)
                updateNotificationSubscriptions.refresh()
                _installedStateRefresh.update { it + 1 }
                refresh()
            }
        } else {
            val installedPackages = _downloadStatuses.value
                .filter { it.value is DownloadStatus.Installing }
                .keys
                .filter { packageRepository.isAppInstalled(it) }
            
            if (installedPackages.isNotEmpty()) {
                _downloadStatuses.update { it - installedPackages }
            }
            _installedStateRefresh.update { it + 1 }
            updateNotificationSubscriptions.refresh()
            refresh()
        }
    }

    private suspend fun waitForInstalledPackage(packageName: String) {
        repeat(INSTALL_STATUS_RETRY_COUNT) {
            if (packageRepository.isAppInstalled(packageName)) {
                _downloadStatuses.update { it - packageName }
                return
            }
            delay(INSTALL_STATUS_RETRY_DELAY_MS)
        }
    }

    fun downloadApp(app: AppModel) {
        viewModelScope.launch {
            try {
                downloadRepository.downloadApk(app)
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                _downloadStatuses.update {
                    it + (app.packageName to DownloadStatus.Error(error.message ?: "Download konnte nicht gestartet werden."))
                }
            }
        }
    }

    fun installApp(packageName: String) {
        viewModelScope.launch {
            val appWithStatus = allApps.value.firstOrNull { it.app.packageName == packageName }
            val appName = appWithStatus?.app?.appName ?: if (packageName == BuildConfig.APPLICATION_ID) "Solvex" else "App"

            val previousStatus = _downloadStatuses.value[packageName]

            _downloadStatuses.update { it + (packageName to DownloadStatus.Installing) }

            val result = downloadRepository.installApk(packageName, appName)

            when (result) {
                InstallResult.Started -> {
                    // Status bleibt auf Installing
                }
                InstallResult.MissingPermission -> {
                    if (previousStatus is DownloadStatus.Success) {
                        _downloadStatuses.update { it + (packageName to previousStatus) }
                    } else {
                        _downloadStatuses.update { it + (packageName to DownloadStatus.Idle) }
                    }
                }
                is InstallResult.Error -> {
                    _downloadStatuses.update { it + (packageName to DownloadStatus.Error(result.message)) }
                }
            }
        }
    }

    fun launchApp(packageName: String) {
        packageRepository.launchApp(packageName)
    }

    sealed interface SelfUpdateState {
        data object Idle : SelfUpdateState
        data object Checking : SelfUpdateState
        data object Current : SelfUpdateState
        data object Unavailable : SelfUpdateState
        data class Available(val app: AppModel) : SelfUpdateState
        data object Error : SelfUpdateState
    }

    private val _selfUpdateState = MutableStateFlow<SelfUpdateState>(SelfUpdateState.Idle)
    val selfUpdateState = _selfUpdateState.asStateFlow()

    fun checkSelfUpdate() {
        if (_selfUpdateState.value == SelfUpdateState.Checking) return
        _selfUpdateState.value = SelfUpdateState.Checking
        viewModelScope.launch {
            try {
                val app = withTimeout(20_000) { appRepository.checkStoreUpdate(BuildConfig.APPLICATION_ID) }
                _selfUpdateState.value = when {
                    app == null -> SelfUpdateState.Unavailable
                    app.versionCode > BuildConfig.VERSION_CODE -> SelfUpdateState.Available(app)
                    else -> SelfUpdateState.Current
                }
            } catch (_: TimeoutCancellationException) {
                _selfUpdateState.value = SelfUpdateState.Error
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _selfUpdateState.value = SelfUpdateState.Error
            }
        }
    }

    fun startSelfUpdate() {
        val status = _downloadStatuses.value[BuildConfig.APPLICATION_ID]
        if (status is DownloadStatus.Downloading || status is DownloadStatus.Installing) return
        if (_downloadStatuses.value[BuildConfig.APPLICATION_ID] is DownloadStatus.Success) {
            installApp(BuildConfig.APPLICATION_ID)
        } else {
            val available = _selfUpdateState.value as? SelfUpdateState.Available ?: return
            downloadApp(available.app)
        }
    }

    fun updateAll() {
        viewModelScope.launch {
            val appsToUpdate = allApps.value.filter { it.hasAnyUpdate }
            appsToUpdate.forEach { appWithStatus ->
                if (appWithStatus.hasUpdate && appWithStatus.app.apkUrl.isNotBlank()) {
                    downloadApp(appWithStatus.app)
                }
                if (appWithStatus.hasWatchUpdate) {
                    installOnWatch(appWithStatus.app)
                }
            }
        }
    }

    fun installOnWatch(app: AppModel) {
        if (!hasWatch.value || !app.offersWatchInstallation) return
        val status = _watchTransferStatuses.value[app.packageName]
        if (status == TransferStatus.Connecting || status is TransferStatus.Transferring) return
        _watchTransferStatuses.update { it + (app.packageName to TransferStatus.Connecting) }
        viewModelScope.launch {
            wearableRepository.sendApkToWatch(app.packageName, app.wearApkUrl)
                .collect { status ->
                    _watchTransferStatuses.update { it + (app.packageName to status) }
                    if (status is TransferStatus.Success) {
                        _watchAppsRefresh.update { it + 1 }
                    }
                }
        }
    }

    fun rateApp(
        appId: String,
        rating: Int,
        improvementText: String,
        displayName: String,
        email: String
    ) {
        viewModelScope.launch {
            appRepository.rateApp(appId, rating, improvementText, displayName, email)
        }
    }

    sealed class StoreUiState {
        object Loading : StoreUiState()
        data class Success(val apps: List<AppWithUpdateStatus>) : StoreUiState()
        object Empty : StoreUiState()
        data class Error(val message: String) : StoreUiState()
    }

    data class AppWithUpdateStatus(
        val app: AppModel,
        val isInstalled: Boolean,
        val hasUpdate: Boolean,
        val isWatchInstalled: Boolean = false,
        val hasWatchUpdate: Boolean = false,
        val isWatchOnlyApp: Boolean = false
    ) {
        val hasAnyUpdate: Boolean
            get() = hasUpdate || hasWatchUpdate
    }

    private companion object {
        const val INSTALL_STATUS_RETRY_COUNT = 16
        const val INSTALL_STATUS_RETRY_DELAY_MS = 500L
    }
}

private fun WatchAppInfo?.hasUpdateFor(app: AppModel): Boolean {
    if (this == null) return false
    val targetVersionCode = app.wearVersionCode.takeIf { it > 0L } ?: app.versionCode
    return targetVersionCode > 0L && versionCode < targetVersionCode
}

private fun AppModel.watchPackageCandidates(): List<String> {
    return listOf(
        wearPackageName,
        packageName,
        "$packageName.watch"
    ).filter { it.isNotBlank() }.distinct()
}
