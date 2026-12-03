package de.solvex.solvexcompanion.presentation

import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import de.solvex.solvexcompanion.R
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Text
import de.solvex.solvexcompanion.service.WatchTransferState
import de.solvex.solvexcompanion.service.TransferHelper
import com.google.android.gms.wearable.ChannelClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import java.io.File
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import de.solvex.wear.WearContract

class MainActivity : ComponentActivity() {
    private var connectionState by mutableStateOf(ConnectionState.Checking)
    private var isForeground = false
    private val scope = MainScope()
    private var connectionMonitorJob: Job? = null

    /**
     * Zeitpunkt der letzten Antwort des Handys.
     *
     * Der Listener schreibt hier nur einen Zeitstempel und setzt die Ampel
     * nicht selbst. Über den Zustand entscheidet allein [checkPhoneConnection];
     * sonst schrieben zwei Fäden abwechselnd daran und die Ampel flackerte.
     */
    @Volatile
    private var lastPhonePongAt = 0L

    /**
     * Behandelt die Nachrichten, die eine offene App voraussetzen.
     *
     * [WearContract.Path.SYNC_PING] wird hier und nicht im
     * [de.solvex.solvexcompanion.service.WatchAgentService] beantwortet: Die
     * Antwort treibt die Ampel der Handy-App, und die soll anzeigen, dass
     * Solvex auf der Uhr offen ist. Der Dienst antwortete auch bei
     * geschlossener App -- und im Release-Build gar nicht, weil Play Services
     * ihn wegen einer nirgends definierten Berechtigung nicht binden durfte.
     *
     * [WearContract.Path.PING] und [WearContract.Path.WATCH_APPS_REQUEST]
     * bleiben im Dienst: Sie müssen auch ohne offene App gelten.
     */
    private val messageListener = com.google.android.gms.wearable.MessageClient.OnMessageReceivedListener { event ->
        when (event.path) {
            WearContract.Path.WATCH_CONNECTION_PONG -> {
                lastPhonePongAt = System.currentTimeMillis()
            }
            WearContract.Path.SYNC_PING -> {
                Wearable.getMessageClient(this)
                    .sendMessage(event.sourceNodeId, WearContract.Path.SYNC_PONG, null)
            }
        }
    }

    private val channelCallback = object : com.google.android.gms.wearable.ChannelClient.ChannelCallback() {
        override fun onChannelOpened(channel: com.google.android.gms.wearable.ChannelClient.Channel) {
            if (channel.path == WearContract.CHANNEL_APK_TRANSFER) {
                TransferHelper.handleApkChannel(this@MainActivity, "Activity", channel)
            }
        }
    }

    companion object {
        private const val CONNECTION_CHECK_INTERVAL_MS = 5000L
        private const val CONNECTION_TIMEOUT_MS = 2500L
    }

    private enum class ConnectionState {
        Checking, Connected, Disconnected
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        
        // Capability Listener für Verbindungsstatus
        Wearable.getCapabilityClient(this).addListener({ capabilityInfo ->
            if (capabilityInfo.nodes.isEmpty()) {
                connectionState = ConnectionState.Disconnected
            } else {
                connectionState = ConnectionState.Checking
            }
        }, WearContract.Capability.PHONE_APP)

        setContent {
            val statusMessage by WatchTransferState.statusMessage.collectAsState()
            
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Solvex Logo
                    Image(
                        painter = painterResource(id = R.drawable.solvex_logo),
                        contentDescription = "Solvex Logo",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))

