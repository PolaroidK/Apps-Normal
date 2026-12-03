package de.solvex.bellacucina.data

/**
 * Welches Symbol und welcher Anzeigename zu einer Kategorie gehören.
 *
 * Nur die **Entscheidung**, nicht die Zeichnung: das Ergebnis ist ein [Kategoriebild]
 * und keine Drawable-Nummer. Dadurch ist die Zuordnung ohne Android-Ressourcen
 * prüfbar – die Umsetzung in `R.drawable.*` steht in
 * `ui/components/Kategoriedarstellung.kt`.
 *
 * Wer eine Kategorie ergänzt, ergänzt sie hier, in [ErlaubteKategorien], in
 * [StandardKategorien] und legt `res/drawable/ic_cat_*.xml` an.
 */
enum class Kategoriebild {
    AIRFRYER, AUFLAEUFE, BEILAGEN, DESSERT, FLEISCH, FRUEHSTUECK, GEBAECK,
    GLUTENFREI, MARINADEN, MARMELADE, PASTA, SALATE, SANDWICH, SAUCEN, SUPPEN,
    THERMOMIX, MOCKTAILS, COCKTAILS,

    /** Rückfall: Kochmütze, wenn keine Kategorie passt. */
    ALLGEMEIN
}

/**
 * Suchbegriffe je Bild, in Prüfreihenfolge.
 *
 * Es wird auf Teiltexte geprüft, weil der Bestand Kurz- und Langformen führt
 * ("Gebäck" wie "Gebäck / Kuchen"). Die Reihenfolge entscheidet bei mehreren
 * Kategorien: die zuerst passende gewinnt. `GLUTENFREI` steht deshalb am Ende – es
 * beschreibt eine Eigenschaft und keine Speiseart, und ein glutenfreier Kuchen soll
 * das Gebäcksymbol zeigen.
 */
private val BILDREGELN: List<Pair<Kategoriebild, List<String>>> = listOf(
    Kategoriebild.AIRFRYER to listOf("airfryer"),
    Kategoriebild.AUFLAEUFE to listOf("auflauf", "aufläufe"),
    Kategoriebild.BEILAGEN to listOf("beilagen"),
    Kategoriebild.DESSERT to listOf("dessert", "süß"),
    Kategoriebild.FLEISCH to listOf("fleisch"),
    Kategoriebild.FRUEHSTUECK to listOf("frühstück"),
    Kategoriebild.GEBAECK to listOf("gebäck", "kuchen"),
    Kategoriebild.MARINADEN to listOf("marinade"),
    Kategoriebild.MARMELADE to listOf("marmelade"),
    Kategoriebild.PASTA to listOf("pasta", "nudel"),
    Kategoriebild.SALATE to listOf("salat"),
    Kategoriebild.SANDWICH to listOf("sandwich", "toast"),
    Kategoriebild.SAUCEN to listOf("sauce"),
    Kategoriebild.SUPPEN to listOf("suppe", "eintopf"),
    Kategoriebild.THERMOMIX to listOf("thermomix"),
    Kategoriebild.MOCKTAILS to listOf("mocktail"),
    Kategoriebild.COCKTAILS to listOf("cocktail"),
    Kategoriebild.GLUTENFREI to listOf("glutenfrei"),
)

/** Passendes Bild zu einer Menge von Kategorien. */
fun kategoriebild(kategorien: List<String>): Kategoriebild {
    val klein = kategorien.map { it.lowercase() }
    for ((bild, begriffe) in BILDREGELN) {
        if (begriffe.any { begriff -> klein.any { it.contains(begriff) } }) return bild
    }
    return Kategoriebild.ALLGEMEIN
}

/**
 * Kurzform einer Kategorie für die Anzeige.
 *
 * Der Altbestand kennt Langformen wie "Gebäck / Kuchen". Angezeigt wird die
 * Kurzform, damit alte und neue Rezepte gleich aussehen; gespeichert wird nichts
 * umgeschrieben – siehe project/bella-cucina/docs/DATENFORMAT.md.
 */
fun kategorieAnzeigename(kategorie: String): String = when (kategorie.lowercase()) {
    "gebäck / kuchen" -> "Gebäck"
    "sandwiches / toast" -> "Sandwich"
    "dessert / süßspeisen" -> "Dessert"
    "suppen / eintöpfe" -> "Suppen"
    else -> kategorie
}
