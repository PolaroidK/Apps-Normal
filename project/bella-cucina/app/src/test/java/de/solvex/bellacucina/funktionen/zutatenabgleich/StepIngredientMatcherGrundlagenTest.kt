package de.solvex.bellacucina.funktionen.zutatenabgleich

import de.solvex.bellacucina.util.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Grundverhalten des Zutaten-Schritt-Abgleichs.
 *
 * Ergänzt `StepIngredientMatcherTest`, der drei ausführliche Käsekuchen-Fälle prüft.
 * Hier stehen die Regeln, auf die man sich verlassen können muss – vor allem die
 * wichtigste: **die gespeicherte Zuordnung hat Vorrang.** Alle Rezepte aus dem
 * Import bringen sie mit; die Heuristik ist nur der Rückfall für den Altbestand.
 */
class StepIngredientMatcherGrundlagenTest {

    private val zutaten = listOf("250 g Mehl", "125 g Butter", "500 g Quark", "3 Eier")

    @Test
    fun gespeicherteZuordnungHatVorrangVorDerSchaetzung() {
        val zubereitung = listOf("Alles verrühren.")
        // Der Schritt nennt keine Zutat; ohne Zuordnung würde geschätzt.
        val ergebnis = StepIngredientMatcher.zutatenFuerSchritt(
            schrittIndex = 0,
            zubereitung = zubereitung,
            zutaten = zutaten,
            zubereitungZutaten = listOf(listOf("500 g Quark"))
        )
        assertEquals(listOf("500 g Quark"), ergebnis)
    }

    /**
     * Hält fest, dass eine **leere** Zuordnung nicht "keine Zutaten" bedeutet.
     *
     * Das Datenformat kann beides nicht unterscheiden: ein bewusst leer gelassenes
     * Feld und ein nie zugeordneter Schritt sind beide `{ zutaten: [] }`. Der
     * Abgleich behandelt es deshalb als "nicht zugeordnet" und schätzt – sonst
     * bekäme der ganze Altbestand nie Zutaten angezeigt.
     *
     * Die Formulare in App und WebApp sagen das inzwischen auch so. Vorher stand
     * dort "Leer lassen ist in Ordnung, etwa beim Vorheizen", was dieses Verhalten
     * falsch beschrieb – dieser Test hat den Widerspruch aufgedeckt.
     */
    @Test
    fun eineLeereZuordnungGiltAlsNichtZugeordnetUndWirdGeschaetzt() {
        val ergebnis = StepIngredientMatcher.zutatenFuerSchritt(
            schrittIndex = 0,
            zubereitung = listOf("Die Butter schmelzen."),
            zutaten = zutaten,
            zubereitungZutaten = listOf(emptyList())
        )
        assertEquals(listOf("125 g Butter"), ergebnis)
    }

    @Test
    fun beimVorheizenFuehrtDasSchaetzenTrotzdemZuNichts() {
        // Der praktisch wichtige Fall: auch ohne Zuordnung bleibt ein reiner
        // Vorbereitungshinweis leer, weil er als solcher erkannt wird.
        val ergebnis = StepIngredientMatcher.zutatenFuerSchritt(
            schrittIndex = 0,
            zubereitung = listOf("Den Ofen auf 180 Grad vorheizen."),
            zutaten = zutaten,
            zubereitungZutaten = listOf(emptyList())
        )
        assertEquals(emptyList<String>(), ergebnis)
    }

    @Test
    fun ohneZuordnungWirdDieImSchrittGenannteZutatGefunden() {
        val ergebnis = StepIngredientMatcher.zutatenFuerSchritt(
            schrittIndex = 0,
            zubereitung = listOf("Das Mehl in eine Schüssel sieben."),
            zutaten = zutaten
        )
        assertEquals(listOf("250 g Mehl"), ergebnis)
    }

    @Test
    fun reineVorbereitungshinweiseBekommenKeineZutaten() {
        val ergebnis = StepIngredientMatcher.zutatenFuerSchritt(
            schrittIndex = 0,
            zubereitung = listOf("Den Backofen auf 180 Grad Ober- und Unterhitze vorheizen."),
            zutaten = zutaten
        )
        assertEquals(emptyList<String>(), ergebnis)
    }

    @Test
    fun eineZutatWirdNichtInJedemSchrittWiederholt() {
        val zubereitung = listOf(
            "Das Mehl mit der Butter verkneten.",
            "Den Teig 30 Minuten kühlen.",
            "Den Teig ausrollen."
        )
        val spaeter = StepIngredientMatcher.zutatenFuerSchritt(1, zubereitung, zutaten)
        assertTrue(
            "Mehl steckt schon in Schritt 1 und soll in Schritt 2 nicht erneut stehen: $spaeter",
            spaeter.none { it.contains("Mehl") }
        )
    }

