package de.solvex.bellacucina.data

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/** Bilddownloads im WLAN; getaktete Netze nur nach ausdrücklicher Freigabe. */
class NetzwerkRepository(
    context: Context,
    private val einstellungen: SharedPreferences = context.getSharedPreferences("bilddownloads", Context.MODE_PRIVATE)
) {
    private val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)
    val mobileBilddownloads = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, schluessel ->
            if (schluessel == MOBILE_BILDER) trySend(einstellungen.getBoolean(MOBILE_BILDER, false))
        }
        einstellungen.registerOnSharedPreferenceChangeListener(listener)
        trySend(einstellungen.getBoolean(MOBILE_BILDER, false))
        awaitClose { einstellungen.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    // KTX edit liefert Unit; hier muss ein fehlgeschlagenes dauerhaftes Speichern gemeldet werden.
    @android.annotation.SuppressLint("UseKtx")
    suspend fun setzeMobileBilddownloads(erlaubt: Boolean) = withContext(Dispatchers.IO) {
        check(einstellungen.edit().putBoolean(MOBILE_BILDER, erlaubt).commit()) {
            "Einstellung konnte nicht gespeichert werden."
        }
    }

    private val netzwerk = callbackFlow {
        fun aktualisieren() {
            val eigenschaften = manager.activeNetwork?.let(manager::getNetworkCapabilities)
            trySend((eigenschaften?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) to
                manager.isActiveNetworkMetered)
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = aktualisieren()
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = aktualisieren()
            override fun onLost(network: Network) = aktualisieren()
        }
        manager.registerDefaultNetworkCallback(callback)
        aktualisieren()
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    val bildDownloadsErlaubt = combine(netzwerk, mobileBilddownloads) { (online, getaktet), mobil ->
        downloadsErlaubt(online, getaktet, mobil)
    }.distinctUntilChanged()

    companion object {
        private const val MOBILE_BILDER = "mobile_bilder"
        internal fun downloadsErlaubt(online: Boolean, getaktet: Boolean, mobil: Boolean) =
            online && (!getaktet || mobil)
    }
}
