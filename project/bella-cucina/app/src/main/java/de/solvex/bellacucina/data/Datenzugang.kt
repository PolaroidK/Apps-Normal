package de.solvex.bellacucina.data

import android.content.Context
import de.solvex.bellacucina.data.lokal.Datenbank

/** Composition Root für Repositories und Datenschutz; keine eigene Einkaufsliste. */
class Datenzugang(context: Context) {

    // Der Anwendungskontext hält die Verbindung über den Lebenszyklus einer
    // Activity hinaus. Im Instrumentierungstest gibt es ihn nicht - der Kontext des
    // Testpakets hat keine Application -, deshalb der Rückfall auf den übergebenen
    // Kontext. Im Betrieb ändert das nichts.
    private val datenbank = Datenbank(context.applicationContext ?: context)

    val netzwerk = NetzwerkRepository(context)
    val kochTimer = de.solvex.bellacucina.data.lokal.AndroidKochTimer.repository(context)
    val bilder = RezeptBildRepository(datenbank)
    val rezepte = RezeptRepository(datenbank, bilder, bildNetz = netzwerk.bildDownloadsErlaubt)
    val rezeptImport: ImportRepository = FirebaseImportRepository(rezepte)
    val favoriten = FavoritenRepository(datenbank)

    val datenschutz = de.solvex.bellacucina.privacy.PrivacyAcknowledgementRepository(
        context.applicationContext ?: context, com.google.firebase.firestore.FirebaseFirestore.getInstance()
    )

    /** Konto und Anzeigename. */
    val konto = KontoRepository

    /** Lädt gesicherte Favoriten. */
    suspend fun ladePersoenlicheDaten(uid: String) {
        val stand = de.solvex.bellacucina.data.cloud.PersoenlicheDatenSync.lade(uid) ?: return
        favoriten.uebernimm(stand.favoriten)
    }

    /** Sichert Favoriten, ohne historische Felder zu überschreiben. */
    suspend fun sicherePersoenlicheDaten(uid: String) {
        de.solvex.bellacucina.data.cloud.PersoenlicheDatenSync.sichere(
            uid = uid,
            favoriten = favoriten.syncItems()
        )
    }
}
