package de.solvex.plansync.data

import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal class WearPairingRejectedException(val statusCode: Int) : Exception("pairing-rejected-$statusCode")

/** Nur der offizielle Einlöseweg liefert eine auf Lesen beschränkte Wear-Sitzung. */
internal object WearPairingService {
    fun redeem(code: String): String {
        val connection = URL("https://europe-west1-plansync-2b78f.cloudfunctions.net/redeemWearPairingCode").openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.doOutput = true
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(JSONObject().put("code", code).toString()) }
            if (connection.responseCode != 200) {
                connection.errorStream?.close()
                throw WearPairingRejectedException(connection.responseCode)
            }
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).getString("customToken")
        } finally {
            connection.disconnect()
        }
    }
}
