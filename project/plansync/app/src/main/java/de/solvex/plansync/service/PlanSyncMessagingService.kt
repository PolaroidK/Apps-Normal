package de.solvex.plansync.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.core.content.edit
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import de.solvex.plansync.MainActivity
import de.solvex.plansync.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PlanSyncMessagingService : FirebaseMessagingService() {

    // Der bestehende Server versendet an FCM-Tokens. FID braucht eine gemeinsame Backend-Migration.
    @Deprecated("Bestehender FCM-Token-Vertrag; erst zusammen mit dem Backend auf FID umstellen.")
    override fun onNewToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .set(
                mapOf(
                    "uid" to uid,
                    "fcmToken" to token,
                    "fcmTokenUpdatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: "Dienstplan Update"
        val body = remoteMessage.notification?.body ?: remoteMessage.data["body"] ?: "Es gibt Änderungen."
        val shiftId = remoteMessage.data["shiftId"]
        if (shouldShowNotification(title, body)) {
            sendNotification(title, body, shiftId)
        }
    }

    private fun shouldShowNotification(title: String, messageBody: String): Boolean {
        val prefs = getSharedPreferences("plansync_notifications", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastAt = prefs.getLong("lastAt", 0L)
        val lastKey = prefs.getString("lastKey", "")
        val key = "$title|$messageBody"
        if (key == lastKey && now - lastAt < 120_000L) return false

        prefs.edit {
            putString("lastKey", key)
            putLong("lastAt", now)
        }
        return true
    }

    private fun sendNotification(title: String, messageBody: String, shiftId: String? = null) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("view_shift_id", shiftId)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val channelId = "plansync_notifications"
        val largeIcon = BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(largeIcon)
            .setColor(0xFFA7C7E7.toInt())
            .setContentTitle(title)
            .setContentText(messageBody)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            channelId,
            "PlanSync Updates",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Wichtige Benachrichtigungen zu Dienstplan-Änderungen"
            enableLights(true)
            lightColor = 0xFFA7C7E7.toInt()
        }
        notificationManager.createNotificationChannel(channel)


        notificationManager.notify(System.currentTimeMillis().toInt(), notificationBuilder.build())
    }
}
