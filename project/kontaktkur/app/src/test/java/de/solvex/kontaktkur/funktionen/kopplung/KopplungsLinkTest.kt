package de.solvex.kontaktkur.funktionen.kopplung

import de.solvex.kontaktkur.verbindung.KopplungsLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stufe 3, Einheit kopplung: Kopplungslinks aus QR-Code und Deep Link. */
class KopplungsLinkTest {
    private val fp = "A".repeat(43)
    private val code = "B".repeat(22)

    @Test
    fun gueltigerLinkMitMehrerenAdressen() {
        val k = KopplungsLink.lesen("kontaktkur://koppeln?v=1&h=192.168.178.20,10.0.0.5&p=48623&fp=$fp&c=$code&n=B%C3%BCro-PC")
        assertEquals("Büro-PC", k.rechner)
        assertEquals(listOf("192.168.178.20", "10.0.0.5"), k.hosts)
        assertEquals(48623, k.port)
        assertEquals(fp, k.fingerabdruck)
        assertEquals(code, k.code)
        assertNull(k.token)
        assertTrue(!k.gekoppelt)
    }

    @Test
    fun ungueltigeLinksNennenDenGrund() {
        // Ausgangslage → erwarteter Hinweis
        val faelle = mapOf(
            "https://example.com" to "kein Kopplungscode",
            "kontaktkur://koppeln?v=2&h=1.2.3.4&p=1&fp=$fp&c=$code&n=x" to "App aktualisieren",
            "kontaktkur://koppeln?v=1&h=&p=1&fp=$fp&c=$code&n=x" to "keine gültige Adresse",
            "kontaktkur://koppeln?v=1&h=1.2.3.4&p=70000&fp=$fp&c=$code&n=x" to "keinen gültigen Port",
            "kontaktkur://koppeln?v=1&h=1.2.3.4&p=1&fp=kurz&c=$code&n=x" to "beschädigt",
            "kontaktkur://koppeln?v=1&h=1.2.3.4&p=1&fp=$fp&n=x" to "fehlt „c“",
        )
        for ((link, grund) in faelle) {
            val fehler = assertThrows(link, KopplungsLink.UngueltigerLinkException::class.java) { KopplungsLink.lesen(link) }
            assertTrue("$link → ${fehler.message}", fehler.message!!.contains(grund))
        }
    }
}
