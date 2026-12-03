package de.solvex.store.domain.repository

import de.solvex.store.domain.model.AppModel
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {
    fun observeStatuses(): Flow<Map<String, DownloadStatus>>
    fun resumePendingUpdates()
    fun getDownloadStatus(packageName: String): Flow<DownloadStatus>
    suspend fun downloadApk(app: AppModel)
    suspend fun installApk(packageName: String, appName: String = "App"): InstallResult
    fun canRequestPackageInstalls(): Boolean
    fun openInstallPermissionSettings(packageName: String)
}

sealed interface DownloadStatus {
    data object Idle : DownloadStatus
    data class Downloading(val progress: Float, val downloadedBytes: Long = 0L, val totalBytes: Long = -1L, val bytesPerSecond: Long = 0L) : DownloadStatus
    data class Success(val fileUri: String) : DownloadStatus
    data object Installing : DownloadStatus
    data class Error(val message: String) : DownloadStatus
}

sealed interface InstallResult {
    data object Started : InstallResult
    data object MissingPermission : InstallResult
    data class Error(val message: String) : InstallResult
}
