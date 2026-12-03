package de.solvex.store.domain.repository

import kotlinx.coroutines.flow.Flow

interface WearableRepository {
    /**
     * Liefert eine Liste aller verbundenen Wear OS Geräte.
     */
    fun getConnectedNodes(): Flow<List<String>>

    /**
     * Prüft, ob mindestens eine Uhr verbunden ist.
     */
    fun hasConnectedWatch(): Flow<Boolean>

    /**
     * Startet den Transfer einer APK zur Uhr und liefert den Fortschritt.
     * Nutzt entweder die lokale Datei oder lädt sie bei Bedarf nach.
     */
    fun sendApkToWatch(packageName: String, apkUrl: String): Flow<TransferStatus>

    /**
     * Führt einen Ping-Pong Test mit der Uhr durch.
     */
    fun pingWatch(): Flow<Boolean>

    /**
     * Beobachtet dauerhaft, ob eine Uhr mit installierter/geöffneter App erreichbar ist.
     */
    fun observeWatchStatus(): Flow<WatchState>

    /**
     * Fordert die Liste der installierten Apps von der Uhr an.
     */
    fun getWatchApps(): Flow<List<WatchAppInfo>>
}

data class WatchAppInfo(
    val packageName: String,
    val versionName: String,
    val versionCode: Long
)

enum class WatchState {
    Idle, Checking, Ready, Offline
}

sealed interface TransferStatus {
    data object Idle : TransferStatus
    data object Connecting : TransferStatus
    data class Transferring(
        val progress: Float,
        val message: String = "Sendet..."
    ) : TransferStatus
    data object Success : TransferStatus
    data class Error(val message: String) : TransferStatus
}
