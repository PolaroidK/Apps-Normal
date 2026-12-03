package de.solvex.store.privacy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Information und Kenntnisnahme, keine pauschale Einwilligung. Im SolvexTheme aufrufen. */
@Composable
fun PrivacyAcknowledgementGate(visible: Boolean, onPrivacyClick: () -> Unit, onAcknowledge: () -> Unit) {
    if (!visible) return
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().wrapContentHeight().padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.PrivacyTip, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Text("Deine Daten in Solvex", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                PrivacySummaryItem("Konto und App-Zugang", "E-Mail-Adresse, Nutzerkennung und Freigaben ermöglichen Anmeldung und App-Zugang.")
                PrivacySummaryItem("Technischer Betrieb", "Google Firebase unterstützt Katalog, Downloads und Push-Mitteilungen. Daten werden auch in den USA verarbeitet.")
                PrivacySummaryItem("Freiwilliges Feedback", "Bewertungen und freiwillige Kontaktdaten sind für berechtigte App-Nutzer und Administratoren abrufbar.")
                Text("Kenntnisnahme pro Konto – keine Einwilligung in Werbung.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onAcknowledge, modifier = Modifier.fillMaxWidth()) { Text("Zur Kenntnis genommen") }
                TextButton(onClick = onPrivacyClick, modifier = Modifier.fillMaxWidth()) { Text("Datenschutzerklärung lesen") }
            }
        }
    }
}

@Composable
private fun PrivacySummaryItem(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
