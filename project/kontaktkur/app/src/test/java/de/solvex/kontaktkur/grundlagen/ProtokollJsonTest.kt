package de.solvex.kontaktkur.grundlagen

import de.solvex.kontaktkur.protokoll.AenderungenAnwenden
import de.solvex.kontaktkur.protokoll.Angemeldet
import de.solvex.kontaktkur.protokoll.Anmelden
import de.solvex.kontaktkur.protokoll.Datenzeile
import de.solvex.kontaktkur.protokoll.Ergebnis
import de.solvex.kontaktkur.protokoll.ErgebnisStatus
import de.solvex.kontaktkur.protokoll.Fehler
import de.solvex.kontaktkur.protokoll.FehlerCode
import de.solvex.kontaktkur.protokoll.GesetzteDatenzeile
import de.solvex.kontaktkur.protokoll.Gekoppelt
import de.solvex.kontaktkur.protokoll.Geraet
import de.solvex.kontaktkur.protokoll.Gruppe
import de.solvex.kontaktkur.protokoll.GruppeAnlegen
import de.solvex.kontaktkur.protokoll.GruppeLoeschen
import de.solvex.kontaktkur.protokoll.GruppeUmbenennen
import de.solvex.kontaktkur.protokoll.Hallo
import de.solvex.kontaktkur.protokoll.KontakteAntwort
import de.solvex.kontaktkur.protokoll.KontakteLesen
import de.solvex.kontaktkur.protokoll.Konto
import de.solvex.kontaktkur.protokoll.Koppeln
import de.solvex.kontaktkur.protokoll.Nachricht
import de.solvex.kontaktkur.protokoll.NeueDatenzeile
import de.solvex.kontaktkur.protokoll.Ping
import de.solvex.kontaktkur.protokoll.Pong
import de.solvex.kontaktkur.protokoll.ProtokollJson
import de.solvex.kontaktkur.protokoll.Rahmen
import de.solvex.kontaktkur.protokoll.Rohkontakt
import de.solvex.kontaktkur.protokoll.RohkontaktAendern
import de.solvex.kontaktkur.protokoll.RohkontaktAnlegen
import de.solvex.kontaktkur.protokoll.RohkontaktLoeschen
import de.solvex.kontaktkur.protokoll.UngueltigeNachrichtException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stufe 1: Jede Nachricht liest sich gleich zurück; Verstöße gegen den Vertrag werden abgelehnt. */
class ProtokollJsonTest {
    private val geraet = Geraet("Testgerät", "1.0", "17")

    private val alle: List<Nachricht> = listOf(
        Hallo(2, 2, "Kontaktkur 1.1"),
        Koppeln("BBBBBBBBBBBBBBBBBBBBBB", geraet),
        Gekoppelt("AAAAAAAAAAAAAAAAAAAAAA", "T".repeat(43), "Test-PC"),
        Anmelden("AAAAAAAAAAAAAAAAAAAAAA", "T".repeat(43), geraet),
        Angemeldet("Test-PC"),
        KontakteLesen("1"),
        KontakteAntwort(
            "1",
            listOf(Konto("com.google", "erika@example.com", "Google", true), Konto("com.whatsapp", "WhatsApp", "WhatsApp", false)),
            listOf(Gruppe(1, "com.google", "erika@example.com", "My Contacts", "Contacts"), Gruppe(2, "com.google", "erika@example.com", "Familie", null)),
            listOf(Rohkontakt(1, 1, "com.google", "erika@example.com", 3, true, false, listOf(
                Datenzeile(10, "vnd.android.cursor.item/name", mapOf("data1" to "Anna Beispiel", "data2" to "Anna", "data3" to null), false),
            ))),
        ),
        AenderungenAnwenden("2", listOf(
            RohkontaktAnlegen("n1", "com.google", "erika@example.com", listOf(NeueDatenzeile("vnd.android.cursor.item/phone_v2", mapOf("data1" to "+49 30 1234567", "data2" to "2"))), favorit = true, fotoVon = 2),
            RohkontaktAendern(1, 3, favorit = false, setzen = listOf(GesetzteDatenzeile(10, mapOf("data1" to "Anna B.", "data3" to null), primaer = true)),
                hinzufuegen = listOf(NeueDatenzeile("vnd.android.cursor.item/note", mapOf("data1" to "Kollegin"), primaer = false)), entfernen = listOf(11L), fotoVon = 4),
            RohkontaktLoeschen(2, 1),
        )),
        AenderungenAnwenden("5", listOf(
            GruppeAnlegen("g1", "com.google", "erika@example.com", "Verein"),
            GruppeUmbenennen(2, "Verwandte"),
            GruppeLoeschen(3),
        )),
        Ergebnis("2", ErgebnisStatus.ANGEWENDET, neueIds = mapOf("n1" to 77L)),
        Ergebnis("3", ErgebnisStatus.KONFLIKT, konflikte = listOf(1L, 2L)),
        Ergebnis("6", ErgebnisStatus.KONFLIKT, konflikte = emptyList(), gruppenKonflikte = listOf(3L)),
        Ping("p1"),
        Pong("p1"),
        Fehler(FehlerCode.BERECHTIGUNG_FEHLT, "Kein Zugriff.", "4"),
        Fehler(FehlerCode.PROTOKOLLVERSION, "Bitte aktualisieren."),
    )

