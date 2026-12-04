package de.solvex.plansync.screenshots

import android.graphics.Bitmap
import android.os.Build
import android.app.UiAutomation
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import de.solvex.plansync.ui.components.WorkTimeSettings
import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.ui.screens.main.MainCalendarRail
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.solvex.plansync.ui.components.AddShiftDialog
import de.solvex.plansync.data.PlanSyncCompany
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.ui.screens.MainSubScreen
import de.solvex.plansync.ui.screens.ViewMode
import de.solvex.plansync.ui.screens.main.DashboardContent
import de.solvex.plansync.ui.screens.main.MainBottomBar
import de.solvex.plansync.ui.screens.main.MainTopBar
import de.solvex.plansync.ui.screens.main.SettingsPage
import de.solvex.plansync.ui.screens.main.WorkTimePage
import de.solvex.plansync.ui.theme.PlanSyncTheme
import de.solvex.plansync.ui.theme.ThemeCyan
import de.solvex.plansync.domain.AdditionalShiftSummary
import de.solvex.plansync.ui.viewmodel.SyncCodeState
import de.solvex.plansync.ui.viewmodel.SyncConnectionState
import de.solvex.plansync.domain.VacationSummary
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * Nimmt die Store-Screenshots auf, die der Gradle-Task `generateScreenshotAssets`
 * anschließend in die APK legt und das Web-Dashboard beim Hochladen übernimmt.
 *
 * Die Bilder entstehen bewusst aus den Screen-Composables mit **erfundenen**
 * Daten und nicht aus der laufenden App: So braucht der Lauf weder Anmeldung
 * noch Firebase noch einen bestimmten Datenbestand. Echte Dienstpläne dürfen
 * hier nicht auftauchen.
 *
 * Der Dateiname bestimmt die Reihenfolge im Store, daher die führende Nummer.
 *
 * Aufruf über `.\gradlew.bat :app:captureStoreScreenshots`; der Task holt die
 * Bilder anschließend vom Emulator nach `docs/screenshots/store/`.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {

    @get:Rule(order = 0)
    val orientation = object : TestWatcher() {
        override fun starting(description: Description) {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            automation.setRotation(if (description.methodName == "monatQuerformat") UiAutomation.ROTATION_FREEZE_90 else UiAutomation.ROTATION_FREEZE_0)
            automation.waitForIdle(1000, 5000)
        }
        override fun finished(description: Description) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        }
    }

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    @Test
    fun monat() = capture("07_monat") {
        InPlanSyncFrame(MainSubScreen.DASHBOARD, logo = true) { Dashboard(ViewMode.MONTH) }
    }

    @Test
    fun monatQuerformat() = capture("08_monat_querformat", darkTheme = true, landscape = true) {
        InPlanSyncFrame(MainSubScreen.DASHBOARD, month = true, logo = true) { Dashboard(ViewMode.MONTH) }
    }

    @Test
    fun dienstplan() = capture("01_dienstplan") {
        InPlanSyncFrame(MainSubScreen.DASHBOARD) {
            Dashboard(ViewMode.DAY)
        }
    }

    @Test
    fun woche() = capture("02_woche") {
        InPlanSyncFrame(MainSubScreen.DASHBOARD, shared = true) {
            Dashboard(ViewMode.WEEK)
        }
    }

    @Test
    fun arbeitszeit() = capture("03_arbeitszeit") {
        InPlanSyncFrame(MainSubScreen.WORKTIME) {
            WorkTimePage(
                currentMonth = YearMonth.from(HEUTE),
                workedHoursSoFar = 118.5,
                totalHours = 164.0,
                targetHours = 160.0,
                weeklyHours = 40.0,
                workingDays = 5,
                vacationSummary = BEISPIEL_URLAUB,
                company = PlanSyncCompany.BO_SERVICE,
                additionalShiftSummary = AdditionalShiftSummary(
                    count = 2,
                    hours = 9.5,
                    yearMonth = YearMonth.from(HEUTE)
                ),
                onExportPdf = {}
            )
        }
    }

    @Test
    fun einstellungen() = capture("04_einstellungen") {
        InPlanSyncFrame(MainSubScreen.SETTINGS) {
            SettingsPage(
                syncConnectionState=SyncConnectionState.LIVE,isWearLinked=false,currentThemeName="cyan",isDarkMode=false,
                syncCode="BEISPIEL",syncCodeState=SyncCodeState.ACTIVE,isSyncCodeVisible=false,wearPairingCode=null,syncGroupId="beispiel-gruppe",
                initialName=ICH,initialWeeklyHours=30.0,initialWorkingDays=5,initialState="Berlin",initialCompany="Musterteam",
                initialVacationAnnual=30.0,initialVacationCarryover=0.0,initialVacationTakenBefore=0.0,vacationSummary=BEISPIEL_URLAUB,
                onThemeSelected={},onDarkModeChanged={},onOpenWeb={},onOpenImpressum={},onOpenDatenschutz={},onShowSyncCode={},
                onRefreshSyncCode={},onCreateWearPairingCode={},onUnlinkPartner={},onUnlinkWear={},onShareCode={},onLinkPartner={},
                onSaveProfile={_,_,_,_,_,_,_,_,_,_ -> })
        }
    }

    @Test
    fun flexibleFirma() = capture("05_flexible_firma", dialog = true) {
        InPlanSyncFrame(MainSubScreen.DASHBOARD) { Dashboard(ViewMode.DAY) }
        AddShiftDialog(
            initialShift = Shift(company = "Musterteam", type = ShiftType.CUSTOM, customLabel = "Werkstatt", startTimeEpoch = HEUTE.atTime(8, 0).atZone(ZoneId.systemDefault()).toEpochSecond(), endTimeEpoch = HEUTE.atTime(17, 0).atZone(ZoneId.systemDefault()).toEpochSecond()),
            userCompany = "Musterteam",
            availableShifts = listOf(ShiftType.CUSTOM, ShiftType.VACATION, ShiftType.SICK, ShiftType.FREE, ShiftType.SCHOOL),
            onDismiss = {}, onConfirm = {}
        )
    }

    @Test
    fun boSchichten() = capture("06_bo_schichten", darkTheme = true, dialog = true) {
        InPlanSyncFrame(MainSubScreen.DASHBOARD) { Dashboard(ViewMode.DAY) }
        AddShiftDialog(
            initialShift = Shift(company = PlanSyncCompany.BO_SERVICE, type = ShiftType.MORNING_4, startTimeEpoch = HEUTE.atTime(6, 0).atZone(ZoneId.systemDefault()).toEpochSecond(), endTimeEpoch = HEUTE.atTime(14, 30).atZone(ZoneId.systemDefault()).toEpochSecond()),
            userCompany = PlanSyncCompany.BO_SERVICE,
            availableShifts = listOf(ShiftType.MORNING_4, ShiftType.MORNING_3, ShiftType.MORNING, ShiftType.MORNING_2, ShiftType.MIDDLE, ShiftType.MIDDLE_2, ShiftType.LATE, ShiftType.LATE_2, ShiftType.LATE_3, ShiftType.EMERGENCY, ShiftType.FREE, ShiftType.VACATION, ShiftType.SICK, ShiftType.CUSTOM),
            onDismiss = {}, onConfirm = {}
        )
    }

    @Composable
    private fun Dashboard(mode: ViewMode) {
        // Dieselben Pager-Startwerte wie in der App: Seite 5000 zeigt den
        // heutigen Tag beziehungsweise die laufende Woche.
        val pager = rememberPagerState(initialPage = 5000) { 10000 }
        val weekPager = rememberPagerState(initialPage = 5000) { 10000 }
        DashboardContent(
            shifts = BEISPIEL_SCHICHTEN,
            name = ICH,
            company = PlanSyncCompany.BO_SERVICE,
            mode = mode,
            onModeChange = {},
            pager = pager,
            weekPager = weekPager,
            start = HEUTE.minusDays(5000),
            startMon = HEUTE.minusDays((HEUTE.dayOfWeek.value - 1).toLong()),
            holidays = emptyMap(),
            currentUserId = MEINE_KENNUNG,
            sync = SyncConnectionState.LIVE,
            gid = "beispiel-gruppe",
            compact = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < 520.dp,
            onShift = {},
            onAddClick = {}
        )
    }

    /**
     * In der App liegt jeder Bereich in einem Scaffold, das Kopfzeile und
     * Navigationsleiste stellt. Ohne diesen Rahmen stünden die Karten auf
     * leerem Fenstergrund und das Bild sähe aus wie ein Bruchstück.
     */
    @Composable
    private fun InPlanSyncFrame(sub: MainSubScreen, month: Boolean = false, shared: Boolean = false, logo: Boolean = false, content: @Composable () -> Unit) {
        val compact = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < 520.dp
        val resources = androidx.compose.ui.platform.LocalResources.current
        val image = androidx.compose.runtime.remember(logo) { if (logo) de.solvex.plansync.data.CompanyLogoImage.crop(android.graphics.BitmapFactory.decodeResource(resources, de.solvex.plansync.R.drawable.logo_bo)) else "" }
        androidx.compose.runtime.CompositionLocalProvider(de.solvex.plansync.ui.components.LocalCompanyLogos provides mapOf(PlanSyncCompany.BO_SERVICE to image)) {
        Scaffold(
            topBar = { if (!(month && compact)) MainTopBar(theme = "cyan", sub = sub, onLogout = {}, onBack = {}) },
            bottomBar = { if (!(month && compact)) MainBottomBar(sub = sub, onSubScreenChange = {}, onTodayClick = {}, shared = shared) }
        ) { innenabstand ->
            Row(Modifier.padding(innenabstand)) {
                if (month && compact) MainCalendarRail({}, {}, {})
                Box(Modifier.weight(1f)) { content() }
            }
        }
        }
    }

    /**
     * @param oeffne Beschriftung eines Abschnitts, der vor der Aufnahme
     *   aufgeklappt wird. Zugeklappte Akkordeons zeigen im Store nichts als
     *   eine Liste von Überschriften.
     */
    private fun capture(name: String, oeffne: String? = null, oeffneDanach: String? = null, darkTheme: Boolean = false, dialog: Boolean = false, landscape: Boolean = false, content: @Composable () -> Unit) {
        var orientationReady = false
        composeRule.setContent {
            val size = LocalWindowInfo.current.containerSize
            orientationReady = if (landscape) size.width > size.height else size.height > size.width
            PlanSyncTheme(darkTheme = darkTheme, primaryColor = ThemeCyan) { content() }
        }
        // Beim Wechsel vom Launcher zur Test-Activity kann Android die frühere
        // Rotation wiederherstellen. Erst am gestarteten Fenster festlegen.
        InstrumentationRegistry.getInstrumentation().uiAutomation.setRotation(
            if (landscape) UiAutomation.ROTATION_FREEZE_90 else UiAutomation.ROTATION_FREEZE_0
        )
        composeRule.waitUntil(10000) { orientationReady }
        composeRule.waitForIdle()

        if (oeffne != null) {
            composeRule.onNodeWithText(oeffne).performClick()
            composeRule.waitForIdle()
        }

        if (oeffneDanach != null) {
            composeRule.onNodeWithText(oeffneDanach).performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText(oeffneDanach).performScrollTo()
        }

        // Die Einblendung des Android-Dialogfensters läuft außerhalb der Compose-Testuhr.
        // Erst nach ruhiger Fensteroberfläche aufnehmen, damit kein halbtransparentes Zwischenbild entsteht.
        if (dialog) InstrumentationRegistry.getInstrumentation().uiAutomation.waitForIdle(1000, 5000)
        val bitmap = if (dialog) InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() else composeRule.onRoot().captureToImage().asAndroidBitmap()
        // WEBP statt PNG: Ein Bildschirm wiegt als PNG rund 230 kB und liegt als
        // Asset in jeder ausgelieferten APK. Verlustbehaftet mit Qualität 90
        // bleiben davon rund 40 Prozent, ohne sichtbaren Unterschied.
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val target = File(outputDirectory(), name + ".webp")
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
        const val WEBP_QUALITY = 90

        const val ICH = "Alex"
        const val PARTNER = "Yves"
        const val MEINE_KENNUNG = "beispiel-ich"
        const val PARTNER_KENNUNG = "beispiel-partner"

        val HEUTE: LocalDate = LocalDate.now()

        val BEISPIEL_URLAUB = VacationSummary(
            annual = 30.0,
            carryover = 4.0,
            maxTakenBeforePlanSync = 20.0,
            plannedVacationDays = 15.0,
            remaining = 13.0,
            takenBeforePlanSync = 6.0,
            totalAvailable = 34.0,
            used = 21.0,
            year = HEUTE.year
        )

        /**
         * Eine erfundene Woche: eigene Spätschichten, beim Partner Frühdienst,
         * dazu ein freier Tag, ein Notdienst und ein Home-Office-Tag.
         *
         * Der freie Tag liegt bewusst nie auf heute: Die Tagesansicht zeigt
         * immer den heutigen Tag, und ein leeres Bild wäre als Store-Screenshot
         * wertlos. Notdienst und Home Office liegen dagegen genau auf heute,
         * damit die Tageskarten ihre Merkmale zeigen.
         */
        val BEISPIEL_SCHICHTEN: List<Shift> = buildList {
            val wochenstart = HEUTE.withDayOfMonth(1)
            val sonntag = wochenstart.plusDays(6)
            val freierTag = if (HEUTE == sonntag) wochenstart.plusDays(5) else sonntag
            (0 until HEUTE.lengthOfMonth()).forEach { versatz ->
                val tag = wochenstart.plusDays(versatz.toLong())
                val frei = tag == freierTag || (tag != HEUTE && tag.dayOfWeek.value == 7)
                add(
                    schicht(
                        kennung = "ich-" + versatz,
                        besitzer = MEINE_KENNUNG,
                        anzeigename = ICH,
                        tag = tag,
                        art = if (frei) ShiftType.FREE else ShiftType.LATE,
                        von = LocalTime.of(11, 30),
                        bis = LocalTime.of(20, 0),
                        notdienst = tag == HEUTE
                    )
                )
                add(
                    schicht(
                        kennung = "partner-" + versatz,
                        besitzer = PARTNER_KENNUNG,
                        anzeigename = PARTNER,
                        tag = tag,
                        art = if (frei) ShiftType.FREE else ShiftType.MORNING_2,
                        von = LocalTime.of(8, 0),
                        bis = LocalTime.of(16, 30),
                        homeOffice = tag == HEUTE
                    )
                )
            }
        }

        private fun schicht(
            kennung: String,
            besitzer: String,
            anzeigename: String,
            tag: LocalDate,
            art: ShiftType,
            von: LocalTime,
            bis: LocalTime,
            notdienst: Boolean = false,
            homeOffice: Boolean = false
        ): Shift {
            val zone = ZoneId.systemDefault()
            val frei = art == ShiftType.FREE
            val beginn = if (frei) tag.atStartOfDay() else tag.atTime(von)
            val ende = if (frei) tag.atStartOfDay() else tag.atTime(bis)
            return Shift(
                id = kennung,
                userId = besitzer,
                userName = anzeigename,
                company = PlanSyncCompany.BO_SERVICE,
                syncGroupId = "beispiel-gruppe",
                type = art,
                startTimeEpoch = beginn.atZone(zone).toEpochSecond(),
                endTimeEpoch = ende.atZone(zone).toEpochSecond(),
                emergencyDuty = notdienst && !frei,
                isHomeOffice = homeOffice && !frei
            )
        }
    }
}
