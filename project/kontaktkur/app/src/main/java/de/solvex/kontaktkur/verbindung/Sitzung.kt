package de.solvex.kontaktkur.verbindung

import de.solvex.kontaktkur.protokoll.AenderungenAnwenden
import de.solvex.kontaktkur.protokoll.Angemeldet
import de.solvex.kontaktkur.protokoll.Anmelden
import de.solvex.kontaktkur.protokoll.Fehler
import de.solvex.kontaktkur.protokoll.FehlerCode
import de.solvex.kontaktkur.protokoll.Gekoppelt
import de.solvex.kontaktkur.protokoll.Geraet
import de.solvex.kontaktkur.protokoll.Hallo
import de.solvex.kontaktkur.protokoll.KontakteLesen
import de.solvex.kontaktkur.protokoll.Koppeln
import de.solvex.kontaktkur.protokoll.Nachricht
import de.solvex.kontaktkur.protokoll.Ping
import de.solvex.kontaktkur.protokoll.Pong
import de.solvex.kontaktkur.protokoll.ProtokollJson
import de.solvex.kontaktkur.protokoll.Rahmen
import de.solvex.kontaktkur.protokoll.UngueltigeNachrichtException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocket

/** Was die Sitzung mit den Kontakten des Geräts tut; umgesetzt von [de.solvex.kontaktkur.kontakte.AndroidKontakte]. */
interface Kontaktbestand {
    /** Beantwortet kontakteLesen; wirft [KontaktFehler] etwa bei fehlender Berechtigung. */
    fun lesen(anfrage: KontakteLesen): Nachricht

    /** Beantwortet aenderungenAnwenden mit ergebnis oder fehler. */
    fun anwenden(anfrage: AenderungenAnwenden): Nachricht
}

/** Fehler, den die App der Gegenseite als fehler mit diesem Code meldet. */
class KontaktFehler(val code: FehlerCode, meldung: String) : Exception(meldung)

/** Beobachter der Sitzung; Aufrufe kommen aus Hintergrundfäden. */
interface SitzungsBeobachter {
    fun verbunden(rechner: String, kopplung: Kopplung) {}
    fun arbeitet(text: String?) {}
    fun getrennt(grund: String, kopplungUngueltig: Boolean) {}
}

/**
 * Eine Verbindung zu Kontaktkur auf dem PC: TLS 1.3 mit Fingerabdruckprüfung, hallo, koppeln oder anmelden, danach
 * Anfragen des PCs beantworten, bis eine Seite trennt. Anfragen laufen nacheinander auf einem eigenen Faden, damit
 * ping und pong währenddessen weiterlaufen.
 */
