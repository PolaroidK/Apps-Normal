package de.solvex.kontaktkur

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import de.solvex.kontaktkur.dienst.VerbindungsDienst
import de.solvex.kontaktkur.dienst.Verbindungsstatus
import de.solvex.kontaktkur.dienst.Zustand
import de.solvex.kontaktkur.ui.Hauptseite
import de.solvex.kontaktkur.ui.Seitenaktionen
import de.solvex.kontaktkur.ui.Seitenzustand
import de.solvex.kontaktkur.ui.design.KontaktkurTheme
import de.solvex.kontaktkur.verbindung.KopplungsLink
import de.solvex.kontaktkur.verbindung.Kopplungsspeicher

/**
 * Verbindet die Seite mit Kopplung, Berechtigungen, QR-Scanner und Verbindungsdienst. Bearbeitet wird in Kontaktkur
 * auf dem PC; die App liefert und speichert nur die Kontakte.
 */
class MainActivity : ComponentActivity(), Seitenaktionen {
    private lateinit var speicher: Kopplungsspeicher
    private var berechtigt by mutableStateOf(false)
    private var hinweis by mutableStateOf<String?>(null)

    private val anfrage = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        berechtigt = Berechtigungen.vollstaendig(this)
        if (berechtigt) verbinden()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        speicher = Kopplungsspeicher(this)
        Verbindungsstatus.ausSpeicher(speicher.laden())
        berechtigt = Berechtigungen.vollstaendig(this)
        if (savedInstanceState == null) linkVerarbeiten(intent)
        setContent {
            val verbindung by Verbindungsstatus.zustand.collectAsStateWithLifecycle()
            KontaktkurTheme {
                Hauptseite(Seitenzustand(verbindung, berechtigt, hinweis), this)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        linkVerarbeiten(intent)
    }

    override fun onStart() {
        super.onStart()
        berechtigt = Berechtigungen.vollstaendig(this)
        // Beim Öffnen verbindet sich die App mit dem gekoppelten PC, außer der Nutzer hat bewusst getrennt.
        if (Verbindungsstatus.zustand.value is Zustand.Getrennt && speicher.halten) verbinden()
    }

    /** Übernimmt einen Kopplungslink aus QR-Code oder Deep Link und verbindet sich sofort. */
    fun kopplungAusLink(link: String) {
        val kopplung = try {
            KopplungsLink.lesen(link.trim())
        } catch (fehler: KopplungsLink.UngueltigerLinkException) {
            hinweis = fehler.message
            return
        }
        speicher.speichern(kopplung)
        Verbindungsstatus.setzen(Zustand.Getrennt(kopplung.rechner))
        dienstStarten(neu = true)
    }

    override fun zugriffErlauben() = anfrage.launch(Berechtigungen.anzufragen().toTypedArray())

    override fun koppeln() {
        val optionen = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(this, optionen).startScan()
            .addOnSuccessListener { code -> code.rawValue?.let(::kopplungAusLink) }
            .addOnFailureListener { hinweis = getString(R.string.hinweis_scanner) }
    }

    override fun verbinden() = dienstStarten(neu = false)

    /** Startet die Verbindung, sofern eine Kopplung und alle Berechtigungen da sind; [neu] löst eine laufende Sitzung ab. */
    private fun dienstStarten(neu: Boolean) {
        if (speicher.laden() == null) return
        if (!Berechtigungen.vollstaendig(this)) {
            hinweis = getString(R.string.hinweis_zugriff)
            return
        }
        hinweis = null
        if (neu) VerbindungsDienst.neuVerbinden(this) else VerbindungsDienst.starten(this)
    }

    override fun trennen() = VerbindungsDienst.trennen(this)

    override fun entkoppeln() {
        VerbindungsDienst.trennen(this)
        speicher.entfernen()
        Verbindungsstatus.setzen(Zustand.KeinPc())
    }

    private fun linkVerarbeiten(intent: Intent?) {
        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString ?: return
        kopplungAusLink(link)
    }
}
