package de.solvex.bellacucina.screenshots

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import de.solvex.bellacucina.test.R as TestR
import de.solvex.bellacucina.data.FavoritenRepository
import de.solvex.bellacucina.data.Rezept
import de.solvex.bellacucina.data.KochTimerRepository
import de.solvex.bellacucina.data.KochTimerStand
import de.solvex.bellacucina.data.TimerSpeicher
import de.solvex.bellacucina.data.TimerAlarm
import de.solvex.bellacucina.data.lokal.Datenbank
import de.solvex.bellacucina.ui.components.AppHintergrund
import de.solvex.bellacucina.ui.components.BottomNavigationBar
import de.solvex.bellacucina.ui.navigation.Bildschirm
import de.solvex.bellacucina.ui.screens.FavoritenScreen
import de.solvex.bellacucina.ui.screens.KategorieScreen
import de.solvex.bellacucina.ui.screens.KochmodusScreen
import de.solvex.bellacucina.ui.screens.KochTimerScreen
import de.solvex.bellacucina.ui.screens.RezeptKarteScreen
import de.solvex.bellacucina.ui.screens.RezeptListeScreen
import de.solvex.bellacucina.ui.screens.StartScreen
import de.solvex.bellacucina.ui.theme.BellaCucinaTheme
import de.solvex.bellacucina.ui.viewmodels.RecipeDetailViewModel
import de.solvex.bellacucina.ui.viewmodels.KochTimerViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Nimmt die Store-Screenshots auf, die der Gradle-Task `generateScreenshotAssets`
 * anschließend in die APK legt und das Web-Dashboard beim Hochladen übernimmt.
 *
 * Die Bilder entstehen aus den Screen-Composables mit **erfundenen** Rezepten und
 * nicht aus der laufenden App: So braucht der Lauf weder Anmeldung noch Firebase
 * noch einen bestimmten Datenbestand und liefert bei jedem Durchgang dasselbe
 * Bild. Kein echtes Rezept landet in einem Store-Bild.
 *
 * Repositories nutzen ausschließlich eine isolierte Datenbank im Test-Unterordner
 * des App-Caches. Die echte Rezeptdatenbank wird weder gelesen noch verändert.
 *
 * Der Dateiname bestimmt die Reihenfolge im Store. Deshalb die führende Nummer.
 *
 * Aufruf über `gradlew :app:captureStoreScreenshots`; der Task holt die Bilder
 * anschließend vom Gerät nach `docs/screenshots/store/`.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rezeptauswahl() = nimmAuf("01_rezeptauswahl") {
        ImRahmen(Bildschirm.START) {
            StartScreen(
                searchQuery = "",
                onSearchQueryChange = {},
                gefilterteRezepte = emptyList(),
                onRezeptClick = {},
                onAlleSuchergebnisseAnzeigen = {},
                onKategorieStart = {},
                onRezepteEntdecken = {},
                onZufallsRezept = {},
                onRezeptHinzufuegen = {}
            )
        }
    }

    @Test
    fun kategorien() = nimmAuf("02_kategorien") {
        ImRahmen(Bildschirm.KATEGORIEN) {
            KategorieScreen(
                kategorien = listOf(
                    "Pasta", "Aufläufe", "Gebäck", "Fleisch",
                    "Salate", "Suppen", "Mocktails", "Marmelade"
                ),
                listState = rememberLazyListState()
            ) {}
        }
    }

    @Test
    fun rezeptliste() = nimmAuf("03_rezepte") {
        ImRahmen(Bildschirm.REZEPTE) {
            RezeptListeScreen(rezepte = BEISPIELREZEPTE) {}
        }
    }

    @Test
    fun rezeptkarte() = nimmAuf("04_rezeptkarte") {
        val rezept = BEISPIELREZEPTE.first()
        ImRahmen(Bildschirm.REZEPTKARTE) {
            RezeptKarteScreen(
                rezept = rezept,
                onKorbiZutaten = { _, _ -> },
                viewModel = testDetailViewModel(rezept),
                überschrift = null,
                onSwipeLinks = {},
                onSwipeRechts = {},
                onKochmodusStarten = {}
            )
        }
    }

    @Test
    fun kochmodus() = nimmAuf("05_kochmodus") {
        // Der Rahmen blendet seine Navigationsleiste im Kochmodus selbst aus,
        // damit beim Kochen der ganze Bildschirm für den Schritt da ist.
        ImRahmen(Bildschirm.KOCHMODUS) {
            KochmodusScreen(
                rezept = BEISPIELREZEPTE.first(), onBeenden = {},
                timerViewModel = testTimerViewModel()
            )
        }
    }

    @Test
    fun favoriten() = nimmAuf("06_favoriten") {
        ImRahmen(Bildschirm.FAVORITEN) {
            // Bewusst eine andere Auswahl als in der Rezeptliste: zwei fast gleiche
            // Bilder nebeneinander wären im Store verschenkter Platz.
            FavoritenScreen(rezepte = listOf(BEISPIELREZEPTE[0], BEISPIELREZEPTE[2])) {}
        }
    }

    @Test
    fun rezeptdatenbank() = nimmAuf("07_rezeptdatenbank") {
        ImRahmen(Bildschirm.IMPRESSUM) {
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.Text("Rezept-Datenbank", modifier = Modifier.padding(24.dp))
                var mobil by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                de.solvex.bellacucina.ui.screens.DatabaseSection(
                    isSyncing = false, offlineBestand = "3 Rezepte · 3 Bilder offline (1 MB)",
                    mobileBilder = mobil, onMobileBilderChange = { mobil = it }, onSyncClick = {})
            }
        }
    }

    @Test
    fun timerbereich() = nimmAuf("08_timer") {
        ImRahmen(Bildschirm.TIMER) {
            KochTimerScreen(testTimerViewModel(laufend = true), onBeenden = {})
        }
    }

    @Composable
    private fun testTimerViewModel(laufend: Boolean = false): KochTimerViewModel {
        val timer = remember {
            KochTimerRepository(object : TimerSpeicher {
                override fun laden(): KochTimerStand? = null
                override fun speichern(stand: KochTimerStand) = Unit
            }, object : TimerAlarm {
                override fun planen(stand: KochTimerStand) = Unit
                override fun abbrechen() = Unit
                override fun melden(rezeptName: String) = Unit
            }, { 0L }).apply {
                if (laufend) starten(20 * 60, "Zitronenkuchen")
            }
        }
        return androidx.lifecycle.viewmodel.compose.viewModel(factory = KochTimerViewModel.Factory(timer))
    }

    /**
     * Der Rahmen, in dem jeder Bildschirm in der App steckt.
     *
     * `AppHintergrund` stellt Farbe und Blattgrafik, die Navigationsleiste schwebt
     * darüber. Ohne diesen Rahmen stünden die Karten auf weißem Fenstergrund und
     * das Bild sähe aus wie aus einer anderen App.
     */
    @Composable
    private fun ImRahmen(bildschirm: Bildschirm, inhalt: @Composable () -> Unit) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                BottomNavigationBar(
                    aktuellerBildschirm = bildschirm,
                    onNavigate = {},
                    onHomeClick = {}
                )
            }
        ) { abstand ->
            AppHintergrund {
                Box(
                    modifier = Modifier
                        .padding(abstand)
                        .align(Alignment.TopCenter)
                ) { inhalt() }
            }
        }
    }

    /**
     * Datenbank in einem eigenen, leeren Verzeichnis.
     *
     * Der Kontext der App wird nur durchgereicht - `filesDir` zeigt aber in einen
     * Unterordner des Zwischenspeichers. So öffnet der Test **nicht** die echte
     * Rezeptdatenbank des Geräts und verändert sie auch nicht. Der Kontext des
     * Testpakets taugt dafür nicht: er hat kein nutzbares Datenverzeichnis.
     */
    private fun testDatenbank(): Datenbank {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val eigenerOrdner = File(app.cacheDir, "screenshot-daten").apply { mkdirs() }
        val abgeschirmt = object : ContextWrapper(app) {
            override fun getFilesDir(): File = eigenerOrdner
        }
        return Datenbank(abgeschirmt as Context)
    }

    private fun testDetailViewModel(rezept: Rezept): RecipeDetailViewModel {
        val datenbank = testDatenbank()
        return RecipeDetailViewModel(
            favoriten = FavoritenRepository(datenbank),
            rezept = rezept
        )
    }

    private fun nimmAuf(name: String, inhalt: @Composable () -> Unit) {
        val db = testDatenbank()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bilder = de.solvex.bellacucina.data.RezeptBildRepository(db,
            de.solvex.bellacucina.data.BildDownload { url ->
                context.contentResolver.openInputStream(android.net.Uri.parse(url))!!.use { it.readBytes() }
            })
        kotlinx.coroutines.runBlocking {
            val repo = de.solvex.bellacucina.data.RezeptRepository(db, bilder)
            BEISPIELREZEPTE.forEach { repo.speichere(it) }
            bilder.synchronisiere(BEISPIELREZEPTE, BEISPIELREZEPTE.map { it.id }.toSet())
        }
        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                de.solvex.bellacucina.ui.components.LocalRezeptBilder provides bilder
            ) { BellaCucinaTheme { inhalt() } }
        }
        composeRule.waitForIdle()

        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        // WEBP statt PNG: Ein Bildschirm in voller Auflösung wiegt als PNG rund
        // 230 kB und liegt als Asset in jeder ausgelieferten APK. Verlustbehaftet
        // mit Qualität 90 bleiben davon rund 40 Prozent, ohne sichtbaren
        // Unterschied auf einer Store-Seite.
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val ziel = File(ausgabeordner(), name + ".webp")
        ziel.outputStream().use { strom -> bitmap.compress(format, WEBP_QUALITAET, strom) }
    }

    private fun ausgabeordner(): File {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // App-eigener Ordner auf dem geteilten Speicher: Er braucht keine
        // Laufzeitberechtigung und lässt sich mit `adb pull` abholen.
        return File(context.getExternalFilesDir(null), "store-screenshots").apply { mkdirs() }
    }

    private companion object {
        const val WEBP_QUALITAET = 90

        /**
         * Beispielbilder aus den **Test**-Ressourcen, nicht aus dem Netz.
         *
         * Coil versteht `android.resource://`; die Adresse zeigt auf das Testpaket.
         * Damit braucht der Lauf keine Verbindung und liefert immer dasselbe Bild.
         * Die Dateien liegen unter `src/androidTest/res/drawable/` und landen
         * deshalb **nicht** in der ausgelieferten APK.
         *
         * Zuerst stand hier das Kopfbanner der App als Platzhalter - dann zeigte
         * jede Rezeptkarte im Store dasselbe Besteck-Logo statt eines Gerichts.
         */
        private const val TESTPAKET = "de.solvex.bellacucina.test"

        private fun bild(res: Int) = "android.resource://$TESTPAKET/$res"

        val BILD_PASTA = bild(TestR.drawable.beispiel_pasta)
        val BILD_AUFLAUF = bild(TestR.drawable.beispiel_auflauf)
        val BILD_KUCHEN = bild(TestR.drawable.beispiel_kuchen)
        val BILD_GETRAENK = bild(TestR.drawable.beispiel_getraenk)

        val BEISPIELREZEPTE = listOf(
            Rezept(
                id = 1,
                name = "Pasta al Pomodoro",
                kategorien = listOf("Pasta"),
                portionen = 4,
                zeit = "30 Min.",
                schwierigkeit = "Einfach",
                zutaten = listOf(
                    "500 g Spaghetti",
                    "800 g Geschälte Tomaten",
                    "3 Knoblauchzehen",
                    "4 EL Olivenöl",
                    "1 Bund Basilikum",
                    "Salz und Pfeffer"
                ),
                zubereitung = listOf(
                    "Den Knoblauch fein hacken und im Olivenöl bei mittlerer Hitze glasig " +
                        "dünsten - er darf keine Farbe nehmen, sonst wird die Sauce bitter. " +
                        "Sobald der Duft aufsteigt, ist der richtige Zeitpunkt für die Tomaten.",
                    "Die geschälten Tomaten zugeben und 20 Minuten einkochen lassen.",
                    "Die Spaghetti in reichlich Salzwasser bissfest garen.",
                    "Nudeln mit der Sauce mischen und mit Basilikum servieren."
                ),
                zubereitungZutaten = listOf(
                    listOf("3 Knoblauchzehen", "4 EL Olivenöl"),
                    listOf("800 g Geschälte Tomaten", "Salz und Pfeffer"),
                    listOf("500 g Spaghetti"),
                    listOf("1 Bund Basilikum")
                ),
                tipps = "Wer es schärfer mag, gibt eine getrocknete Chili in das Öl.",
                imageUrl = BILD_PASTA
            ),
            Rezept(
                id = 2,
                name = "Ofengemüse mit Feta",
                kategorien = listOf("Aufläufe"),
                portionen = 3,
                zeit = "45 Min.",
                schwierigkeit = "Einfach",
                zutaten = listOf("600 g Kartoffeln", "2 Zucchini", "200 g Feta", "2 EL Olivenöl"),
                zubereitung = listOf(
                    "Das Gemüse würfeln und mit dem Olivenöl mischen.",
                    "45 Minuten backen, den Feta in den letzten 10 Minuten zugeben."
                ),
                zubereitungZutaten = listOf(
                    listOf("600 g Kartoffeln", "2 Zucchini", "2 EL Olivenöl"),
                    listOf("200 g Feta")
                ),
                tipps = "",
                imageUrl = BILD_AUFLAUF
            ),
            Rezept(
                id = 3,
                name = "Zitronenkuchen vom Blech",
                kategorien = listOf("Gebäck"),
                portionen = 12,
                zeit = "1 Std.",
                schwierigkeit = "Mittel",
                zutaten = listOf("300 g Mehl", "250 g Butter", "4 Eier", "2 Zitronen"),
                zubereitung = listOf(
                    "Butter und Zucker schaumig rühren, die Eier einzeln zugeben.",
                    "Mit dem Saft der Zitronen 50 Minuten backen."
                ),
                zubereitungZutaten = listOf(
                    listOf("250 g Butter", "4 Eier"),
                    listOf("2 Zitronen")
                ),
                tipps = "",
                imageUrl = BILD_KUCHEN
            ),
            Rezept(
                id = 4,
                name = "Pfannkuchen mit Puderzucker",
                kategorien = listOf("Gebäck"),
                portionen = 8,
                zeit = "2 Std.",
                schwierigkeit = "Mittel",
                zutaten = listOf("500 g Mehl", "1 Würfel Hefe", "250 ml Milch", "80 g Zucker"),
                zubereitung = listOf(
                    "Aus Mehl, Hefe, Milch und Zucker einen Hefeteig kneten und gehen lassen.",
                    "Kugeln formen, ausbacken und mit Puderzucker bestäuben."
                ),
                zubereitungZutaten = listOf(
                    listOf("500 g Mehl", "1 Würfel Hefe", "250 ml Milch", "80 g Zucker"),
                    emptyList()
                ),
                tipps = "",
                imageUrl = BILD_GETRAENK
            )
        )
    }
}
