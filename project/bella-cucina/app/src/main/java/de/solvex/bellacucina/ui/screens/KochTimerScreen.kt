package de.solvex.bellacucina.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.ui.theme.*
import de.solvex.bellacucina.ui.viewmodels.KochTimerViewModel
import java.util.Locale

/** Direktes Ziel der Systemanzeige, auch ohne zuvor geöffnetes Rezept erreichbar. */
@Composable
fun KochTimerScreen(timerViewModel: KochTimerViewModel, onBeenden: () -> Unit) {
    val stand by timerViewModel.stand.collectAsState()
    val sekunden by timerViewModel.sekunden.collectAsState()
    val fehler by timerViewModel.fehler.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)) {
        Icon(Icons.Default.Timer, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(48.dp))
        Text("Küchentimer", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = BrandSurface)) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stand?.rezeptName ?: "Kein Timer gestartet", color = BrandInk)
                Text(String.format(Locale.GERMANY, "%02d:%02d", sekunden / 60, sekunden % 60),
                    fontSize = 48.sp, fontWeight = FontWeight.Bold, color = BrandPrimary)
                Text(when {
                    stand?.aktiv == true -> "Timer läuft"
                    sekunden > 0 -> "Timer pausiert"
                    else -> "Timer beendet"
                }, color = BrandInk)
                if (sekunden > 0) {
                    Button(onClick = { if (stand?.aktiv == true) timerViewModel.pausieren() else timerViewModel.fortsetzen() },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)) {
                        Text(if (stand?.aktiv == true) "Pausieren" else "Fortsetzen")
                    }
                    OutlinedButton(onClick = timerViewModel::stoppen) { Text("Timer stoppen", color = BrandPrimary) }
                }
            }
        }
        TextButton(onClick = onBeenden) { Text("Zurück", color = BrandPrimary) }
    }
    fehler?.let {
        AlertDialog(onDismissRequest = timerViewModel::fehlerSchliessen,
            title = { Text("Timer konnte nicht fortgesetzt werden") }, text = { Text(it) },
            confirmButton = { TextButton(onClick = timerViewModel::fehlerSchliessen) { Text("OK") } })
    }
}
