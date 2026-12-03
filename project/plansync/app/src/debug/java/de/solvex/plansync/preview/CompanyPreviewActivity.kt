package de.solvex.plansync.preview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.*
import de.solvex.plansync.ui.components.AddShiftDialog
import de.solvex.plansync.ui.components.WorkTimeSettings
import de.solvex.plansync.ui.screens.main.ProfilePageContent
import de.solvex.plansync.ui.theme.PlanSyncTheme
import de.solvex.plansync.domain.VacationSummary

/** Interactive local sample, deliberately absent from release builds. */
class CompanyPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var dark by remember { mutableStateOf(false) }
            var page by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            var showShift by remember { mutableStateOf(false) }
            var logo by remember { mutableStateOf("") }
            var message by remember { mutableStateOf("") }
            var rules by remember { mutableStateOf(emptyList<WorkTimeRule>()) }
            var draft by remember { mutableStateOf<WorkTimeRule?>(null) }
            val baseline=WorkTimeRule(company="Musterteam",weeklyHours=30.0)
            PlanSyncTheme(darkTheme=dark) {
                Scaffold { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal=16.dp)) {
                        Text("Live-Vorschau · Musterteam",style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(top=12.dp))
                        Text("Beispieldaten · keine Serveränderungen",style=MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected=page==0,onClick={page=0},label={Text("Arbeitszeit")})
                            FilterChip(selected=page==1,onClick={page=1},label={Text("Profil & Logo")})
                            TextButton(onClick={dark=!dark}) { Text(if(dark) "Hell" else "Dunkel") }
                        }
                        OutlinedButton(onClick={showShift=true},modifier=Modifier.fillMaxWidth()) { Text("Schicht bearbeiten") }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            if(page==0) {
                                WorkTimeSettings("Musterteam",baseline,rules) { draft=it }
                                Button(onClick={
                                    runCatching { draft?.let { rules=WorkTimeRule.append(rules,it,baseline) } }
                                        .onSuccess { message="In dieser Vorschau gespeichert." }.onFailure { message=it.message.orEmpty() }
                                },enabled=draft?.valid()==true) { Text("Modell ausprobieren") }
                            } else ProfilePageContent(
                                initialName="Alex Beispiel",initialWeeklyHours=30.0,initialWorkingDays=5,initialState="Berlin",initialCompany="Musterteam",
                                initialVacationAnnual=30.0,initialVacationCarryover=0.0,initialVacationTakenBefore=0.0,
                                vacationSummary=VacationSummary(30.0,0.0,20.0,0.0,30.0,0.0,30.0,0.0,2026),workTimeRules=rules,initialLogo=logo,
                                onSave={_,_,_,_,_,_,_,_,rule,image ->
                                    logo=image
                                    runCatching { rule?.let { rules=WorkTimeRule.append(rules,it,baseline) } }
                                        .onSuccess { message="Profil lokal gespeichert." }.onFailure { message=it.message.orEmpty() }
                                })
                            if(message.isNotBlank()) Text(message)
                        }
                    }
                }
                if(showShift) AddShiftDialog(userCompany="Musterteam",onDismiss={showShift=false},onConfirm={message="${it.displayLabel}: ${it.breakMinutes} Min. Pause · lokal gespeichert";showShift=false})
            }
        }
    }
}
