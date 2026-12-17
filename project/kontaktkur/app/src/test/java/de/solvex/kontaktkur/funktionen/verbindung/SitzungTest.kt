package de.solvex.kontaktkur.funktionen.verbindung

import de.solvex.kontaktkur.protokoll.AenderungenAnwenden
import de.solvex.kontaktkur.protokoll.Angemeldet
import de.solvex.kontaktkur.protokoll.Anmelden
import de.solvex.kontaktkur.protokoll.Ergebnis
import de.solvex.kontaktkur.protokoll.ErgebnisStatus
import de.solvex.kontaktkur.protokoll.Fehler
import de.solvex.kontaktkur.protokoll.FehlerCode
import de.solvex.kontaktkur.protokoll.Gekoppelt
import de.solvex.kontaktkur.protokoll.Geraet
import de.solvex.kontaktkur.protokoll.Hallo
import de.solvex.kontaktkur.protokoll.KontakteAntwort
import de.solvex.kontaktkur.protokoll.KontakteLesen
import de.solvex.kontaktkur.protokoll.Koppeln
import de.solvex.kontaktkur.protokoll.Nachricht
import de.solvex.kontaktkur.protokoll.Ping
import de.solvex.kontaktkur.protokoll.Pong
import de.solvex.kontaktkur.protokoll.Rahmen
import de.solvex.kontaktkur.protokoll.RohkontaktLoeschen
import de.solvex.kontaktkur.verbindung.FingerabdruckPruefung
import de.solvex.kontaktkur.verbindung.KontaktFehler
import de.solvex.kontaktkur.verbindung.Kontaktbestand
import de.solvex.kontaktkur.verbindung.Kopplung
import de.solvex.kontaktkur.verbindung.Sitzung
import de.solvex.kontaktkur.verbindung.SitzungsBeobachter
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.security.KeyStore
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/**
 * Stufe 3, Einheit verbindung: die Sitzung der App gegen einen nachgebildeten PC mit echtem TLS 1.3 auf 127.0.0.1.
 * Das Testzertifikat erzeugt keytool zur Laufzeit in einem Wegwerfordner.
 */
class SitzungTest {
    private val geraet = Geraet("Testgerät", "1.0", "17")

    /** Ein Durchlauf des PCs: bekommt Ein- und Ausgabe nach dem TLS-Handshake. */
    private fun interface Pc {
        fun ablauf(ein: InputStream, aus: OutputStream)
    }

    private class Protokoll : SitzungsBeobachter {
        val verbunden = CompletableFuture<String>()
        val getrennt = CompletableFuture<Pair<String, Boolean>>()
        override fun verbunden(rechner: String, kopplung: Kopplung) {
            verbunden.complete(rechner)
        }
        override fun getrennt(grund: String, kopplungUngueltig: Boolean) {
            getrennt.complete(grund to kopplungUngueltig)
        }
    }

    private class Bestand : Kontaktbestand {
        val angewendet = CopyOnWriteArrayList<AenderungenAnwenden>()
        var berechtigt = true
        override fun lesen(anfrage: KontakteLesen): Nachricht {
            if (!berechtigt) throw KontaktFehler(FehlerCode.BERECHTIGUNG_FEHLT, "Kein Zugriff.")
            return KontakteAntwort(anfrage.id, emptyList(), emptyList(), emptyList())
        }
        override fun anwenden(anfrage: AenderungenAnwenden): Nachricht {
            angewendet += anfrage
            return Ergebnis(anfrage.id, ErgebnisStatus.ANGEWENDET, neueIds = emptyMap())
        }
    }

    private fun lauf(kopplung: Kopplung, bestand: Kontaktbestand = Bestand(), gespeichert: MutableList<Kopplung> = mutableListOf(), pc: Pc): Pair<String, Boolean> {
        val server = kontext.serverSocketFactory.createServerSocket(0) as SSLServerSocket
        server.enabledProtocols = arrayOf("TLSv1.3")
        val pcFertig = CompletableFuture.runAsync {
            server.use { s ->
                runCatching { s.accept() }.getOrNull()?.use { verbindung -> runCatching { pc.ablauf(verbindung.inputStream, verbindung.outputStream) } }
            }
        }
        val protokoll = Protokoll()
        val sitzung = Sitzung(kopplung.copy(port = server.localPort), geraet, bestand, protokoll, { gespeichert += it }, verbindungsFrist = 2000)
        val faden = Thread { sitzung.ausfuehren() }.also { it.start() }
        val ende = protokoll.getrennt.get(20, TimeUnit.SECONDS)
        faden.join(5000)
        pcFertig.get(5, TimeUnit.SECONDS)
        return ende
    }

