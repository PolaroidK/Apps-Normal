package de.solvex.bellacucina.data.cloud

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import de.solvex.bellacucina.data.FavoritSyncItem
import de.solvex.bellacucina.data.PersonalSyncState
import kotlinx.coroutines.tasks.await

/** Synchronisiert Favoriten. Historische Einkaufsdaten werden weder gelesen noch überschrieben. */
object PersoenlicheDatenSync {

    private val db get() = FirebaseFirestore.getInstance()

    private fun personalData(uid: String) =
        db.collection("users").document(uid).collection("bellaCucina").document("personalData")

    private fun gemeinsameFavoriten(id: String) =
        db.collection("haushalte").document(id).collection("bellaCucina").document("favoriten")

    private suspend fun favoritenDokument(uid: String): com.google.firebase.firestore.DocumentReference {
        val haushalt = db.collection("users").document(uid).get().await().getString("haushaltId")
        return if (haushalt.isNullOrBlank()) personalData(uid) else gemeinsameFavoriten(haushalt)
    }

    /** Nur beim Aktivieren: eigene Auswahl einmal übernehmen, bestehende Gruppe erhalten. */
    suspend fun initialisiereHaushalt(uid: String) {
        val ziel = gemeinsameFavoriten(uid)
        db.runTransaction { tx ->
            val stand = tx.get(ziel)
            val privat = tx.get(personalData(uid))
            if (!stand.exists()) tx.set(ziel, mapOf("favoriten" to (privat.get("favoriten") ?: emptyList<Any>())))
        }.await()
    }

    /** Ändert genau ein Rezept atomar; parallele Partneränderungen bleiben erhalten. */
    suspend fun setzeFavorit(uid: String, rezeptId: Int, aktiv: Boolean, addedBy: String?) {
        val ziel = favoritenDokument(uid)
        db.runTransaction { tx ->
            val roh = tx.get(ziel).get("favoriten") as? List<*> ?: emptyList<Any>()
            val neu = roh.filterNot { ((it as? Map<*, *>)?.get("rezeptId") as? Number)?.toInt() == rezeptId }.toMutableList()
            if (aktiv) neu.add(mapOf("rezeptId" to rezeptId, "addedBy" to addedBy))
            tx.set(ziel, mapOf("favoriten" to neu), com.google.firebase.firestore.SetOptions.merge())
        }.await()
    }

    suspend fun sichere(
        uid: String,
        favoriten: List<FavoritSyncItem>
    ) {
        personalData(uid).set(mapOf("favoriten" to favoriten), com.google.firebase.firestore.SetOptions.merge()).await()
    }

    suspend fun lade(uid: String): PersonalSyncState? = try {
        favoritenDokument(uid).get().await().takeIf { it.exists() }?.toObject(PersonalSyncState::class.java)
    } catch (_: Exception) {
        null
    }

    /**
     * Beobachtet die Favoriten laufend.
     *
     * Zwei Vorkehrungen: `hasPendingWrites` überspringt den eigenen, noch nicht
     * bestätigten Schreibvorgang – sonst würde ein Umschalten in der App sofort mit
     * dem Serverstand von vorher überschrieben. Und ein **fehlendes** Feld
     * `favoriten` liefert nichts: ein leeres Feld ist eine Aussage ("keine
     * Favoriten"), ein fehlendes nicht, und ein frisch angelegtes Dokument darf die
     * lokalen Favoriten nicht löschen.
     */
    suspend fun beobachteFavoriten(
        uid: String,
        beiAenderung: (List<FavoritSyncItem>) -> Unit
    ): ListenerRegistration = favoritenDokument(uid).addSnapshotListener { schnappschuss, fehler ->
        if (fehler != null || schnappschuss == null) return@addSnapshotListener
        if (!schnappschuss.exists()) { beiAenderung(emptyList()); return@addSnapshotListener }
        if (schnappschuss.metadata.hasPendingWrites()) return@addSnapshotListener

        val rohdaten = schnappschuss.get("favoriten") as? List<*> ?: return@addSnapshotListener
        beiAenderung(rohdaten.mapNotNull { eintrag ->
            val felder = eintrag as? Map<*, *> ?: return@mapNotNull null
            val id = (felder["rezeptId"] as? Number)?.toInt() ?: return@mapNotNull null
            FavoritSyncItem(rezeptId = id, addedBy = felder["addedBy"] as? String)
        })
    }

    /** Beobachtet das Kontodokument – für den Anzeigenamen. */
    fun beobachteKonto(uid: String, beiAenderung: (name: String?, email: String?) -> Unit) =
        db.collection("users").document(uid).addSnapshotListener { schnappschuss, fehler ->
            if (fehler != null || schnappschuss == null) return@addSnapshotListener
            beiAenderung(schnappschuss.getString("name"), schnappschuss.getString("email"))
        }
}
