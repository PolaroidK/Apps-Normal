package de.solvex.store.screenshots

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.repository.DownloadStatus
import de.solvex.store.ui.admin.AdminUserManagementScreen
import de.solvex.store.ui.admin.AdminViewModel
import de.solvex.store.ui.detail.AppDetailScreen
import de.solvex.store.ui.main.MainScreen
import de.solvex.store.ui.navigation.MainDestination
import de.solvex.store.ui.settings.SettingsScreen
import de.solvex.store.ui.store.StoreScreen
import de.solvex.store.ui.store.StoreViewModel
import de.solvex.store.ui.theme.SolvexTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Nimmt die Store-Screenshots auf, die der Gradle-Task `generateScreenshotAssets`
 * anschließend in die APK legt und das Web-Dashboard beim Hochladen übernimmt.
 *
 * Die Bilder entstehen bewusst aus den zustandsfreien Screen-Composables mit
 * erfundenen Daten und nicht aus der laufenden App: So braucht der Lauf weder
 * Anmeldung noch Firebase noch einen bestimmten Datenbestand und liefert bei
 * jedem Durchgang dasselbe Bild.
 *
 * Der Dateiname bestimmt die Reihenfolge im Store. Deshalb die führende Nummer.
 *
 * Aufruf über `.\gradlew.bat :app:captureStoreScreenshots`; der Task holt die
 * Bilder anschließend vom Gerät nach `docs/screenshots/store/`.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun uebersicht() = capture("01_uebersicht") {
        // In der App liegt jeder Bereich in MainScreen; dort kommen Hintergrund
        // und schwebende Bottom-Bar her. Ohne diesen Rahmen zeigte der
        // Screenshot dunkle Karten auf hellem Fenstergrund.
        InMainFrame(MainDestination.Store) {
        StoreScreen(
            destination = MainDestination.Store,
            uiState = StoreViewModel.StoreUiState.Success(
                SAMPLE_APPS.map { app ->
                    StoreViewModel.AppWithUpdateStatus(
                        app = app,
                        isInstalled = app.packageName == "de.solvex.zeitblick",
                        hasUpdate = false
                    )
                }
            ),
            downloadStatuses = emptyMap(),
            isRefreshing = false,
            greetingName = "Alex",
            onRefresh = {},
            onAppClick = {},
            onInstallClick = {}
        )
        }
    }

    @Test
    fun detail() = capture("02_detail") {
        InMainFrame(MainDestination.AppDetail("sample")) {
        AppDetailScreen(
            app = SAMPLE_APPS.first(),
            downloadStatus = DownloadStatus.Idle,
            isInstalled = false,
            hasUpdate = false,
            onBackClick = {},
            onInstallClick = {}
        )
        }
    }

    @Test
    fun einstellungen() = capture("03_einstellungen") {
        InMainFrame(MainDestination.Settings) {
            SettingsScreen(
                userEmail = "name@example.invalid",
                greetingName = "Alex",
                isAdmin = true,
                onLogoutClick = {}
            )
        }
    }

    @Test
    fun updates() = capture("04_updates") {
        InMainFrame(MainDestination.Updates) {
            StoreScreen(MainDestination.Updates,
                StoreViewModel.StoreUiState.Success(SAMPLE_APPS.take(2).map { StoreViewModel.AppWithUpdateStatus(it, true, true) }),
                emptyMap(), false, greetingName = "Alex", onRefresh = {}, onAppClick = {}, onInstallClick = {})
        }
    }

    @Test
    fun installiertHell() = capture("05_meine_apps_hell", dark = false) {
        InMainFrame(MainDestination.Installed) {
            StoreScreen(MainDestination.Installed,
                StoreViewModel.StoreUiState.Success(SAMPLE_APPS.map { StoreViewModel.AppWithUpdateStatus(it, true, false) }),
                emptyMap(), false, greetingName = "Alex", onRefresh = {}, onAppClick = {}, onInstallClick = {})
        }
    }

    @Test
    fun updatesGrosseSchrift() = capture("06_updates_grosse_schrift") {
        val density = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, 1.3f)
        ) {
            InMainFrame(MainDestination.Updates) {
                StoreScreen(MainDestination.Updates,
                    StoreViewModel.StoreUiState.Success(SAMPLE_APPS.take(2).map { StoreViewModel.AppWithUpdateStatus(it, true, true) }),
                    emptyMap(), false, greetingName = "Alex", onRefresh = {}, onAppClick = {}, onInstallClick = {})
            }
        }
    }

    @Test
    fun uhrApps() = capture("07_uhr_apps") {
        val apps = listOf(
            StoreViewModel.AppWithUpdateStatus(
                app = AppModel(
                    id = "zeitblick-watch", appName = "Zeitblick für die Uhr",
                    packageName = "example.zeitblick.watch", wearVersion = "2.1",
                    wearApkUrl = "https://example.invalid/zeitblick-watch.apk",
                    description = "Timer direkt am Handgelenk starten."
                ),
                isInstalled = false, hasUpdate = false, isWatchInstalled = true,
                hasWatchUpdate = true, isWatchOnlyApp = true
            ),
            StoreViewModel.AppWithUpdateStatus(
                app = AppModel(
                    id = "notizraum-watch", appName = "Notizraum",
                    packageName = "example.notizraum.watch", wearVersion = "1.2",
                    wearApkUrl = "https://example.invalid/notizraum-watch.apk",
                    description = "Kurze Notizen am Handgelenk ansehen."
                ),
                isInstalled = false, hasUpdate = false, isWatchOnlyApp = true
            )
        )
        InMainFrame(MainDestination.WatchApps, hasWatch = true) {
            StoreScreen(
                destination = MainDestination.WatchApps,
                uiState = StoreViewModel.StoreUiState.Success(apps),
                downloadStatuses = emptyMap(),
                isRefreshing = false,
                hasWatch = true,
                watchStatus = StoreViewModel.WatchStatus.Ready,
                greetingName = "Alex",
                onRefresh = {},
                onAppClick = {},
                onInstallClick = {}
            )
        }
    }

    @Test
    fun kontoAnlegen() = capture("08_konto_anlegen", dark = false) {
        InMainFrame(MainDestination.Admin) {
            AdminUserManagementScreen(
                uiState = AdminViewModel.AdminUiState.Idle,
                onCreateUser = { _, _, _, _ -> },
                onResetState = {}
            )
        }
    }

    @Composable
    private fun InMainFrame(destination: MainDestination, hasWatch: Boolean = false, content: @Composable () -> Unit) {
        MainScreen(
            currentDestination = destination,
            isAdmin = false,
            onNavigate = {},
            hasWatch = hasWatch,
            content = content
        )
    }

    private fun capture(name: String, dark: Boolean = USE_DARK_THEME, content: @Composable () -> Unit) {
        composeRule.setContent {
            SolvexTheme(darkTheme = dark) { content() }
        }
        composeRule.waitForIdle()

        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        // WEBP statt PNG: Ein Bildschirm in voller Auflösung wiegt als PNG rund
        // 230 kB und liegt als Asset in jeder ausgelieferten APK. Verlustbehaftet
        // mit Qualität 90 bleiben davon rund 40 Prozent, ohne sichtbaren
        // Unterschied auf einer Store-Seite.
        val format = Bitmap.CompressFormat.WEBP_LOSSY
        val target = File(outputDirectory(), "$name.webp")
        target.outputStream().use { stream ->
            bitmap.compress(format, WEBP_QUALITY, stream)
        }
    }

    private fun outputDirectory(): File {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // App-eigener Ordner auf dem geteilten Speicher: Er braucht keine
        // Laufzeitberechtigung und lässt sich mit `adb pull` abholen.
        return File(context.getExternalFilesDir(null), "store-screenshots").apply { mkdirs() }
    }

    private companion object {
        /** Der Store zeigt Solvex dunkel; eine Umstellung ist diese eine Zeile. */
        const val USE_DARK_THEME = true

        const val WEBP_QUALITY = 90

        val SAMPLE_APPS = listOf(
            AppModel(
                appName = "Notizraum",
                packageName = "example.notizraum",
                version = de.solvex.store.BuildConfig.VERSION_NAME,
                versionCode = de.solvex.store.BuildConfig.VERSION_CODE.toLong(),
                // Ohne apkUrl hält der Detailschirm den Eintrag für eine reine
                // Watch-App und zeigt statt "Installieren" nur den Uhr-Knopf.
                apkUrl = "https://example.invalid/notizraum.apk",
                description = "Notizen und Ideen an einem Ort sammeln, nach Themen ordnen "
                    + "und unterwegs schnell wiederfinden.",
                changelog = "24.11.2026 · Version 2.5 (Build 31)\nVerbesserte Suche und übersichtlichere Themenordner.",
                releaseChannel = "Stabil",
                category = "System",
                supportedDevices = listOf("Smartphone", "Tablet"),
                averageRating = 4.6,
                ratingCount = 12
            ),
            AppModel(
                appName = "Zeitblick",
                packageName = "de.solvex.zeitblick",
                version = "2.3",
                versionCode = 9,
                apkUrl = "https://example.invalid/app.apk",
                description = "Arbeitszeiten erfassen, Schichten planen und Überstunden im Blick behalten.",
                releaseChannel = "Stabil",
                category = "Produktivität",
                supportedDevices = listOf("Smartphone"),
                averageRating = 4.2,
                ratingCount = 7
            ),
            AppModel(
                appName = "Avendo",
                packageName = "de.solvex.avendo",
                version = "1.1",
                versionCode = 4,
                apkUrl = "https://example.invalid/app.apk",
                description = "Aufgaben und Termine an einem Ort, ohne Konto und ohne Werbung.",
                releaseChannel = "Stabil",
                category = "Produktivität",
                supportedDevices = listOf("Smartphone"),
                averageRating = 4.8,
                ratingCount = 5
            )
        )
    }
}
