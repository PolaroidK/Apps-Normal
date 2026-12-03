package de.solvex.plansync.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.service.ShiftAlarmReceiver
import java.time.Instant

object ShiftReminderManager {
    private const val TAG = "ShiftReminderManager"
    private const val REMINDER_HOURS_BEFORE = 10L

    fun scheduleReminder(context: Context, nextShift: Shift?) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ShiftAlarmReceiver::class.java).apply {
            putExtra("shift_id", nextShift?.id)
            putExtra("shift_type", nextShift?.type?.name)
            putExtra("shift_label", nextShift?.displayLabel)
            putExtra("start_time_epoch", nextShift?.startTimeEpoch ?: 0L)
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1001,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Cancel any existing reminder first
        alarmManager.cancel(pendingIntent)

        if (nextShift == null || 
            nextShift.startTimeEpoch <= 0L || 
            nextShift.type == ShiftType.FREE || 
            nextShift.type == ShiftType.VACATION || 
            nextShift.type == ShiftType.SICK
        ) {
            return
        }

        // Calculate reminder time: shift start minus 10 hours
        val reminderTimeSeconds = nextShift.startTimeEpoch - (REMINDER_HOURS_BEFORE * 3600)
        val reminderTimeMillis = reminderTimeSeconds * 1000
        val nowMillis = System.currentTimeMillis()

        if (reminderTimeMillis > nowMillis) {
            Log.d(TAG, "Scheduling reminder for shift ${nextShift.displayLabel} at ${Instant.ofEpochMilli(reminderTimeMillis)}")
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminderTimeMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminderTimeMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminderTimeMillis,
                    pendingIntent
                )
            }
        } else {
            Log.d(TAG, "Shift is too soon or already started, skipping reminder.")
        }
    }
}
