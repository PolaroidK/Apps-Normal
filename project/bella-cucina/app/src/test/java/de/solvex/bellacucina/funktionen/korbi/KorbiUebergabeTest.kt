package de.solvex.bellacucina.funktionen.korbi

import de.solvex.bellacucina.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class KorbiUebergabeTest {
    private val zutaten = listOf("[[GRUPPE]] Gemüse", "½ Bund Petersilie", "1,5 l Milch", "2 Bio Eier", "Salz nach Geschmack", "", "½ Bund Petersilie")
    private val rezept = Rezept(42, "Gemüse & Käse", emptyList(), 4, "30 Min", "einfach", zutaten, emptyList())

    @Test fun originaltexteUndDoppelteZeilenBleibenErhalten() {
        val daten = JSONObject(KorbiUebergabe.erstellen(rezept, zutaten, "test-42").json)
        assertEquals("com.yvesproductivity.korbi.ingredients", daten.getString("schema"))
        assertEquals(1, daten.getInt("version"))
        assertEquals("test-42", daten.getString("requestId"))
        assertEquals("42", daten.getJSONObject("recipe").getString("id"))
        assertEquals(4, daten.getJSONObject("recipe").getInt("yieldCount"))
        val items = daten.getJSONArray("items")
        assertEquals(5, items.length())
        assertEquals("½ Bund Petersilie", items.getJSONObject(0).getString("text"))
        assertEquals("2 Bio Eier", items.getJSONObject(2).getString("text"))
        assertEquals("½ Bund Petersilie", items.getJSONObject(4).getString("text"))
        assertFalse(daten.toString().contains("addedBy"))
    }

    @Test fun einzelzutatEnthaeltNurDieAuswahl() {
        val daten = JSONObject(KorbiUebergabe.erstellen(rezept, listOf("1,5 l Milch")).json)
        assertEquals(1, daten.getJSONArray("items").length())
        assertEquals("1,5 l Milch", daten.getJSONArray("items").getJSONObject(0).getString("text"))
    }

    @Test fun jederBewussteAuftragBekommtEigeneKennung() {
        assertNotEquals(KorbiUebergabe.erstellen(rezept, zutaten).requestId, KorbiUebergabe.erstellen(rezept, zutaten).requestId)
    }

    @Test fun leerUndGruppenSindKeinAuftrag() {
        assertThrows(IllegalArgumentException::class.java) { KorbiUebergabe.erstellen(rezept, listOf("", "[[GRUPPE]] Gemüse")) }
    }

    @Test fun fremdeZutatWirdAbgelehnt() {
        assertThrows(IllegalArgumentException::class.java) { KorbiUebergabe.erstellen(rezept, listOf("500 g Mehl")) }
    }

    @Test fun begrenztAnzahlUndUtf8Bytes() {
        assertThrows(IllegalArgumentException::class.java) { KorbiUebergabe.erstellen(rezept, List(201) { "2 Bio Eier" }) }
        val text = "ä".repeat(33000)
        assertThrows(IllegalArgumentException::class.java) { KorbiUebergabe.erstellen(rezept.copy(zutaten = listOf(text)), listOf(text)) }
    }

    @Test fun mengenartWirdNichtAlsFaktorAngewandt() {
        val daten = JSONObject(KorbiUebergabe.erstellen(rezept.copy(kategorien = listOf("Gebäck"), portionen = 12), listOf("2 Bio Eier")).json)
        assertEquals("Stücke", daten.getJSONObject("recipe").getString("yieldUnit"))
        assertEquals("2 Bio Eier", daten.getJSONArray("items").getJSONObject(0).getString("text"))
    }
}
