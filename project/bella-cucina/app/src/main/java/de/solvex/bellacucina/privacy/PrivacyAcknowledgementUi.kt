package de.solvex.bellacucina.privacy

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Oberfläche zur Kenntnisnahme der Datenschutzerklärung.
 *
 * Beide Composables sind verdrahtet: das Gate über allem, das Häkchen dort, wo
 * ein Konto entsteht.
 */

/**
 * Nachgang-Dialog für alle, die schon ein Konto haben.
 *
 * Gehört an die oberste Stelle der Oberfläche, damit er unabhängig davon
 * erscheint, auf welchem Bildschirm die App gerade steht.
 *
 * Genau eine Schaltfläche, und kein Weg, den Dialog wegzuwischen. Beides mit
 * Absicht: Es gibt hier nichts abzulehnen – die Verarbeitung stützt sich nicht
 * auf eine Einwilligung –, und ein Ablehnen-Knopf, der dann doch nichts
 * bewirkt, wäre irreführend. Wer bestätigt, verliert nichts; wer es nicht tut,
 * verliert ebenfalls nichts.
 */
@Composable
fun PrivacyAcknowledgementGate(
    visible: Boolean,
    onPrivacyClick: () -> Unit,
    onAcknowledge: () -> Unit,
) {
    if (!visible) return

    AlertDialog(
        // Bewusst leer: Zurück-Taste und Tippen daneben lassen den Hinweis
        // stehen. Er soll gesehen werden, nicht weggewischt.
        onDismissRequest = { },
        title = { Text("Kurz zum Datenschutz") },
        text = {
            Column {
                Text(
                    "Wir haben festgehalten, welche Daten diese App speichert und wer " +
                        "sie verarbeitet. An deinen Daten ändert sich dadurch nichts – " +
                        "sie bleiben unverändert erhalten.",
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onPrivacyClick) {
                    Text("Datenschutzerklärung lesen")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAcknowledge) { Text("Verstanden") }
        },
        // Kein dismissButton: siehe oben.
    )
}

/**
 * Häkchen für das Anlegen eines Kontos.
 *
 * Beginnt leer und bleibt es, bis jemand es setzt. Ein vorbelegtes Kästchen
 * dokumentiert nichts – es belegt nur, dass niemand es weggeklickt hat.
 *
 * Der Wortlaut ist Absicht und sollte nicht zu „Ich willige ein" geändert
 * werden; die Begründung steht in [PrivacyAcknowledgementRepository].
 */
@Composable
fun PrivacyAcknowledgementCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onPrivacyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(4.dp))
        Column {
            Text("Ich habe die Datenschutzerklärung gelesen.")
            TextButton(onClick = onPrivacyClick) {
                Text("Datenschutzerklärung öffnen")
            }
        }
    }
}
