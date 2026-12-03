package de.solvex.bellacucina.data

import android.content.ContentValues
import de.solvex.bellacucina.data.lokal.Datenbank
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** Dauerhafte Bildkopien in SQLite, getrennt von den kleinen Rezeptabfragen. */
class RezeptBildRepository(
    private val datenbank: Datenbank,
    private val download: BildDownload = HttpBildDownload()
) {
    data class Bild(val daten: ByteArray, val schluessel: String)
    private val stand = MutableStateFlow(0 to emptyMap<Int, Int>())
    data class Bestand(val rezepte: Int, val bilder: Int, val bytes: Long)
    fun beobachteBestand() = stand.map {
        withContext(Dispatchers.IO) {
            datenbank.zugriff { db ->
                db.rawQuery("SELECT (SELECT COUNT(*) FROM rezepte), COUNT(*), COALESCE(SUM(length(daten)), 0) FROM rezept_bilder", null).use {
                    it.moveToFirst()
                    Bestand(it.getInt(0), it.getInt(1), it.getLong(2))
                }
            }
        }
    }.distinctUntilChanged()
    fun beobachte(rezeptId: Int) = stand.map { it.first to it.second[rezeptId] }
        .distinctUntilChanged().map { lade(rezeptId) }
    fun geaendert(rezeptId: Int? = null) {
        stand.update { (gesamt, einzeln) ->
            if (rezeptId == null) gesamt + 1 to einzeln
            else gesamt to (einzeln + (rezeptId to ((einzeln[rezeptId] ?: 0) + 1)))
        }
    }

    suspend fun lade(rezeptId: Int): Bild? = withContext(Dispatchers.IO) {
        datenbank.zugriff { db ->
            db.rawQuery("SELECT daten, inhalt_hash FROM rezept_bilder WHERE rezept_id = ?",
                arrayOf(rezeptId.toString())).use { cursor ->
                if (cursor.moveToFirst()) Bild(cursor.getBlob(0), cursor.getString(1)) else null
            }
        }
    }

    /** Lädt nur fehlende/geänderte Bilder; vier Downloads gleichzeitig, Fehler bleiben nachholbar. */
    suspend fun synchronisiere(rezepte: List<Rezept>, geaenderteIds: Set<Int>) = coroutineScope {
        val plaetze = Semaphore(4)
        rezepte.forEach { rezept -> launch(Dispatchers.IO) {
            plaetze.withPermit {
                val url = rezept.imageUrl?.takeIf { it.isNotBlank() }
                if (url == null) {
                    val entfernt = datenbank.zugriff { it.delete("rezept_bilder", "rezept_id = ?", arrayOf(rezept.id.toString())) }
                    if (entfernt > 0) geaendert(rezept.id)
                    return@withPermit
                }
                val vorhanden = datenbank.zugriff { db ->
                    db.rawQuery("SELECT url, aktuell FROM rezept_bilder WHERE rezept_id = ?", arrayOf(rezept.id.toString())).use {
                        it.moveToFirst() && it.getString(0) == url && it.getInt(1) == 1
                    }
                }
                if (vorhanden && rezept.id !in geaenderteIds) return@withPermit
                try {
                    val bytes = download.laden(url)
                    require(bytes.size <= HttpBildDownload.MAX_BILD_BYTES)
                    val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                    datenbank.zugriff { db ->
                        // Ein inzwischen gelöschtes/geändertes Rezept darf nicht wieder Bilddaten bekommen.
                        db.rawQuery("SELECT imageUrl FROM rezepte WHERE id = ?", arrayOf(rezept.id.toString())).use {
                            if (it.moveToFirst() && it.getString(0) == url) {
                                db.insertWithOnConflict("rezept_bilder", null, ContentValues().apply {
                                    put("rezept_id", rezept.id); put("url", url)
                                    put("daten", bytes); put("inhalt_hash", hash); put("aktuell", 1)
                                }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                            }
                        }
                    }
                    geaendert(rezept.id)
                } catch (abbruch: CancellationException) {
                    throw abbruch
                } catch (_: Exception) {
                    // Vorhandene Bildkopie bleibt lesbar. Fehlende Bilder werden beim nächsten Abgleich versucht.
                }
            }
        } }
    }
}
