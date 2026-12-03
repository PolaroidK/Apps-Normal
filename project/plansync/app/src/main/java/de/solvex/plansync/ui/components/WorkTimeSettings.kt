package de.solvex.plansync.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.GermanHolidays
import de.solvex.plansync.data.WorkTimeRule
import java.time.YearMonth

@Composable
fun WorkTimeSettings(company: String, initial: WorkTimeRule, history: List<WorkTimeRule>, onChange: (WorkTimeRule?) -> Unit) {
    var enabled by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(if(initial.mode=="MONTHLY") "MONTHLY" else "WEEKLY") }
    var start by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var weekly by rememberSaveable { mutableStateOf(initial.weeklyHours.toString()) }
    var monthly by rememberSaveable { mutableStateOf(initial.monthlyHours.toString()) }
    var absence by rememberSaveable { mutableStateOf(initial.absenceHours.toString()) }
    var days by remember { mutableStateOf(initial.workingDays) }
    var state by rememberSaveable { mutableStateOf(initial.state.takeIf { it in GermanHolidays.states } ?: "Berlin") }
    var reduce by rememberSaveable { mutableStateOf(initial.holidaysReduceTarget) }
    var regional by remember { mutableStateOf(initial.regionalHolidays) }
    var stateMenu by remember { mutableStateOf(false) }
    val rule = WorkTimeRule(start,company,mode,weekly.replace(',','.').toDoubleOrNull() ?: Double.NaN,days,
        monthly.replace(',','.').toDoubleOrNull() ?: Double.NaN,absence.replace(',','.').toDoubleOrNull() ?: Double.NaN,state,reduce,regional)
    LaunchedEffect(enabled,rule) { onChange(if(enabled) rule else null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Meine Firma & Arbeitszeit", style = MaterialTheme.typography.titleMedium)
        Text(if (initial.mode=="LEGACY") "Bisheriges Modell: Wochenstunden im Monatsdurchschnitt. Aktiviert wird ein neues Modell erst beim Speichern." else "Aktuell: ${if(initial.mode=="WEEKLY") "Wochenarbeitszeit" else "Festes Monatssoll"}", style=MaterialTheme.typography.bodySmall)
        history.filter { it.mode != "LEGACY" }.forEach { Text("Ab ${it.effectiveFrom}: ${if(it.mode=="MONTHLY") "${it.monthlyHours} Std./Monat" else "${it.weeklyHours} Std./Woche"}",style=MaterialTheme.typography.bodySmall) }
        Row(Modifier.fillMaxWidth().toggleable(value=enabled,role=Role.Switch,onValueChange={enabled=it})) { Switch(checked=enabled,onCheckedChange=null); Text("Arbeitszeitmodell ändern",modifier=Modifier.padding(12.dp)) }
        if(enabled) {
            listOf("WEEKLY" to "Feste Wochenarbeitszeit", "MONTHLY" to "Festes Monatssoll").forEach { (value,label) ->
                FilterChip(selected=mode==value,onClick={mode=value},label={Text(label)})
            }
            OutlinedTextField(value=start,onValueChange={start=it},label={Text("Gültig ab (JJJJ-MM)")},singleLine=true,modifier=Modifier.fillMaxWidth())
            Text("Ab diesem Monat wird neu gerechnet. Frühere Monate behalten ihr Modell. Ein bereits geplantes Modell für denselben Monat wird ersetzt.",style=MaterialTheme.typography.bodySmall)
            if(mode=="WEEKLY") {
                OutlinedTextField(value=weekly,onValueChange={weekly=it},label={Text("Wochenstunden")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Text("Regelmäßige Arbeitstage · gleich lange Tage",style=MaterialTheme.typography.labelLarge)
                listOf(listOf(1,2,3,4),listOf(5,6,7)).forEach { row -> Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    row.forEach { day -> FilterChip(selected=day in days,onClick={days=if(day in days) days-day else (days+day).sorted()},label={Text(listOf("Mo","Di","Mi","Do","Fr","Sa","So")[day-1])}) }
                } }
                Box {
                    OutlinedButton(onClick={stateMenu=true}) { Text("Bundesland: $state") }
                    DropdownMenu(expanded=stateMenu,onDismissRequest={stateMenu=false}) { GermanHolidays.states.forEach { value ->
                        DropdownMenuItem(text={Text(value)},onClick={state=value;regional=emptyList();stateMenu=false})
                    } }
                }
                Row { Checkbox(checked=reduce,onCheckedChange={reduce=it}); Text("Feiertage zählen nicht als Arbeitstage",modifier=Modifier.padding(top=12.dp)) }
                if(reduce) {
                    val options = when(state) { "Bayern" -> listOf("ASSUMPTION" to "Mariä Himmelfahrt in meiner Gemeinde", "AUGSBURG" to "Augsburger Friedensfest"); "Sachsen", "Thüringen" -> listOf("CORPUS" to "Fronleichnam in meiner Gemeinde"); else -> emptyList() }
                    options.forEach { (id,label) -> Row { Checkbox(checked=id in regional,onCheckedChange={regional=if(it) regional+id else regional-id}); Text(label,modifier=Modifier.padding(top=12.dp)) } }
                }
            } else {
                OutlinedTextField(value=monthly,onValueChange={monthly=it},label={Text("Monatssoll in Stunden")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(value=absence,onValueChange={absence=it},label={Text("Stunden je Urlaubs-/Kranktag")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Text("Bei wechselnden Dienstplänen Abwesenheiten nur für vorgesehene Arbeitstage eintragen. Feiertage verändern das feste Monatssoll nicht.",style=MaterialTheme.typography.bodySmall)
            }
            val valid = rule.valid() && runCatching { YearMonth.parse(start)>=YearMonth.now() }.getOrDefault(false)
            if(valid) Text("Vorschau $start: ${"%.1f".format(rule.targetHours(YearMonth.parse(start)))} Sollstunden",style=MaterialTheme.typography.titleSmall)
            else Text("Bitte gültige Werte und einen Monat ab ${YearMonth.now()} eingeben.",color=MaterialTheme.colorScheme.error)
        }
    }
}
