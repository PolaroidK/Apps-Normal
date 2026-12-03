package de.solvex.bellacucina.data.lokal

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/**
 * Die lokale SQLite-Datenbank: Verbindung und Schema.
 *
 * Bewusst **nur** das. Die frühere Fassung (`DatabaseHelper`) hatte zusätzlich 25
 * Methoden, die nichts taten, als an die DAOs weiterzureichen – sie war im Code
 * selbst als "Fassade für Kompatibilität" markiert. Zusammen mit den Repositories
 * ergab das drei Ebenen Durchreichen für jede Abfrage. Die fachlichen Zugriffe
 * stehen jetzt in den Repositories in `data/`, die [zugriff] verwenden.
 *
 * Die Datenbank liegt in `filesDir` und nicht über `SQLiteOpenHelper`: sie war
 * ursprünglich eine mitgelieferte Datei. Das Schema wird einmal je Datenbankinstanz
 * sichergestellt – das ist billig und übersteht auch eine Datenbank,
 * die aus einer alten Installation stammt.
 */
class Datenbank(private val context: Context) {

    private val dateiname = "rezepte.db"
    private var schemaBereit = false

    /**
     * Öffnet die Datenbank, führt einen Zugriff aus und schließt sie wieder.
     *
     * Öffnen und Schließen je Zugriff ist bewusst beibehalten: die Abfragen sind
     * kurz, und eine dauerhaft offene Verbindung müsste an den Lebenszyklus
     * gebunden werden.
     */
    @Synchronized
    fun <T> zugriff(block: (SQLiteDatabase) -> T): T {
        val db = oeffne()
        try {
            return block(db)
        } finally {
            db.close()
        }
    }

    private fun oeffne(): SQLiteDatabase {
        val datei = java.io.File(context.filesDir, dateiname)
        // Das Verzeichnis kann fehlen, wenn die App dort noch nie geschrieben hat -
        // etwa im Instrumentierungstest mit dem Kontext des Testpakets. Ohne diese
        // Zeile scheitert openOrCreateDatabase mit SQLITE_CANTOPEN.
        datei.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(datei, null)
        if (!schemaBereit) {
            try {
                stelleSchemaSicher(db)
                schemaBereit = true
            } catch (fehler: Exception) {
                db.close()
                throw fehler
            }
        }
        return db
    }

    private fun stelleSchemaSicher(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS rezepte (
                id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, portionen INTEGER,
                zeit TEXT, schwierigkeit TEXT, tipps TEXT, imageUrl TEXT
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS favoriten (
                id INTEGER PRIMARY KEY AUTOINCREMENT, rezept_id INTEGER, added_by TEXT
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS rezept_bilder (
                rezept_id INTEGER PRIMARY KEY, url TEXT NOT NULL,
                daten BLOB NOT NULL, inhalt_hash TEXT NOT NULL, aktuell INTEGER NOT NULL DEFAULT 1
            )
        """.trimIndent())

        // Tabellen alter Einkaufslisten bleiben unberührt, werden aber nicht mehr genutzt.

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS zutaten (
                id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS rezept_zutaten (
                id INTEGER PRIMARY KEY AUTOINCREMENT, rezept_id INTEGER, zutat_id INTEGER,
                menge TEXT, einheit TEXT, gruppe TEXT
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS zubereitungsschritte (
                id INTEGER PRIMARY KEY AUTOINCREMENT, rezept_id INTEGER, schritt_nr INTEGER,
                beschreibung TEXT
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS zubereitung_zutaten (
                id INTEGER PRIMARY KEY AUTOINCREMENT, rezept_id INTEGER, schritt_nr INTEGER,
                zutat_text TEXT, sortierung INTEGER DEFAULT 0
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS kategorien (
                id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS rezept_kategorien (
                rezept_id INTEGER, kategorie_id INTEGER,
                PRIMARY KEY(rezept_id, kategorie_id)
            )
        """.trimIndent())

        // Spalten, die später dazugekommen sind. ALTER TABLE schlägt fehl, wenn die
        // Spalte schon existiert – das ist der Normalfall und wird verworfen. Die
        // Alternative wäre, die Tabellendefinition auszulesen; für vier Spalten ist
        // das nicht der Mühe wert.
        val nachtraeglicheSpalten = listOf(
            "rezepte" to listOf("tipps TEXT", "imageUrl TEXT"),
            "favoriten" to listOf("added_by TEXT"),
            "rezept_zutaten" to listOf("gruppe TEXT", "originaltext TEXT"),
            "rezept_bilder" to listOf("aktuell INTEGER NOT NULL DEFAULT 1")
        )
        for ((tabelle, spalten) in nachtraeglicheSpalten) {
            for (spalte in spalten) {
                try {
                    db.execSQL("ALTER TABLE $tabelle ADD COLUMN $spalte")
                } catch (_: Exception) {
                    // Spalte ist bereits vorhanden.
                }
            }
        }
    }
}
