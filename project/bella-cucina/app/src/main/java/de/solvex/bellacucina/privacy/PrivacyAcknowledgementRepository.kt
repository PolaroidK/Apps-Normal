package de.solvex.bellacucina.privacy

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Festhalten, dass die Datenschutzerklärung gelesen wurde.
 *
 * Der bestätigte Stand liegt lokal **und** im Konto, damit die Frage nach einem
 * Gerätewechsel nicht erneut kommt. Beide Richtungen laufen über
 * [syncWithAccount].
 *
 * ## Kenntnisnahme, nicht Einwilligung
 *
 * Das ist kein Wortspiel, sondern der Kern. Rechtsgrundlage für die Verarbeitung
 * ist hier Art. 6 Abs. 1 lit. b DSGVO – sie ist zur Erfüllung des Vertrags
 * erforderlich. Wer diese App mit Konto nutzt, für den *ist* das Speichern die
 * Leistung. Dafür braucht es keine Einwilligung, sondern die Information nach
 * Art. 13.
 *
 * Eine Einwilligung wäre hier nicht sicherer, sondern schlechter: Sie ist frei
 * widerrufbar, und nach einem Widerruf müsste die Verarbeitung tatsächlich
 * enden – die App wäre danach funktionsunfähig.
 *
 * Deshalb bestätigt der Nutzer, **gelesen** zu haben. Es gibt folgerichtig auch
 * kein Ablehnen: Niemand verliert Daten, weil er etwas nicht angehakt hat.
 *
 * ## Warum SharedPreferences
 *
 * Ein einzelner Zahlenwert. DataStore wäre die neuere Wahl, ist aber nicht in
 * allen Solvex-Apps vorhanden; SharedPreferences ist es immer. So kompiliert
 * diese Datei überall, ohne dass eine Abhängigkeit ergänzt werden muss.
 *
 * Aus demselben Grund wartet [erwarte] von Hand auf die Firebase-Aufgaben,
 * statt `kotlinx.coroutines.tasks.await` zu verwenden: Das steckt in
 * `kotlinx-coroutines-play-services`, und das haben nur vier der zehn Apps.
 */
class PrivacyAcknowledgementRepository(
    context: Context,
    private val firestore: FirebaseFirestore,
) {

    private val preferences =
        context.applicationContext.getSharedPreferences(DATEI, Context.MODE_PRIVATE)

    private val _acknowledged = MutableStateFlow(gespeicherteFassung() >= PRIVACY_VERSION)

    /** `true`, sobald die aktuelle Fassung auf diesem Gerät bestätigt ist. */
    val acknowledged: StateFlow<Boolean> = _acknowledged.asStateFlow()

    /**
     * Gleicht den bestätigten Stand mit dem Konto ab – in beide Richtungen.
     *
     * **Herunter:** Wer sich auf einem neuen Gerät anmeldet, hat gelesen; nur
     * dieses Gerät weiß es noch nicht.
     *
     * **Hinauf:** Wer beim Anlegen des Kontos bestätigt hat, tat das, bevor es
     * ein Konto gab – der Stand liegt dann nur lokal. Ohne diesen Weg stünde im
     * Konto nie etwas, und jedes weitere Gerät fragte erneut.
     *
     * Ohne Verbindung wird nichts angenommen; dann bleibt der lokale Stand
     * maßgeblich, und im Zweifel wird einmal zu viel gefragt statt einmal zu wenig.
     */
    suspend fun syncWithAccount(userId: String) {
        val remote = runCatching {
            firestore.collection(USERS).document(userId).get().erwarte().getLong(FELD) ?: 0L
        }.getOrElse { fehler ->
            Log.d(TAG, "Stand des Kontos nicht abrufbar; lokaler Stand gilt.", fehler)
            return
        }
        if (remote >= PRIVACY_VERSION) {
            merkeLokal()
            return
        }
        if (gespeicherteFassung() >= PRIVACY_VERSION) schreibeInsKonto(userId)
    }

    /**
     * Bestätigt die aktuelle Fassung.
     *
     * Lokal zuerst: Der Dialog soll auch dann verschwinden, wenn gerade keine
     * Verbindung besteht. Das Konto zieht nach, sobald es geht; misslingt das,
     * wird beim nächsten Mal erneut gefragt – lästig, aber harmlos.
     */
    suspend fun acknowledge(userId: String?) {
        merkeLokal()
        if (userId == null) return
        schreibeInsKonto(userId)
    }

    /** `merge`, damit das Profil im selben Dokument unangetastet bleibt. */
    private suspend fun schreibeInsKonto(userId: String) {
        runCatching {
            firestore.collection(USERS).document(userId)
                .set(mapOf(FELD to PRIVACY_VERSION), SetOptions.merge())
                .erwarte()
        }.onFailure { fehler ->
            Log.w(TAG, "Bestätigung konnte nicht im Konto vermerkt werden.", fehler)
        }
    }

    private fun merkeLokal() {
        preferences.edit { putInt(SCHLUESSEL, PRIVACY_VERSION) }
        _acknowledged.value = true
    }

    private fun gespeicherteFassung(): Int = preferences.getInt(SCHLUESSEL, 0)

    /**
     * Wartet auf eine Firebase-Aufgabe, ohne den aufrufenden Strang zu blockieren.
     *
     * Wird die Coroutine abgebrochen, endet das Warten; die Aufgabe selbst läuft
     * weiter, denn Firebase kennt keinen Abbruch. Das ist hier folgenlos: Beide
     * Aufrufe sind entweder ein Lesevorgang oder ein Schreibvorgang, der auch
     * ohne Zuhörer richtig zu Ende geht.
     */
    private suspend fun <T> Task<T>.erwarte(): T = suspendCancellableCoroutine { fortsetzung ->
        addOnSuccessListener { ergebnis -> fortsetzung.resume(ergebnis) }
        addOnFailureListener { fehler -> fortsetzung.resumeWithException(fehler) }
        addOnCanceledListener { fortsetzung.cancel() }
    }

    companion object {
        /**
         * Hochzählen, sobald sich die Datenschutzerklärung **inhaltlich** ändert.
         *
         * Nur dann. Eine Wiedervorlage wegen einer Tippfehlerkorrektur nutzt
         * niemandem und gewöhnt die Leute daran, den Dialog ungelesen
         * wegzuklicken.
         */
        const val PRIVACY_VERSION = 2

        private const val TAG = "Privacy"
        private const val DATEI = "privacy"
        private const val SCHLUESSEL = "acknowledged_version"
        private const val USERS = "users"

        /**
         * Feld im Nutzerdokument. Steht in den Firestore-Regeln eine
         * `hasOnly`-Liste, muss dieser Name dort aufgenommen werden – sonst
         * scheitert das Schreiben stillschweigend.
         */
        private const val FELD = "privacyVersion"
    }
}