class Sitzung(
    private val kopplung: Kopplung,
    private val geraet: Geraet,
    private val bestand: Kontaktbestand,
    private val beobachter: SitzungsBeobachter,
    private val kopplungGeaendert: (Kopplung) -> Unit,
    private val verbindungsFrist: Int = VERBINDUNGSFRIST_MS,
    private val pingNachMs: Long = PING_NACH_MS,
    private val trennenNachMs: Long = TRENNEN_NACH_MS,
) {
    private val beendet = AtomicBoolean(false)
    @Volatile private var stille = false
    private val zuletztEmpfangen = AtomicLong(System.nanoTime())
    private val zuletztGesendet = AtomicLong(System.nanoTime())
    private val schreibsperre = Any()
    private val anfragen = Executors.newSingleThreadExecutor { Thread(it, "Kontaktkur-Anfragen") }
    private val wache = Executors.newSingleThreadScheduledExecutor { Thread(it, "Kontaktkur-Wache") }
    @Volatile private var socket: SSLSocket? = null
    private var naechstePing = 0L

    /** Verbindet sich und blockiert, bis die Sitzung endet. Ruft am Ende genau einmal [SitzungsBeobachter.getrennt]. */
    fun ausfuehren() {
        var grund = "Verbindung beendet."
        var ungueltig = false
        try {
            val tls = verbinden()
            socket = tls
            val ein = tls.inputStream.buffered()
            senden(Hallo(ProtokollJson.VERSION, ProtokollJson.AELTESTE_GEGENVERSION, "Kontaktkur-App ${geraet.app}"))
            when (val hallo = Rahmen.lesen(ein)) {
                is Hallo -> if (hallo.protokoll < ProtokollJson.AELTESTE_GEGENVERSION || hallo.aeltesteGegenversion > ProtokollJson.VERSION) {
                    val meldung = if (hallo.protokoll < ProtokollJson.AELTESTE_GEGENVERSION) "Bitte Kontaktkur auf dem PC aktualisieren."
                    else "Bitte die App aktualisieren."
                    senden(Fehler(FehlerCode.PROTOKOLLVERSION, meldung))
                    throw SitzungsEnde(meldung)
                }
                is Fehler -> throw SitzungsEnde(hallo.meldung)
                else -> throw SitzungsEnde("Ungültige Antwort vom PC.")
            }
            val code = kopplung.code
            if (!kopplung.gekoppelt && code != null) senden(Koppeln(code, geraet))
            else senden(Anmelden(kopplung.geraeteId!!, kopplung.token!!, geraet))
            val gueltig = when (val antwort = Rahmen.lesen(ein)) {
                is Gekoppelt -> kopplung.copy(code = null, geraeteId = antwort.geraeteId, token = antwort.token, rechner = antwort.rechner)
                    .also(kopplungGeaendert)
                is Angemeldet -> kopplung.copy(rechner = antwort.rechner).also { if (it != kopplung) kopplungGeaendert(it) }
                is Fehler -> {
                    ungueltig = antwort.code == FehlerCode.UNGUELTIGER_CODE || antwort.code == FehlerCode.NICHT_GEKOPPELT
                    throw SitzungsEnde(
                        when (antwort.code) {
                            FehlerCode.UNGUELTIGER_CODE -> "Code abgelaufen. Bitte neuen QR-Code scannen."
                            FehlerCode.NICHT_GEKOPPELT -> "Bitte neu koppeln."
                            else -> antwort.meldung
                        },
                    )
                }
                null -> throw SitzungsEnde("Der PC hat die Verbindung beendet.")
                else -> throw SitzungsEnde("Ungültige Antwort vom PC.")
            }
            beobachter.verbunden(gueltig.rechner, gueltig)
            // Ab jetzt blockiert das Lesen ohne Frist; die Wache schließt die Verbindung nach 90 s Stille. Ein Lese-Timeout
            // mitten in einem Rahmen würde den Datenstrom zerreißen.
            tls.soTimeout = 0
            wache.scheduleWithFixedDelay(::wachen, 1, 1, TimeUnit.SECONDS)
            grund = leseschleife(ein)
        } catch (ende: SitzungsEnde) {
            grund = ende.message ?: grund
        } catch (fehler: javax.net.ssl.SSLHandshakeException) {
            grund = "Zertifikat passt nicht. Bitte neu koppeln."
        } catch (fehler: UngueltigeNachrichtException) {
            grund = "Ungültige Antwort vom PC."
        } catch (fehler: IOException) {
            if (!beendet.get()) grund = if (stille) "Der PC antwortet nicht mehr." else "Verbindung abgebrochen."
        } finally {
            schliessen()
            beobachter.getrennt(grund, ungueltig)
        }
    }

    /**
     * Beendet die Sitzung von außen, etwa über „Trennen“. Kehrt sofort zurück: Das Schließen sendet bei TLS noch
     * close_notify und läuft darum nie auf dem Aufrufer, der oft der Hauptfaden ist.
     */
    fun beenden() {
        if (beendet.getAndSet(true)) return
        Thread(::schliessen, "Kontaktkur-Trennen").start()
    }

    private fun verbinden(): SSLSocket {
        val fabrik = FingerabdruckPruefung(kopplung.fingerabdruck).socketFactory()
        var letzter: IOException? = null
        for (host in kopplung.hosts) {
            if (beendet.get()) break
            val roh = Socket()
            try {
                roh.connect(InetSocketAddress(host, kopplung.port), verbindungsFrist)
                roh.soTimeout = HANDSHAKE_FRIST_MS
                val tls = fabrik.createSocket(roh, host, kopplung.port, true) as SSLSocket
                tls.enabledProtocols = arrayOf("TLSv1.3")
                tls.startHandshake()
                return tls
            } catch (fehler: javax.net.ssl.SSLHandshakeException) {
                roh.close()
                throw fehler
            } catch (fehler: IOException) {
                roh.close()
                letzter = fehler
            }
        }
        throw SitzungsEnde(
            if (letzter is SocketTimeoutException || letzter != null) "PC nicht erreichbar."
            else "Verbindung abgebrochen.",
        )
    }

    private fun leseschleife(ein: java.io.InputStream): String {
        while (!beendet.get()) {
            val nachricht = Rahmen.lesen(ein) ?: return "Der PC hat die Verbindung beendet."
            zuletztEmpfangen.set(System.nanoTime())
            when (nachricht) {
                is Ping -> senden(Pong(nachricht.id))
                is Pong -> Unit
                is KontakteLesen -> anfragen.execute { beantworten(nachricht.id, "Kontakte werden gelesen …") { bestand.lesen(nachricht) } }
                is AenderungenAnwenden -> anfragen.execute { beantworten(nachricht.id, "Änderungen werden gespeichert …") { bestand.anwenden(nachricht) } }
                is Fehler -> Unit
                else -> senden(Fehler(FehlerCode.UNGUELTIGE_NACHRICHT, "Diese Nachricht erwartet die App nicht."))
            }
        }
        return "Verbindung getrennt."
    }

    private fun beantworten(id: String, text: String, aktion: () -> Nachricht) {
        beobachter.arbeitet(text)
        val antwort = try {
            aktion()
        } catch (fehler: KontaktFehler) {
            Fehler(fehler.code, fehler.message ?: "Fehler", id)
        } catch (fehler: RuntimeException) {
            Fehler(FehlerCode.INTERN, "Die App konnte die Anfrage nicht ausführen: ${fehler.javaClass.simpleName}", id)
        } finally {
            beobachter.arbeitet(null)
        }
        try {
            senden(antwort)
        } catch (_: IOException) {
            schliessen()
        }
    }

    /** Lebenszeichen nach dem Vertrag: nach 30 s Stille ping, nach 90 s ohne Empfang trennen. */
    private fun wachen() {
        val jetzt = System.nanoTime()
        if (TimeUnit.NANOSECONDS.toMillis(jetzt - zuletztEmpfangen.get()) > trennenNachMs) {
            stille = true
            schliessen()
            return
        }
        if (TimeUnit.NANOSECONDS.toMillis(jetzt - zuletztGesendet.get()) > pingNachMs) {
            try {
                senden(Ping("p${++naechstePing}"))
            } catch (_: IOException) {
                schliessen()
            }
        }
    }

    private fun senden(nachricht: Nachricht) {
        val tls = socket ?: throw IOException("Nicht verbunden.")
        synchronized(schreibsperre) {
            Rahmen.schreiben(tls.outputStream, nachricht)
        }
        zuletztGesendet.set(System.nanoTime())
    }

    private fun schliessen() {
        wache.shutdownNow()
        anfragen.shutdownNow()
        try {
            socket?.close()
        } catch (_: IOException) {
        }
    }

    private class SitzungsEnde(meldung: String) : Exception(meldung)

    companion object {
        const val VERBINDUNGSFRIST_MS = 5_000
        const val HANDSHAKE_FRIST_MS = 30_000
        const val PING_NACH_MS = 30_000L
        const val TRENNEN_NACH_MS = 90_000L
    }
}
