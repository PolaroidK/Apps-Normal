package de.solvex.bellacucina.data

/** Daten des Importablaufs, unabhängig von Firebase und UI. */
object RezeptImportDaten {
    data class Vorschlag(
        val id: String = "",
        val name: String = "",
        val adresse: String = "",
        val notiz: String = "",
        val vorgeschlagenVon: String = "",
        val vorgeschlagenVonName: String = "",
        val status: String = "offen"
    )

    /** Woraus ein Rezept erkannt werden soll. */
    sealed interface Quelle {
        data class Adresse(val url: String) : Quelle
        data class Bild(val daten: ByteArray, val medientyp: String) : Quelle
    }

    data class Zutatengruppe(val gruppe: String, val zutaten: List<String>)

    /**
     * Ein erkanntes, noch nicht gespeichertes Rezept.
     *
     * Ohne `id` und `imageUrl`: die Nummer vergibt dem Speichern in einer
     * Transaktion, das Bild landet danach in Storage.
     */
    data class ErkanntesRezept(
        val name: String,
        val kategorien: List<String>,
        val portionen: Int,
        val zeit: String,
        val schwierigkeit: String,
        val zutatenGruppiert: List<Zutatengruppe>,
        val zubereitung: List<String>,
        val zubereitungZutaten: List<List<String>>,
        val tipps: String
    ) {
        /** Flache Zutatenliste – der Bestand führt sie neben den Gruppen. */
        val zutaten: List<String> get() = zutatenGruppiert.flatMap { it.zutaten }
    }

    data class Ergebnis(
        val rezept: ErkanntesRezept,
        val fehler: List<String>,
        val warnungen: List<String>,
        val eingabeTokens: Int,
        val ausgabeTokens: Int,
        /** Beim Import von einer Adresse mitgeladenes Bild der Seite. */
        val bildvorschlag: ByteArray?,
        val bildvorschlagTyp: String?,
        val quellenhinweis: String?
    )

}
