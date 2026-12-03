package de.solvex.bellacucina.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Alles zum angemeldeten Konto: Anmeldung, Anzeigename und Haushaltszuordnung.
 *
 * Diese Klasse gibt es, damit die Oberfläche kein Firebase mehr kennt. Vorher lagen
 * `FirebaseAuth.getInstance()` und `FirebaseFirestore.getInstance()` in der
 * Kontokarte, im Infobildschirm, im Startbildschirm und in zwei ViewModels – und
 * damit auch Entscheidungen wie "Anzeigename ist der Teil vor dem @" an mehreren
 * Stellen mit leicht anderem Ergebnis.
 *
 * Der Haushalt gehört hierher und nicht in eine eigene Klasse: er ist eine
 * Eigenschaft des Kontos (Feld `haushaltId` in `users/{uid}`), und der frühere
 * `HaushaltSyncManager` bestand fast nur aus Zugriffen auf dieses Dokument.
 */
object KontoRepository {

    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    /** Das angemeldete Konto, oder null. */
    data class Konto(val uid: String, val email: String?)

    val angemeldet: Konto?
        get() = auth.currentUser?.let { Konto(it.uid, it.email) }

    /**
     * Meldet an oder ab.
     *
     * @return Funktion zum Abmelden des Beobachters.
     */
    fun beobachteAnmeldung(beiAenderung: (Konto?) -> Unit): () -> Unit {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            beiAenderung(firebaseAuth.currentUser?.let { Konto(it.uid, it.email) })
        }
        auth.addAuthStateListener(listener)
        return { auth.removeAuthStateListener(listener) }
    }

    suspend fun meldeAn(email: String, passwort: String) {
        auth.signInWithEmailAndPassword(email.trim(), passwort).await()
    }

    /**
     * Legt ein Konto an und sichert die vorhandenen persönlichen Daten hoch.
     */
    suspend fun registriere(email: String, passwort: String, sichereDaten: suspend (String) -> Unit) {
        auth.createUserWithEmailAndPassword(email.trim(), passwort).await()
        val nutzer = auth.currentUser ?: return
        val name = standardname(email)
        // `merge`: Im Nutzerdokument steht neben diesen Angaben auch der bestätigte
        // Stand der Datenschutzerklärung. Ein vollständiges Überschreiben löschte
        // ihn, und das nächste Gerät fragte erneut.
        db.collection("users").document(nutzer.uid).set(
            hashMapOf(
                "email" to email.trim(),
                "name" to name,
                "createdAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
        UserNameService.updateName(email.trim(), name)
        // Wer sich bis hierher ohne Konto eingerichtet hat, verliert Favoriten sonst beim nächsten Start - dann wird von der leeren Cloud
        // gelesen. Was gesichert wird, entscheidet der Aufrufer.
        sichereDaten(nutzer.uid)
    }

    fun meldeAb() {
        auth.signOut()
    }

    /** Teil der E-Mail vor dem @ – der Rückfall, wenn kein Name gesetzt ist. */
    private fun standardname(email: String) = email.trim().substringBefore("@")

    /** Anzeigename des angemeldeten Kontos. */
    suspend fun anzeigename(): String = withContext(Dispatchers.IO) {
        val konto = angemeldet ?: return@withContext ""
        val gespeichert = try {
            db.collection("users").document(konto.uid).get().await().getString("name")
        } catch (_: Exception) {
            null
        }
        gespeichert?.takeIf { it.isNotBlank() } ?: konto.email?.let(::standardname).orEmpty()
    }

    /**
     * Setzt den Anzeigenamen.
     *
     * Mit `merge`, weil im Kontodokument auch `haushaltId` und `email` stehen – ein
     * vollständiges Überschreiben würde die Haushaltszuordnung löschen.
     */
    suspend fun setzeAnzeigename(name: String) = withContext(Dispatchers.IO) {
        val konto = angemeldet ?: return@withContext
        db.collection("users").document(konto.uid)
            .set(mapOf("name" to name), SetOptions.merge()).await()
        konto.email?.let { UserNameService.updateName(it, name) }
    }

    /** Haushalts-ID des Kontos, oder null, wenn es keinem Haushalt zugeordnet ist. */
    suspend fun haushaltId(uid: String): String? = withContext(Dispatchers.IO) {
        try {
            db.collection("users").document(uid).get().await()
                .getString("haushaltId")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /** Ob das angemeldete Konto mit einem anderen einen Haushalt teilt. */
    suspend fun teiltHaushalt(): Boolean {
        val konto = angemeldet ?: return false
        val id = haushaltId(konto.uid)
        return id != null
    }

    /** Lädt Änderungen der Zuordnung, damit Favoriten-Listener sicher wechseln. */
    fun beobachteHaushalt(uid: String, beiAenderung: (String?) -> Unit) =
        db.collection("users").document(uid).addSnapshotListener { snapshot, fehler ->
            if (fehler == null && snapshot != null) beiAenderung(snapshot.getString("haushaltId"))
        }

    /** Aktiviert die gemeinsame Favoritenauswahl und stellt einen Einmal-Code aus. */
    suspend fun erstelleSyncCode(): String {
        val konto = angemeldet ?: error("Bitte zuerst anmelden.")
        val haushalt = haushaltId(konto.uid) ?: konto.uid
        if (haushalt == konto.uid) {
            de.solvex.bellacucina.data.cloud.PersoenlicheDatenSync.initialisiereHaushalt(konto.uid)
            db.collection("users").document(konto.uid)
                .set(mapOf("haushaltId" to konto.uid), SetOptions.merge()).await()
        }
        repeat(5) {
            val code = (100000..999999).random().toString()
            val ref = db.collection("sync_codes").document(code)
            val erstellt = db.runTransaction { tx ->
                if (tx.get(ref).exists()) false else {
                    tx.set(ref, mapOf("code" to code, "haushaltId" to haushalt,
                        "createdBy" to konto.uid, "createdAt" to FieldValue.serverTimestamp()))
                    true
                }
            }.await()
            if (erstellt) return code
        }
        error("Bitte versuche es erneut; es konnte kein freier Code erstellt werden.")
    }

    /** Beitritt und Verbrauch des gültigen Codes erfolgen atomar. */
    suspend fun verbindeHaushalt(code: String): Boolean {
        val konto = angemeldet ?: return false
        if (!Regex("[0-9]{6}").matches(code.trim())) return false
        val ref = db.collection("sync_codes").document(code.trim())
        return db.runTransaction { tx ->
            val eintrag = tx.get(ref)
            val id = eintrag.getString("haushaltId") ?: return@runTransaction false
            val erstellt = eintrag.getTimestamp("createdAt") ?: return@runTransaction false
            if (System.currentTimeMillis() - erstellt.toDate().time !in 0..900000) return@runTransaction false
            tx.set(db.collection("users").document(konto.uid),
                mapOf("haushaltId" to id, "haushaltCode" to code.trim()), SetOptions.merge())
            tx.delete(ref)
            true
        }.await()
    }

    /** Persönliche Auswahl wird wieder aktiv; gemeinsame Favoriten werden nicht gelöscht. */
    suspend fun trenneHaushalt() {
        val konto = angemeldet ?: return
        db.collection("users").document(konto.uid).update(mapOf(
            "haushaltId" to FieldValue.delete(), "haushaltCode" to FieldValue.delete()
        )).await()
    }
}
