package de.solvex.bellacucina.funktionen.kategorien

import de.solvex.bellacucina.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Prüft die Kategoriezuordnung.
 *
 * Der Anlass für diese Tests: Symbol und Anzeigename lagen doppelt in der
 * Oberfläche und waren auseinandergelaufen – `Glutenfrei` bekam nur an einer Stelle
 * sein Symbol. Der letzte Test hier verhindert genau diese Art von Lücke für alle
 * künftigen Kategorien.
 */
class KategoriezuordnungTest {

    @Test
    fun jedeStandardkategorieHatEinEigenesBild() {
        val ohneBild = StandardKategorien.filter { kategoriebild(listOf(it)) == Kategoriebild.ALLGEMEIN }
        assertEquals(
            "Diese Kategorien zeigen die Kochmütze statt eines eigenen Symbols. " +
                "Wer eine Kategorie ergänzt, ergänzt auch BILDREGELN in Kategoriezuordnung.kt.",
            emptyList<String>(),
            ohneBild
        )
    }

    @Test
    fun erkenntLangformenDesAltbestands() {
        assertEquals(Kategoriebild.GEBAECK, kategoriebild(listOf("Gebäck / Kuchen")))
        assertEquals(Kategoriebild.DESSERT, kategoriebild(listOf("Dessert / Süßspeisen")))
        assertEquals(Kategoriebild.SANDWICH, kategoriebild(listOf("Sandwiches / Toast")))
        assertEquals(Kategoriebild.SUPPEN, kategoriebild(listOf("Suppen / Eintöpfe")))
    }

    @Test
    fun glutenfreiTrittHinterDieSpeiseartZurueck() {
        // Eine Eigenschaft, keine Speiseart: ein glutenfreier Kuchen zeigt Gebäck.
        assertEquals(Kategoriebild.GEBAECK, kategoriebild(listOf("Glutenfrei", "Gebäck")))
        assertEquals(Kategoriebild.GEBAECK, kategoriebild(listOf("Gebäck", "Glutenfrei")))
        // Allein steht sie für sich.
        assertEquals(Kategoriebild.GLUTENFREI, kategoriebild(listOf("Glutenfrei")))
    }

    @Test
    fun unbekanntesFuehrtZurKochmuetze() {
        assertEquals(Kategoriebild.ALLGEMEIN, kategoriebild(listOf("Wok")))
        assertEquals(Kategoriebild.ALLGEMEIN, kategoriebild(emptyList()))
    }

    @Test
    fun zeigtLangformenInDerKurzschreibweise() {
        assertEquals("Gebäck", kategorieAnzeigename("Gebäck / Kuchen"))
        assertEquals("Sandwich", kategorieAnzeigename("Sandwiches / Toast"))
        assertEquals("Dessert", kategorieAnzeigename("Dessert / Süßspeisen"))
        assertEquals("Suppen", kategorieAnzeigename("Suppen / Eintöpfe"))
        // Kurzformen bleiben unverändert - auch in der Schreibweise.
        assertEquals("Gebäck", kategorieAnzeigename("Gebäck"))
        assertEquals("Airfryer", kategorieAnzeigename("Airfryer"))
    }

    @Test
    fun standardkategorienStehenAuchInDerFilterliste() {
        // Sonst wird eine Kategorie gespeichert, nach der die App nicht filtern kann.
        val fehlende = StandardKategorien.filter { it.lowercase() !in ErlaubteKategorien }
        assertEquals(
            "Diese Kategorien lassen sich speichern, fallen aber aus dem Filter: ",
            emptyList<String>(),
            fehlende
        )
    }

    @Test
    fun standardkategorienSindKurzformenInTitleCase() {
        // Der Bestand verwendet Title Case in Kurzform. Eine Langform in dieser Liste
        // würde in der Kategorieübersicht einen zweiten Eintrag erzeugen.
        val langformen = StandardKategorien.filter { it.contains("/") }
        assertEquals(emptyList<String>(), langformen)

        val kleingeschriebene = StandardKategorien.filter { it != it.replaceFirstChar(Char::uppercase) }
        assertEquals(emptyList<String>(), kleingeschriebene)
    }

    @Test
    fun verschiedeneSpeisearteneErgebenVerschiedeneBilder() {
        assertNotEquals(kategoriebild(listOf("Fleisch")), kategoriebild(listOf("Salate")))
        assertNotEquals(kategoriebild(listOf("Mocktails")), kategoriebild(listOf("Cocktails")))
    }
}
