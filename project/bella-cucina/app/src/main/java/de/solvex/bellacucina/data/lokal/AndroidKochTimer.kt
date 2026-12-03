package de.solvex.bellacucina.data.lokal

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import de.solvex.bellacucina.MainActivity
import de.solvex.bellacucina.R
import de.solvex.bellacucina.data.KochTimerRepository
import de.solvex.bellacucina.data.KochTimerStand
import de.solvex.bellacucina.data.TimerAlarm
import de.solvex.bellacucina.data.TimerSpeicher

/** Android-Anbindung mit Anwendungskontext; auch vom Systemreceiver nach Prozessende erreichbar. */
object AndroidKochTimer {
    const val KANAL = "kochtimer"
    const val LAUFEND_KANAL = "kochtimer_laufend"
    const val MELDUNG = 7301
    const val AKTION_ABGELAUFEN = "de.solvex.bellacucina.KOCHTIMER_ABGELAUFEN"
    const val AKTION_STOPPEN = "de.solvex.bellacucina.KOCHTIMER_STOPPEN"
    const val AKTION_OEFFNEN = "de.solvex.bellacucina.KOCHTIMER_OEFFNEN"
    private var repository: KochTimerRepository? = null

    @Synchronized
    fun repository(context: Context): KochTimerRepository = repository ?: run {
        val app = context.applicationContext ?: context
        KochTimerRepository(AndroidTimerSpeicher(app), AndroidTimerAlarm(app), SystemClock::elapsedRealtime)
            .also { repository = it }
    }

