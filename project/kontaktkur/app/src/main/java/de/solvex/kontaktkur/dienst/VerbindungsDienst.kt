package de.solvex.kontaktkur.dienst

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import de.solvex.kontaktkur.BuildConfig
import de.solvex.kontaktkur.MainActivity
import de.solvex.kontaktkur.R
import de.solvex.kontaktkur.kontakte.AndroidKontakte
import de.solvex.kontaktkur.protokoll.Geraet
import de.solvex.kontaktkur.verbindung.Kopplung
import de.solvex.kontaktkur.verbindung.Kopplungsspeicher
import de.solvex.kontaktkur.verbindung.Sitzung
import de.solvex.kontaktkur.verbindung.SitzungsBeobachter
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Zustand der Verbindung zum PC, beobachtet von der Oberfläche. */
sealed interface Zustand {
    /** Kein PC gekoppelt; [meldung] erklärt etwa, warum eine Kopplung scheiterte. */
    data class KeinPc(val meldung: String? = null) : Zustand

    /** Gekoppelt, aber bewusst getrennt: Es gibt keine Versuche, bis der Nutzer wieder verbindet. */
    data class Getrennt(val rechner: String, val meldung: String? = null) : Zustand

    data class Verbinde(val rechner: String) : Zustand

    data class Verbunden(val rechner: String, val taetigkeit: String? = null) : Zustand

    /** Der PC ist gerade nicht erreichbar; die App versucht es von selbst weiter. */
    data class Wartet(val rechner: String, val meldung: String? = null) : Zustand
}

object Verbindungsstatus {
    private val wert = MutableStateFlow<Zustand>(Zustand.KeinPc())
    val zustand: StateFlow<Zustand> = wert.asStateFlow()

    fun setzen(zustand: Zustand) {
        wert.value = zustand
    }

    /** Stellt nach einem Neustart der App den Ruhezustand aus der gespeicherten Kopplung her. */
    fun ausSpeicher(kopplung: Kopplung?) {
        val jetzt = wert.value
        if (jetzt is Zustand.Verbinde || jetzt is Zustand.Verbunden || jetzt is Zustand.Wartet) return
        wert.value = when {
            kopplung == null -> jetzt as? Zustand.KeinPc ?: Zustand.KeinPc()
            jetzt is Zustand.Getrennt && jetzt.rechner == kopplung.rechner -> jetzt
            else -> Zustand.Getrennt(kopplung.rechner)
        }
    }
}

/**
 * Hält die Verbindung zu Kontaktkur auf dem PC dauerhaft als Vordergrunddienst, ähnlich wie Smartphone Link: Bricht
 * sie ab, verbindet der Dienst von selbst neu, sofort bei neuem WLAN und sonst mit wachsenden Pausen bis zu einer
 * Minute. Nach einem Neustart des Handys startet er wieder. Er endet nur über „Trennen“ oder wenn die Kopplung
 * ungültig wird.
 */
class VerbindungsDienst : Service() {
    @Volatile private var halter: Halter? = null

    /** Zählt Halter; Rückmeldungen eines abgelösten Halters werden daran erkannt und verworfen. */
    private val generation = AtomicInteger()

