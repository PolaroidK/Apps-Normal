package de.solvex.bellacucina.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.data.Rezept
import de.solvex.bellacucina.data.lokal.AndroidKochTimer
import de.solvex.bellacucina.ui.viewmodels.KochTimerViewModel
import de.solvex.bellacucina.ui.components.KochmodusTimer
import de.solvex.bellacucina.ui.components.ZubereitungsSchrittCard
import de.solvex.bellacucina.ui.theme.*
import de.solvex.bellacucina.util.StepIngredientMatcher
import kotlinx.coroutines.launch

@Composable
fun KochmodusScreen(
    rezept: Rezept,
    onBeenden: () -> Unit,
    timerViewModel: KochTimerViewModel
) {
    var aktuellerSchritt by remember { mutableIntStateOf(0) }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val timerStand by timerViewModel.stand.collectAsState()
    val restSekunden by timerViewModel.sekunden.collectAsState()
    val timerFehler by timerViewModel.fehler.collectAsState()
    val timerAktiv = timerStand?.aktiv == true
    var showTimerDialog by remember { mutableStateOf(false) }
    var fehlendeFreigabe by remember { mutableStateOf<String?>(null) }
    var benachrichtigungenAngefragt by rememberSaveable { mutableStateOf(false) }
    val benachrichtigungen = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Der Start bleibt eine ausdrückliche Benutzeraktion nach der Freigabe.
        benachrichtigungenAngefragt = true
        fehlendeFreigabe = AndroidKochTimer.fehlendeFreigabe(context)
    }

    fun mitFreigabe(aktion: () -> Unit) {
        fehlendeFreigabe = AndroidKochTimer.fehlendeFreigabe(context)
        if (fehlendeFreigabe == null) aktion()
    }
    val zutatenFuerAktuellenSchritt = remember(
        aktuellerSchritt,
        rezept.zubereitung,
        rezept.zutaten,
        rezept.zubereitungZutaten
    ) {
        StepIngredientMatcher.zutatenFuerSchritt(
            schrittIndex = aktuellerSchritt,
            zubereitung = rezept.zubereitung,
            zutaten = rezept.zutaten,
            zubereitungZutaten = rezept.zubereitungZutaten
        )
    }

    fun extrahiereZeit(text: String): Long {
        val pattern = """(\d+)\s*(Minuten?|min|Std|Stunden?)""".toRegex(RegexOption.IGNORE_CASE)
        val match = pattern.find(text)
        return if (match != null) {
            val wert = match.groupValues[1].toLong()
            val einheit = match.groupValues[2].lowercase()
            if (einheit.startsWith("s") || einheit.startsWith("h")) wert * 3600 else wert * 60
        } else 0L
    }

    val vorschlag = remember(rezept.id, aktuellerSchritt) {
        extrahiereZeit(rezept.zubereitung[aktuellerSchritt])
    }
    val gehoertZumSchritt = timerStand?.rezeptId == rezept.id && timerStand?.schrittIndex == aktuellerSchritt
    val timerSekunden = if (timerAktiv || restSekunden > 0 || gehoertZumSchritt) restSekunden else vorschlag

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBeenden) { Icon(Icons.Default.Close, null, tint = BrandInk) }
            Text(text = "Kochmodus", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BrandInk)
            KochmodusTimer(
                sekunden = timerSekunden,
                aktiv = timerAktiv,
                onToggle = {
                    if (timerAktiv) timerViewModel.pausieren()
                    else if (restSekunden > 0) mitFreigabe { timerViewModel.fortsetzen() }
                    else if (timerSekunden > 0) mitFreigabe { timerViewModel.starten(timerSekunden, rezept.name, rezept.id, aktuellerSchritt) }
                    else showTimerDialog = true
                },
                onSetTimer = { showTimerDialog = true }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            ZubereitungsSchrittCard(
                index = aktuellerSchritt,
                schritt = rezept.zubereitung[aktuellerSchritt],
                zutatenFuerSchritt = zutatenFuerAktuellenSchritt,
                modifier = Modifier
                    .fillMaxHeight()
                    .heightIn(max = maxHeight)
                    .graphicsLayer {
                        translationX = offsetX.value
                        rotationZ = offsetX.value / 20f
                        alpha = (1f - (kotlin.math.abs(offsetX.value) / 500f)).coerceAtLeast(0f)
                    }
                    .pointerInput(aktuellerSchritt) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, drag -> scope.launch { offsetX.snapTo(offsetX.value + drag) } },
                            onDragEnd = {
                                scope.launch {
                                    if (offsetX.value < -150f && aktuellerSchritt < rezept.zubereitung.lastIndex) {
                                        offsetX.animateTo(-1000f)
                                        aktuellerSchritt++
                                        offsetX.snapTo(0f)
                                    } else if (offsetX.value > 150f && aktuellerSchritt > 0) {
                                        offsetX.animateTo(1000f)
                                        aktuellerSchritt--
                                        offsetX.snapTo(0f)
                                    } else {
                                        offsetX.animateTo(0f)
                                    }
                                }
                            }
                        )
                    }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Fortschrittsanzeige
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            rezept.zubereitung.forEachIndexed { i, _ ->
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp).size(if (i == aktuellerSchritt) 12.dp else 8.dp)
                        .background(if (i == aktuellerSchritt) BrandPrimary else BrandAccent.copy(alpha = 0.3f), RoundedCornerShape(50))
                )
            }
        }
        
        Spacer(modifier = Modifier.height(0.dp))
        
        if (aktuellerSchritt == rezept.zubereitung.lastIndex) {
            Button(
                onClick = onBeenden, modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
            ) {
                Text("Fertig! Guten Appetit", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showTimerDialog) {
        TimerDialog(
            initialSekunden = timerSekunden,
            onDismiss = { showTimerDialog = false },
            ersetztTimer = timerAktiv,
            onConfirm = { sekunden ->
                mitFreigabe { timerViewModel.starten(sekunden, rezept.name, rezept.id, aktuellerSchritt); showTimerDialog = false }
            }
        )
    }

    fehlendeFreigabe?.let { freigabe ->
        AlertDialog(
            onDismissRequest = { fehlendeFreigabe = null },
            title = { Text("Timer-Freigabe fehlt") },
            text = { Text("Bitte „$freigabe“ für Bella Cucina erlauben. Starte den Timer danach erneut, damit er auch bei gesperrtem Bildschirm mit Ton melden kann.") },
            confirmButton = { TextButton(onClick = {
                fehlendeFreigabe = null
                if (freigabe == "Benachrichtigungen" && !benachrichtigungenAngefragt && Build.VERSION.SDK_INT >= 33 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    benachrichtigungen.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    val intent = when (freigabe) {
                        "Wecker und Erinnerungen" -> if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
                            else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        "Timer-Signalton" -> Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, AndroidKochTimer.KANAL)
                        "Timer-Anzeige" -> Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, AndroidKochTimer.LAUFEND_KANAL)
                        else -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    context.startActivity(intent)
                }
            }) { Text("Freigeben") } },
            dismissButton = { TextButton(onClick = { fehlendeFreigabe = null }) { Text("Abbrechen") } }
        )
    }
    timerFehler?.let { fehler ->
        AlertDialog(onDismissRequest = timerViewModel::fehlerSchliessen,
            title = { Text("Timer nicht gestartet") }, text = { Text(fehler) },
            confirmButton = { TextButton(onClick = timerViewModel::fehlerSchliessen) { Text("OK") } })
    }
}

