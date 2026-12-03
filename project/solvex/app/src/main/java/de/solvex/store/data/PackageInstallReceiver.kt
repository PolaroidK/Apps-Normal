package de.solvex.store.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PackageInstallReceiver : BroadcastReceiver() {
    @Inject lateinit var downloads: AndroidDownloadRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "de.solvex.store.INSTALL_STATUS") return
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                downloads.onInstallStatus(intent)
            } finally {
                result.finish()
            }
        }
    }
}