    @Test
    fun jedeNachrichtLiestSichGleichZurueck() {
        for (nachricht in alle) assertEquals(nachricht, ProtokollJson.lesen(ProtokollJson.schreiben(nachricht)))
    }

    @Test
    fun leereWerteStehenAlsNullImJson() {
        val json = JSONObject(ProtokollJson.schreiben(alle[6]))
        val werte = json.getJSONArray("rohkontakte").getJSONObject(0).getJSONArray("daten").getJSONObject(0).getJSONObject("werte")
        assertTrue(werte.has("data3"))
        assertTrue(werte.isNull("data3"))
    }

    @Test
    fun optionaleFelderFehlenStattNull() {
        val json = JSONObject(ProtokollJson.schreiben(Fehler(FehlerCode.INTERN, "x")))
        assertFalse(json.has("id"))
        val loeschen = JSONObject(ProtokollJson.schreiben(AenderungenAnwenden("1", listOf(RohkontaktAendern(1, 1)))))
            .getJSONArray("aenderungen").getJSONObject(0)
        assertFalse(loeschen.has("setzen"))
        assertFalse(loeschen.has("fotoVon"))
    }

    @Test
    fun vertragsverstoesseWerdenAbgelehnt() {
        val falsch = listOf(
            """{"typ":"unbekannt"}""",
            """{"typ":"kontakteLesen"}""",
            """{"typ":"kontakteLesen","id":""}""",
            """{"typ":"aenderungenAnwenden","id":"1","aenderungen":[]}""",
            """{"typ":"aenderungenAnwenden","id":"1","aenderungen":[{"art":"rohkontaktLoeschen","rohkontaktId":"1","erwarteteVersion":1}]}""",
            """{"typ":"aenderungenAnwenden","id":"1","aenderungen":[{"art":"rohkontaktAendern","rohkontaktId":1,"erwarteteVersion":1,"setzen":[{"datenId":1,"werte":{"data15":"x"}}]}]}""",
            """{"typ":"aenderungenAnwenden","id":"1","aenderungen":[{"art":"rohkontaktAnlegen","ref":"n1","kontoTyp":"","kontoName":"","daten":[]}]}""",
            """{"typ":"aenderungenAnwenden","id":"1","aenderungen":[{"art":"gruppeAnlegen","ref":"g1","kontoTyp":"","kontoName":"","titel":"  "}]}""",
            """{"typ":"aenderungenAnwenden","id":"1","aenderungen":[{"art":"gruppeUmbenennen","gruppeId":2}]}""",
            """{"typ":"aenderungenAnwenden","id":"1","aenderungen":[{"art":"gruppeLoeschen","gruppeId":"2"}]}""",
            """kein json""",
        )
        for (text in falsch) assertThrows(text, UngueltigeNachrichtException::class.java) { ProtokollJson.lesen(text) }
    }

    @Test
    fun unbekannterFehlercodeWirdZuIntern() {
        val fehler = ProtokollJson.lesen("""{"typ":"fehler","code":"neuerCode","meldung":"x"}""") as Fehler
        assertEquals(FehlerCode.INTERN, fehler.code)
        assertNull(fehler.id)
    }

    @Test
    fun gewichtZaehltAenderungUndDatenzeilen() {
        val aenderungen = (alle[7] as AenderungenAnwenden).aenderungen
        assertEquals(listOf(2, 4, 1), aenderungen.map { it.gewicht })
    }

    @Test
    fun rahmenTragenLaengeUndUtf8() {
        val puffer = ByteArrayOutputStream()
        Rahmen.schreiben(puffer, Angemeldet("Büro-PC"))
        Rahmen.schreiben(puffer, Ping("p"))
        val bytes = puffer.toByteArray()
        val laenge = ((bytes[0].toInt() and 0xFF) shl 24) or ((bytes[1].toInt() and 0xFF) shl 16) or ((bytes[2].toInt() and 0xFF) shl 8) or (bytes[3].toInt() and 0xFF)
        assertEquals(ProtokollJson.schreiben(Angemeldet("Büro-PC")).toByteArray(Charsets.UTF_8).size, laenge)
        val ein = ByteArrayInputStream(bytes)
        assertEquals(Angemeldet("Büro-PC"), Rahmen.lesen(ein))
        assertEquals(Ping("p"), Rahmen.lesen(ein))
        assertNull(Rahmen.lesen(ein))
    }

    @Test
    fun zuGrosseRahmenWerdenAbgelehnt() {
        val laenge = Rahmen.HOECHSTE_GROESSE + 1
        val kopf = byteArrayOf((laenge ushr 24).toByte(), (laenge ushr 16).toByte(), (laenge ushr 8).toByte(), laenge.toByte())
        assertThrows(IOException::class.java) { Rahmen.lesen(ByteArrayInputStream(kopf)) }
    }
}
