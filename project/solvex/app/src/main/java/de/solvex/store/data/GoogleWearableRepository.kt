package de.solvex.store.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.util.Log
import com.google.android.gms.wearable.Wearable
import de.solvex.store.domain.repository.TransferStatus
import de.solvex.store.domain.repository.WatchState
import de.solvex.store.domain.repository.WearableRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileInputStream
import java.io.DataOutputStream
import java.util.Locale
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton
import de.solvex.wear.WearContract
import com.google.android.gms.common.api.ApiException

@Singleton
class GoogleWearableRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : WearableRepository {

    private val channelClient = Wearable.getChannelClient(context)

    override fun getConnectedNodes(): Flow<List<String>> = flow {
        val nodeClient = Wearable.getNodeClient(context)
        // Die Uhr kann verbunden sein, auch wenn Solvex auf ihr noch nicht läuft.
        while (currentCoroutineContext().isActive) {
            val nodeIds = try {
                nodeClient.connectedNodes.await().map { it.id }.sorted()
            } catch (_: ApiException) {
                emptyList()
            }
            emit(nodeIds)
            delay(3_000)
        }
    }.distinctUntilChanged()

    override fun hasConnectedWatch(): Flow<Boolean> = getConnectedNodes().map { it.isNotEmpty() }.distinctUntilChanged()

    override fun pingWatch(): Flow<Boolean> = callbackFlow {
        val messageClient = Wearable.getMessageClient(context.applicationContext)
        
        val listener = com.google.android.gms.wearable.MessageClient.OnMessageReceivedListener { event ->
            if (event.path.contains("pong")) {
                trySend(true)
            }
        }

        messageClient.addListener(listener)

        val job = launch {
            try {
                val nodes = Wearable.getNodeClient(context).connectedNodes.await()
                if (nodes.isEmpty()) {
                    trySend(false)
                } else {
                    nodes.forEach { node ->
                        messageClient.sendMessage(node.id, WearContract.Path.PING, null)
                    }
                    delay(6000)
                    trySend(false)
                }
            } catch (_: Exception) {
                trySend(false)
            }
        }

        awaitClose {
            messageClient.removeListener(listener)
            job.cancel()
        }
    }

    /**
     * Meldet fortlaufend, ob Solvex auf der Uhr offen und erreichbar ist.
     *
     * [WatchState.Checking] steht ausschließlich für den Aufbau, also für die
     * Zeit bis zum ersten Ergebnis. Danach wechselt der Zustand nur noch, wenn
     * er sich wirklich ändert. Vorher ging jeder Durchlauf über Gelb, was bei
     * geschlossener Uhr-App als Dauerblinken zwischen Gelb und Rot ankam.
     *
     * Den Zustand bestimmt allein diese Schleife. Der Listener vermerkt nur den
     * Zeitpunkt der Antwort -- setzte er den Zustand selbst, schrieben zwei
     * Fäden abwechselnd daran.
     */
    override fun observeWatchStatus(): Flow<WatchState> = callbackFlow {
        val capabilityClient = Wearable.getCapabilityClient(context)
        val messageClient = Wearable.getMessageClient(context)
        val capability = WearContract.Capability.WATCH_AGENT

        val lastPongAt = java.util.concurrent.atomic.AtomicLong(0L)

        val pongListener = com.google.android.gms.wearable.MessageClient.OnMessageReceivedListener { event ->
            when (event.path) {
                WearContract.Path.SYNC_PONG -> lastPongAt.set(System.currentTimeMillis())
                // Gegenstück zur Ampel auf der Uhr: Sie darf nur grün werden,
                // solange die Handy-App hinsieht -- also genau hier.
                WearContract.Path.WATCH_CONNECTION_PING -> {
                    messageClient.sendMessage(event.sourceNodeId, WearContract.Path.WATCH_CONNECTION_PONG, null)
                }
            }
        }
        messageClient.addListener(pongListener)

        var reported: WatchState? = null
        val job = launch {
            while (true) {
                val state = try {
                    val info = capabilityClient.getCapability(
                        capability,
                        com.google.android.gms.wearable.CapabilityClient.FILTER_REACHABLE
                    ).await()
                    val watchNode = info.nodes.firstOrNull { it.isNearby } ?: info.nodes.firstOrNull()

                    if (watchNode != null) {
                        if (reported == null) {
                            reported = WatchState.Checking
                            trySend(WatchState.Checking)
                        }
                        val sentAt = System.currentTimeMillis()
                        messageClient.sendMessage(watchNode.id, WearContract.Path.SYNC_PING, null)
                        delay(SYNC_PONG_TIMEOUT_MS)
                        if (lastPongAt.get() >= sentAt) WatchState.Ready else WatchState.Offline
                    } else {
                        WatchState.Offline
                    }
                } catch (e: Exception) {
                    WatchState.Offline
                }

                if (state != reported) {
                    reported = state
                    trySend(state)
                }
                delay(SYNC_CYCLE_PAUSE_MS)
            }
        }

        awaitClose {
            messageClient.removeListener(pongListener)
            job.cancel()
        }
    }

