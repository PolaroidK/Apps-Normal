package de.solvex.kontaktkur.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import de.solvex.kontaktkur.R
import de.solvex.kontaktkur.dienst.Zustand
import de.solvex.kontaktkur.ui.design.Aktionen
import de.solvex.kontaktkur.ui.design.Hauptaktion
import de.solvex.kontaktkur.ui.design.Hinweistext
import de.solvex.kontaktkur.ui.design.Karte
import de.solvex.kontaktkur.ui.design.KontaktkurDesign
import de.solvex.kontaktkur.ui.design.KontaktkurTheme
import de.solvex.kontaktkur.ui.design.Markenkopf
import de.solvex.kontaktkur.ui.design.Nebenaktion
import de.solvex.kontaktkur.ui.design.Statusart
import de.solvex.kontaktkur.ui.design.Statuszeile
import de.solvex.kontaktkur.ui.design.Textaktion
import de.solvex.kontaktkur.ui.design.Warnhinweis

/** Was die Seite anzeigt; entsteht in der Activity aus Verbindungszustand und Berechtigungen. */
data class Seitenzustand(
    val verbindung: Zustand,
    val berechtigt: Boolean,
    val hinweis: String? = null,
)

/** Was die Seite auslösen kann; die Activity setzt es um. */
interface Seitenaktionen {
    fun zugriffErlauben()
    fun koppeln()
    fun verbinden()
    fun trennen()
    fun entkoppeln()
}

/** Einzige Seite der App: Zugriff, gekoppelter PC mit Verbindung und eine kurze Anleitung. */
@Composable
fun Hauptseite(zustand: Seitenzustand, aktionen: Seitenaktionen) {
    val abstand = KontaktkurDesign.abstaende
    Scaffold { innen ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innen)
                .verticalScroll(rememberScrollState())
                .padding(abstand.seite),
            verticalArrangement = Arrangement.spacedBy(abstand.normal),
        ) {
            Markenkopf(stringResource(R.string.app_name), stringResource(R.string.untertitel))
            if (!zustand.berechtigt) ZugriffKarte(aktionen)
            PcKarte(zustand, aktionen)
            zustand.hinweis?.let { Warnhinweis(it, Modifier.testTag("hinweis")) }
        }
    }
}

@Composable
private fun ZugriffKarte(aktionen: Seitenaktionen) {
    Karte(stringResource(R.string.zugriff_titel)) {
        Hinweistext(stringResource(R.string.zugriff_text))
        Hauptaktion(stringResource(R.string.zugriff_erlauben), aktionen::zugriffErlauben, Modifier.testTag("zugriff"))
    }
}

@Composable
private fun PcKarte(zustand: Seitenzustand, aktionen: Seitenaktionen) {
    Karte(stringResource(R.string.pc_titel)) {
        when (val verbindung = zustand.verbindung) {
            is Zustand.KeinPc -> {
                Hinweistext(stringResource(R.string.kein_pc))
                verbindung.meldung?.let { Warnhinweis(it) }
                Hauptaktion(stringResource(R.string.koppeln), aktionen::koppeln, Modifier.testTag("koppeln"), aktiv = zustand.berechtigt)
            }
            is Zustand.Getrennt -> {
                Rechnername(verbindung.rechner)
                Statuszeile(verbindung.meldung ?: stringResource(R.string.nicht_verbunden), Statusart.RUHE)
                Aktionen {
                    Hauptaktion(stringResource(R.string.verbinden), aktionen::verbinden, aktiv = zustand.berechtigt)
                    Nebenaktion(stringResource(R.string.neu_koppeln), aktionen::koppeln, aktiv = zustand.berechtigt)
                }
                Textaktion(stringResource(R.string.entkoppeln), aktionen::entkoppeln, warnend = true)
            }
            is Zustand.Wartet -> {
                Rechnername(verbindung.rechner)
                Statuszeile(stringResource(R.string.wartet), Statusart.LAEUFT)
                verbindung.meldung?.let { Hinweistext(it) }
                Aktionen {
                    Hauptaktion(stringResource(R.string.jetzt_verbinden), aktionen::verbinden, aktiv = zustand.berechtigt)
                    Nebenaktion(stringResource(R.string.trennen), aktionen::trennen)
                }
            }
            is Zustand.Verbinde -> {
                Rechnername(verbindung.rechner)
                Statuszeile(stringResource(R.string.verbinde), Statusart.LAEUFT)
                Nebenaktion(stringResource(R.string.abbrechen), aktionen::trennen)
            }
            is Zustand.Verbunden -> {
                Rechnername(verbindung.rechner)
                Statuszeile(stringResource(R.string.verbunden), Statusart.AKTIV)
                verbindung.taetigkeit?.let { Hinweistext(it) }
                Nebenaktion(stringResource(R.string.trennen), aktionen::trennen)
            }
        }
    }
}

@Composable
private fun Rechnername(name: String) {
    Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("rechner"))
}

private object KeineAktionen : Seitenaktionen {
    override fun zugriffErlauben() = Unit
    override fun koppeln() = Unit
    override fun verbinden() = Unit
    override fun trennen() = Unit
    override fun entkoppeln() = Unit
}

@Preview(name = "Verbunden", widthDp = 400)
@Composable
private fun VorschauVerbunden() = KontaktkurTheme {
    Hauptseite(Seitenzustand(Zustand.Verbunden("Arbeitszimmer-PC"), berechtigt = true), KeineAktionen)
}

@Preview(name = "Ohne Zugriff", widthDp = 400)
@Composable
private fun VorschauOhneZugriff() = KontaktkurTheme {
    Hauptseite(Seitenzustand(Zustand.KeinPc(), berechtigt = false), KeineAktionen)
}
