package de.solvex.plansync.ui.screens.main

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import de.solvex.plansync.ui.theme.readableShiftColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.Shift
import de.solvex.plansync.ui.theme.getShiftColor
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthDayDescription = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN)
private val monthTime = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun MonthCalendar(
    shifts: List<Shift>, monthPager: PagerState, startMonth: YearMonth,
    currentUserId: String, currentUserName: String, holidays: Map<LocalDate, String>,
    selectedDate: LocalDate, onDayClick: (LocalDate) -> Unit, modifier: Modifier = Modifier, compact: Boolean = false,
    onAdd: (LocalDate) -> Unit = {}, onShift: (Shift) -> Unit = {}, onDetails: (LocalDate) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    Column(modifier.padding(horizontal = 12.dp)) {
        if (!compact) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Tag auswählen", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            IconButton(onClick = { scope.launch { monthPager.animateScrollToPage(monthPager.currentPage - 1) } }, enabled = monthPager.currentPage > 0) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Vorheriger Monat")
            }
            IconButton(onClick = { scope.launch { monthPager.animateScrollToPage(monthPager.currentPage + 1) } }, enabled = monthPager.currentPage < monthPager.pageCount - 1) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Nächster Monat")
            }
        }
        HorizontalPager(state = monthPager, modifier = Modifier.weight(1f)) { page ->
            val month = startMonth.plusMonths((page - 5000).toLong())
            val day = month.atDay(selectedDate.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 600.dp
                val entries = shifts.filter { it.userId == currentUserId && it.startTime.toLocalDate() == day }
                val details: @Composable (Modifier) -> Unit = { size ->
                    MonthSelectedDay(day, entries, size, onAdd, onShift, onDetails)
                }
                if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) { MonthGridView(shifts, month, currentUserId, holidays, day, false, onDayClick) }
                    details(Modifier.weight(1f))
                } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { MonthGridView(shifts, month, currentUserId, holidays, day, false, onDayClick) }
                    details(Modifier.fillMaxWidth().padding(bottom = 8.dp))
                }
            }
        }
    }
}

@Composable
fun MonthGridView(
    shifts: List<Shift>, currentMonth: YearMonth, currentUserId: String,
    holidays: Map<LocalDate, String>, selectedDate: LocalDate,
    showPartner: Boolean, onDayClick: (LocalDate) -> Unit
) {
    val offset = currentMonth.atDay(1).dayOfWeek.value - 1
    val rows = (offset + currentMonth.lengthOfMonth() + 6) / 7
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cellHeight = ((maxHeight - 28.dp - (4 * (rows - 1)).dp) / rows).coerceAtLeast(1.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.height(24.dp)) {
                listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach { label ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            repeat(rows) { row ->
                Row(Modifier.clip(RoundedCornerShape(14.dp)).background(if (row % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f))) {
                    repeat(7) { column ->
                        val day = row * 7 + column - offset + 1
                        val date = if (day in 1..currentMonth.lengthOfMonth()) currentMonth.atDay(day) else null
                        val chosen = date == selectedDate
                        val today = date == LocalDate.now()
                        Box(Modifier.weight(1f).height(cellHeight)
                            .background(if (column >= 5) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .35f) else Color.Transparent)
                            .then(if (date != null) Modifier.clickable { onDayClick(date) }.semantics {
                                contentDescription = date.format(monthDayDescription) + (holidays[date]?.let { ", $it" } ?: "")
                                selected = chosen
                            } else Modifier), contentAlignment = Alignment.Center) {
                            if (date != null) Box(Modifier.size(cellHeight.coerceAtMost(40.dp)).then(
                                if (chosen) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                                else if (today) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                                Text(day.toString(), style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                                    color = if (chosen) MaterialTheme.colorScheme.onPrimary else if (holidays.containsKey(date)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (today || chosen) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthSelectedDay(date: LocalDate, entries: List<Shift>, modifier: Modifier,
    onAdd: (LocalDate) -> Unit, onShift: (Shift) -> Unit, onDetails: (LocalDate) -> Unit) {
    var index by rememberSaveable(date.toString()) { mutableIntStateOf(0) }
    val ordered = entries.sortedBy { it.startTimeEpoch }
    val current = index.coerceIn(0, (ordered.size - 1).coerceAtLeast(0))
    val shift = ordered.getOrNull(current)
    val background = MaterialTheme.colorScheme.surface
    val actions = ButtonDefaults.textButtonColors(contentColor = readableShiftColor(MaterialTheme.colorScheme.primary, background))
    val indicator = shift?.let { getShiftColor(it.type) } ?: MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier.testTag("selected-day"), shape = RoundedCornerShape(16.dp), color = background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
    ) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    date.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)),
                    Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                TextButton(onClick = { onDetails(date) }, colors = actions) { Text("Details") }
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(indicator, RoundedCornerShape(4.dp)))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        shift?.displayLabel ?: "Kein Eintrag", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        shift?.scheduleTime() ?: "Schicht für diesen Tag eintragen",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val flags = listOfNotNull(
                        if (shift?.isHomeOffice == true) "Home Office" else null,
                        if (shift?.emergencyDuty == true) "Notdienst" else null
                    ).joinToString(" · ")
                    if (flags.isNotBlank()) Text(flags, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { if (shift != null) onShift(shift) else onAdd(date) }) {
                    Icon(if (shift != null) Icons.Default.Edit else Icons.Default.Add,
                        if (shift != null) "Schicht bearbeiten" else "Schicht hinzufügen",
                        tint = readableShiftColor(MaterialTheme.colorScheme.primary, background))
                }
            }
            if (ordered.size > 1) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { index = current - 1 }, enabled = current > 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Vorherige Schicht")
                    }
                    Text("${current + 1} von ${ordered.size}", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = { index = current + 1 }, enabled = current < ordered.lastIndex) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Nächste Schicht")
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthDaySheet(
    date: LocalDate, shifts: List<Shift>, currentUserId: String, currentUserName: String,
    holiday: String?, onDismiss: () -> Unit, onAdd: () -> Unit, onShift: (Shift) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(date.format(monthDayDescription), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            holiday?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            if (shifts.isEmpty()) Text("Für diesen Tag sind noch keine Schichten eingetragen.", style = MaterialTheme.typography.bodyMedium)
            shifts.sortedWith(compareBy<Shift> { it.userId != currentUserId }.thenBy { it.startTimeEpoch }).forEach { shift ->
                Surface(shape = RoundedCornerShape(16.dp), color = getShiftColor(shift.type).copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (shift.userId == currentUserId) currentUserName else shift.userName.ifBlank { "Partner" }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(shift.displayLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(shift.company, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (shift.showsClockTime()) {
                            val nextDay = if (shift.endTime.toLocalDate() > date) " (+1 Tag)" else ""
                            Text("${shift.startTime.format(monthTime)} – ${shift.endTime.format(monthTime)} Uhr$nextDay", style = MaterialTheme.typography.bodyLarge)
                        }
                        if (shift.isHomeOffice) Text("Home Office", style = MaterialTheme.typography.bodyMedium)
                        if (shift.emergencyDuty) Text("Notdienst", style = MaterialTheme.typography.bodyMedium)
                        if (shift.note.isNotBlank()) Text(shift.note, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { onShift(shift) }) { Text(if (shift.userId == currentUserId) "Bearbeiten" else "Details öffnen") }
                    }
                }
            }
            Button(onClick = onAdd, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) { Text("Eigene Schicht hinzufügen") }
        }
    }
}
