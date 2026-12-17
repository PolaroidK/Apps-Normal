package de.solvex.kontaktkur.ui.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import de.solvex.kontaktkur.R

/** Kopf jeder Seite: Logo, Produktname und Untertitel. */
@Composable
fun Markenkopf(titel: String, untertitel: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.kontaktkur_marke),
            contentDescription = null,
            modifier = Modifier.size(KontaktkurDesign.masse.marke),
        )
        Spacer(Modifier.width(KontaktkurDesign.abstaende.mittel))
        Column {
            Text(
                titel,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Text(untertitel, style = MaterialTheme.typography.bodyMedium, color = KontaktkurDesign.farben.textGedaempft)
        }
    }
}

/** Karte mit Überschrift: die Grundfläche aller Abschnitte, wie KartenRahmen im Windows-Programm. */
@Composable
fun Karte(titel: String, modifier: Modifier = Modifier, inhalt: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .border(KontaktkurDesign.masse.rahmen, KontaktkurDesign.farben.linie, MaterialTheme.shapes.medium)
            .padding(KontaktkurDesign.abstaende.normal),
        verticalArrangement = Arrangement.spacedBy(KontaktkurDesign.abstaende.mittel),
    ) {
        Text(titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        inhalt()
    }
}

/** Fließtext in einer Karte; gedämpft für Erklärungen. */
@Composable
fun Hinweistext(text: String, modifier: Modifier = Modifier, gedaempft: Boolean = false) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = if (gedaempft) KontaktkurDesign.farben.textGedaempft else MaterialTheme.colorScheme.onSurface,
    )
}

/** Meldung, die eine Handlung erfordert, etwa ein gescheiterter Verbindungsversuch. */
@Composable
fun Warnhinweis(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodyMedium, color = KontaktkurDesign.farben.warnung)
}

/** Art eines Status: ruhend, laufend oder erfolgreich verbunden. */
enum class Statusart { RUHE, LAEUFT, AKTIV }

/** Statuszeile mit Punkt oder Fortschrittsanzeige und Text. */
@Composable
fun Statuszeile(text: String, art: Statusart, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val groesse = KontaktkurDesign.masse
        when (art) {
            Statusart.LAEUFT -> CircularProgressIndicator(Modifier.size(groesse.fortschritt), strokeWidth = groesse.fortschrittStrich)
            else -> Box(
                Modifier
                    .size(groesse.statuspunkt)
                    .background(if (art == Statusart.AKTIV) KontaktkurDesign.farben.erfolg else KontaktkurDesign.farben.linie, CircleShape),
            )
        }
        Spacer(Modifier.width(KontaktkurDesign.abstaende.eng))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (art == Statusart.AKTIV) KontaktkurDesign.farben.erfolg else MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Reihe von Aktionen mit festem Abstand. */
@Composable
fun Aktionen(inhalt: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(KontaktkurDesign.abstaende.eng), content = inhalt)
}

/** Wichtigste Aktion eines Abschnitts. */
@Composable
fun Hauptaktion(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, aktiv: Boolean = true) {
    Button(onClick = onClick, enabled = aktiv, modifier = modifier, shape = MaterialTheme.shapes.small) { Text(text) }
}

/** Weitere Aktion neben der Hauptaktion. */
@Composable
fun Nebenaktion(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, aktiv: Boolean = true) {
    OutlinedButton(onClick = onClick, enabled = aktiv, modifier = modifier, shape = MaterialTheme.shapes.small) { Text(text) }
}

/** Zurückhaltende Aktion, etwa zum Entfernen; in Warnfarbe, wenn sie etwas löscht. */
@Composable
fun Textaktion(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, warnend: Boolean = false) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(text, color = if (warnend) KontaktkurDesign.farben.warnung else Color.Unspecified)
    }
}