    override fun getWatchApps(): Flow<List<de.solvex.store.domain.repository.WatchAppInfo>> = callbackFlow {
        val capabilityClient = Wearable.getCapabilityClient(context)
        val messageClient = Wearable.getMessageClient(context)
        val capability = WearContract.Capability.WATCH_AGENT

        val responseListener = com.google.android.gms.wearable.MessageClient.OnMessageReceivedListener { event ->
            if (event.path == WearContract.Path.WATCH_APPS_RESPONSE) {
                try {
                    val jsonArray = JSONArray(String(event.data))
                    val apps = mutableListOf<de.solvex.store.domain.repository.WatchAppInfo>()
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        apps.add(
                            de.solvex.store.domain.repository.WatchAppInfo(
                                packageName = obj.getString("packageName"),
                                versionName = obj.getString("versionName"),
                                versionCode = obj.getLong("versionCode")
                            )
                        )
                    }
                    Log.d("SolvexWear", "Watch Apps empfangen: ${apps.size}")
                    trySend(apps)
                } catch (e: Exception) {
                    Log.e("SolvexWear", "Fehler beim Parsen der Watch Apps", e)
                    trySend(emptyList())
                }
            }
        }
        
        messageClient.addListener(responseListener)

        val job = launch {
            try {
                val info = capabilityClient.getCapability(capability, com.google.android.gms.wearable.CapabilityClient.FILTER_REACHABLE).await()
                val watchNode = info.nodes.firstOrNull { it.isNearby } ?: info.nodes.firstOrNull()
                
                if (watchNode != null) {
                    Log.d("SolvexWear", "Fordere App-Liste von Watch an: ${watchNode.id}")
                    messageClient.sendMessage(watchNode.id, WearContract.Path.WATCH_APPS_REQUEST, null)
                } else {
                    trySend(emptyList())
                }
            } catch (e: Exception) {
                Log.e("SolvexWear", "Fehler bei Watch-Apps Anfrage", e)
                trySend(emptyList())
            }
        }

