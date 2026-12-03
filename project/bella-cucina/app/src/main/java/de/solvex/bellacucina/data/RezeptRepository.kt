package de.solvex.bellacucina.data

import de.solvex.bellacucina.data.dao.RecipeDao
import de.solvex.bellacucina.data.dao.UpsertStatus
import de.solvex.bellacucina.data.lokal.Datenbank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest

/**
 * Zugriff auf Rezepte und Kategorien.
 *
 * Alle Methoden sind `suspend` und laufen auf [Dispatchers.IO]. Vorher gab es
 * synchrone Aufrufe mitten in Composables – ein Datenbankzugriff im Zeichenpfad,
 * der bei jeder Neuzeichnung erneut lief.
 */
class RezeptRepository(
    private val datenbank: Datenbank,
    val bilder: RezeptBildRepository = RezeptBildRepository(datenbank),
    private val online: RezeptOnlineQuelle = de.solvex.bellacucina.data.cloud.RezeptSync,
    private val bildNetz: kotlinx.coroutines.flow.Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)
) {
    private val abgleich = kotlinx.coroutines.sync.Mutex()
    private val lokaleAenderung = kotlinx.coroutines.flow.MutableStateFlow(0)
    val aenderungen: kotlinx.coroutines.flow.StateFlow<Int> = lokaleAenderung

    /** Metadaten erscheinen vor Bilddownloads; WLAN-Wechsel holt fehlende Bilder nach. */
    fun beobachteOnline(): kotlinx.coroutines.flow.Flow<SyncResult> = kotlinx.coroutines.flow.channelFlow {
        kotlinx.coroutines.flow.combine(online.beobachte(), bildNetz) { rezepte, erlaubt -> rezepte to erlaubt }
            .collectLatest { (rezepte, erlaubt) ->
                abgleich.withLock {
                    val (resultat, geaendert) = uebernehmeServerstand(rezepte)
                    send(resultat)
                    if (erlaubt) bilder.synchronisiere(rezepte, geaendert)
                }
            }
    }

    suspend fun synchronisiere(): SyncResult = abgleich.withLock {
        val daten = online.laden()
        val (resultat, geaendert) = uebernehmeServerstand(daten)
        if (bildNetz.first()) kotlinx.coroutines.coroutineScope {
            val download = launch { bilder.synchronisiere(daten, geaendert) }
            val sperre = launch { bildNetz.first { !it }; download.cancel() }
            try { download.join() } finally { sperre.cancel() }
        }
        resultat
    }

    private suspend fun uebernehmeServerstand(rezepte: List<Rezept>): Pair<SyncResult, Set<Int>> = withContext(Dispatchers.IO) {
        require(rezepte.map { it.id }.distinct().size == rezepte.size) { "Doppelte Rezeptkennungen im Serverbestand." }
        val geaendert = mutableSetOf<Int>()
        val ergebnis = datenbank.zugriff { db ->
            db.beginTransaction()
            try {
                val dao = RecipeDao(db)
                val onlineIds = rezepte.map { it.id }.toSet()
                var neu = 0
                var aktualisiert = 0
                var geloescht = 0
                for (rezept in rezepte) when (dao.upsertRezept(rezept)) {
                    UpsertStatus.NEU -> { neu++; geaendert.add(rezept.id) }
                    UpsertStatus.AKTUALISIERT -> { aktualisiert++; geaendert.add(rezept.id) }
                    UpsertStatus.UNVERAENDERT -> Unit
                }
                geaendert.forEach { id -> db.execSQL("UPDATE rezept_bilder SET aktuell = 0 WHERE rezept_id = ?", arrayOf(id)) }
                rezepte.filter { it.imageUrl.isNullOrBlank() }.forEach {
                    db.delete("rezept_bilder", "rezept_id = ?", arrayOf(it.id.toString()))
                }
                dao.getAlleRezepte().filter { it.id !in onlineIds }.forEach { dao.deleteRecipe(it.id); geloescht++ }
                dao.cleanupOrphans()
                db.setTransactionSuccessful()
                SyncResult(neu, aktualisiert, geloescht)
            } finally { db.endTransaction() }
        }
        if (ergebnis.neu + ergebnis.aktualisiert + ergebnis.gelöscht > 0) {
            lokaleAenderung.value++
            bilder.geaendert()
        }
        ergebnis to geaendert
    }


    private fun <T> lokal(block: (RecipeDao) -> T): T =
        datenbank.zugriff { block(RecipeDao(it)) }

    suspend fun alleRezepte(): List<Rezept> = withContext(Dispatchers.IO) {
        lokal { it.getAlleRezepte() }
    }

    /**
     * Kategorien für die Auswahl: sortiert.
     *
     * Früher wurde hier gegen `ErlaubteKategorien` gefiltert. Seit der Einführung
     * dynamischer Kategorien zeigt die Übersicht ungefiltert alles, was der Bestand
     * tatsächlich enthält.
     */
    suspend fun kategorien(): List<String> = withContext(Dispatchers.IO) {
        lokal { it.getKategorien() }
            .sortedBy { it.lowercase() }
    }

    /** Alle Kategorienamen, ungefiltert – für die Auswahl beim Import. */
    suspend fun alleKategorienamen(): List<String> = withContext(Dispatchers.IO) {
        lokal { it.getKategorien() }
    }

    suspend fun rezepteInKategorie(kategorie: String): List<Rezept> = withContext(Dispatchers.IO) {
        lokal { it.getRezepteByKategorie(kategorie) }
    }

    suspend fun rezept(id: Int): Rezept? = withContext(Dispatchers.IO) {
        lokal { it.getRezeptById(id) }
    }

    suspend fun speichere(rezept: Rezept): UpsertStatus = withContext(Dispatchers.IO) {
        datenbank.zugriff { db ->
            db.beginTransaction()
            try {
                val status = RecipeDao(db).upsertRezept(rezept)
                db.setTransactionSuccessful()
                status
            } finally { db.endTransaction() }
        }
    }

    suspend fun loesche(id: Int) = withContext(Dispatchers.IO) {
        lokal { it.deleteRecipe(id) }
    }

    /** Entfernt Zutaten und Kategorien, auf die kein Rezept mehr verweist. */
    suspend fun bereinigeVerwaiste() = withContext(Dispatchers.IO) {
        lokal { it.cleanupOrphans() }
    }
}