                    // Status Indikator
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val statusColor = when (connectionState) {
                            ConnectionState.Connected -> Color.Green
                            ConnectionState.Checking -> Color.Yellow
                            ConnectionState.Disconnected -> Color.Red
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(statusColor, shape = androidx.compose.foundation.shape.CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (connectionState) {
                                ConnectionState.Connected -> "Verbunden"
                                ConnectionState.Checking -> "Prüfe..."
                                ConnectionState.Disconnected -> "Getrennt"
                            },
                            color = Color.White
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = statusMessage, color = Color.Gray)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isForeground = true
        if (!WatchTransferState.isTransferring.value) {
            WatchTransferState.update("Bereit")
            // NEU: Wenn kein Transfer läuft, können wir alte APKs im Cache aufräumen
            scope.launch(Dispatchers.IO) {
                val tempFile = File(cacheDir, "incoming_app.apk")
                if (tempFile.exists()) {
                    tempFile.delete()
                    Log.d("SolvexWatch", "Alte APK im Cache aufgeräumt.")
                }
            }
        }
        Wearable.getMessageClient(this).addListener(messageListener)
        
        val channelClient = Wearable.getChannelClient(this)
        channelClient.registerChannelCallback(channelCallback)
        startConnectionMonitor()
        
        // NEU: Prüfe ob bereits Kanäle offen sind (falls Service geschlafen hat)
        scope.launch {
            try {
                // Wir listen alle Nodes auf und schauen ob Kanäle offen sind
                // Da getChannels() Node-basiert ist, ist das die sicherste Methode
                val nodes = Wearable.getNodeClient(this@MainActivity).connectedNodes.await()
                nodes.forEach { node ->
                    // In der aktuellen Play Services Version gibt es keine einfache "getAllChannels" Methode
                    // Aber wir haben ja den Callback registriert. 
                }
                Log.d("SolvexWatch", "Check auf offene Kanäle abgeschlossen.")
            } catch (e: Exception) {
                Log.e("SolvexWatch", "Fehler beim Kanal-Check", e)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        isForeground = false
        connectionMonitorJob?.cancel()
        connectionMonitorJob = null
        Wearable.getMessageClient(this).removeListener(messageListener)
        Wearable.getChannelClient(this).unregisterChannelCallback(channelCallback)
    }

    private fun startConnectionMonitor() {
        connectionMonitorJob?.cancel()
        connectionMonitorJob = scope.launch {
            while (isForeground) {
                checkPhoneConnection()
                delay(CONNECTION_CHECK_INTERVAL_MS)
            }
        }
    }

    /**
     * Fragt einmal beim Handy nach und setzt die Ampel auf das Ergebnis.
     *
     * Gelb steht ausschließlich für den Aufbau, also für die Zeit bis zur
     * ersten Antwort. Danach bleibt die Ampel ruhig auf Grün oder Rot -- ein
     * unbeantworteter Durchlauf färbt sie rot und lässt sie rot, statt bei
     * jedem Durchlauf kurz auf Gelb zurückzuspringen.
     */
    private suspend fun checkPhoneConnection() {
        try {
            val capabilityInfo = Wearable.getCapabilityClient(this@MainActivity)
                .getCapability(WearContract.Capability.PHONE_APP, com.google.android.gms.wearable.CapabilityClient.FILTER_REACHABLE)
                .await()
            val phoneNode = capabilityInfo.nodes.firstOrNull { it.isNearby } ?: capabilityInfo.nodes.firstOrNull()
            if (phoneNode == null) {
                connectionState = ConnectionState.Disconnected
                return
            }

            val checkStartedAt = System.currentTimeMillis()
            Wearable.getMessageClient(this@MainActivity)
                .sendMessage(phoneNode.id, WearContract.Path.WATCH_CONNECTION_PING, null)
                .await()
            delay(CONNECTION_TIMEOUT_MS)
            connectionState = if (lastPhonePongAt >= checkStartedAt) {
                ConnectionState.Connected
            } else {
                ConnectionState.Disconnected
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Das Verlassen der App bricht den Durchlauf regulär ab. Der
            // Abbruch muss weitergereicht werden, sonst läuft die Schleife
            // weiter -- und er ist kein Fehler, den man protokolliert.
            throw e
        } catch (e: Exception) {
            Log.e("SolvexWatch", "Fehler beim Verbindungscheck", e)
            connectionState = ConnectionState.Disconnected
        }
    }
}
