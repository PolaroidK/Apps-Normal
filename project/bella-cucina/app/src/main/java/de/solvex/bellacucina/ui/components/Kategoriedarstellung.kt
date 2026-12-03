package de.solvex.bellacucina.ui.components

import de.solvex.bellacucina.R
import de.solvex.bellacucina.data.Kategoriebild
import de.solvex.bellacucina.data.kategoriebild

/**
 * Zeichnet die Kategoriezuordnung: [Kategoriebild] zu Drawable.
 *
 * Die **Entscheidung**, welches Bild passt, liegt in `data/Kategoriezuordnung.kt` und
 * ist dort ohne Android-Ressourcen prüfbar. Hier steht nur die Umsetzung – eine
 * Tabelle, in der nichts entschieden wird.
 *
 * Vorher gab es die Zuordnung zweimal, in der Rezeptkarte und im
 * Kategoriebildschirm, mit unterschiedlicher Vergleichslogik. Eine neu ergänzte
 * Kategorie bekam ihr Symbol nur an einer Stelle.
 */
fun kategorieSymbol(kategorien: List<String>): Int = when (kategoriebild(kategorien)) {
    Kategoriebild.AIRFRYER -> R.drawable.ic_cat_airfryer
    Kategoriebild.AUFLAEUFE -> R.drawable.ic_cat_auflaeufe
    Kategoriebild.BEILAGEN -> R.drawable.ic_cat_beilagen
    Kategoriebild.DESSERT -> R.drawable.ic_cat_dessert
    Kategoriebild.FLEISCH -> R.drawable.ic_cat_fleisch
    Kategoriebild.FRUEHSTUECK -> R.drawable.ic_cat_fruehstueck
    Kategoriebild.GEBAECK -> R.drawable.ic_cat_gebaeck
    Kategoriebild.GLUTENFREI -> R.drawable.ic_cat_glutenfrei
    Kategoriebild.MARINADEN -> R.drawable.ic_cat_marinaden
    Kategoriebild.MARMELADE -> R.drawable.ic_cat_marmelade
    Kategoriebild.PASTA -> R.drawable.ic_cat_pasta
    Kategoriebild.SALATE -> R.drawable.ic_cat_salate
    Kategoriebild.SANDWICH -> R.drawable.ic_cat_sandwich
    Kategoriebild.SAUCEN -> R.drawable.ic_cat_saucen
    Kategoriebild.SUPPEN -> R.drawable.ic_cat_suppen
    Kategoriebild.THERMOMIX -> R.drawable.ic_cat_thermomix
    Kategoriebild.MOCKTAILS -> R.drawable.ic_cat_mocktails
    Kategoriebild.COCKTAILS -> R.drawable.ic_cat_cocktails
    Kategoriebild.ALLGEMEIN -> R.drawable.ic_bc_chef_hat
}

/** Symbol für eine einzelne Kategorie, etwa in der Kategorieübersicht. */
fun kategorieSymbol(kategorie: String): Int = kategorieSymbol(listOf(kategorie))
