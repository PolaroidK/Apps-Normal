package de.solvex.bellacucina.funktionen.mengen

import de.solvex.bellacucina.data.*
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Prüft die Mengenart und ihre Wörter.
 *
 * Die gleiche Zuordnung gibt es als `mengenwort` in `web/frontend/src/rezepte.ts`.
 * Weichen sie voneinander ab, zeigen App und WebApp verschiedene Einheiten für
 * dasselbe Rezept – deshalb sind die Grenzfälle hier festgeschrieben.
 */
class MengenangabeTest {

    @Test
    fun kuchenWirdInStueckenGezaehlt() {
        assertEquals(Mengenart.STUECK, mengenart(listOf("Gebäck")))
        assertEquals(Mengenart.STUECK, mengenart(listOf("Gebäck / Kuchen")))
        assertEquals("Stücke", mengenart(listOf("Gebäck")).wort(12))
        assertEquals("Stück", mengenart(listOf("Gebäck")).wort(1))
    }

    @Test
    fun marmeladeWirdInGlaesernGezaehlt() {
        assertEquals(Mengenart.EINMACHGLAS, mengenart(listOf("Marmelade")))
        assertEquals("Gläser", mengenart(listOf("Marmelade")).wort(4))
        assertEquals("Glas", mengenart(listOf("Marmelade")).wort(1))
    }

    @Test
    fun getraenkeBekommenDasTrinkglas() {
        assertEquals(Mengenart.TRINKGLAS, mengenart(listOf("Mocktails")))
        assertEquals(Mengenart.TRINKGLAS, mengenart(listOf("Cocktails")))
        // Einmach- und Trinkglas haben dasselbe Wort, aber verschiedene Symbole.
        assertEquals("Gläser", mengenart(listOf("Mocktails")).wort(2))
    }

    @Test
    fun allesUebrigeSindPortionen() {
        assertEquals(Mengenart.PORTION, mengenart(listOf("Fleisch")))
        assertEquals(Mengenart.PORTION, mengenart(emptyList()))
        assertEquals(Mengenart.PORTION, mengenart(listOf("Glutenfrei")))
        assertEquals("Portionen", mengenart(listOf("Pasta")).wort(4))
        assertEquals("Portion", mengenart(listOf("Pasta")).wort(1))
    }

    @Test
    fun eingekochtesGewinntGegenGebackenes() {
        // Ein Rezept unter beiden Kategorien wird in Gläsern gezählt: es wird
        // eingekocht, nicht gebacken. Die Reihenfolge der Prüfungen entscheidet das.
        assertEquals(Mengenart.EINMACHGLAS, mengenart(listOf("Gebäck", "Marmelade")))
        assertEquals(Mengenart.EINMACHGLAS, mengenart(listOf("Marmelade", "Gebäck")))
    }

    @Test
    fun dessertMitGebaeckBleibtBeiStuecken() {
        assertEquals(Mengenart.STUECK, mengenart(listOf("Dessert", "Gebäck")))
    }

    @Test
    fun grossKleinschreibungIstUnerheblich() {
        assertEquals(Mengenart.STUECK, mengenart(listOf("GEBÄCK")))
        assertEquals(Mengenart.EINMACHGLAS, mengenart(listOf("marmelade")))
    }

    /**
     * Dieselben Fälle wie `rezepte.test.ts` in der WebApp.
     *
     * Die Datei ist die gemeinsame Wahrheit für beide Plattformen: eine Änderung an
     * der Zuordnung fällt hier auf, wenn sie nur auf einer Seite gemacht wurde.
     */
    @Test
    fun stimmtMitDenGemeinsamenFaellenUeberein() {
        val strom = javaClass.getResourceAsStream("/mengenarten-faelle.json")
            ?: error("mengenarten-faelle.json fehlt in den Test-Ressourcen.")
        val liste = JSONObject(strom.bufferedReader().use { it.readText() })
            .getJSONArray("mengenarten")

        for (i in 0 until liste.length()) {
            val fall = liste.getJSONObject(i)
            val rohKategorien = fall.getJSONArray("kategorien")
            val kategorien = (0 until rohKategorien.length()).map { rohKategorien.getString(it) }
            val anzahl = fall.getInt("anzahl")
            val hinweis = fall.optString("hinweis").ifBlank { "kein Hinweis" }

            assertEquals(
                "$anzahl bei $kategorien ($hinweis)",
                fall.getString("wort"),
                mengenart(kategorien).wort(anzahl)
            )
        }
    }
}