    @Test
    fun eineAusdruecklichErneutGenannteZutatDarfWiederholtWerden() {
        val zubereitung = listOf(
            "Die Hälfte der Butter mit dem Mehl verkneten.",
            "Die restliche Butter in der Pfanne schmelzen."
        )
        val zweiter = StepIngredientMatcher.zutatenFuerSchritt(1, zubereitung, zutaten)
        assertTrue(
            "Der Schritt nennt Butter ausdrücklich erneut: $zweiter",
            zweiter.any { it.contains("Butter") }
        )
    }

    @Test
    fun gruppenueberschriftenErscheinenNieAlsZutat() {
        val mitGruppen = listOf(
            "[[GRUPPE]] Für den Teig", "250 g Mehl", "125 g Butter",
            "[[GRUPPE]] Für die Füllung", "500 g Quark"
        )
        val zubereitung = listOf("Für den Teig alle Zutaten verkneten.")
        val ergebnis = StepIngredientMatcher.zutatenFuerSchritt(0, zubereitung, mitGruppen)

        assertTrue(
            "Der interne Marker darf nie in der Anzeige landen: $ergebnis",
            ergebnis.none { it.startsWith("[[GRUPPE]]") }
        )
        // Der Schritt nennt die Gruppe, also gehören ihre Zutaten dazu.
        assertEquals(listOf("250 g Mehl", "125 g Butter"), ergebnis)
    }

    @Test
    fun einSchrittausserhalbDerListeLiefertNichts() {
        assertEquals(
            emptyList<String>(),
            StepIngredientMatcher.zutatenFuerSchritt(5, listOf("Verrühren."), zutaten)
        )
        assertEquals(
            emptyList<String>(),
            StepIngredientMatcher.zutatenFuerSchritt(-1, listOf("Verrühren."), zutaten)
        )
    }

    @Test
    fun eineKuerzereZuordnungAlsSchritteFuehrtNichtZumAbsturz() {
        // Kommt bei fehlerhaften Altdaten vor: drei Schritte, eine Zuordnung.
        val zubereitung = listOf("Mehl sieben.", "Butter zugeben.", "Backen.")
        val ergebnis = StepIngredientMatcher.zutatenFuerSchritt(
            schrittIndex = 2,
            zubereitung = zubereitung,
            zutaten = zutaten,
            zubereitungZutaten = listOf(listOf("250 g Mehl"))
        )
        // Für Schritt 3 gibt es keine Zuordnung, also wird geschätzt - ohne Fehler.
        assertTrue(ergebnis.none { it.startsWith("[[GRUPPE]]") })
    }

    /**
     * Sichert, dass eine gespeicherte Zuordnung unverändert angezeigt wird.
     *
     * Bis Juli 2026 lief die Wiederholungsfilterung auch über gespeicherte
     * Zuordnungen. Wer in der WebApp bewusst „Öl zum Anbraten" zweimal zuordnete,
     * weil zweimal angebraten wird, sah es in der App nur einmal – seine Korrektur
     * wurde von der Schätzung überstimmt.
     */
    @Test
    fun eineBewussteWiederholungBleibtErhalten() {
        val zubereitung = listOf(
            "Das Fleisch scharf anbraten und herausnehmen.",
            "Nun das Gemüse in derselben Pfanne anbraten."
        )
        val zutatenMitOel = listOf("500 g Rindfleisch", "2 EL Öl", "1 Zwiebel")

        val zweiter = StepIngredientMatcher.zutatenFuerSchritt(
            schrittIndex = 1,
            zubereitung = zubereitung,
            zutaten = zutatenMitOel,
            // Beide Schritte brauchen Öl - so hat es jemand ausdrücklich zugeordnet.
            zubereitungZutaten = listOf(
                listOf("500 g Rindfleisch", "2 EL Öl"),
                listOf("1 Zwiebel", "2 EL Öl")
            )
        )
        assertEquals(listOf("1 Zwiebel", "2 EL Öl"), zweiter)
    }

    @Test
    fun ohneGespeicherteZuordnungWirdWeiterhinNichtWiederholt() {
        // Die Filterung bleibt für die Schätzung erhalten - sonst stünde dieselbe
        // Zutat in jedem Schritt, der sie beiläufig erwähnt.
        val zubereitung = listOf(
            "Das Mehl mit der Butter verkneten.",
            "Den Teig aus Mehl und Butter 30 Minuten kühlen."
        )
        val zweiter = StepIngredientMatcher.zutatenFuerSchritt(1, zubereitung, zutaten)
        assertEquals(
            "Ohne ausdrückliche Zuordnung soll die Wiederholung gefiltert bleiben: $zweiter",
            true,
            zweiter.size < 2
        )
    }
}