    fun fehlendeFreigabe(context: Context): String? {
        kanalAnlegen(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        if ((Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) ||
            !manager.areNotificationsEnabled()) return "Benachrichtigungen"
        val kanal = manager.getNotificationChannel(KANAL)
        if (kanal.importance < NotificationManager.IMPORTANCE_DEFAULT || kanal.sound == null) return "Timer-Signalton"
        if (manager.getNotificationChannel(LAUFEND_KANAL).importance == NotificationManager.IMPORTANCE_NONE) return "Timer-Anzeige"
        if (Build.VERSION.SDK_INT >= 31 && !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) return "Wecker und Erinnerungen"
        return null
    }

    fun kanalAnlegen(context: Context) {
        val klang = "android.resource://${context.packageName}/${R.raw.timer_sound}".toUri()
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(KANAL, "Küchentimer", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Signal und Vibration nach Ablauf eines Rezept-Timers."
                enableVibration(true)
                setSound(klang, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(LAUFEND_KANAL, "Laufender Küchentimer", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Restzeit und Stoppen auf dem Sperrbildschirm."
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }
}

private class AndroidTimerSpeicher(context: Context) : TimerSpeicher {
    private val prefs = context.getSharedPreferences("kochtimer", Context.MODE_PRIVATE)
    private val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    override fun laden(): KochTimerStand? {
        // elapsedRealtime beginnt nach einem Neustart bei null. Alte Ablaufzeiten gelten dann nicht.
        if (!prefs.contains("kennung") || prefs.getInt("boot", -1) != boot) return null
        return KochTimerStand(
            prefs.getString("kennung", "")!!,
            prefs.getString("rezept", "")!!,
            prefs.getLong("rest", 0),
            prefs.getLong("ablauf", -1).takeIf { it >= 0 },
            prefs.getInt("rezeptId", -1).takeIf { it >= 0 },
            prefs.getInt("schrittIndex", -1).takeIf { it >= 0 }
        )
    }

    // KTX edit(commit = true) gibt Unit zurück. Hier muss ein fehlgeschlagener Datenträgerzugriff den Start verhindern.
    @SuppressLint("UseKtx")
    override fun speichern(stand: KochTimerStand) {
        check(prefs.edit().putString("kennung", stand.kennung).putString("rezept", stand.rezeptName)
            .putLong("rest", stand.restMillis).putLong("ablauf", stand.ablaufMillis ?: -1)
            .putInt("rezeptId", stand.rezeptId ?: -1).putInt("schrittIndex", stand.schrittIndex ?: -1)
            .putInt("boot", boot).commit()) { "Der Timer konnte nicht gespeichert werden. Bitte erneut starten." }
    }
}

private class AndroidTimerAlarm(private val context: Context) : TimerAlarm {
    private val manager = context.getSystemService(AlarmManager::class.java)

    private fun operation(kennung: String = ""): PendingIntent = PendingIntent.getBroadcast(
        context, AndroidKochTimer.MELDUNG,
        Intent(context, KochTimerReceiver::class.java).setAction(AndroidKochTimer.AKTION_ABGELAUFEN).putExtra("kennung", kennung),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    override fun planen(stand: KochTimerStand) {
        AndroidKochTimer.fehlendeFreigabe(context)?.let {
            throw IllegalStateException("Bitte „$it“ für Bella Cucina erlauben und den Timer danach erneut starten.")
        }
        // AlarmClock wird auch in Doze pünktlich zugestellt, ohne die Drosselung kurzer Folge-Timer.
        // Nur die Übergabe an Android nutzt die Wanduhr; die Restzeit bleibt monoton.
        val faellig = System.currentTimeMillis() + stand.verbleibend(SystemClock.elapsedRealtime())
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(faellig, oeffnen()), operation(stand.kennung))
        context.getSystemService(NotificationManager::class.java).cancel(AndroidKochTimer.MELDUNG)
        zeigeLaufend(stand, faellig)
    }

    override fun abbrechen() {
        manager.cancel(operation())
        context.getSystemService(NotificationManager::class.java).cancel(AndroidKochTimer.MELDUNG)
    }

    private fun stoppen(kennung: String): PendingIntent = PendingIntent.getBroadcast(context, AndroidKochTimer.MELDUNG,
        Intent(context, KochTimerReceiver::class.java).setAction(AndroidKochTimer.AKTION_STOPPEN)
            .setData("bellacucina://timer/$kennung".toUri()).putExtra("kennung", kennung),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun zeigeLaufend(stand: KochTimerStand, faellig: Long) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val builder = NotificationCompat.Builder(context, AndroidKochTimer.LAUFEND_KANAL)
            .setSmallIcon(R.drawable.ic_bc_chef_hat)
            .setColor(context.getColor(R.color.brand_primary))
            .setContentTitle("Küchentimer · ${stand.rezeptName}")
            .setContentText("Noch verbleibend")
            .setWhen(faellig).setShowWhen(true)
            .setUsesChronometer(true).setChronometerCountDown(true)
            .setOngoing(true).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(oeffnen())
            .setRequestPromotedOngoing(true)
            .addAction(0, "Timer stoppen", stoppen(stand.kennung))
            .addAction(0, "Timer öffnen", oeffnen())
        // AndroidX berücksichtigt die benötigte Android-Nebenversion. Ältere
        // Systeme behalten denselben Countdown als normale Benachrichtigung.
        context.getSystemService(NotificationManager::class.java).notify(AndroidKochTimer.MELDUNG, builder.build())
    }

    override fun melden(rezeptName: String) {
        AndroidKochTimer.kanalAnlegen(context)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        context.getSystemService(NotificationManager::class.java).cancel(AndroidKochTimer.MELDUNG)
        context.getSystemService(NotificationManager::class.java).notify(
            AndroidKochTimer.MELDUNG,
            NotificationCompat.Builder(context, AndroidKochTimer.KANAL)
                .setSmallIcon(R.drawable.ic_bc_chef_hat)
                .setColor(context.getColor(R.color.brand_primary))
                .setContentTitle("Timer abgelaufen")
                .setContentText(rezeptName)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(oeffnen())
                .addAction(0, "Timer stoppen", stoppen(AndroidKochTimer.repository(context).stand.value?.kennung ?: ""))
                .setAutoCancel(true)
                .build()
        )
    }

    private fun oeffnen(): PendingIntent = PendingIntent.getActivity(context, AndroidKochTimer.MELDUNG,
        Intent(context, MainActivity::class.java).setAction(AndroidKochTimer.AKTION_OEFFNEN)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

class KochTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timer = AndroidKochTimer.repository(context)
        when (intent.action) {
            AndroidKochTimer.AKTION_ABGELAUFEN -> timer.abgelaufen(intent.getStringExtra("kennung") ?: return)
            AndroidKochTimer.AKTION_STOPPEN -> timer.stoppen(intent.getStringExtra("kennung") ?: return)
            Intent.ACTION_TIME_CHANGED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                if (AndroidKochTimer.fehlendeFreigabe(context) == null) timer.neuPlanen()
            }
        }
    }
}