@Composable
fun TimerDialog(initialSekunden: Long, onDismiss: () -> Unit, onConfirm: (Long) -> Unit, ersetztTimer: Boolean = false) {
    var minInput by remember { mutableStateOf((initialSekunden / 60).toString()) }
    var secInput by remember { mutableStateOf((initialSekunden % 60).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Timer einstellen") },
        text = {
            Column {
                if (ersetztTimer) Text("Beim Start wird der laufende Timer ersetzt.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TimerInputColumn("Minuten", minInput) { minInput = it }
                    Text(":", fontSize = 24.sp, modifier = Modifier.padding(horizontal = 8.dp))
                    TimerInputColumn("Sekunden", secInput) { secInput = it }
                }
            }
        },
        confirmButton = { Button(
            enabled = (minInput.toLongOrNull() ?: 0) + (secInput.toLongOrNull() ?: 0) > 0,
            onClick = { onConfirm((minInput.toLongOrNull() ?: 0) * 60 + (secInput.toLongOrNull() ?: 0)) }
        ) { Text("Start") } }
    )
}

@Composable
fun TimerInputColumn(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = value, onValueChange = { if (it.length <= 2) onValueChange(it.filter { c -> c.isDigit() }) },
            modifier = Modifier.width(70.dp), textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center)
        )
        Text(label, fontSize = 12.sp)
    }
}
