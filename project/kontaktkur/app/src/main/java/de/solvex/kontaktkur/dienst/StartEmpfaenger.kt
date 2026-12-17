package de.solvex.kontaktkur.dienst

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Nimmt die gehaltene Verbindung nach einem Neustart des Handys oder einem App-Update wieder auf. */
class StartEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            VerbindungsDienst.automatisch(context)
        }
    }
}