    private fun neueKopplung() = Kopplung("Test-PC", listOf("127.0.0.1"), 0, fingerabdruck, code = "B".repeat(22))

    @Test
    fun koppelnLesenAnwendenUndTrennen() {
        val bestand = Bestand()
        val gespeichert = mutableListOf<Kopplung>()
        val antworten = mutableListOf<Nachricht?>()
        val (grund, ungueltig) = lauf(neueKopplung(), bestand, gespeichert) { ein, aus ->
            assertEquals(Hallo(1, 1, "Kontaktkur-App 1.0"), Rahmen.lesen(ein))
            Rahmen.schreiben(aus, Hallo(1, 1, "Kontaktkur 1.0"))
            assertEquals(Koppeln("B".repeat(22), geraet), Rahmen.lesen(ein))
            Rahmen.schreiben(aus, Gekoppelt("G".repeat(22), "T".repeat(43), "Büro-PC"))
            Rahmen.schreiben(aus, KontakteLesen("1"))
            antworten += Rahmen.lesen(ein)
            Rahmen.schreiben(aus, AenderungenAnwenden("2", listOf(RohkontaktLoeschen(5, 1))))
            antworten += Rahmen.lesen(ein)
            Rahmen.schreiben(aus, Ping("x"))
            antworten += Rahmen.lesen(ein)
        }
        assertEquals(listOf(KontakteAntwort("1", emptyList(), emptyList(), emptyList()), Ergebnis("2", ErgebnisStatus.ANGEWENDET, neueIds = emptyMap()), Pong("x")), antworten)
        assertEquals(1, bestand.angewendet.size)
        val kopplung = gespeichert.single()
        assertEquals("Büro-PC", kopplung.rechner)
        assertTrue(kopplung.gekoppelt)
        assertEquals(null, kopplung.code)
        assertEquals("Der PC hat die Verbindung beendet.", grund)
        assertFalse(ungueltig)
    }

    @Test
    fun wiederverbindenMeldetSichMitTokenAn() {
        val gekoppelt = neueKopplung().copy(code = null, geraeteId = "G".repeat(22), token = "T".repeat(43))
        var anmeldung: Nachricht? = null
        lauf(gekoppelt) { ein, aus ->
            Rahmen.lesen(ein)
            Rahmen.schreiben(aus, Hallo(1, 1, "Kontaktkur 1.0"))
            anmeldung = Rahmen.lesen(ein)
            Rahmen.schreiben(aus, Angemeldet("Test-PC"))
        }
        assertEquals(Anmelden("G".repeat(22), "T".repeat(43), geraet), anmeldung)
    }

    @Test
    fun fehlenderKontaktzugriffWirdAlsFehlerGemeldet() {
        val bestand = Bestand().apply { berechtigt = false }
        var antwort: Nachricht? = null
        lauf(neueKopplung(), bestand) { ein, aus ->
            Rahmen.lesen(ein)
            Rahmen.schreiben(aus, Hallo(1, 1, "Kontaktkur 1.0"))
            Rahmen.lesen(ein)
            Rahmen.schreiben(aus, Gekoppelt("G".repeat(22), "T".repeat(43), "Test-PC"))
            Rahmen.schreiben(aus, KontakteLesen("7"))
            antwort = Rahmen.lesen(ein)
        }
        assertEquals(Fehler(FehlerCode.BERECHTIGUNG_FEHLT, "Kein Zugriff.", "7"), antwort)
    }

    @Test
    fun abgelaufenerCodeMachtDieKopplungUngueltig() {
        val (grund, ungueltig) = lauf(neueKopplung()) { ein, aus ->
            Rahmen.lesen(ein)
            Rahmen.schreiben(aus, Hallo(1, 1, "Kontaktkur 1.0"))
            Rahmen.lesen(ein)
            Rahmen.schreiben(aus, Fehler(FehlerCode.UNGUELTIGER_CODE, "Code abgelaufen."))
        }
        assertTrue(ungueltig)
        assertTrue(grund.contains("neuen QR-Code"))
    }

