package de.solvex.plansync.repository

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Authentifizierter HTTP-Auftrag; Tokens verlassen weder Logs noch ViewModels. */
class WearPairingRepository {
    private class Rejected(val status: Int) : RuntimeException()
    fun create(scope: CoroutineScope, result: (String?, String?) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        user.getIdToken(false).addOnSuccessListener { token ->
            val idToken = token.token
            if (idToken.isNullOrBlank()) { result(null, "Anmeldung abgelaufen. Bitte neu anmelden."); return@addOnSuccessListener }
            scope.launch {
                try {
                    val code = withContext(Dispatchers.IO) {
                        val connection = URL("https://europe-west1-plansync-2b78f.cloudfunctions.net/createWearPairingCode").openConnection() as HttpsURLConnection
                        try {
                            connection.requestMethod = "POST"
                            connection.setRequestProperty("Authorization", "Bearer $idToken")
                            connection.setRequestProperty("Content-Type", "application/json")
                            connection.connectTimeout = 15_000; connection.readTimeout = 15_000; connection.doOutput = true
                            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write("{}") }
                            if (connection.responseCode != 200) { connection.errorStream?.close(); throw Rejected(connection.responseCode) }
                            JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).getString("code")
                        } finally { connection.disconnect() }
                    }
                    if (FirebaseAuth.getInstance().currentUser?.uid == user.uid) result(code, null)
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (failure: Exception) {
                    val message = when {
                        failure !is Rejected -> "Keine Verbindung zum Kopplungsdienst."
                        failure.status == 401 || failure.status == 403 -> "Anmeldung abgelaufen. Bitte neu anmelden."
                        failure.status == 404 -> "Profil nicht gefunden."
                        failure.status == 429 -> "Kopplungsdienst ist ausgelastet. Gleich erneut versuchen."
                        failure.status >= 500 -> "Kopplungsdienst gerade nicht erreichbar."
                        else -> "Kopplung gerade nicht möglich."
                    }
                    if (FirebaseAuth.getInstance().currentUser?.uid == user.uid) result(null, message)
                }
            }
        }.addOnFailureListener { result(null, "Anmeldung abgelaufen. Bitte neu anmelden.") }
    }
}
