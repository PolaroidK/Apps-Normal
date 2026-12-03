package de.solvex.bellacucina.funktionen.mengen

import de.solvex.bellacucina.data.*
import org.junit.Assert.*
import org.junit.Test

class PortionsrechnerTest {
    @Test fun halbiertDezimalzahlenBruecheUndGemischteZahlen() {
        val faelle = mapOf("500 g Mehl" to "250 g Mehl", "1,5 l Milch" to "0,75 l Milch",
            "½ Bund Petersilie" to "0,25 Bund Petersilie", "1/2 TL Salz" to "0,25 TL Salz",
            "1 1/2 EL Öl" to "0,75 EL Öl", "1½ EL Öl" to "0,75 EL Öl", "250ml Wasser" to "125ml Wasser")
        faelle.forEach { (eingabe, erwartet) -> assertEquals(eingabe, erwartet, Portionsrechner.zutat(eingabe, 4, 2)) }
    }

    @Test fun bereicheUndPackungsgroessenBleibenVerstaendlich() {
        assertEquals("1–1,5 EL Öl", Portionsrechner.zutat("2–3 EL Öl", 4, 2))
        assertEquals("1–1,5 EL Öl", Portionsrechner.zutat("2 bis 3 EL Öl", 4, 2))
        assertEquals("1 × 400 g Tomaten", Portionsrechner.zutat("2 × 400 g Tomaten", 4, 2))
        assertEquals("ca. 50 g Käse", Portionsrechner.zutat("ca. 100 g Käse", 4, 2))
    }

    @Test fun textGruppenUndUngueltigeBruecheBleibenErhalten() {
        listOf("Salz nach Geschmack", "[[GRUPPE]] Für 4 Personen", "1/0 TL Salz", "").forEach {
            assertEquals(it, Portionsrechner.zutat(it, 4, 2))
        }
    }

    @Test fun originalBleibtUnveraendertUndSchrittzutatenWerdenMitgerechnet() {
        val original = Rezept(1, "Suppe", emptyList(), 4, "20 Min", "Einfach", listOf("500 g Gemüse"),
            listOf("20 Minuten bei 100 °C garen."), listOf(listOf("500 g Gemüse")))
        val halb = Portionsrechner.rezept(original, 2)
        assertEquals(listOf("250 g Gemüse"), halb.zutaten)
        assertEquals(listOf(listOf("250 g Gemüse")), halb.zubereitungZutaten)
        assertEquals(original.zubereitung, halb.zubereitung)
        assertSame(original, Portionsrechner.rezept(original, 4))
        assertEquals(listOf("500 g Gemüse"), original.zutaten)
    }

    @Test fun korbiErhaeltSkalierteMengenUndNeuePortionszahl() {
        val original = Rezept(1, "Suppe", emptyList(), 4, "", "", listOf("500 g Gemüse"), emptyList())
        val halb = Portionsrechner.rezept(original, 2)
        val json = org.json.JSONObject(KorbiUebergabe.erstellen(halb, halb.zutaten).json)
        assertEquals(2, json.getJSONObject("recipe").getInt("yieldCount"))
        assertEquals("250 g Gemüse", json.getJSONArray("items").getJSONObject(0).getString("text"))
    }
}
