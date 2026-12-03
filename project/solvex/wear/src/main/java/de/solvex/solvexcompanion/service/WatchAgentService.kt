package de.solvex.solvexcompanion.service

import android.util.Log
import com.google.android.gms.wearable.ChannelClient.Channel
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import de.solvex.wear.WearContract

/**
 * Beantwortet die Nachrichten, die auch ohne offene App gelten müssen: den
 * Verbindungstest, die Paketliste und den APK-Kanal.
 *
 * [WearContract.Path.SYNC_PING] gehört ausdrücklich **nicht** dazu. Der treibt
 * die Ampel der Handy-App, und die soll anzeigen, ob Solvex auf der Uhr offen
 * ist. Beantwortete dieser Dienst ihn, stünde sie auch bei geschlossener App
 * auf Grün. Zuständig ist deshalb
 * [de.solvex.solvexcompanion.presentation.MainActivity].
 */
class WatchAgentService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        try {
            when (messageEvent.path) {
                WearContract.Path.PING -> {
                    WatchTransferState.update("Ping erhalten!")
                    val messageClient = Wearable.getMessageClient(this)
                    messageClient.sendMessage(messageEvent.sourceNodeId, WearContract.Path.PONG, "Ick lebe!".toByteArray())
                }
                WearContract.Path.WATCH_APPS_REQUEST -> {
                    Log.d("SolvexWatch", "App-Liste angefordert")
                    val appsJson = WatchAppScanner.getInstalledAppsJson(this)
                    Wearable.getMessageClient(this)
                        .sendMessage(messageEvent.sourceNodeId, WearContract.Path.WATCH_APPS_RESPONSE, appsJson.toByteArray())
                }
            }
        } catch (e: Exception) {
            Log.e("SolvexWatch", "Fehler in onMessageReceived", e)
        }
    }

    override fun onChannelOpened(channel: Channel) {
        if (channel.path == WearContract.CHANNEL_APK_TRANSFER) {
            TransferHelper.handleApkChannel(this, "Service", channel)
        }
    }
}
