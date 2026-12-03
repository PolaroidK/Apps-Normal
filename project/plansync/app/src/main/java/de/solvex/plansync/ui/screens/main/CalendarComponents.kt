package de.solvex.plansync.ui.screens.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.plansync.data.Shift
import de.solvex.plansync.ui.components.ShiftLabel
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.ui.theme.getShiftColor
import de.solvex.plansync.ui.theme.readableShiftColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val weekDayFormatter = DateTimeFormatter.ofPattern("EE", Locale.GERMAN)
private val weekMonthFormatter = DateTimeFormatter.ofPattern("MMM", Locale.GERMAN)

@Composable
fun WeekComparisonView(
    shifts: List<Shift>,
    startDate: LocalDate,
    currentUserId: String,
    currentUserName: String,
    holidays: Map<LocalDate, String>,
    hasPartner: Boolean = false,
    onShiftClick: (Shift) -> Unit
) {
    // Keep one stable column per person, even when their day has no entry.
    val partners = shifts.filter { it.userId != currentUserId }
        .distinctBy { it.userId }.map { it.userId to it.userName.ifBlank { "Partner" } }
    val people = listOf(currentUserId to currentUserName.ifBlank { "Ich" }) +
        if (partners.isEmpty() && hasPartner) listOf(null to "Partner") else partners
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasPartner || partners.isNotEmpty()) SharedFreeDayCard(shifts, currentUserId)
        Row(Modifier.fillMaxWidth().padding(start = 54.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            people.forEach { (_, owner) -> Text(owner, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        repeat(7) { i ->
            val date = startDate.plusDays(i.toLong())
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.width(42.dp)) {
                    Text(date.format(weekDayFormatter), style = MaterialTheme.typography.bodyMedium)
                    Text(date.dayOfMonth.toString().padStart(2, '0') + ".", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(date.format(weekMonthFormatter), style = MaterialTheme.typography.labelSmall)
                }
                people.forEach { (uid, owner) ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = owner }) {
                        val entries = shifts.filter { it.userId == uid && it.startTime.toLocalDate() == date }.sortedBy { it.startTimeEpoch }
                        if (entries.isEmpty()) ScheduleShiftText(null, onShiftClick, ownerLabel = owner)
                        else entries.forEach { ScheduleShiftText(it, onShiftClick, ownerLabel = owner) }
                    }
                }
            }
            holidays[date]?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
        }
    }
}

@Composable
fun SmallShiftCard(
    shift: Shift,
    onClick: (Shift) -> Unit,
    ownerLabel: String? = null,
    onEditClick: (() -> Unit)? = null
) {
    val color = getShiftColor(shift.type)
    val background = color.copy(alpha = 0.15f).compositeOver(MaterialTheme.colorScheme.surface)
    val labelColor = readableShiftColor(color, background)
    Card(
        onClick = { onClick(shift) },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = background),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (ownerLabel != null) {
                    Text(
                        ownerLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ShiftLabel(shift.displayLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = labelColor)
                if (shift.showsClockTime()) {
                    Text(
                        "${shift.startTime.format(DateTimeFormatter.ofPattern("HH:mm"))} - ${shift.endTime.format(DateTimeFormatter.ofPattern("HH:mm"))}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (onEditClick != null) {
                IconButton(onClick = onEditClick, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
fun EmptyShiftSlot(ownerName: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) {},
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(ownerName, style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Kein Eintrag", style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun Shift.showsClockTime(): Boolean = type != ShiftType.VACATION && type != ShiftType.SICK && type != ShiftType.FREE
