package de.solvex.bellacucina.data

/**
 * Was das Feld `portionen` bei einem Rezept eigentlich zählt.
 *
 * Bei einem Kuchen sind es Stücke, bei Marmelade Gläser zum Einkochen, bei einem
 * Mocktail ein Glas zum Trinken. Ein Personensymbol daneben ist dann irreführend.
 *
 * Bewusst aus den Kategorien abgeleitet und **nicht** als eigenes Feld gespeichert:
 * ein zusätzliches Feld müsste in App, WebApp, Importwerkzeug und Datenformat
 * gepflegt werden und wäre im Altbestand ohnehin leer. Die Kategorie steht bei
 * jedem Rezept und sagt genug.
 *
 * Die gleiche Zuordnung gibt es in `project/bella-cucina/web/frontend/src/rezepte.ts` als `mengenwort`.
 * Wer hier etwas ändert, ändert es dort mit – sonst zeigen App und WebApp
 * verschiedene Einheiten für dasselbe Rezept.
 */
enum class Mengenart(val einzahl: String, val mehrzahl: String) {
    PORTION("Portion", "Portionen"),
    STUECK("Stück", "Stücke"),
    EINMACHGLAS("Glas", "Gläser"),
    TRINKGLAS("Glas", "Gläser");

    /** Passendes Wort zur Anzahl, z. B. "12 Stücke". */
    fun wort(anzahl: Int): String = if (anzahl == 1) einzahl else mehrzahl
}

/**
 * Leitet die Mengenart aus den Kategorien eines Rezepts ab.
 *
 * Die Reihenfolge der Prüfungen entscheidet bei mehreren Kategorien: ein Rezept
 * unter "Marmelade" und "Gebäck" wird in Gläsern gezählt, weil eingekocht wird und
 * nicht gebacken. Danach kommen Getränke, zuletzt Gebäck – so bleibt
 * "Dessert + Gebäck" bei Stücken.
 *
 * Es wird auf Teiltexte geprüft, weil der Bestand Kurz- und Langformen führt
 * ("Gebäck" wie "Gebäck / Kuchen"), siehe [ErlaubteKategorien].
 */
fun mengenart(kategorien: List<String>): Mengenart {
    val klein = kategorien.map { it.lowercase() }
    fun hat(vararg werte: String) = werte.any { wert -> klein.any { it.contains(wert) } }

    return when {
        hat("marmelade", "gelee", "einkoch") -> Mengenart.EINMACHGLAS
        hat("mocktail", "cocktail", "smoothie", "getränk") -> Mengenart.TRINKGLAS
        hat("gebäck", "kuchen", "torte") -> Mengenart.STUECK
        else -> Mengenart.PORTION
    }
}
