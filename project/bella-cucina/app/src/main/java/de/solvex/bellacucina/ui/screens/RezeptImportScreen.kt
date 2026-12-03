package de.solvex.bellacucina.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import de.solvex.bellacucina.data.RezeptImportDaten
import de.solvex.bellacucina.data.ImportRepository
import de.solvex.bellacucina.ui.viewmodels.RezeptImportViewModel
import de.solvex.bellacucina.ui.components.Kopfbereich
import de.solvex.bellacucina.ui.theme.*
import de.solvex.bellacucina.util.Bildverkleinerung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.foundation.Image as FoundationImage

/** Schwierigkeitsstufen, wie sie im Bestand vorkommen. */
private val Stufen = listOf("", "Einfach", "Mittel", "Schwer")

/**
 * Rezeptimport in der App: aus einem Foto oder von einer Webseite.
 *
 * Der Ablauf ist derselbe wie in der WebApp und bewusst zweistufig: erkennen,
 * prüfen, dann speichern. Die Erkennung kostet Geld (etwa 5 Cent je Aufruf),
 * deshalb steht auf dem Knopf, was er auslöst, und es gibt keinen Weg, sie
 * versehentlich mehrfach anzustoßen.
 */
@Composable
fun RezeptImportScreen(
    viewModel: RezeptImportViewModel,
    snackbarHostState: SnackbarHostState,
    onFertig: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val laeuft = viewModel.laeuft || !viewModel.bereit
    val ergebnis = viewModel.ergebnis
    val bild = viewModel.bild
    val kategorien = viewModel.kategorien
    val istImporteur = viewModel.istImporteur
    val vorschlaege = viewModel.vorschlaege

    DisposableEffect(viewModel) {
        viewModel.starten()
        onDispose { viewModel.verlassen() }
    }
    val fertig by rememberUpdatedState(onFertig)
    LaunchedEffect(viewModel.gespeichert) {
        viewModel.gespeichert?.let {
            snackbarHostState.showSnackbar(it)
            fertig()
        }
    }

    val galerie = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val jpeg = withContext(Dispatchers.IO) { Bildverkleinerung.alsJpeg(context, uri) }
            if (jpeg == null) viewModel.fehler = "Das Bild konnte nicht gelesen werden."
            else viewModel.erkennen(RezeptImportDaten.Quelle.Bild(jpeg, "image/jpeg"))
        }
    }

    // Die Kamera schreibt in eine eigene Datei im Zwischenspeicher. Die Vorschau-
    // Variante von TakePicture liefert nur ein Miniaturbild, auf dem sich ein Rezept
    // nicht lesen lässt.
    var kameraZiel by remember { mutableStateOf<Uri?>(null) }
    val kamera = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { erfolgreich ->
        val ziel = kameraZiel
        kameraZiel = null
        if (!erfolgreich || ziel == null) {
            // Auch ein abgebrochenes Foto hinterlässt eine (leere) Datei.
            loescheAufnahmen(context)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val jpeg = withContext(Dispatchers.IO) {
                val verkleinert = Bildverkleinerung.alsJpeg(context, ziel)
                // Das Original ist mit dem Verkleinern erledigt: ein Kamerafoto hat
                // 4 bis 12 MB, und der Zwischenspeicher wird vom System erst bei
                // Platzmangel geleert. Ohne das Löschen sammelt die App bei zehn
                // Importen bis zu 100 MB an.
                loescheAufnahmen(context)
                verkleinert
            }
            if (jpeg == null) viewModel.fehler = "Das Foto konnte nicht gelesen werden."
            else viewModel.erkennen(RezeptImportDaten.Quelle.Bild(jpeg, "image/jpeg"))
        }
    }

    // Reste aus einem abgebrochenen Import, etwa wenn die App währenddessen beendet
    // wurde: beim Betreten des Bildschirms aufräumen.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { loescheAufnahmen(context) }
    }

    // Die Importkarten verwenden die helle Markenfläche auch bei dunklem Systemdesign.
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(
        primary = BrandPrimary,
        onPrimary = BrandSurface,
        surface = BrandSurface,
        onSurface = BrandInk,
        onSurfaceVariant = BrandInk.copy(alpha = 0.75f),
        outline = BrandInk.copy(alpha = 0.5f)
    )) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Kopfbereich(titel = "Rezept hinzufügen")
            Spacer(Modifier.height(16.dp))

            val vorhanden = ergebnis
            if (vorhanden == null) {
                if (istImporteur) {
                    if (vorschlaege.isNotEmpty()) {
                        VorschlaegeSichten(
                            liste = vorschlaege,
                            onLaden = { v ->
                                viewModel.adresse = v.adresse
                            },
                            onErledigt = { id ->
                                viewModel.vorschlagBearbeiten(id, ImportRepository.VorschlagAktion.ERLEDIGEN)
                            },
                            onAblehnen = { id ->
                                viewModel.vorschlagBearbeiten(id, ImportRepository.VorschlagAktion.ABLEHNEN)
                            }
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                    Quellenwahl(
                        adresse = viewModel.adresse,
                        onAdresse = { viewModel.adresse = it },
                        laeuft = laeuft,
                        onFoto = {
                            kameraZiel = neuesKameraZiel(context)
                            kameraZiel?.let { kamera.launch(it) }
                        },
                        onGalerie = {
                            galerie.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onAdresseErkennen = {
                            viewModel.erkennen(RezeptImportDaten.Quelle.Adresse(viewModel.adresse.trim()))
                        }
                    )
                } else {
                    VorschlagSenden(
                        name = viewModel.vName, onName = { viewModel.vName = it },
                        adresse = viewModel.vAdresse, onAdresse = { viewModel.vAdresse = it },
                        notiz = viewModel.vNotiz, onNotiz = { viewModel.vNotiz = it },
                        laeuft = laeuft,
                        onSenden = viewModel::vorschlagen
                    )
                    if (vorschlaege.isNotEmpty()) {
                        Spacer(Modifier.height(24.dp))
                        Text(
                            "Deine Vorschläge",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandInk
                        )
                        Spacer(Modifier.height(8.dp))
                        vorschlaege.forEach { v ->
                            EigeneVorschlagKarte(
                                vorschlag = v,
                                onZurueckziehen = {
                                    viewModel.vorschlagBearbeiten(v.id, ImportRepository.VorschlagAktion.ZURUECKZIEHEN)
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            } else {
                Pruefformular(
                    ergebnis = vorhanden,
                    bild = bild,
                    alleKategorien = kategorien,
                    onBildEntfernen = { viewModel.bild = null },
                    onVerwerfen = viewModel::verwerfen,
                    onSpeichern = viewModel::speichern,
                    laeuft = laeuft,
                    onKategorieSpeichern = viewModel::kategorieSpeichern
                )
            }

            viewModel.fehler?.let {
                Spacer(Modifier.height(16.dp))
                Meldung(text = it, farbe = BrandFavorite)
            }

            Spacer(Modifier.height(120.dp))
        }
    }
}

/**
 * Legt eine Zieldatei für die Kamera an und gibt ihre Uri zurück.
 *
 * Über FileProvider, weil eine Kamera-App keine Datei-Uris eines anderen Programms
 * annehmen darf. Der Zwischenspeicher genügt: nach dem Import wird das Foto nicht
 * mehr gebraucht, das System räumt ihn selbst auf.
 */
/**
 * Löscht alle Kameraaufnahmen aus dem Zwischenspeicher.
 *
 * Die App legt außerhalb ihres eigenen Bereichs nichts ab, und auch intern soll
 * nichts liegenbleiben: Nach dem Verkleinern ist das Original ohne Wert.
 */
private fun loescheAufnahmen(context: Context) {
    try {
        File(context.cacheDir, "import").listFiles()?.forEach { it.delete() }
    } catch (_: Exception) {
        // Ein nicht gelöschter Zwischenspeicher ist kein Grund, den Import abzubrechen.
    }
}

private fun neuesKameraZiel(context: Context): Uri? = try {
    val ordner = File(context.cacheDir, "import").apply { mkdirs() }
    val datei = File(ordner, "aufnahme_${System.currentTimeMillis()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.dateien", datei)
} catch (_: Exception) {
    null
}

@Composable
private fun Quellenwahl(
    adresse: String,
    onAdresse: (String) -> Unit,
    laeuft: Boolean,
    onFoto: () -> Unit,
    onGalerie: () -> Unit,
    onAdresseErkennen: () -> Unit
) {
    Karte {
        Text(
            "So läuft es",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = BrandInk
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "1. Quelle wählen – ein Foto der Rezeptseite oder die Adresse einer Webseite.\n" +
                "2. Ergebnis prüfen und ergänzen. Bis zum Speichern ist nichts endgültig.\n" +
                "3. Speichern – danach steht das Rezept auf allen Geräten.",
            fontSize = 15.sp,
            lineHeight = 24.sp,
            color = BrandInk
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Die Erkennung kostet etwa 5 Cent pro Rezept.",
            fontSize = 13.sp,
            color = BrandInk.copy(alpha = 0.7f)
        )
    }

    Spacer(Modifier.height(16.dp))

    Karte {
        Text("Foto", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Spacer(Modifier.height(4.dp))
        Text(
            "Eine Kochbuchseite, ein Ausdruck oder ein Bildschirmfoto. Wichtig ist, dass " +
                "Zutaten und Zubereitung vollständig und lesbar drauf sind.",
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = BrandInk.copy(alpha = 0.8f)
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onFoto,
                enabled = !laeuft,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
            ) {
                Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Aufnehmen")
            }
            OutlinedButton(
                onClick = onGalerie,
                enabled = !laeuft,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Image, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Auswählen")
            }
        }
    }

    Spacer(Modifier.height(16.dp))

    Karte {
        Text("Webseite", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Spacer(Modifier.height(4.dp))
        Text(
            "Adresse eines Rezepts, etwa von chefkoch.de oder familienkost.de. Ein Bild " +
                "der Seite wird mitgeladen, sofern eines vorhanden ist.",
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = BrandInk.copy(alpha = 0.8f)
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = adresse,
            onValueChange = onAdresse,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://…") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = KeyboardType.Uri
            )
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onAdresseErkennen,
            enabled = !laeuft && adresse.trim().startsWith("http"),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
        ) {
            Text("Rezept von dieser Seite erkennen")
        }
    }

    if (laeuft) {
        Spacer(Modifier.height(16.dp))
        Karte {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = BrandPrimary
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Das Rezept wird gelesen…", fontWeight = FontWeight.Medium, color = BrandInk)
                    Text(
                        "Das dauert bis zu einer Minute.",
                        fontSize = 13.sp,
                        color = BrandInk.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

/**
 * Prüfformular für das erkannte Rezept.
 *
 * Listen werden als mehrzeilige Textfelder bearbeitet – eine Zeile je Eintrag. Das
 * ist auf einem Handy deutlich handlicher als ein Feld pro Zutat, und es entspricht
 * dem Formular der WebApp.
 */
@Composable
private fun Pruefformular(
    ergebnis: RezeptImportDaten.Ergebnis,
    bild: ByteArray?,
    alleKategorien: List<String>,
    onBildEntfernen: () -> Unit,
    onVerwerfen: () -> Unit,
    onSpeichern: (RezeptImportDaten.ErkanntesRezept) -> Unit,
    laeuft: Boolean,
    onKategorieSpeichern: (String) -> Unit
) {
    val roh = ergebnis.rezept
    var name by remember { mutableStateOf(roh.name) }
    var portionen by remember { mutableStateOf(roh.portionen.toString()) }
    var zeit by remember { mutableStateOf(roh.zeit) }
    var stufe by remember { mutableStateOf(roh.schwierigkeit) }
    var gewaehlt by remember { mutableStateOf(roh.kategorien.toSet()) }
    var tipps by remember { mutableStateOf(roh.tipps) }

    var neueKategorie by remember { mutableStateOf("") }
    var dynamischeKategorien by remember(alleKategorien) { mutableStateOf(alleKategorien) }

    fun kategorieHinzufuegen() {
        val getrimmt = neueKategorie.trim()
        if (getrimmt.isEmpty()) return

        val existiertBereits = dynamischeKategorien.find { it.equals(getrimmt, ignoreCase = true) }
        if (existiertBereits != null) {
            gewaehlt = gewaehlt + existiertBereits
        } else {
            dynamischeKategorien = (dynamischeKategorien + getrimmt).sortedBy { it.lowercase() }
            gewaehlt = gewaehlt + getrimmt
            onKategorieSpeichern(getrimmt)
        }
        neueKategorie = ""
    }

    // Zutaten je Gruppe und Schritte als Text – beim Speichern wieder zerlegt.
    var gruppen by remember {
        mutableStateOf(
            roh.zutatenGruppiert.ifEmpty { listOf(RezeptImportDaten.Zutatengruppe("", emptyList())) }
                .map { it.gruppe to it.zutaten.joinToString("\n") }
        )
    }
    var schritte by remember {
        mutableStateOf(
            roh.zubereitung.mapIndexed { index, text ->
                text to roh.zubereitungZutaten.getOrNull(index).orEmpty().joinToString("\n")
            }
        )
    }

    fun gebaut() = RezeptImportDaten.ErkanntesRezept(
        name = name.trim(),
        kategorien = gewaehlt.toList(),
        portionen = portionen.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        zeit = zeit.trim(),
        schwierigkeit = stufe,
        zutatenGruppiert = gruppen
            .map { (gruppe, text) -> RezeptImportDaten.Zutatengruppe(gruppe.trim(), text.zeilen()) }
            .filter { it.zutaten.isNotEmpty() || it.gruppe.isNotEmpty() },
        zubereitung = schritte.map { it.first.trim() }.filter { it.isNotEmpty() },
        zubereitungZutaten = schritte.filter { it.first.isNotBlank() }.map { it.second.zeilen() },
        tipps = tipps.trim()
    )

    val fertig = gebaut()
    val offeneMaengel = buildList {
        if (fertig.name.isEmpty()) add("Der Rezeptname fehlt.")
        if (fertig.kategorien.isEmpty()) add("Es ist keine Kategorie gewählt.")
        if (fertig.zutaten.isEmpty()) add("Es sind keine Zutaten eingetragen.")
        if (fertig.zubereitung.isEmpty()) add("Es sind keine Zubereitungsschritte eingetragen.")
    }

    Karte {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Ergebnis prüfen", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandInk)
            TextButton(onClick = onVerwerfen, enabled = !laeuft) { Text("Verwerfen") }
        }
        ergebnis.quellenhinweis?.let {
            Text(it, fontSize = 13.sp, color = BrandInk.copy(alpha = 0.7f))
        }
        Text(
            "Erkennung: ${ergebnis.eingabeTokens} Tokens hinein, ${ergebnis.ausgabeTokens} heraus.",
            fontSize = 13.sp,
            color = BrandInk.copy(alpha = 0.7f)
        )
    }

    ergebnis.fehler.forEach {
        Spacer(Modifier.height(8.dp))
        Meldung(it, BrandFavorite)
    }
    ergebnis.warnungen.forEach {
        Spacer(Modifier.height(8.dp))
        Meldung(it, BrandWarning)
    }

    Spacer(Modifier.height(16.dp))

    Karte {
        Feld("Name", name) { name = it }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) {
                Feld("Menge", portionen, KeyboardType.Number) { portionen = it }
            }
            Box(Modifier.weight(1f)) {
                Feld("Zeit", zeit) { zeit = it }
            }
        }
        Text(
            "Menge sind Portionen, Stücke oder Gläser – je nach Rezept.",
            fontSize = 12.sp,
            color = BrandInk.copy(alpha = 0.65f)
        )
        Spacer(Modifier.height(12.dp))
        StufenWahl(stufe) { stufe = it }
    }

    Spacer(Modifier.height(16.dp))

    Karte {
        Text("Kategorien", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Text(
            "Danach wird in der App gefiltert. Mehrere sind erlaubt, im Zweifel weniger.",
            fontSize = 13.sp,
            color = BrandInk.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(8.dp))
        // Einfache Liste statt FlowRow, um Abstürze durch Bibliotheksversionen zu vermeiden
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            dynamischeKategorien.chunked(3).forEach { zeile ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    zeile.forEach { kategorie ->
                        val an = kategorie in gewaehlt
                        FilterChip(
                            selected = an,
                            onClick = {
                                gewaehlt = if (an) gewaehlt - kategorie else gewaehlt + kategorie
                            },
                            label = { Text(kategorie, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // Platzhalter für leere Zellen in der Zeile
                    repeat(3 - zeile.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = neueKategorie,
                onValueChange = { neueKategorie = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Neue Kategorie") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            Button(
                onClick = { kategorieHinzufuegen() },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
            ) {
                Text("Hinzufügen")
            }
        }
    }

    Spacer(Modifier.height(16.dp))

    Karte {
        Text("Zutaten", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Text(
            "Eine Zutat je Zeile, mit Menge und Einheit: „500 g Hackfleisch“. Der " +
                "Gruppenname („Für den Teig“) ist freiwillig.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = BrandInk.copy(alpha = 0.7f)
        )
        gruppen.forEachIndexed { index, (gruppe, text) ->
            Spacer(Modifier.height(12.dp))
            Feld("Gruppe (darf leer bleiben)", gruppe) { neu ->
                gruppen = gruppen.toMutableList().also { it[index] = neu to text }
            }
            Spacer(Modifier.height(8.dp))
            Feld("Zutaten", text, mehrzeilig = true) { neu ->
                gruppen = gruppen.toMutableList().also { it[index] = gruppe to neu }
            }
            if (gruppen.size > 1) {
                TextButton(onClick = {
                    gruppen = gruppen.filterIndexed { i, _ -> i != index }
                }) { Text("Gruppe entfernen") }
            }
        }
        TextButton(onClick = { gruppen = gruppen + ("" to "") }) { Text("Gruppe hinzufügen") }
    }

    Spacer(Modifier.height(16.dp))

    Karte {
        Text("Zubereitung", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Text(
            "Unter jedem Schritt stehen die Zutaten, die in diesem Schritt verarbeitet " +
                "werden – der Kochmodus hebt sie dann hervor. Eine je Zeile, genau so " +
                "geschrieben wie oben. Bleibt das Feld leer, schätzt die App selbst.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = BrandInk.copy(alpha = 0.7f)
        )
        schritte.forEachIndexed { index, (text, zutaten) ->
            Spacer(Modifier.height(12.dp))
            Feld("Schritt ${index + 1}", text, mehrzeilig = true) { neu ->
                schritte = schritte.toMutableList().also { it[index] = neu to zutaten }
            }
            Spacer(Modifier.height(4.dp))
            Feld("Zutaten für Schritt ${index + 1}", zutaten, mehrzeilig = true) { neu ->
                schritte = schritte.toMutableList().also { it[index] = text to neu }
            }
            TextButton(onClick = {
                schritte = schritte.filterIndexed { i, _ -> i != index }
            }) { Text("Schritt entfernen") }
        }
        TextButton(onClick = { schritte = schritte + ("" to "") }) { Text("Schritt hinzufügen") }
    }

    Spacer(Modifier.height(16.dp))

    Karte {
        Feld("Tipps", tipps, mehrzeilig = true) { tipps = it }
        Text(
            "Hinweise zum Gelingen oder zur Form. Erscheint in der App unter der Zubereitung.",
            fontSize = 12.sp,
            color = BrandInk.copy(alpha = 0.65f)
        )
    }

    if (bild != null) {
        Spacer(Modifier.height(16.dp))
        Karte {
            Text("Bild", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BrandInk)
            Spacer(Modifier.height(8.dp))
            val vorschau = remember(bild) {
                runCatching { BitmapFactory.decodeByteArray(bild, 0, bild.size) }.getOrNull()
            }
            if (vorschau != null) {
                Image(
                    bitmap = vorschau.asImageBitmap(),
                    beschreibung = "Vorschau des Rezeptbildes"
                )
            }
            TextButton(onClick = onBildEntfernen) { Text("Ohne Bild speichern") }
        }
    }

    Spacer(Modifier.height(20.dp))

    offeneMaengel.forEach {
        Meldung(it, BrandFavorite)
        Spacer(Modifier.height(8.dp))
    }

    Button(
        onClick = { onSpeichern(fertig) },
        enabled = !laeuft && offeneMaengel.isEmpty(),
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
    ) {
        Text(
            if (laeuft) "Wird gespeichert…" else "Rezept speichern",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Zerlegt ein mehrzeiliges Feld in Einträge und wirft Leerzeilen weg. */
private fun String.zeilen(): List<String> =
    split("\n").map { it.trim() }.filter { it.isNotEmpty() }

@Composable
private fun VorschlaegeSichten(
    liste: List<RezeptImportDaten.Vorschlag>,
    onLaden: (RezeptImportDaten.Vorschlag) -> Unit,
    onErledigt: (String) -> Unit,
    onAblehnen: (String) -> Unit
) {
    Text(
        "Vorschläge zum Sichten",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = BrandInk
    )
    Spacer(Modifier.height(8.dp))
    liste.forEach { v ->
        Karte {
            Text(v.name.ifEmpty { "Unbenannt" }, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("von ${v.vorgeschlagenVonName}", fontSize = 13.sp, color = BrandInk.copy(0.7f))
            if (v.adresse.isNotEmpty()) {
                Text(v.adresse, fontSize = 13.sp, color = BrandPrimary)
            }
            if (v.notiz.isNotEmpty()) {
                Text(v.notiz, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { onLaden(v) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("In Formular laden", fontSize = 13.sp)
                }
                TextButton(
                    onClick = { onErledigt(v.id) },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Erledigt", fontSize = 13.sp)
                }
                TextButton(
                    onClick = { onAblehnen(v.id) },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Ablehnen", fontSize = 13.sp, color = BrandFavorite)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun VorschlagSenden(
    name: String, onName: (String) -> Unit,
    adresse: String, onAdresse: (String) -> Unit,
    notiz: String, onNotiz: (String) -> Unit,
    laeuft: Boolean,
    onSenden: () -> Unit
) {
    Karte {
        Text("Rezept vorschlagen", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandInk)
        Text(
            "Du kannst hier Rezepte vorschlagen, die Alex dann sichtet und mit der KI-Erkennung in die Sammlung übernimmt.",
            fontSize = 14.sp, lineHeight = 21.sp, color = BrandInk.copy(0.8f)
        )
        Spacer(Modifier.height(12.dp))
        Feld("Name des Gerichts", name, onWert = onName)
        Spacer(Modifier.height(8.dp))
        Feld("Link zum Rezept", adresse, KeyboardType.Uri, onWert = onAdresse)
        Spacer(Modifier.height(8.dp))
        Feld("Eigener Text oder Notiz", notiz, mehrzeilig = true, onWert = onNotiz)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onSenden,
            enabled = !laeuft && (name.isNotBlank() || adresse.isNotBlank() || notiz.isNotBlank()),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
        ) {
            Text(if (laeuft) "Wird gesendet…" else "Vorschlagen")
        }
    }
}

@Composable
private fun EigeneVorschlagKarte(
    vorschlag: RezeptImportDaten.Vorschlag,
    onZurueckziehen: () -> Unit
) {
    Karte {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(vorschlag.name.ifEmpty { "Unbenannter Vorschlag" }, fontWeight = FontWeight.Bold)
                val statusText = when (vorschlag.status) {
                    "offen" -> "Offen"
                    "erledigt" -> "Übernommen"
                    "abgelehnt" -> "Abgelehnt"
                    else -> vorschlag.status
                }
                val statusColor = when (vorschlag.status) {
                    "erledigt" -> BrandPrimary
                    "abgelehnt" -> BrandFavorite
                    else -> BrandInk.copy(0.6f)
                }
                Text(statusText, color = statusColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            if (vorschlag.status == "offen") {
                TextButton(onClick = onZurueckziehen) {
                    Text("Zurückziehen", color = BrandFavorite, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun Karte(inhalt: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BrandSurface.copy(alpha = 0.95f))
    ) {
        Column(modifier = Modifier.padding(16.dp), content = inhalt)
    }
}

@Composable
private fun Feld(
    beschriftung: String,
    wert: String,
    tastatur: KeyboardType = KeyboardType.Text,
    mehrzeilig: Boolean = false,
    onWert: (String) -> Unit
) {
    OutlinedTextField(
        value = wert,
        onValueChange = onWert,
        label = { Text(beschriftung) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = !mehrzeilig,
        minLines = if (mehrzeilig) 3 else 1,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = tastatur)
    )
}

@Composable
private fun StufenWahl(gewaehlt: String, onWahl: (String) -> Unit) {
    Column {
        Text("Stufe", fontSize = 13.sp, color = BrandInk.copy(alpha = 0.7f))
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stufen.forEach { stufe ->
                FilterChip(
                    selected = stufe == gewaehlt,
                    onClick = { onWahl(stufe) },
                    label = { Text(stufe.ifEmpty { "offen" }) }
                )
            }
        }
    }
}

@Composable
private fun Meldung(text: String, farbe: Color) {
    Surface(
        color = farbe.copy(alpha = 0.1f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text,
            modifier = Modifier.padding(12.dp),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = farbe
        )
    }
}

@Composable
private fun Image(
    bitmap: androidx.compose.ui.graphics.ImageBitmap,
    beschreibung: String
) {
    FoundationImage(
        bitmap = bitmap,
        contentDescription = beschreibung,
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        contentScale = ContentScale.Fit
    )
}
