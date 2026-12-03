package de.solvex.plansync.ui.screens.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.Shift
import de.solvex.plansync.ui.theme.getShiftColor
import de.solvex.plansync.ui.theme.readableShiftColor
import de.solvex.plansync.util.nextSharedFreeDay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun Shift.scheduleTime(): String = if (!showsClockTime()) "Ganztägig" else
    "${startTime.format(DateTimeFormatter.ofPattern("HH:mm"))} – ${endTime.format(DateTimeFormatter.ofPattern("HH:mm"))}" +
        if (endTime.toLocalDate() > startTime.toLocalDate()) " (+1 Tag)" else ""

@Composable
internal fun ScheduleShiftText(shift: Shift?, onClick: (Shift) -> Unit, modifier: Modifier = Modifier, ownerLabel: String? = null) {
    Column(modifier.semantics { ownerLabel?.let { contentDescription = it } }.clip(RoundedCornerShape(8.dp)).then(if (shift != null) Modifier.clickable { onClick(shift) } else Modifier)
        .padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(shift?.displayLabel ?: "Kein Eintrag", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        if (shift != null) {
            Text(shift.scheduleTime(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val flags = listOfNotNull(if (shift.isHomeOffice) "Home Office" else null, if (shift.emergencyDuty) "Notdienst" else null)
            if (flags.isNotEmpty()) Text(flags.joinToString(" · "), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun SharedFreeDayCard(shifts: List<Shift>, currentUserId: String) {
    val users = shifts.map { it.userId }.filter { it.isNotBlank() }.toSet() + currentUserId
    val next = nextSharedFreeDay(shifts, users, LocalDate.now())
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .10f).compositeOver(MaterialTheme.colorScheme.surface), contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.WbSunny, null, tint = readableShiftColor(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Nächster gemeinsamer freier Tag", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(next?.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMAN))
                    ?: "Im geladenen Dienstplan ist noch kein gemeinsamer freier Tag eingetragen.", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
internal fun PersonalScheduleOverview(shifts: List<Shift>, date: LocalDate, uid: String,
    holidays: Map<LocalDate, String>, onShift: (Shift) -> Unit, onAdd: (LocalDate) -> Unit) {
    val own = shifts.filter { it.userId == uid }.sortedBy { it.startTimeEpoch }
    val focus = own.filter { it.startTime.toLocalDate() == date }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text((if (date == LocalDate.now()) "Heute · " else "") + date.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)),
                    Modifier.testTag("focus-date"), style = MaterialTheme.typography.labelMedium)
                holidays[date]?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                if (focus.isEmpty()) {
                    Text("Noch kein Eintrag", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { onAdd(date) }) { Text("Schicht eintragen") }
                }
                focus.forEach { shift ->
                    Column(Modifier.fillMaxWidth().clickable { onShift(shift) }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(shift.displayLabel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(shift.scheduleTime(), style = if (shift.showsClockTime()) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium)
                        val extra = listOfNotNull(
                            if (shift.showsClockTime()) "${shift.calculateBreakMinutes(shift.company)} Min. Pause" else null,
                            if (shift.isHomeOffice) "Home Office" else null, if (shift.emergencyDuty) "Notdienst" else null).joinToString(" · ")
                        if (extra.isNotBlank()) Text(extra, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Text("Nächste Tage", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        repeat(7) { offset ->
            val day = date.plusDays(offset.toLong() + 1)
            val entries = own.filter { it.startTime.toLocalDate() == day }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(42.dp)) {
                    Text(day.format(DateTimeFormatter.ofPattern("EE", Locale.GERMAN)), style = MaterialTheme.typography.bodyMedium)
                    Text(day.format(DateTimeFormatter.ofPattern("dd")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f)) {
                    holidays[day]?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
                    if (entries.isEmpty()) TextButton(onClick = { onAdd(day) }) { Text("Schicht eintragen") }
                    entries.forEach { shift ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.width(3.dp).height(36.dp).background(readableShiftColor(getShiftColor(shift.type), MaterialTheme.colorScheme.background), RoundedCornerShape(2.dp)))
                            ScheduleShiftText(shift, onShift, Modifier.weight(1f))
                            IconButton(onClick = { onShift(shift) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Schicht öffnen") }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
        }
    }
}
