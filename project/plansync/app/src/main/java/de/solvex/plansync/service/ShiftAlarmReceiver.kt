package de.solvex.plansync.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import androidx.core.app.NotificationCompat
import de.solvex.plansync.MainActivity
import de.solvex.plansync.R
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ShiftAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val shiftId = intent.getStringExtra("shift_id")
        val shiftType = intent.getStringExtra("shift_type")
        val startTimeEpoch = intent.getLongOfExtra("start_time_epoch", 0L)
        val shiftLabel = intent.getStringExtra("shift_label") ?: shiftType ?: "Schicht"

        if (startTimeEpoch <= 0L) return

        // Keine Benachrichtigung für freie Tage, Urlaub oder Krankheit
        if (shiftType == "FREE" || shiftType == "VACATION" || shiftType == "SICK") return

        val startTime = LocalDateTime.ofInstant(
            Instant.ofEpochSecond(startTimeEpoch),
            ZoneId.systemDefault()
        )
        val timeStr = startTime.format(DateTimeFormatter.ofPattern("HH:mm"))

        // Berechne Wecker-Zeit (2 Stunden vor Schichtbeginn)
        val alarmTime = startTime.minusHours(2)

        sendReminderNotification(context, shiftId, shiftLabel, timeStr, alarmTime)
    }

    private fun sendReminderNotification(
        context: Context,
        shiftId: String?,
        label: String,
        time: String,
        alarmTime: LocalDateTime
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "shift_reminders"

        val channel = NotificationChannel(
            channelId,
            "Schicht-Erinnerungen",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Erinnerung zum Weckerstellen vor dem Dienst"
        }
        notificationManager.createNotificationChannel(channel)


        // Haupt-Intent: App öffnen
        val mainIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("view_shift_id", shiftId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, mainIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Alarm-Intent: Wecker-App öffnen
        val alarmIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, alarmTime.hour)
            putExtra(AlarmClock.EXTRA_MINUTES, alarmTime.minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, "PlanSync: $label")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false) // Zeigt die UI an, damit der User nur noch bestätigen muss
        }
        val alarmPendingIntent = PendingIntent.getActivity(
            context, 1, alarmIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Dienst-Erinnerung ⏰")
            .setContentText("Deine Schicht ($label) beginnt um $time Uhr. Nicht vergessen, den Wecker zu stellen!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_notification, "Wecker stellen (für ${alarmTime.format(DateTimeFormatter.ofPattern("HH:mm"))})", alarmPendingIntent)
            .build()

        notificationManager.notify(1001, notification)
    }

    private fun Intent.getLongOfExtra(name: String, defaultValue: Long): Long {
        return if (hasExtra(name)) getLongExtra(name, defaultValue) else defaultValue
    }
}