        awaitClose {
            messageClient.removeListener(responseListener)
            job.cancel()
        }
    }

    override fun sendApkToWatch(packageName: String, apkUrl: String): Flow<TransferStatus> = flow {
        emit(TransferStatus.Connecting)
        
        var tempFile: File? = null
        val wakeLock = context.getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Solvex:PhoneApkSend")
            ?.apply {
                setReferenceCounted(false)
                acquire(10 * 60 * 1000L)
            }
        try {
            // 1. Watch mit dem Agenten finden
            val capabilityClient = Wearable.getCapabilityClient(context)
            val capabilityInfo = capabilityClient.getCapability(
                WearContract.Capability.WATCH_AGENT,
                com.google.android.gms.wearable.CapabilityClient.FILTER_REACHABLE
            ).await()
            
            val watchNode = capabilityInfo.nodes.firstOrNull { it.isNearby }
                ?: capabilityInfo.nodes.firstOrNull()
            
            if (watchNode == null) {
                emit(TransferStatus.Error("Keine Watch mit Solvex-App gefunden!"))
                return@flow
            }

            Log.d("SolvexWear", "Target Watch gefunden: ${watchNode.displayName} (${watchNode.id}), Nearby: ${watchNode.isNearby}")
            emit(TransferStatus.Transferring(0.05f, "Watch gefunden"))

            // 2. APK in den Cache laden
            Log.d("SolvexWear", "Starte Download von URL: $apkUrl")
            tempFile = File(context.cacheDir, "transfer_wear.apk")
            val connection = java.net.URL(apkUrl).openConnection()
            val expectedDownloadBytes = connection.contentLengthLong.takeIf { it > 0L } ?: -1L
            connection.getInputStream().use { input ->
                tempFile!!.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var downloadedBytes = 0L
                    var lastProgressTime = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read

                        val now = System.currentTimeMillis()
                        if (now - lastProgressTime >= PROGRESS_UPDATE_INTERVAL_MS) {
                            val progress = if (expectedDownloadBytes > 0L) {
                                0.05f + (downloadedBytes.toFloat() / expectedDownloadBytes.toFloat()).coerceIn(0f, 1f) * 0.25f
                            } else {
                                0.1f
                            }
                            emit(TransferStatus.Transferring(progress, "Download ${formatBytes(downloadedBytes)}"))
                            lastProgressTime = now
                        }
                    }
                    output.flush()
                }
            }
            
            Log.d("SolvexWear", "APK geladen (${tempFile!!.length()} Bytes). Pfad: ${tempFile!!.absolutePath}")
            Log.d("SolvexWear", "Öffne Kanal '/apk_transfer'...")
            emit(TransferStatus.Transferring(0.3f, "APK geladen: ${formatBytes(tempFile!!.length())}"))

            // 3. Kanal öffnen
            val channel = channelClient.openChannel(watchNode.id, WearContract.CHANNEL_APK_TRANSFER).await()
            
            Log.d("SolvexWear", "Kanal erfolgreich geöffnet. Starte Stream-Transfer...")
            emit(TransferStatus.Transferring(0.35f, "Sende zur Watch..."))

            // 4. Datei über den Channel-Stream senden.
            // sendFile() kann auf manchen Wear-Kombinationen Erfolg melden, bevor die
            // Gegenseite die Payload wirklich liest; der Stream macht den Transfer explizit.
            val expectedBytes = tempFile!!.length()
            val outputStream = channelClient.getOutputStream(channel).await()
            var sentBytes = 0L
            FileInputStream(tempFile!!).use { input ->
                DataOutputStream(outputStream).use { output ->
                    output.writeLong(expectedBytes)
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var lastProgressTime = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        sentBytes += read

                        val now = System.currentTimeMillis()
                        if (now - lastProgressTime >= PROGRESS_UPDATE_INTERVAL_MS || sentBytes == expectedBytes) {
                            val progress = 0.35f + (sentBytes.toFloat() / expectedBytes.toFloat()).coerceIn(0f, 1f) * 0.6f
                            emit(
                                TransferStatus.Transferring(
                                    progress,
                                    "Sende ${formatBytes(sentBytes)} / ${formatBytes(expectedBytes)}"
                                )
                            )
                            lastProgressTime = now
                        }
                    }
                    output.flush()
                }
            }
            
            // Kanal explizit schließen, damit die Watch EOF bekommt
            try {
                channelClient.close(channel).await()
            } catch (_: Exception) {}

            Log.i("SolvexWear", "APK Stream übertragen: $sentBytes / $expectedBytes Bytes")
            emit(TransferStatus.Transferring(0.98f, "Warte auf Watch-Bestätigung..."))

            // NEU: Warte auf Bestätigung von der Uhr oder Timeout
            var confirmed = false
            val ackListener = com.google.android.gms.wearable.MessageClient.OnMessageReceivedListener { event ->
                if (event.path == WearContract.Path.TRANSFER_RECEIVED) {
                    confirmed = true
                    Log.d("SolvexWear", "Bestätigung von Uhr erhalten: ${String(event.data)} Bytes")
                }
            }
            
            val messageClient = Wearable.getMessageClient(context)
            messageClient.addListener(ackListener)
            
            try {
                // Warte bis zu 60 Sekunden auf das ACK der Uhr
                val startTime = System.currentTimeMillis()
                while (!confirmed && System.currentTimeMillis() - startTime < 60000) {
                    delay(500)
                }
                emit(TransferStatus.Success)
            } finally {
                messageClient.removeListener(ackListener)
                // Jetzt löschen wir die Datei sicher
                if (tempFile?.exists() == true) {
                    val deleted = tempFile.delete()
                    Log.d("SolvexWear", "Temporäre APK nach Bestätigung gelöscht: $deleted")
                }
            }

        } catch (e: Exception) {
            Log.e("SolvexWear", "Channel Transfer Fehler: ${e.message}", e)
            emit(TransferStatus.Error(e.message ?: "Übertragungsfehler"))
        } finally {
            // Sicherheitshalber falls ein Fehler auftrat und oben nicht gelöscht wurde
            try {
                if (tempFile?.exists() == true) {
                    tempFile.delete()
                }
            } catch (_: Exception) {}
            if (wakeLock?.isHeld == true) {
                wakeLock.release()
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private companion object {
        const val PROGRESS_UPDATE_INTERVAL_MS = 500L

        /** Wartezeit auf das Pong der Uhr, bevor ein Durchlauf als erfolglos gilt. */
        const val SYNC_PONG_TIMEOUT_MS = 2500L

        /** Pause zwischen zwei Durchläufen der Erreichbarkeitsprüfung. */
        const val SYNC_CYCLE_PAUSE_MS = 4000L
    }
}
