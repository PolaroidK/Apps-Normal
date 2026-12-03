package de.solvex.plansync.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import de.solvex.plansync.ui.theme.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.solvex.plansync.BuildConfig
import de.solvex.plansync.ui.viewmodel.SyncCodeState
import de.solvex.plansync.ui.viewmodel.SyncConnectionState
import de.solvex.plansync.domain.VacationSummary
import de.solvex.plansync.privacy.PrivacyScreen

@Composable
fun SettingsPage(
    syncConnectionState: SyncConnectionState,
    isWearLinked: Boolean,
    currentThemeName: String,
    isDarkMode: Boolean?,
    syncCode: String,
    syncCodeState: SyncCodeState,
    isSyncCodeVisible: Boolean,
    wearPairingCode: String?,
    syncGroupId: String?,
    initialName: String,
    initialWeeklyHours: Double,
    initialWorkingDays: Int,
    initialState: String,
    initialCompany: String,
    initialVacationAnnual: Double,
    initialVacationCarryover: Double,
    initialVacationTakenBefore: Double,
    vacationSummary: VacationSummary,
    onThemeSelected: (String) -> Unit,
    onDarkModeChanged: (Boolean?) -> Unit,
    onOpenWeb: () -> Unit,
    onOpenImpressum: () -> Unit,
    onOpenDatenschutz: () -> Unit,
    onShowSyncCode: () -> Unit,
    onRefreshSyncCode: () -> Unit,
    onCreateWearPairingCode: () -> Unit,
    onUnlinkPartner: () -> Unit,
    onUnlinkWear: () -> Unit,
    onShareCode: () -> Unit,
    onLinkPartner: (String) -> Unit,
    workTimeRules: List<de.solvex.plansync.data.WorkTimeRule> = emptyList(),
    companyLogo: String = "",
    onSaveProfile: (String, Double, Int, String, String, Double, Double, Double, de.solvex.plansync.data.WorkTimeRule?, String) -> Unit
) {
    var page by rememberSaveable { mutableStateOf(SettingsDestination.HOME) }
    var unlinkConfirmArmed by remember(page) { mutableStateOf(false) }
    var unlinkWearConfirmArmed by remember(page) { mutableStateOf(false) }
    BackHandler(enabled = page != SettingsDestination.HOME) {
        page = if (page == SettingsDestination.PRIVACY || page == SettingsDestination.CHANGES) SettingsDestination.ABOUT else SettingsDestination.HOME
    }
    if (page == SettingsDestination.PRIVACY) {
        PrivacyScreen(onBack = { page = SettingsDestination.ABOUT })
        return
    }
    val colors = MaterialTheme.colorScheme
    val baseline = de.solvex.plansync.data.WorkTimeRule(company = initialCompany, weeklyHours = initialWeeklyHours,
        workingDays = (1..initialWorkingDays.coerceIn(1, 7)).toList(), state = initialState)
    val currentRule = de.solvex.plansync.data.WorkTimeRule.resolve(workTimeRules, java.time.LocalDate.now(), baseline)
    val workSummary = if (de.solvex.plansync.data.PlanSyncCompany.isFlexible(initialCompany) && currentRule.mode == "MONTHLY")
        "${java.text.NumberFormat.getNumberInstance(java.util.Locale.GERMAN).format(currentRule.monthlyHours)} Std./Monat · Urlaub" else "${java.text.NumberFormat.getNumberInstance(java.util.Locale.GERMAN).format(currentRule.weeklyHours)} Std./Woche · Urlaub"
    val modeLabel = when (isDarkMode) { true -> "Dunkel"; false -> "Hell"; null -> "Wie System" }
    key(page) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (page != SettingsDestination.HOME) {
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(page.title, Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 48.dp),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton(onClick = { page = if (page == SettingsDestination.CHANGES) SettingsDestination.ABOUT else SettingsDestination.HOME },
                        modifier = Modifier.align(Alignment.CenterStart)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück zu Einstellungen")
                    }
                }
            }
            when (page) {
                SettingsDestination.HOME -> {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = CircleShape, color = colors.primaryContainer, modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Person, null, tint = colors.onPrimaryContainer) }
                        }
                        Column {
                            Text(initialName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(initialCompany, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                    SettingsGroup {
                        SettingsLink("Profil", "Name und Unternehmen", Icons.Default.Person) { page = SettingsDestination.PROFILE }
                        SettingsLink("Arbeitsmodell", workSummary, Icons.Default.Schedule) { page = SettingsDestination.WORK }
                        SettingsLink("Darstellung", "${settingsThemes.firstOrNull { it.first == currentThemeName }?.second ?: currentThemeName} · $modeLabel", Icons.Default.Palette) { page = SettingsDestination.APPEARANCE }
                    }
                    SettingsGroup {
                        SettingsLink("Partner & Synchronisierung", if (syncGroupId.isNullOrBlank()) "Nicht verbunden" else syncConnectionState.label, Icons.Default.PeopleOutline) { page = SettingsDestination.PARTNER }
                        SettingsLink("Smartwatch", if (isWearLinked) "Gekoppelt" else "Nicht gekoppelt", Icons.Default.Watch) { page = SettingsDestination.WATCH }
                    }
                    Text("Hilfe & Informationen", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    SettingsGroup {
                        SettingsLink("Hilfe", "Antworten auf häufige Fragen", Icons.AutoMirrored.Filled.HelpOutline) { page = SettingsDestination.HELP }
                        SettingsLink("Über PlanSync", "Version ${BuildConfig.VERSION_NAME} · Rechtliches", Icons.Default.Info) { page = SettingsDestination.ABOUT }
                    }
                }
                SettingsDestination.PROFILE, SettingsDestination.WORK -> {

            ProfilePageContent(
                initialName = initialName,
                initialWeeklyHours = initialWeeklyHours,
                initialWorkingDays = initialWorkingDays,
                initialState = initialState,
                initialCompany = initialCompany,
                initialVacationAnnual = initialVacationAnnual,
                initialVacationCarryover = initialVacationCarryover,
                initialVacationTakenBefore = initialVacationTakenBefore,
                vacationSummary = vacationSummary,
                workTimeRules = workTimeRules,
                initialLogo = companyLogo,
                section = if (page == SettingsDestination.PROFILE) ProfileSection.PROFILE else ProfileSection.WORK,
                onSave = onSaveProfile
            )

                }
                SettingsDestination.APPEARANCE -> {
                    Text("Farbschema", style = MaterialTheme.typography.titleSmall)
                    settingsThemes.forEach { (id, label, color) ->
                        Surface(shape = RoundedCornerShape(14.dp), color = if (currentThemeName == id) colors.primaryContainer else colors.surface) {
                            Row(Modifier.fillMaxWidth().selectable(selected = currentThemeName == id, role = Role.RadioButton,
                                onClick = { onThemeSelected(id) }).padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(24.dp).clip(CircleShape).background(color))
                                Text(label, Modifier.weight(1f), color = colors.onSurface)
                                RadioButton(selected = currentThemeName == id, onClick = null)
                            }
                        }
                    }
                    Text("Farbmodus", style = MaterialTheme.typography.titleSmall)
                    listOf(null to "Wie System", false to "Hell", true to "Dunkel").forEach { (value, label) ->
                        Row(Modifier.fillMaxWidth().selectable(selected = isDarkMode == value, role = Role.RadioButton,
                            onClick = { onDarkModeChanged(value) }).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = isDarkMode == value, onClick = null)
                            Text(label, Modifier.padding(start = 8.dp))
                        }
                    }
                }
                SettingsDestination.PARTNER -> {

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Partner-Synchronisation", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Dein Sync-Code", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                shape = CircleShape
                            ) {
                                Text(
                                    syncCodeState.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (isSyncCodeVisible) {
                            Box(
                                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small).clickable { onShareCode() }
                            ) {
                                Text(text = syncCode, modifier = Modifier.padding(12.dp).align(Alignment.Center), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = onRefreshSyncCode) {
                                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Code erneuern", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        } else {
                            Button(onClick = onShowSyncCode, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Visibility, null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Code anzeigen")
                            }
                        }
                    }
                }

                if (syncGroupId != null) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Link, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Verbindung aktiv", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("Schichten werden geteilt.", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(
                                onClick = { if (unlinkConfirmArmed) { unlinkConfirmArmed = false; onUnlinkPartner() } else { unlinkConfirmArmed = true } },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text(if (unlinkConfirmArmed) "Sicher?" else "Trennen")
                            }
                        }
                    }
                } else {
                    var partnerCodeInput by remember { mutableStateOf("") }
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Partner verbinden", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = partnerCodeInput,
                                onValueChange = { partnerCodeInput = it.uppercase() },
                                label = { Text("Partner-Code") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Button(
                                onClick = { onLinkPartner(partnerCodeInput); partnerCodeInput = "" },
                                enabled = partnerCodeInput.length == 6,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Verbinden")
                            }
                        }
                    }
                }


            }

                }
                SettingsDestination.WATCH -> {

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Smartwatch (Wear OS)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isWearLinked) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, null, tint = readableShiftColor(Color(0xFF4CAF50), MaterialTheme.colorScheme.surface), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Uhr ist gekoppelt.", style = MaterialTheme.typography.labelMedium, color = readableShiftColor(Color(0xFF4CAF50), MaterialTheme.colorScheme.surface), modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = { if (unlinkWearConfirmArmed) { unlinkWearConfirmArmed = false; onUnlinkWear() } else { unlinkWearConfirmArmed = true } },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(Icons.Default.WatchOff, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (unlinkWearConfirmArmed) "Sicher?" else "Trennen")
                                }
                            }
                        } else {
                            if (wearPairingCode != null) {
                                Box(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small)) {
                                    Text(text = wearPairingCode, modifier = Modifier.padding(12.dp).align(Alignment.Center), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                Text("Code auf der Uhr eingeben.", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterHorizontally))
                            } else {
                                Button(onClick = onCreateWearPairingCode, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.Watch, null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Uhr koppeln")
                                }
                            }
                        }
                    }
                }
            }

                }
                SettingsDestination.HELP -> {

            val faqItems = listOf(
                "Wie verbinde ich mich mit meinem Partner?" to "Gehe in 'Partner & Synchronisierung' und kopiere deinen 6-stelligen Sync-Code. Dein Partner muss diesen Code unter 'Partner verbinden' eingeben. Sobald die Verbindung steht, seht ihr eure Schichten gegenseitig im Dashboard.",
                "Was bedeuten die Farben?" to "Dein Farbschema gestaltet Menüs, Schaltflächen und ausgewählte Tage. Die Kennfarben der Schichtarten bleiben dabei gleich, damit du sie in jedem Farbschema wiedererkennst. Eigene und gemeinsame Einträge werden zusätzlich durch Namen und feste Bereiche zugeordnet.",
                "Wie funktioniert der Schicht-Wecker?" to "Der Schicht-Wecker erinnert dich genau 10 Stunden vor Dienstbeginn daran, deinen Wecker zu stellen. Du erhältst eine Benachrichtigung, die dich direkt zur Wecker-App führen kann.",
                "Warum sehe ich keine Schichten auf meiner Uhr?" to "Stelle sicher, dass deine Uhr unter 'Smartwatch' gekoppelt ist. Zudem muss die Uhr Internetzugriff haben oder per Bluetooth mit dem Handy verbunden sein.",
                "Was ist der 'Arbeitszeitnachweis'?" to "Dies ist ein PDF-Export, den du am Ende des Monats unter 'Arbeitszeit' generieren kannst. Er listet alle deine Schichten, Ist-Stunden und Soll-Stunden sauber auf.",
                "Daten löschen?" to "Du kannst jederzeit einzelne Schichten löschen. Da wir Firebase nutzen, werden Daten bei einer Löschung sofort von den Servern entfernt."
            )

            faqItems.forEach { (question, answer) ->
                Text(question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
            }

                }
                SettingsDestination.ABOUT -> {
                    Text("PlanSync", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Version ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}", color = colors.onSurfaceVariant)
                    SettingsGroup {
                        SettingsLink("Änderungsverlauf", "Neu in dieser Version", Icons.Default.History) { page = SettingsDestination.CHANGES }
                        SettingsLink("PlanSync Web öffnen", "Dienstplan im Browser", Icons.Default.Language, onOpenWeb)
                        SettingsLink("Impressum", "Anbieterinformationen", Icons.Default.Info, onOpenImpressum)
                        SettingsLink("Datenschutzerklärung", "Datenschutz in der App", Icons.Default.PrivacyTip) { page = SettingsDestination.PRIVACY }
                        SettingsLink("Datenschutz im Web", "Online ansehen", Icons.AutoMirrored.Filled.OpenInNew, onOpenDatenschutz)
                    }
                }
                SettingsDestination.CHANGES -> {
                    val context = LocalContext.current
                    val changes = remember { runCatching { context.assets.open("changelog.txt").bufferedReader().use { it.readText() } }
                        .getOrDefault("Der Änderungsverlauf konnte nicht geladen werden.") }
                    Text("Neu in Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                    Text(changes, style = MaterialTheme.typography.bodyMedium)
                }
                SettingsDestination.PRIVACY -> Unit
            }
        }
    }
}

private enum class SettingsDestination(val title: String) {
    HOME("Einstellungen"), PROFILE("Profil"), WORK("Arbeitsmodell"), APPEARANCE("Darstellung"),
    PARTNER("Partner & Synchronisierung"), WATCH("Smartwatch"), HELP("Hilfe"), ABOUT("Über PlanSync"),
    PRIVACY("Datenschutzerklärung"), CHANGES("Änderungsverlauf")
}

private val settingsThemes = listOf(
    Triple("cyan", "Hellblau", ThemeCyan), Triple("orange", "Apricot", ThemeOrange),
    Triple("slate", "Schiefer", ThemeSlate), Triple("onyx", "Onyx", ThemeOnyx),
    Triple("darkGreen", "Salbei", ThemeDarkGreen), Triple("anthracite", "Lavendel", ThemeAnthracite),
    Triple("taupe", "Sand", ThemeTaupe)
)

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(content = content)
    }
}

@Composable
private fun SettingsLink(title: String, summary: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = readableShiftColor(colors.primary, colors.surface))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
    }
}