    @Test
    fun neuererPcVerlangtEinUpdateDerApp() {
        var antwort: Nachricht? = null
        val (grund, _) = lauf(neueKopplung()) { ein, aus ->
            Rahmen.lesen(ein)
            Rahmen.schreiben(aus, Hallo(3, 2, "Kontaktkur 3.0"))
            antwort = Rahmen.lesen(ein)
        }
        assertEquals(FehlerCode.PROTOKOLLVERSION, (antwort as Fehler).code)
        assertTrue(grund.contains("App aktualisieren"))
    }

    @Test
    fun fremdesZertifikatWirdAbgelehntOhneEtwasZuSenden() {
        var empfangen: Nachricht? = null
        val (grund, ungueltig) = lauf(neueKopplung().copy(fingerabdruck = "Z".repeat(43))) { ein, _ ->
            empfangen = runCatching { Rahmen.lesen(ein) }.getOrNull()
        }
        assertEquals(null, empfangen)
        assertTrue(grund.contains("Zertifikat"))
        assertFalse(ungueltig)
    }

    @Test
    fun stummerPcWirdNachDerFristGetrennt() {
        val protokoll = Protokoll()
        val server = kontext.serverSocketFactory.createServerSocket(0) as SSLServerSocket
        server.use { s ->
            CompletableFuture.runAsync {
                s.accept().use { v ->
                    Rahmen.lesen(v.inputStream)
                    Rahmen.schreiben(v.outputStream, Hallo(1, 1, "Kontaktkur 1.0"))
                    Rahmen.lesen(v.inputStream)
                    Rahmen.schreiben(v.outputStream, Angemeldet("Test-PC"))
                    Thread.sleep(4000)
                }
            }
            val kopplung = neueKopplung().copy(port = s.localPort, code = null, geraeteId = "G".repeat(22), token = "T".repeat(43))
            val sitzung = Sitzung(kopplung, geraet, Bestand(), protokoll, {}, pingNachMs = 300, trennenNachMs = 1200)
            Thread { sitzung.ausfuehren() }.start()
            assertEquals("Test-PC", protokoll.verbunden.get(10, TimeUnit.SECONDS))
            assertEquals("Der PC antwortet nicht mehr.", protokoll.getrennt.get(10, TimeUnit.SECONDS).first)
        }
    }

    companion object {
        private lateinit var ordner: File
        private lateinit var kontext: SSLContext
        private lateinit var fingerabdruck: String

        @BeforeClass
        @JvmStatic
        fun zertifikatErzeugen() {
            ordner = Files.createTempDirectory("kontaktkur-test").toFile()
            val speicher = File(ordner, "server.pfx")
            val keytool = File(System.getProperty("java.home"), "bin/keytool" + if (File.separatorChar == '\\') ".exe" else "")
            val prozess = ProcessBuilder(
                keytool.path, "-genkeypair", "-alias", "server", "-keyalg", "EC", "-groupname", "secp256r1",
                "-dname", "CN=Kontaktkur Test", "-validity", "2", "-storetype", "PKCS12",
                "-keystore", speicher.path, "-storepass", PASSWORT, "-keypass", PASSWORT,
            ).redirectErrorStream(true).start()
            check(prozess.waitFor(60, TimeUnit.SECONDS) && prozess.exitValue() == 0) { prozess.inputStream.bufferedReader().readText() }
            val schluessel = KeyStore.getInstance("PKCS12").apply { speicher.inputStream().use { load(it, PASSWORT.toCharArray()) } }
            fingerabdruck = FingerabdruckPruefung.fingerabdruck(schluessel.getCertificate("server").encoded)
            val verwaltung = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(schluessel, PASSWORT.toCharArray()) }
            kontext = SSLContext.getInstance("TLSv1.3").apply { init(verwaltung.keyManagers, null, null) }
        }

        @AfterClass
        @JvmStatic
        fun aufraeumen() {
            ordner.deleteRecursively()
        }

        private const val PASSWORT = "nur-fuer-den-test"
    }
}
