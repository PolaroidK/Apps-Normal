package de.solvex.plansync.ui.screens.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import de.solvex.plansync.ui.components.CompanyLogoCropDialog
import de.solvex.plansync.ui.components.CompanyLogoCropState
import de.solvex.plansync.ui.components.bundledCompanyLogo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.PlanSyncCompany
import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.data.CompanyLogoImage
import de.solvex.plansync.ui.components.WorkTimeSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.time.LocalDate
import java.time.YearMonth
import de.solvex.plansync.ui.components.CompanyLogo
import de.solvex.plansync.domain.VacationSummary

enum class ProfileSection { ALL, PROFILE, WORK }

@Composable
fun ProfilePageContent(
    initialName: String,
    initialWeeklyHours: Double,
    initialWorkingDays: Int,
    initialState: String,
    initialCompany: String,
    initialVacationAnnual: Double,
    initialVacationCarryover: Double,
    initialVacationTakenBefore: Double,
    vacationSummary: VacationSummary,
    workTimeRules: List<WorkTimeRule> = emptyList(),
    initialLogo: String = "",
    section: ProfileSection = ProfileSection.ALL,
    onSave: (String, Double, Int, String, String, Double, Double, Double, WorkTimeRule?, String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var weeklyHours by remember { mutableStateOf(initialWeeklyHours.toString()) }
    var workingDays by remember { mutableStateOf(initialWorkingDays.toString()) }
    var state by remember { mutableStateOf(initialState) }
    var company by rememberSaveable { mutableStateOf(if (PlanSyncCompany.isFlexible(initialCompany)) PlanSyncCompany.OTHER else initialCompany) }
    var customCompany by rememberSaveable { mutableStateOf(if (PlanSyncCompany.isFlexible(initialCompany)) initialCompany else "") }
    var vacAnnual by remember { mutableStateOf(initialVacationAnnual.toString()) }
    var vacCarry by remember { mutableStateOf(initialVacationCarryover.toString()) }
    var vacTaken by remember { mutableStateOf(initialVacationTakenBefore.toString()) }

    var newRule by remember { mutableStateOf<WorkTimeRule?>(null) }
    var logo by rememberSaveable(initialLogo) { mutableStateOf(initialLogo) }
    var logoBusy by remember { mutableStateOf(false) }
    var logoError by remember { mutableStateOf<String?>(null) }
    val logoCropState: CompanyLogoCropState = viewModel()
    val resources = androidx.compose.ui.platform.LocalResources.current
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri != null) scope.launch {
            logoBusy=true; logoError=null
            runCatching { withContext(Dispatchers.IO) { CompanyLogoImage.readForCrop(resolver,uri) } }
                .onSuccess { logoCropState.source=it }.onFailure { logoError=it.message ?: "Bild konnte nicht gelesen werden." }
            logoBusy=false
        }
    }
    val baseline = WorkTimeRule(company=initialCompany,weeklyHours=initialWeeklyHours,workingDays=(1..initialWorkingDays.coerceIn(1,7)).toList(),state=initialState)
    val initialRule = WorkTimeRule.resolve(workTimeRules,LocalDate.now(),baseline)
    val ruleValid = newRule?.let { it.valid() && runCatching { YearMonth.parse(it.effectiveFrom)>=YearMonth.now() }.getOrDefault(false) } ?: true

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (section != ProfileSection.WORK) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Dein Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

        Text("Unternehmen:", style = MaterialTheme.typography.labelSmall)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PlanSyncCompany.all.forEach { comp ->
                val isSelected = company == comp
                Surface(
                    onClick = { if (company != comp) { company = comp; logo = "" } },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(width = if (isSelected) 2.dp else 1.dp, color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth(),
                    tonalElevation = if (isSelected) 4.dp else 0.dp
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (bundledCompanyLogo(comp) != null) {
                            CompanyLogo(company = comp, width = 76.dp, height = 32.dp, logoData = "", showBundled = true)
                            Spacer(modifier = Modifier.width(16.dp))
                        }
                        Text(comp, style = MaterialTheme.typography.titleMedium, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        if (isSelected) { Spacer(modifier = Modifier.weight(1f)); Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) }
                    }
                }
            }
        }

        if (company == PlanSyncCompany.OTHER) {
            OutlinedTextField(value = customCompany, onValueChange = { customCompany = it.take(60) }, label = { Text("Firmenname") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        Text("Logo (optional)", style = MaterialTheme.typography.titleSmall)
        Text("Du entscheidest, ob dein Logo im Plan erscheint. Ohne Logo bleibt kein Platzhalter; ein einfarbiger Bildhintergrund wird automatisch transparent.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CompanyLogo(company = company, logoData = logo)
            TextButton(enabled = !logoBusy, onClick = { picker.launch("image/*") }) {
                Text(if (logo.isEmpty()) "Logo hochladen" else "Bild ersetzen")
            }
        }
        val bundled = bundledCompanyLogo(company)
        if (bundled != null && logo.isEmpty()) TextButton(enabled = !logoBusy, onClick = {
            logoCropState.source = android.graphics.BitmapFactory.decodeResource(resources, bundled)
        }) { Text(if (company == "DB Sicherheit") "DB-Logo verwenden" else "B&O-Logo verwenden") }
        if (logo.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = !logoBusy, onClick = { logoCropState.source = CompanyLogoImage.decode(logo) }) { Text("Ausschnitt ändern") }
            TextButton(onClick = { logo = "" }) { Text("Logo entfernen") }
        }
        if (logoBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        logoError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("Änderungen werden mit „Profil speichern“ übernommen.", style = MaterialTheme.typography.bodySmall)
        logoCropState.source?.let { source ->
            CompanyLogoCropDialog(source, onDismiss = { logoCropState.source = null }, onConfirm = {
                logo = it
                logoCropState.source = null
            })
        }
        }
        if (section != ProfileSection.PROFILE) {
        if(company == PlanSyncCompany.OTHER) {
            WorkTimeSettings(company=customCompany.trim(),initial=initialRule,history=workTimeRules,onChange={newRule=it})
        } else {
        OutlinedTextField(value = weeklyHours, onValueChange = { weeklyHours = it }, label = { Text("Wochenstunden *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = workingDays, onValueChange = { if (it.isEmpty() || (it.toIntOrNull() != null && it.toInt() in 1..(if (company == PlanSyncCompany.OTHER) 7 else 6))) workingDays = it }, label = { Text(if (company == PlanSyncCompany.OTHER) "Arbeitstage (1-7) *" else "Arbeitstage (1-6) *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("Bundesland") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Text("Urlaubsanspruch", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = vacAnnual, onValueChange = { vacAnnual = it }, label = { Text("Jahresurlaub") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = vacCarry, onValueChange = { vacCarry = it }, label = { Text("Übertrag") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        OutlinedTextField(value = vacTaken, onValueChange = { vacTaken = it }, label = { Text("Urlaub vor PlanSync") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Aktueller Stand: ${vacationSummary.remaining.toInt()} Tage übrig", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        }

        Button(
            enabled = !logoBusy && (company != PlanSyncCompany.OTHER || (PlanSyncCompany.isValidCustomName(customCompany) && ruleValid)),
            onClick = { onSave(name, weeklyHours.toDoubleOrNull() ?: initialWeeklyHours, workingDays.toIntOrNull() ?: initialWorkingDays, state, if (company == PlanSyncCompany.OTHER) customCompany.trim() else company, vacAnnual.toDoubleOrNull() ?: initialVacationAnnual, vacCarry.toDoubleOrNull() ?: initialVacationCarryover, vacTaken.toDoubleOrNull() ?: initialVacationTakenBefore, newRule.takeIf { company == PlanSyncCompany.OTHER }, logo) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.Save, null)
            Spacer(modifier = Modifier.width(12.dp))
            Text(if (section == ProfileSection.WORK) "Arbeitsmodell speichern" else "Profil speichern", fontWeight = FontWeight.Bold)
        }
    }
}