    private var netz: ConnectivityManager.NetworkCallback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // Neues WLAN: sofort versuchen statt die Pause abzuwarten.
        val rueckruf = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                halter?.wecken()
            }
        }
        val anfrage = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        getSystemService(ConnectivityManager::class.java).registerNetworkCallback(anfrage, rueckruf)
        netz = rueckruf
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val speicher = Kopplungsspeicher(this)
        val laeuft = halter?.laeuft == true
        when (intent?.action) {
            AKTION_TRENNEN -> {
                speicher.halten = false
                // Der Halter meldet „Getrennt“ und beendet den Dienst, sobald die Sitzung zu ist.
                if (laeuft) halter?.beenden() else stopSelf(startId)
                return START_NOT_STICKY
            }
            AKTION_NEU_VERBINDEN -> {
                speicher.halten = true
                halter?.beenden()
            }
            AKTION_VERBINDEN -> {
                speicher.halten = true
                if (laeuft) {
                    halter?.wecken()
                    return START_STICKY
                }
            }
            // Automatisch: nach Neustart des Handys, App-Update oder Neustart des Dienstes durch das System.
            else -> if (laeuft) return START_STICKY
        }
        val kopplung = speicher.laden()
        if (kopplung == null || !speicher.halten) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        vordergrund(kopplung.rechner, getString(R.string.benachrichtigung_verbinde))
        Verbindungsstatus.setzen(Zustand.Verbinde(kopplung.rechner))
        halter = Halter(speicher, generation.incrementAndGet()).also { it.starten() }
        return START_STICKY
    }

    override fun onDestroy() {
        netz?.let { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) }
        generation.incrementAndGet()
        halter?.beenden()
        super.onDestroy()
    }

    /** Eigener Faden: verbindet, wartet nach einem Abbruch und verbindet wieder, bis [beenden] gerufen wird. */
    private inner class Halter(private val speicher: Kopplungsspeicher, private val nummer: Int) {
        private val beendet = AtomicBoolean(false)
        private val signal = LinkedBlockingQueue<Unit>()
        @Volatile private var sitzung: Sitzung? = null
        private val faden = Thread(::laufen, "Kontaktkur-Verbindung")
        private val aktuell get() = nummer == generation.get()

        val laeuft get() = faden.isAlive && !beendet.get()

        fun starten() = faden.start()

        fun wecken() {
            signal.offer(Unit)
        }

        fun beenden() {
            if (beendet.getAndSet(true)) return
            sitzung?.beenden()
            wecken()
        }

        private fun laufen() {
            var versuch = 0
            while (!beendet.get()) {
                val kopplung = speicher.laden() ?: break
                if (aktuell) Verbindungsstatus.setzen(Zustand.Verbinde(kopplung.rechner))
                val ende = Ende()
                val neu = Sitzung(kopplung, geraet(), AndroidKontakte(applicationContext), Beobachter(ende), speicher::speichern)
                sitzung = neu
                if (beendet.get()) break
                neu.ausfuehren()
                sitzung = null
                if (!aktuell) return
                if (ende.ungueltig) {
                    speicher.entfernen()
                    Verbindungsstatus.setzen(Zustand.KeinPc(ende.grund))
                    break
                }
                if (beendet.get()) break
                if (ende.warVerbunden) versuch = 0
                Verbindungsstatus.setzen(Zustand.Wartet(kopplung.rechner, ende.grund))
                vordergrund(kopplung.rechner, getString(R.string.benachrichtigung_wartet))
                signal.clear()
                signal.poll(PAUSEN_S[minOf(versuch++, PAUSEN_S.lastIndex)], TimeUnit.SECONDS)
            }
            if (!aktuell) return
            // Bewusst getrennt, auch während einer Pause: Ruhezustand mit gespeichertem PC.
            if (beendet.get()) speicher.laden()?.let { Verbindungsstatus.setzen(Zustand.Getrennt(it.rechner)) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }

        /** Wie eine Sitzung endete; die Sitzung meldet es auf diesem Faden, bevor ausfuehren() zurückkehrt. */
        private inner class Ende {
            var grund: String? = null
            var ungueltig = false
            var warVerbunden = false
        }

        private inner class Beobachter(private val ende: Ende) : SitzungsBeobachter {
            override fun verbunden(rechner: String, kopplung: Kopplung) {
                ende.warVerbunden = true
                if (!aktuell) return
                Verbindungsstatus.setzen(Zustand.Verbunden(rechner))
                vordergrund(rechner, getString(R.string.benachrichtigung_verbunden, rechner))
            }

            override fun arbeitet(text: String?) {
                if (!aktuell) return
                val jetzt = Verbindungsstatus.zustand.value
                if (jetzt is Zustand.Verbunden) Verbindungsstatus.setzen(jetzt.copy(taetigkeit = text))
            }

            override fun getrennt(grund: String, kopplungUngueltig: Boolean) {
                ende.grund = grund
                ende.ungueltig = kopplungUngueltig
            }
        }
    }

    private fun geraet() = Geraet(
        name = Build.MODEL.take(128),
        app = BuildConfig.VERSION_NAME,
        android = Build.VERSION.RELEASE.take(32),
    )

    private fun vordergrund(rechner: String, text: String) {
        val verwaltung = getSystemService(NotificationManager::class.java)
        verwaltung.createNotificationChannel(
            NotificationChannel(KANAL, getString(R.string.kanal_verbindung), NotificationManager.IMPORTANCE_LOW),
        )
        val oeffnen = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val trennen = PendingIntent.getService(
            this, 1, Intent(this, VerbindungsDienst::class.java).setAction(AKTION_TRENNEN), PendingIntent.FLAG_IMMUTABLE,
        )
        val benachrichtigung = Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle(rechner)
            .setContentText(text)
            .setContentIntent(oeffnen)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.trennen), trennen).build())
            .build()
        startForeground(NUMMER, benachrichtigung, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
    }

    companion object {
        private const val KANAL = "verbindung"
        private const val NUMMER = 1
        private const val AKTION_VERBINDEN = "de.solvex.kontaktkur.VERBINDEN"
        private const val AKTION_TRENNEN = "de.solvex.kontaktkur.TRENNEN"
        private const val AKTION_NEU_VERBINDEN = "de.solvex.kontaktkur.NEU_VERBINDEN"

        /** Pausen zwischen Versuchen, solange der PC nicht erreichbar ist; danach bleibt es bei der letzten. */
        private val PAUSEN_S = longArrayOf(3, 5, 10, 20, 30, 60)

        /** Verbindet mit dem gespeicherten PC und hält die Verbindung; ein laufender Dienst versucht es sofort erneut. */
        fun starten(context: Context) {
            context.startForegroundService(Intent(context, VerbindungsDienst::class.java).setAction(AKTION_VERBINDEN))
        }

        /** Startet nur, wenn der Nutzer nicht getrennt hat, etwa nach einem Neustart des Handys. */
        fun automatisch(context: Context) {
            val speicher = Kopplungsspeicher(context)
            if (speicher.laden() != null && speicher.halten) {
                context.startForegroundService(Intent(context, VerbindungsDienst::class.java))
            }
        }

        /** Löst eine laufende Sitzung ab und verbindet mit der gerade gespeicherten Kopplung, etwa nach neuem QR-Code. */
        fun neuVerbinden(context: Context) {
            context.startForegroundService(Intent(context, VerbindungsDienst::class.java).setAction(AKTION_NEU_VERBINDEN))
        }

        fun trennen(context: Context) {
            Kopplungsspeicher(context).halten = false
            context.startService(Intent(context, VerbindungsDienst::class.java).setAction(AKTION_TRENNEN))
        }
    }
}
