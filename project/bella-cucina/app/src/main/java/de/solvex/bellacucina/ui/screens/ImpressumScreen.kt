package de.solvex.bellacucina.ui.screens

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.data.Datenzugang
import de.solvex.bellacucina.data.*
import de.solvex.bellacucina.ui.components.KontoSyncKarte
import de.solvex.bellacucina.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import de.solvex.bellacucina.privacy.PrivacyScreen

@Composable
fun ImpressumScreen(
    datenzugang: Datenzugang,
    snackbarHostState: SnackbarHostState,
    onSyncDone: () -> Unit,
    offlineBestand: String = "",
    // Das Häkchen steht, bevor es ein Konto gibt. Ohne diesen Vermerk begrüßt
    // der Nachgang-Hinweis den frisch Registrierten mit derselben Frage, die
    // er gerade beantwortet hat.
    onPrivacyAcknowledged: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()

    // Die Erklaerung muss dauerhaft erreichbar bleiben, nicht nur beim Anlegen
    // des Kontos. Sie oeffnet als eigene Seite darueber, statt einen Rueckruf
    // durch mehrere Ebenen zu reichen.
    var zeigeDatenschutz by remember { mutableStateOf(false) }
    if (zeigeDatenschutz) {
        PrivacyScreen(onBack = { zeigeDatenschutz = false })
        return
    }

    val mobileBilder by datenzugang.netzwerk.mobileBilddownloads.collectAsState(initial = false)

    var isSyncing by remember { mutableStateOf(false) }
    var isAccountBusy by remember { mutableStateOf(false) }
    var konto by remember { mutableStateOf(KontoRepository.angemeldet) }

    var showKonto by remember { mutableStateOf(false) }
    var showFaq by remember { mutableStateOf(false) }
    var showDb by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showLegal by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val abmelden = KontoRepository.beobachteAnmeldung { konto = it }
        onDispose { abmelden() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(40.dp))

        AppHeaderSection()

        Spacer(modifier = Modifier.height(48.dp))

        ExpandableSectionCard(
            title = "Konto & Synchronisierung",
            icon = Icons.Default.CloudSync,
            isExpanded = showKonto,
            onToggle = { showKonto = !showKonto }
        ) {
            KontoSyncKarte(
                currentEmail = konto?.email,
                isBusy = isAccountBusy,
                snackbarHostState = snackbarHostState,
                onOpenPrivacy = { zeigeDatenschutz = true },
                onLogin = { email, password ->
                    kontoAktion(
                        laeuft = isAccountBusy,
                        setzeLaeuft = { isAccountBusy = it },
                        bereich = scope,
                        meldung = snackbarHostState,
                        erfolg = "Willkommen zurück!",
                        fehlschlag = "Anmeldung fehlgeschlagen"
                    ) { KontoRepository.meldeAn(email, password) }
                },
                onRegister = { email, password ->
                    kontoAktion(
                        laeuft = isAccountBusy,
                        setzeLaeuft = { isAccountBusy = it },
                        bereich = scope,
                        meldung = snackbarHostState,
                        erfolg = "Konto erstellt und Daten gesichert",
                        fehlschlag = "Registrierung fehlgeschlagen"
                    ) {
                        KontoRepository.registriere(email, password, datenzugang::sicherePersoenlicheDaten)
                        // Erst nach dem Anlegen: Schlägt es fehl, ist nichts zu vermerken.
                        onPrivacyAcknowledged()
                    }
                },
                onLogout = {
                    KontoRepository.meldeAb()
                    scope.launch { snackbarHostState.showSnackbar("Abgemeldet") }
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        ExpandableSectionCard(
            title = "Hilfe & FAQ",
            icon = Icons.AutoMirrored.Outlined.HelpOutline,
            isExpanded = showFaq,
            onToggle = { showFaq = !showFaq }
        ) {
            FaqSection()
        }

        Spacer(modifier = Modifier.height(16.dp))

        ExpandableSectionCard(
            title = "Rezept-Datenbank",
            icon = Icons.AutoMirrored.Filled.LibraryBooks,
            isExpanded = showDb,
            onToggle = { showDb = !showDb }
        ) {
            DatabaseSection(
                mobileBilder = mobileBilder,
                onMobileBilderChange = { erlaubt ->
                    scope.launch {
                        try { datenzugang.netzwerk.setzeMobileBilddownloads(erlaubt) }
                        catch (abbruch: kotlinx.coroutines.CancellationException) { throw abbruch }
                        catch (_: Exception) { snackbarHostState.showSnackbar("Einstellung konnte nicht gespeichert werden.") }
                    }
                },
                offlineBestand = offlineBestand,
                isSyncing = isSyncing,
                onSyncClick = {
                    isSyncing = true
                    scope.launch {
                        try {
                            val result = datenzugang.rezepte.synchronisiere()
                            val message = if (result.neu == 0 && result.aktualisiert == 0 && result.gelöscht == 0) {
                                "Bereits alles aktuell!"
                            } else {
                                onSyncDone()
                                "Datenbank aktualisiert"
                            }
                            isSyncing = false
                            snackbarHostState.showSnackbar(message)
                        } catch (_: Exception) {
                            isSyncing = false
                            snackbarHostState.showSnackbar("Fehler beim Abgleich")
                        }
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        ExpandableSectionCard(
            title = "App-Informationen",
            icon = Icons.Outlined.Info,
            isExpanded = showInfo,
            onToggle = { showInfo = !showInfo }
        ) {
            AppInfoSection()
        }

        Spacer(modifier = Modifier.height(16.dp))

        ExpandableSectionCard(
            title = "Haftungsausschluss",
            icon = Icons.AutoMirrored.Outlined.ListAlt,
            isExpanded = showLegal,
            onToggle = { showLegal = !showLegal }
        ) {
            LegalSection()
        }

        Spacer(modifier = Modifier.height(60.dp))
    }
}

/**
 * Führt eine Kontoaktion aus und meldet das Ergebnis.
 *
 * Anmelden und Registrieren unterschieden sich vorher nur in der Aktion und den
 * beiden Texten, hatten aber jeweils ihren eigenen Block mit Sperre, try/catch und
 * Rückmeldung.
 */
private fun kontoAktion(
    laeuft: Boolean,
    setzeLaeuft: (Boolean) -> Unit,
    bereich: kotlinx.coroutines.CoroutineScope,
    meldung: SnackbarHostState,
    erfolg: String,
    fehlschlag: String,
    aktion: suspend () -> Unit
) {
    if (laeuft) return
    setzeLaeuft(true)
    bereich.launch {
        try {
            aktion()
            meldung.showSnackbar(erfolg)
        } catch (e: Exception) {
            meldung.showSnackbar(e.localizedMessage ?: fehlschlag)
        } finally {
            setzeLaeuft(false)
        }
    }
}

@Composable
fun AppHeaderSection() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .background(BrandPrimary.copy(alpha = 0.15f), CircleShape)
                .border(2.dp, BrandPrimary.copy(alpha = 0.3f), CircleShape)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = BrandPrimary, modifier = Modifier.fillMaxSize())
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text("Bella Cucina", fontSize = 36.sp, fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, color = BrandInk)

        val context = LocalContext.current
        val packageInfo = remember { try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (_: Exception) { null } }
        val versionName = packageInfo?.versionName ?: "1.0.1"
        val lastUpdate = packageInfo?.lastUpdateTime ?: System.currentTimeMillis()
        val updateDate = remember(lastUpdate) { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(lastUpdate)) }

        Text("Version $versionName • Stand: $updateDate", fontSize = 13.sp, color = BrandPrimary.copy(alpha = 0.7f), fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Entwickelt mit Leidenschaft für guten Geschmack.\nMöge jedes Rezept zu einem besonderen Moment in deiner Küche werden.",
            fontSize = 16.sp, fontStyle = FontStyle.Italic, fontFamily = PlayfairDisplay, lineHeight = 26.sp, color = BrandInk.copy(alpha = 0.9f), textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

@Composable
fun DatabaseSection(
    isSyncing: Boolean,
    offlineBestand: String = "",
    mobileBilder: Boolean,
    onMobileBilderChange: (Boolean) -> Unit,
    onSyncClick: () -> Unit
) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text(offlineBestand, fontSize = 14.sp, lineHeight = 22.sp, color = BrandInk.copy(alpha = 0.8f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).toggleable(
                value = mobileBilder, role = androidx.compose.ui.semantics.Role.Switch,
                onValueChange = onMobileBilderChange),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bilder auch über mobile Daten laden", modifier = Modifier.weight(1f), fontSize = 14.sp, color = BrandInk)
            Spacer(Modifier.width(12.dp))
            Switch(checked = mobileBilder, onCheckedChange = null)
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onSyncClick, enabled = !isSyncing, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Sync, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text("Jetzt synchronisieren", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun AppInfoSection() {
    val context = LocalContext.current
    Column(modifier = Modifier.padding(16.dp)) {
        InfoRowElegant("Herausgeber", "Solvex")
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BrandAccent.copy(alpha = 0.2f))
        InfoRowElegant("Produkt", "Bella Cucina")
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BrandAccent.copy(alpha = 0.2f))
        InfoRowElegant("Kontakt", "solvex@mail.de", onClick = {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = "mailto:solvex@mail.de".toUri()
                putExtra(Intent.EXTRA_SUBJECT, "Anfrage Bella Cucina")
            }
            try { context.startActivity(Intent.createChooser(intent, "E-Mail senden...")) } catch (_: Exception) { }
        })
    }
}

@Composable
fun LegalSection() {
    Text(
        text = "Die Inhalte dieser App wurden mit größter Sorgfalt erstellt. Für die Richtigkeit, Vollständigkeit und Aktualität der Rezepte kann keine Gewähr übernommen werden. Die Nutzung der Rezepte sowie die Beachtung von Allergenen erfolgen auf eigene Gefahr.",
        fontSize = 13.sp, lineHeight = 20.sp, color = BrandInk.copy(alpha = 0.7f), modifier = Modifier.padding(16.dp)
    )
}

@Composable
fun FaqSection() {
    Column(modifier = Modifier.padding(16.dp)) {
        FaqItem("Wie erhalte ich neue Rezepte?", "Bella Cucina prüft bei jedem App-Start automatisch im Hintergrund, ob neue Rezepte in der Cloud verfügbar sind.")
        FaqItem("Wie übergebe ich Zutaten an Korbi?", "Tippe in einem Rezept auf das Plus neben einer Zutat oder auf „Alle Zutaten an Korbi senden“. Dafür muss eine Korbi-Version mit Zutatenimport installiert sein. Einkauf und gemeinsame Listen verwaltest du in Korbi.")
    }
}

@Composable
fun ExpandableSectionCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, isExpanded: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)),
        shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = BrandSurface.copy(alpha = 0.95f)), border = BorderStroke(1.dp, BrandAccent.copy(alpha = 0.3f))
    ) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().clickable { onToggle() }.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = BrandPrimary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BrandInk)
                }
                Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = BrandPrimary.copy(alpha = 0.6f))
            }
            AnimatedVisibility(visible = isExpanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Box(modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp)) { content() }
            }
        }
    }
}

@Composable
fun FaqItem(question: String, answer: String) {
    Column(modifier = Modifier.padding(bottom = 20.dp)) {
        Text(question, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Spacer(modifier = Modifier.height(4.dp))
        Text(answer, fontSize = 14.sp, lineHeight = 20.sp, color = BrandInk.copy(alpha = 0.7f))
    }
}

@Composable
fun InfoRowElegant(label: String, value: String, onClick: (() -> Unit)? = null) {
    Row(modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, color = BrandPrimary.copy(alpha = 0.8f), fontWeight = FontWeight.Medium)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BrandInk)
    }
}
