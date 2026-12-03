package de.solvex.store

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SolvexApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        createUpdateNotificationChannel()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(this.cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.05) // 5% des freien Speichers
                    .build()
            }
            .crossfade(true)
            .build()
    }

    private fun createUpdateNotificationChannel() {
        val channel = NotificationChannel(
            "solvex_updates_channel",
            "Solvex Appstore",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Benachrichtigungen über neue Apps und Updates"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }

        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }
}
