package de.solvex.store.data

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.app.NotificationCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import de.solvex.store.MainActivity
import de.solvex.store.R
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.model.UpdateRequest
import de.solvex.store.domain.model.UpdateRequest.State
import de.solvex.store.domain.repository.DownloadRepository
import de.solvex.store.domain.repository.DownloadStatus
import de.solvex.store.domain.repository.InstallResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidDownloadRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) : DownloadRepository {
    private val downloads = context.getSystemService(DownloadManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val installer = context.packageManager.packageInstaller
    private val prefs = context.getSharedPreferences("solvex_update_queue", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    @Volatile var isForeground: Boolean = false

    init {
        notifications.createNotificationChannel(NotificationChannel(
            CHANNEL, "App-Aktualisierungen", NotificationManager.IMPORTANCE_DEFAULT
        ))
    }

    override fun observeStatuses(): Flow<Map<String, DownloadStatus>> = flow {
        while (true) {
            emit(withContext(Dispatchers.IO) { requests().associate { it.packageName to status(it) } })
            delay(500)
        }
    }.distinctUntilChanged()

    override fun getDownloadStatus(packageName: String): Flow<DownloadStatus> =
        observeStatuses().map { it[packageName] ?: DownloadStatus.Idle }.distinctUntilChanged()

    override fun resumePendingUpdates() {
        UpdateWorker.enqueue(context)
    }

    override suspend fun downloadApk(app: AppModel) = withContext(Dispatchers.IO) {
        mutex.withLock {
            require(app.packageName.isNotBlank() && app.apkUrl.isNotBlank() && app.versionCode > 0) {
                "App-Paket, Download-Adresse oder Versionsnummer fehlt."
            }
            require(app.packageName.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))) {
                "Der App-Paketname ist ungültig."
            }
            val old = requests().firstOrNull { it.packageName == app.packageName }
            if (old != null && old.state != State.ERROR) return@withLock
            if (old != null && old.versionCode == app.versionCode && apk(old).exists() &&
                downloadInfo(old.downloadId)?.first == DownloadManager.STATUS_SUCCESSFUL) {
                save(old.copy(state = State.READY, sessionId = -1, confirmationUri = "", error = ""))
            } else {
                old?.let { downloads.remove(it.downloadId); apk(it).delete() }
                val name = "${app.packageName}-${app.versionCode}.apk"
                File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name).delete()
                val id = downloads.enqueue(DownloadManager.Request(Uri.parse(app.apkUrl))
                    .setTitle("Aktualisierung: ${app.appName}")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, name)
                    .setAllowedOverMetered(true).setAllowedOverRoaming(false))
                save(UpdateRequest(app.packageName, app.appName, app.versionCode, id, System.currentTimeMillis()))
            }
        }
        resumePendingUpdates()
    }

    override suspend fun installApk(packageName: String, appName: String): InstallResult =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val request = requests().firstOrNull { it.packageName == packageName }
                    ?: return@withLock InstallResult.Error("Bitte die Aktualisierung erneut laden.")
                if (request.state == State.CONFIRMATION) {
                    launchConfirmation(request)
                    return@withLock InstallResult.Started
                }
                if (!canRequestPackageInstalls()) {
                    openInstallPermissionSettings(packageName)
                    return@withLock InstallResult.MissingPermission
                }
                if (request.state == State.PERMISSION || request.state == State.ERROR) {
                    save(request.copy(state = State.READY, error = "", sessionId = -1))
                }
                resumePendingUpdates()
                InstallResult.Started
            }
        }

    /** Runs off the UI thread. Mutex also protects against callbacks and double taps. */
    suspend fun advanceQueue() = withContext(Dispatchers.IO) {
        mutex.withLock {
            for (request in requests()) {
                if (request.isComplete(installedVersion(request.packageName))) {
                    complete(request)
                    continue
                }
                when (request.state) {
                    State.DOWNLOADING -> when (downloadInfo(request.downloadId)?.first) {
                        DownloadManager.STATUS_SUCCESSFUL -> save(request.copy(state = State.READY))
                        DownloadManager.STATUS_FAILED, null -> fail(request, "Download fehlgeschlagen. Bitte erneut versuchen.")
                    }
                    State.PERMISSION -> if (canRequestPackageInstalls()) save(request.copy(state = State.READY))
                    State.INSTALLING, State.CONFIRMATION -> {
                        val session = installer.getSessionInfo(request.sessionId)
                        if (session == null) {
                            fail(request, "Installation unterbrochen. Bitte erneut versuchen.")
                        } else if (!session.isSealed) {
                            // Process stopped while copying. No commit occurred; retry the verified file.
                            installer.abandonSession(request.sessionId)
                            save(request.copy(state = State.READY, sessionId = -1))
                        } else if (request.state == State.CONFIRMATION && request.confirmationUri.isNotBlank()) {
                            notifyAction(request, "Aktualisierung bestätigen",
                                Intent.parseUri(request.confirmationUri, Intent.URI_INTENT_SCHEME))
                        }
                    }
                    else -> Unit
                }
            }
            while (true) {
                val next = UpdateRequest.nextReady(requests(), context.packageName) ?: break
                if (!canRequestPackageInstalls()) {
                    save(next.copy(state = State.PERMISSION))
                    notifyAction(next, "Installation erlauben", permissionIntent())
                    continue
                }
                try {
                    startSession(next)
                    break
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    requests().firstOrNull { it.packageName == next.packageName }?.let { current ->
                        if (current.sessionId >= 0) runCatching { installer.abandonSession(current.sessionId) }
                    }
                    fail(next, error.message ?: "Installation konnte nicht vorbereitet werden.")
                }
            }
        }
    }

    private fun startSession(request: UpdateRequest) {
        val downloaded = apk(request)
        check(downloaded.isFile && downloaded.length() > 0) { "Die heruntergeladene APK fehlt oder ist leer." }
        // Parse and install the same private snapshot. Native APK parsing cannot reliably
        // read scoped external storage on all devices.
        val file = File(context.cacheDir, "pending-update.apk")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(downloads.openDownloadedFile(request.downloadId)).use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        try {
            val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            if (archive == null || archive.packageName != request.packageName ||
                archive.longVersionCode != request.versionCode) {
                downloads.remove(request.downloadId)
                downloaded.delete()
                error("Die APK passt nicht zur angeforderten App-Version. Bitte erneut laden.")
            }
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(request.packageName)
                setAppLabel(request.appName)
                setSize(file.length())
                setInstallReason(PackageManager.INSTALL_REASON_USER)
                setRequireUserAction(if (installedVersion(request.packageName) >= 0)
                    PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                else PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
            val id = installer.createSession(params)
            save(request.copy(state = State.INSTALLING, sessionId = id, confirmationUri = ""))
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("base.apk", 0, file.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val callback = Intent(context, PackageInstallReceiver::class.java).apply {
                    action = "de.solvex.store.INSTALL_STATUS"
                    putExtra("extra_package_name", request.packageName)
                    putExtra("queue_session_id", id)
                }
                session.commit(PendingIntent.getBroadcast(context, id, callback,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE).intentSender)
            }
        } finally {
            file.delete()
        }
    }

    suspend fun onInstallStatus(intent: Intent) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val name = intent.getStringExtra("extra_package_name") ?: return@withLock
            val request = requests().firstOrNull { it.packageName == name } ?: return@withLock
            if (request.sessionId != intent.getIntExtra("queue_session_id", -2)) return@withLock
            when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirmation =
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    if (confirmation == null) {
                        runCatching { installer.abandonSession(request.sessionId) }
                        fail(request, "Die Installationsbestätigung fehlt. Bitte erneut versuchen.")
                    } else {
                        val pending = request.copy(state = State.CONFIRMATION,
                            confirmationUri = confirmation.toUri(Intent.URI_INTENT_SCHEME))
                        save(pending)
                        notifyAction(pending, "Aktualisierung bestätigen", confirmation)
                        if (isForeground) launchConfirmation(pending)
                    }
                }
                PackageInstaller.STATUS_SUCCESS -> {
                    if (request.isComplete(installedVersion(name))) complete(request)
                    else fail(request, "Die erwartete App-Version wurde noch nicht erkannt. Bitte erneut prüfen.")
                }
                PackageInstaller.STATUS_FAILURE_ABORTED -> fail(request, "Installation abgebrochen. Du kannst sie erneut starten.")
                PackageInstaller.STATUS_FAILURE_STORAGE -> fail(request, "Nicht genug Speicherplatz verfügbar.")
                PackageInstaller.STATUS_FAILURE_CONFLICT -> fail(request, "Die APK-Signatur passt nicht zur installierten App.")
                else -> fail(request, "Android konnte das Update nicht installieren. Bitte erneut versuchen.")
            }
        }
        resumePendingUpdates()
    }

    private fun launchConfirmation(request: UpdateRequest) {
        if (request.confirmationUri.isBlank()) return
        val intent = Intent.parseUri(request.confirmationUri, Intent.URI_INTENT_SCHEME)
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { notifyAction(request, "Aktualisierung bestätigen", intent) }
    }

    private fun status(request: UpdateRequest): DownloadStatus = when (request.state) {
        State.DOWNLOADING -> downloadInfo(request.downloadId)?.second ?: DownloadStatus.Downloading(0f)
        State.READY, State.INSTALLING -> DownloadStatus.Installing
        State.CONFIRMATION, State.PERMISSION -> DownloadStatus.Success("")
        State.ERROR -> DownloadStatus.Error(request.error)
    }

    private fun downloadInfo(id: Long): Pair<Int, DownloadStatus>? =
        downloads.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val state = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val bytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            state to DownloadStatus.Downloading(if (total > 0) bytes.toFloat() / total else 0f, bytes, total)
        }

    private fun installedVersion(packageName: String): Long = try {
        context.packageManager.getPackageInfo(packageName, 0).longVersionCode
    } catch (_: PackageManager.NameNotFoundException) { -1L }

    private fun apk(request: UpdateRequest) = File(
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
        "${request.packageName}-${request.versionCode}.apk"
    )

    private fun complete(request: UpdateRequest) {
        check(prefs.edit().remove(request.packageName).commit()) { "Aktualisierungsstatus konnte nicht gespeichert werden." }
        downloads.remove(request.downloadId)
        apk(request).delete()
        notifications.cancel(request.packageName.hashCode())
    }

    private fun fail(request: UpdateRequest, message: String) {
        save(request.copy(state = State.ERROR, sessionId = -1, confirmationUri = "", error = message))
        notifyAction(request, message, Intent(context, MainActivity::class.java))
    }

    override fun canRequestPackageInstalls(): Boolean = context.packageManager.canRequestPackageInstalls()

    private fun permissionIntent() = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"))

    override fun openInstallPermissionSettings(packageName: String) {
        context.startActivity(permissionIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun notifyAction(request: UpdateRequest, message: String, intent: Intent) {
        val pending = PendingIntent.getActivity(context, request.packageName.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(request.appName).setContentText(message)
            .setContentIntent(pending).setAutoCancel(true).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build()
        // The in-app action remains available if notifications are disabled.
        runCatching { notifications.notify(request.packageName.hashCode(), notification) }
    }

    private fun save(request: UpdateRequest) {
        val json = JSONObject().put("package", request.packageName).put("name", request.appName)
            .put("version", request.versionCode).put("download", request.downloadId)
            .put("created", request.createdAt).put("state", request.state.name)
            .put("session", request.sessionId).put("confirmation", request.confirmationUri)
            .put("error", request.error)
        check(prefs.edit().putString(request.packageName, json.toString()).commit()) {
            "Die Aktualisierung konnte nicht gespeichert werden."
        }
    }

    private fun requests(): List<UpdateRequest> = prefs.all.values.mapNotNull { value ->
        runCatching {
            val json = JSONObject(value as String)
            UpdateRequest(json.getString("package"), json.getString("name"),
                json.getLong("version"), json.getLong("download"), json.getLong("created"),
                State.valueOf(json.getString("state")), json.optInt("session", -1),
                json.optString("confirmation"), json.optString("error"))
        }.getOrNull()
    }

    private companion object { const val CHANNEL = "solvex_install_queue" }
}
