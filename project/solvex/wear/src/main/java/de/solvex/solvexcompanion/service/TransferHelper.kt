package de.solvex.solvexcompanion.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.google.android.gms.wearable.ChannelClient.Channel
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.DataInputStream
import java.io.File
import java.util.Locale
import de.solvex.wear.WearContract

object TransferHelper {
    private const val TAG = "SolvexWatch"
    private var lastHandledChannelId: String? = null

    fun handleApkChannel(context: Context, receiverName: String, channel: Channel) {
        val channelId = channel.toString() // Eindeutige ID des Kanal-Objekts
        if (lastHandledChannelId == channelId) {
            Log.d(TAG, "TransferHelper ($receiverName): Kanal $channelId wird bereits verarbeitet.")
            return
        }
        lastHandledChannelId = channelId

        WatchTransferState.update("Empfange APK...", true)

        val tempFile = File(context.cacheDir, "incoming_app.apk")
        
        if (tempFile.exists()) {
            tempFile.delete()
        }

        val appContext = context.applicationContext
        val channelClient = Wearable.getChannelClient(appContext)

        CoroutineScope(Dispatchers.IO).launch {
            val wakeLock = appContext.getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Solvex:WatchApkReceive")
                ?.apply {
                    setReferenceCounted(false)
                    acquire(10 * 60 * 1000L)
                }
            try {
                val inputStream = channelClient.getInputStream(channel).await()
                DataInputStream(inputStream).use { input ->
                    val expectedBytes = input.readLong().takeIf { it > 0L } ?: -1L
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var receivedBytes = 0L
                        var lastProgressTime = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            receivedBytes += read

                            val now = System.currentTimeMillis()
                            if (now - lastProgressTime >= PROGRESS_UPDATE_INTERVAL_MS || receivedBytes == expectedBytes) {
                                WatchTransferState.update(formatReceiveProgress(receivedBytes, expectedBytes), true)
                                lastProgressTime = now
                            }
                        }
                        output.flush()
                    }
                }

                // Kanal schließen
                try {
                    channelClient.close(channel).await()
                } catch (_: Exception) {}

                val bytes = tempFile.length()
                val sizeMb = String.format(Locale.US, "%.2f", bytes / (1024.0 * 1024.0))

                if (bytes > 0) {
                    WatchTransferState.update("APK empfangen: $sizeMb MB")
                    vibrateTransferComplete(appContext)

                    // Bestätigung an das Handy senden
                    val messageClient = Wearable.getMessageClient(appContext)
                    messageClient.sendMessage(channel.nodeId, WearContract.Path.TRANSFER_RECEIVED, bytes.toString().toByteArray())

                    showNotification(appContext, "Empfang fertig!", "Starte Installation...")
                    installApk(appContext, tempFile)
                } else {
                    WatchTransferState.update("Fehler: Datei ist leer", false)
                    Log.e(TAG, "TransferHelper: FEHLER - Empfangene Datei ist leer (0 bytes)!")
                }
            } catch (e: Exception) {
                WatchTransferState.update("Fehler beim Empfang", false)
                Log.e(TAG, "TransferHelper: Stream FAILURE", e)
            } finally {
                if (wakeLock?.isHeld == true) {
                    wakeLock.release()
                }
            }
        }
    }

    private fun installApk(context: Context, file: File) {
        try {
            WatchTransferState.update("Installer wird geöffnet")
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }

            context.startActivity(intent)
            WatchTransferState.update("Installer geöffnet", false)
        } catch (e: Exception) {
            WatchTransferState.update("Fehler: ${e.message}", false)
            Log.e(TAG, "TransferHelper: Fehler beim Starten des Installers", e)
        }
    }

    private fun vibrateTransferComplete(context: Context) {
        try {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 450), -1)
            context.getSystemService(Vibrator::class.java)?.vibrate(effect)
        } catch (e: Exception) {
            Log.e(TAG, "TransferHelper: Konnte Abschluss-Vibration nicht auslösen", e)
        }
    }

    private fun showNotification(context: Context, title: String, text: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "transfer_channel"
        
        val channel = NotificationChannel(channelId, "App Transfers", NotificationManager.IMPORTANCE_HIGH)
        notificationManager.createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(context, channelId)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        try {
            notificationManager.notify(1001, notification)
        } catch (e: SecurityException) {
            Log.e(TAG, "TransferHelper: Keine Notification Permission", e)
        }
    }

    private fun formatReceiveProgress(receivedBytes: Long, expectedBytes: Long): String {
        val receivedMb = receivedBytes / (1024.0 * 1024.0)
        if (expectedBytes <= 0L) {
            return String.format(Locale.US, "Empfange %.1f MB", receivedMb)
        }
        val expectedMb = expectedBytes / (1024.0 * 1024.0)
        val percent = (receivedBytes * 100.0 / expectedBytes).coerceIn(0.0, 100.0)
        return String.format(Locale.US, "Empfange %.1f / %.1f MB (%.0f%%)", receivedMb, expectedMb, percent)
    }

    private const val PROGRESS_UPDATE_INTERVAL_MS = 500L
}
