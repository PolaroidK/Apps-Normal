package de.solvex.bellacucina.data

/**
 * Ein Rezept, wie es die App führt.
 *
 * Entspricht dem Firestore-Format aus `project/bella-cucina/docs/DATENFORMAT.md`. `zutaten` enthält
 * Gruppenüberschriften als Einträge mit dem Präfix `[[GRUPPE]] ` – ein interner
 * Marker, der nie in Nutzertexten stehen darf.
 *
 * Bis Juli 2026 gab es zusätzlich ein Feld `foto: ByteArray?` aus der Zeit der
 * gebündelten SQLite-Datenbank. Es war seit dem Umstieg auf Firebase Storage immer
 * leer – Firestore führt ausschließlich `imageUrl` –, erzwang aber ein
 * handgeschriebenes `equals`/`hashCode` über die ganze Klasse, weil Arrays sich
 * nicht wertgleich vergleichen. Mit dem Feld sind auch die 40 Zeilen entfallen.
 */
data class Rezept(
    val id: Int,
    val name: String,
    val kategorien: List<String>,
    val portionen: Int,
    val zeit: String,
    val schwierigkeit: String,
    val zutaten: List<String>,
    val zubereitung: List<String>,
    /** Je Zubereitungsschritt die darin verwendeten Zutaten. Gleiche Länge wie [zubereitung]. */
    val zubereitungZutaten: List<List<String>> = emptyList(),
    val tipps: String? = null,
    val imageUrl: String? = null,
    /** Anzeigename des Kontos, das das Rezept angelegt hat. */
    val addedBy: String? = null
)
