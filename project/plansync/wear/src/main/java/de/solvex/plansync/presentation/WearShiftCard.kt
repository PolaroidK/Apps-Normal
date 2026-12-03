package de.solvex.plansync.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.data.Shift
import java.time.format.DateTimeFormatter

/**
 * Eine Schicht des gewählten Tages.
 *
 * Antippen klappt Dauer und Notiz auf. Die Notiz war auf der Uhr bislang gar
 * nicht zu sehen, obwohl sie am Handy zur Schicht gehört.
 */
@Composable
internal fun TransformingLazyColumnItemScope.ShiftCard(
    title: String,
    workRule: WorkTimeRule? = null,
    shift: Shift?,
    company: String,
    spec: TransformationSpec
) {
    if (shift == null) {
        EmptyShiftRow(title = title, spec = spec)
        return
    }

    var expanded by remember(shift.id) { mutableStateOf(false) }
    val accent = Color(shift.type.colorArgb)
    // „Frei“ und ähnliche Einträge tragen Mitternacht als Anfang und Ende. Eine
    // Zeitspanne gibt es dort nicht; „00:00 – 00:00“ wäre nur zu lesender Lärm.
    val hasTimes = shift.endTimeEpoch > shift.startTimeEpoch
    val label = remember(shift) {
        buildString {
            append(shift.displayLabel)
            if (shift.emergencyDuty) append(" · Notdienst")
            if (shift.isHomeOffice) append(" · HO")
        }
    }

    Card(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
        transformation = SurfaceTransformation(spec),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Farbstreifen in der Kennfarbe der Schichtart: erkennbar, bevor
            // der Text gelesen ist.
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = label,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (hasTimes) {
                    Text(
                        text = "${shift.startTime.format(TIME_FORMATTER)} – ${shift.endTime.format(TIME_FORMATTER)}",
                        color = accent,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (expanded) {
            Spacer(modifier = Modifier.height(6.dp))
            if (hasTimes) {
                val hours = remember(shift, company, workRule) { if(shift.type==de.solvex.plansync.data.ShiftType.SCHOOL && workRule!=null) workRule.dailyHours(shift.startTime.toLocalDate()) else shift.calculateDurationHours(company) }
                Text(
                    text = "Dauer: %.1f h".format(hours),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            if (shift.note.isNotBlank()) {
                Text(
                    text = shift.note,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

/** Ein freier Tag braucht keine Karte – nur die Auskunft, dass nichts ansteht. */
@Composable
private fun TransformingLazyColumnItemScope.EmptyShiftRow(title: String, spec: TransformationSpec) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .transformedHeight(this@EmptyShiftRow, spec)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall
        )
        Text(
            text = "frei",
            color = MaterialTheme.colorScheme.outline,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}


private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")
