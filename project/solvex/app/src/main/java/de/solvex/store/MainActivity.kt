package de.solvex.store

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.runtime.*
import dagger.hilt.android.AndroidEntryPoint
import de.solvex.store.data.UserPreferencesRepository
import de.solvex.store.ui.main.SolvexApp
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var downloads: de.solvex.store.data.AndroidDownloadRepository

    private var currentIntent by mutableStateOf(Intent())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentIntent = intent
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        
        setContent {
            SolvexApp(
                userPreferencesRepository = userPreferencesRepository,
                intent = currentIntent
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        currentIntent = intent
    }

    override fun onResume() {
        super.onResume()
        downloads.isForeground = true
        downloads.resumePendingUpdates()
    }

    override fun onPause() {
        downloads.isForeground = false
        super.onPause()
    }

    private fun requestNotificationPermissionIfNeeded() {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            return
        }

        ActivityCompat.requestPermissions(this, arrayOf(permission), NOTIFICATION_PERMISSION_REQUEST_CODE)
    }

    private companion object {
        const val NOTIFICATION_PERMISSION_REQUEST_CODE = 1002
    }
}
