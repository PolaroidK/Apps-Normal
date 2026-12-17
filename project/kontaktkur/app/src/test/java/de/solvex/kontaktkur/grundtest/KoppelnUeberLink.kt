package de.solvex.kontaktkur.grundtest

import android.app.Activity
import de.solvex.androidtest.Kernaktion
import de.solvex.kontaktkur.MainActivity
import de.solvex.kontaktkur.dienst.Verbindungsstatus
import de.solvex.kontaktkur.dienst.Zustand
import de.solvex.kontaktkur.verbindung.Kopplungsspeicher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull

/**
 * Kernaktion für den gemeinsamen Grundtest: einen Kopplungslink übernehmen, wie nach dem Scannen des QR-Codes. Ohne
 * Netz bleibt die App beim gekoppelten, noch nicht verbundenen PC; nach dem Neustart kennt sie ihn weiterhin.
 */
class KoppelnUeberLink : Kernaktion {
    override fun ausfuehren(app: Activity) {
        (app as MainActivity).kopplungAusLink(LINK)
    }

    override fun pruefen(app: Activity) {
        val kopplung = Kopplungsspeicher(app).laden()
        assertNotNull("Die Kopplung muss gespeichert sein.", kopplung)
        kopplung!!
        assertEquals("Test-PC", kopplung.rechner)
        assertEquals(listOf("192.168.178.20"), kopplung.hosts)
        assertEquals(48623, kopplung.port)
        val zustand = Verbindungsstatus.zustand.value
        assertEquals("Test-PC", (zustand as? Zustand.Getrennt)?.rechner ?: (zustand as? Zustand.Verbinde)?.rechner)
    }

    private companion object {
        const val LINK = "kontaktkur://koppeln?v=2&h=192.168.178.20&p=48623" +
            "&fp=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA&c=BBBBBBBBBBBBBBBBBBBBBB&n=Test-PC"
    }
}
