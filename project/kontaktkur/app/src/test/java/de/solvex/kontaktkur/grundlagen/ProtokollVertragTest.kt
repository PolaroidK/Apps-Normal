package de.solvex.kontaktkur.grundlagen

import de.solvex.kontaktkur.protokoll.FehlerCode
import de.solvex.kontaktkur.protokoll.ProtokollJson
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stufe 1: Die App folgt der Kopie von contracts/protokoll.json (Version, Grenzen, Fehlercodes). */
class ProtokollVertragTest {
    private val vertrag = JSONObject(
        requireNotNull(javaClass.classLoader!!.getResourceAsStream("protokoll.json")) { "protokoll.json fehlt im Testpfad." }
            .bufferedReader(Charsets.UTF_8).readText(),
    )

    @Test
    fun protokollversionPasstZumVertrag() {
        assertEquals(vertrag.getInt("x-protokollversion"), ProtokollJson.VERSION)
        assertEquals(vertrag.getInt("x-aelteste-unterstuetzte-version"), ProtokollJson.AELTESTE_GEGENVERSION)
    }

    @Test
    fun paketgrenzenPassenZumVertrag() {
        val anwenden = vertrag.getJSONObject("\$defs").getJSONObject("aenderungenAnwenden")
        assertEquals(anwenden.getJSONObject("properties").getJSONObject("aenderungen").getInt("maxItems"), ProtokollJson.HOECHSTE_PAKETGROESSE)
        assertTrue(vertrag.getJSONObject("x-anfragen").getString("aenderungenAnwenden").contains("höchstens ${ProtokollJson.HOECHSTES_PAKETGEWICHT}"))
    }

    @Test
    fun fehlercodesSindDieDesVertrags() {
        val codes = vertrag.getJSONObject("\$defs").getJSONObject("fehler").getJSONObject("properties")
            .getJSONObject("code").getJSONArray("enum")
        assertEquals((0 until codes.length()).map { codes.getString(it) }.toSet(), FehlerCode.entries.map { it.text }.toSet())
    }
}
