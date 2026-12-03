package de.solvex.plansync.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.solvex.plansync.data.PlanSyncCompany
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftBreakDefaults
import de.solvex.plansync.data.ShiftDefaults
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.data.labelForCompany
import de.solvex.plansync.ui.theme.getShiftColor
import de.solvex.plansync.util.PlanSyncTime
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private val absenceTypes = setOf(ShiftType.VACATION, ShiftType.SICK, ShiftType.FREE)
private val editorDate = DateTimeFormatter.ofPattern("EE, dd. MMM yyyy", Locale.GERMAN)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddShiftDialog(
    initialShift: Shift? = null,
    initialDate: LocalDate = LocalDate.now(),
    userCompany: String = "DB Sicherheit",
    availableShifts: List<ShiftType> = ShiftType.entries,
    onDismiss: () -> Unit,
    onConfirm: (Shift) -> Unit,
    onConfirmRange: (Shift, LocalDate, LocalDate, Boolean) -> Unit = { _, _, _, _ -> },
    onDeleteRange: (LocalDate, LocalDate) -> Unit = { _, _ -> },
    onDelete: (String) -> Unit = {},
    previousShifts: List<Shift> = emptyList()
) {
    val flexible = PlanSyncCompany.isFlexible(userCompany)
    val isEditing = initialShift != null
    val supportsEmergency = ShiftType.EMERGENCY in availableShifts
    var chosenType by rememberSaveable { mutableStateOf<ShiftType?>(initialShift?.type) }
    var customLabel by rememberSaveable { mutableStateOf(initialShift?.customLabel.orEmpty()) }
    var startDateText by rememberSaveable { mutableStateOf((initialShift?.startTime?.toLocalDate() ?: initialDate).toString()) }
    var endDateText by rememberSaveable { mutableStateOf(startDateText) }
    val startDate = LocalDate.parse(startDateText)
    val endDate = LocalDate.parse(endDateText)
    var isRangeMode by rememberSaveable { mutableStateOf(false) }
    var skipWeekends by rememberSaveable { mutableStateOf(true) }
    var startInput by rememberSaveable { mutableStateOf(initialShift?.startTime?.toLocalTime()?.let(PlanSyncTime::formatTime).orEmpty()) }
    var endInput by rememberSaveable { mutableStateOf(initialShift?.endTime?.toLocalTime()?.let(PlanSyncTime::formatTime).orEmpty()) }
    var manualBreak by rememberSaveable { mutableStateOf(initialShift?.breakManual ?: (initialShift?.breakMinutes != null)) }
    val supportsBreak = userCompany != PlanSyncCompany.DB_SICHERHEIT
    var breakInput by rememberSaveable { mutableStateOf((initialShift?.breakMinutes ?: 0).toString()) }
    var nextDay by rememberSaveable { mutableStateOf(initialShift?.let { it.endTime.toLocalDate() > it.startTime.toLocalDate() && it.endTime.toLocalTime() >= it.startTime.toLocalTime() } ?: false) }
    var note by rememberSaveable { mutableStateOf(initialShift?.note.orEmpty()) }
    var homeOffice by rememberSaveable { mutableStateOf(initialShift?.isHomeOffice ?: false) }
    var emergency by rememberSaveable { mutableStateOf(initialShift?.emergencyDuty == true || initialShift?.type == ShiftType.EMERGENCY) }
    var extrasExpanded by rememberSaveable { mutableStateOf(note.isNotBlank() || homeOffice || emergency) }
    var choosingType by rememberSaveable { mutableStateOf(false) }
    var pickingDate by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedType = chosenType ?: ShiftType.CUSTOM
    val hasSelection = chosenType != null || startInput.isNotBlank() || endInput.isNotBlank()
    val absence = selectedType in absenceTypes
    val typeLabel = selectedType.editorLabel(userCompany)
    val parsedBreakStart = PlanSyncTime.parseTimeInput(startInput)
    val parsedBreakEnd = PlanSyncTime.parseTimeInput(endInput)
    val breakDuration = if (parsedBreakStart != null && parsedBreakEnd != null) {
        val from = startDate.atTime(parsedBreakStart)
        val until = startDate.plusDays(if (nextDay || parsedBreakEnd < parsedBreakStart) 1 else 0).atTime(parsedBreakEnd)
        Duration.between(from, until).toMinutes()
    } else 0L
    val effectiveBreakInput = if (manualBreak) breakInput else ShiftBreakDefaults.minutes(userCompany, breakDuration).toString()

    fun selectType(type: ShiftType) {
        chosenType = type
        if (selectedType != type) {
            customLabel = ""
            error = null
            if (type == ShiftType.EMERGENCY) emergency = true
            if (type !in absenceTypes) {
                ShiftDefaults.forCompany(userCompany, type)?.let { defaults ->
                    startInput = PlanSyncTime.formatTime(defaults.start)
                    endInput = PlanSyncTime.formatTime(defaults.end)
                    nextDay = false
                }
            }
        }
        choosingType = false
    }

    fun save() {
        error = null
        if (isRangeMode && endDate < startDate) { error = "Das Enddatum muss am oder nach dem Startdatum liegen."; return }
        val start = if (absence) LocalTime.MIDNIGHT else PlanSyncTime.parseTimeInput(startInput)
        val end = if (absence) LocalTime.MIDNIGHT else PlanSyncTime.parseTimeInput(endInput)
        if (start == null || end == null) { error = "Bitte Start und Ende eingeben, z. B. 08:00 oder 0800."; return }
        if (!absence && start == end && !nextDay && selectedType != ShiftType.EMERGENCY) {
            error = "Start und Ende sind gleich. Prüfe die Zeiten oder wähle das Ende am Folgetag."; return
        }
        val from = startDate.atTime(start)
        val until = startDate.plusDays(if (!absence && (nextDay || end < start)) 1 else 0).atTime(end)
        val pause = if (supportsBreak && !absence) effectiveBreakInput.toIntOrNull() else null
        if (supportsBreak && !absence && (pause == null || pause < 0 || pause > Duration.between(from, until).toMinutes())) {
            error = "Die Pause muss zwischen 0 Minuten und der Schichtdauer liegen."; return
        }
        val shift = (initialShift ?: Shift(id = UUID.randomUUID().toString())).copy(
            company = userCompany, type = selectedType,
            customLabel = if (selectedType == ShiftType.CUSTOM) customLabel.trim().ifBlank { "Eigene Schicht" } else if (flexible) customLabel.trim() else "",
            startTimeEpoch = PlanSyncTime.toEpochSeconds(from), endTimeEpoch = PlanSyncTime.toEpochSeconds(until),
            breakMinutes = pause,
            breakManual = if (supportsBreak && !absence) manualBreak else null,
            emergencyDuty = emergency || selectedType == ShiftType.EMERGENCY,
            isHomeOffice = homeOffice, note = note
        )
        if (isRangeMode && !isEditing) onConfirmRange(shift, startDate, endDate, skipWeekends) else onConfirm(shift)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val dialogView = LocalView.current
        val lightSystemBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
        SideEffect {
            (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, dialogView).apply {
                    isAppearanceLightStatusBars = lightSystemBars
                    isAppearanceLightNavigationBars = lightSystemBars
                }
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Abbrechen") }
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(if (isEditing) "Schicht bearbeiten" else "Schicht planen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(userCompany, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isEditing || isRangeMode) IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.DeleteOutline, if (isRangeMode) "Bereich löschen" else "Schicht löschen", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                bottomBar = {
                    Surface(color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxWidth().windowInsetsPadding(ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Horizontal)), contentAlignment = Alignment.Center) {
                            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                                Button(onClick = ::save, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                    Text(if (isEditing) "Speichern" else "Planen", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        EditorSection("Schicht") {
                            Surface(onClick = { choosingType = true }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(getShiftColor(selectedType).copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                                        Icon(if (absence) Icons.Default.EventBusy else Icons.Default.WorkOutline, null, Modifier.size(20.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(if (hasSelection) typeLabel else "Ohne Vorgabe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(if (!hasSelection) "Zeiten eintragen oder Schicht auswählen" else if (absence) "Ganztägige Abwesenheit" else if (selectedType == ShiftType.CUSTOM) "Eigener Name und eigene Zeiten" else "Zeiten individuell anpassbar",
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Default.ExpandMore, "Schichtart wählen")
                                }
                            }
                            if ((selectedType == ShiftType.CUSTOM && hasSelection) || flexible) {
                                OutlinedTextField(value = customLabel, onValueChange = { customLabel = it.take(36) },
                                    label = { Text(if (absence) "Bezeichnung der Abwesenheit" else "Schichtname (optional)") },
                                    placeholder = { Text(if (absence) typeLabel else "z. B. Werkstatt oder Sonderdienst") },
                                    singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().keepEditorFieldVisible())
                                if (absence) Text("Wird als $typeLabel erfasst und ausgewertet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        EditorSection("Datum") {
                            if (!isEditing) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !isRangeMode, onClick = { isRangeMode = false }, label = { Text("Ein Tag") })
                                FilterChip(selected = isRangeMode, onClick = { isRangeMode = true }, label = { Text("Zeitraum") })
                            }
                            OutlinedButton(onClick = { pickingDate = "start" }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.DateRange, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                                Text((if (isRangeMode) "Von: " else "") + startDate.format(editorDate))
                            }
                            if (isRangeMode) {
                                OutlinedButton(onClick = { pickingDate = "end" }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) { Text("Bis: " + endDate.format(editorDate)) }
                                EditorToggle("Wochenende überspringen", skipWeekends) { skipWeekends = it }
                            }
                        }
                        if (!absence) EditorSection("Zeiten") {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(value = startInput, onValueChange = { startInput = sanitizeTimeInput(it) }, label = { Text("Start") }, placeholder = { Text("08:00") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).keepEditorFieldVisible())
                                OutlinedTextField(value = endInput, onValueChange = { endInput = sanitizeTimeInput(it) }, label = { Text("Ende") }, placeholder = { Text("16:00") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).keepEditorFieldVisible())
                            }
                            val parsedStart = PlanSyncTime.parseTimeInput(startInput)
                            val parsedEnd = PlanSyncTime.parseTimeInput(endInput)
                            if (parsedStart != null && parsedEnd != null && parsedEnd < parsedStart) {
                                Text("Endet am Folgetag", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else EditorToggle("Ende am Folgetag", nextDay) { nextDay = it }
                            if (supportsBreak) {
                                OutlinedTextField(value = effectiveBreakInput, onValueChange = { manualBreak = true; breakInput = it.filter(Char::isDigit).take(4) }, label = { Text("Pause in Minuten") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().keepEditorFieldVisible())
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (manualBreak) "Individuelle Pause" else "Automatisch · über 6 Std.: 30 Min. · über 9 Std.: 45 Min.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (manualBreak) TextButton(onClick = { manualBreak = false }) { Text("Automatisch") }
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable { extrasExpanded = !extrasExpanded }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Zusatzangaben", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Icon(if (extrasExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (extrasExpanded) "Zusatzangaben zuklappen" else "Zusatzangaben öffnen")
                            }
                            if (extrasExpanded) {
                                if (supportsEmergency) EditorToggle("Notdienst", emergency) { emergency = it }
                                if (userCompany != PlanSyncCompany.DB_SICHERHEIT) EditorToggle("Home Office", homeOffice) { homeOffice = it }
                                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Notizen") }, minLines = 2, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().keepEditorFieldVisible())
                            }
                        }
                    }
                }
            }
        }
        if (choosingType) {
            ModalBottomSheet(onDismissRequest = { choosingType = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Schichtart wählen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val choices = (availableShifts + selectedType + ShiftType.CUSTOM).distinct()
                    val templates = previousShifts.filter { it.type == ShiftType.CUSTOM && it.customLabel.isNotBlank() }.sortedByDescending { it.startTimeEpoch }
                        .distinctBy { listOf(it.customLabel, it.startTime.toLocalTime(), it.endTime.toLocalTime(), it.breakMinutes) }.take(8)
                    if (!isEditing && templates.isNotEmpty()) {
                        Text("Zuletzt verwendet", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                        templates.forEach { template ->
                            EditorChoice(template.customLabel, "${PlanSyncTime.formatTime(template.startTime.toLocalTime())} – ${PlanSyncTime.formatTime(template.endTime.toLocalTime())}", false) {
                                chosenType = ShiftType.CUSTOM; customLabel = template.customLabel
                                startInput = PlanSyncTime.formatTime(template.startTime.toLocalTime()); endInput = PlanSyncTime.formatTime(template.endTime.toLocalTime())
                                manualBreak = template.breakManual ?: (template.breakMinutes != null); breakInput = (template.breakMinutes ?: 0).toString(); nextDay = template.endTime.toLocalDate() > template.startTime.toLocalDate() && template.endTime.toLocalTime() >= template.startTime.toLocalTime()
                                choosingType = false
                            }
                        }
                    }
                    listOf("Eigene Schicht" to choices.filter { it == ShiftType.CUSTOM }, "Vorgegebene Schichten" to choices.filter { it != ShiftType.CUSTOM && it !in absenceTypes }, "Abwesenheiten" to choices.filter { it in absenceTypes }).forEach { (group, types) ->
                        if (types.isNotEmpty()) Text(group, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
                        types.forEach { type ->
                            val defaults = ShiftDefaults.forCompany(userCompany, type)
                            val description = when {
                                type == ShiftType.CUSTOM -> "Freier Name · eigene Arbeitszeiten"
                                type in absenceTypes -> "Ganztägig · wird als ${type.editorLabel(userCompany)} gewertet"
                                defaults != null -> "${PlanSyncTime.formatTime(defaults.start)} – ${PlanSyncTime.formatTime(defaults.end)} Uhr"
                                else -> "Zeiten selbst festlegen"
                            }
                            EditorChoice(type.editorLabel(userCompany), description, hasSelection && type == selectedType) { selectType(type) }
                        }
                    }
                }
            }
        }
        pickingDate?.let { target ->
            val date = if (target == "end") endDate else startDate
            val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            DatePickerDialog(onDismissRequest = { pickingDate = null }, confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val selected = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC).toLocalDate()
                        if (target == "end") endDateText = selected.toString()
                        else { startDateText = selected.toString(); if (endDate < selected) endDateText = selected.toString() }
                    }
                    pickingDate = null
                }) { Text("Übernehmen") }
            }, dismissButton = { TextButton(onClick = { pickingDate = null }) { Text("Abbrechen") } }) { DatePicker(state) }
        }
        if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text(if (isRangeMode) "Bereich löschen?" else "Schicht löschen?") },
            text = { Text(if (isRangeMode) "Eigene Einträge vom ${startDate.format(editorDate)} bis ${endDate.format(editorDate)} werden gelöscht." else "Diese Schicht wird aus deinem Dienstplan entfernt.") },
            confirmButton = { TextButton(onClick = { if (isEditing) onDelete(initialShift.id) else onDeleteRange(startDate, endDate); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Behalten") } })
    }
}

@Composable
private fun Modifier.keepEditorFieldVisible(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboardHeight) {
        if (focused) {
            // The fixed footer moves with the IME. Wait for its new viewport to be laid out.
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    return bringIntoViewRequester(requester).onFocusChanged { focused = it.hasFocus }
}

@Composable
private fun EditorSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun EditorToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun EditorChoice(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(12.dp), color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Icon(Icons.Default.Check, "Ausgewählt", Modifier.size(20.dp))
        }
    }
}

private fun ShiftType.editorLabel(company: String): String = if (this == ShiftType.CUSTOM) "Eigene Schicht" else labelForCompany(company)

private fun sanitizeTimeInput(value: String): String {
    val filtered = value.filter { it.isDigit() || it == ':' }
    if (':' in filtered) return filtered.substringBefore(':').take(2) + ":" + filtered.substringAfter(':').filter(Char::isDigit).take(2)
    val digits = filtered.take(4)
    return if (digits.length == 4) "${digits.take(2)}:${digits.drop(2)}" else digits
}
