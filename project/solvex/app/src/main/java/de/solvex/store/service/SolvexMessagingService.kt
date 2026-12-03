package de.solvex.store.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import de.solvex.store.MainActivity
import de.solvex.store.R

class SolvexMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        
        val title = message.notification?.title ?: message.data["title"] ?: "Solvex"
        val body = message.notification?.body ?: message.data["body"] ?: "Es gibt Neuigkeiten im Appstore."
        val target = message.data[NotificationContract.NAVIGATE_TO]
            ?: when (message.data[NotificationContract.TYPE]) {
                "new_app" -> NotificationContract.TARGET_STORE
                else -> NotificationContract.TARGET_UPDATES
            }
        val packageName = message.data[NotificationContract.PACKAGE_NAME]
        val appId = message.data[NotificationContract.APP_ID]
        
        val notificationId = listOf(
            message.messageId,
            appId,
            packageName,
            System.currentTimeMillis().toString()
        ).firstOrNull { !it.isNullOrBlank() }?.hashCode() ?: (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        
        sendNotification(title, body, target, notificationId, packageName, appId)
    }

    private fun sendNotification(
        title: String, 
        body: String, 
        target: String, 
        notificationId: Int, 
        packageName: String? = null,
        appId: String? = null
    ) {
        // Dieselben Schlüssel wie die data-Nutzlast: Im Hintergrund legt FCM sie
        // unverändert als Extras ab, dann läuft diese Methode gar nicht.
        // Nur so liest die Oberfläche auf beiden Zustellwegen dasselbe.
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationContract.NAVIGATE_TO, target)
            putExtra(NotificationContract.PACKAGE_NAME, packageName)
            putExtra(NotificationContract.APP_ID, appId)
        }
        
        val pendingIntent = PendingIntent.getActivity(
            this, notificationId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = "solvex_updates_channel"
        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            channelId,
            "Solvex Appstore",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Benachrichtigungen über neue Apps und Updates"
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }
        notificationManager.createNotificationChannel(channel)

        notificationManager.notify(notificationId, notificationBuilder.build())
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Der vollständige, paketgenaue Abgleich braucht den Katalog und läuft
        // beim nächsten Start der angemeldeten Store-Oberfläche. Das globale
        // Topic kann dagegen sofort erneuert werden.
        FirebaseMessaging.getInstance().subscribeToTopic(NotificationTopics.NEW_APP)
    }
}
