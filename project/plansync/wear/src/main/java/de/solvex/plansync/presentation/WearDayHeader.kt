package de.solvex.plansync.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Datum des angezeigten Tages mit den Schaltflächen zum Blättern.
 *
 * Das Datum trägt die Zeile, die Pfeile bleiben bewusst klein: Auf der Uhr
 * zählt jede Zeile, und ein Blätterpfeil ist nie das, was gelesen werden soll.
 */
@Composable
internal fun DayHeader(
    selectedDate: LocalDate,
    status: String,
    isLive: Boolean,
    onMoveDay: (Long) -> Unit
) {
    val today = LocalDate.now()
    val dayLabel = remember(selectedDate, today) {
        when (selectedDate) {
            today -> "Heute"
            today.plusDays(1) -> "Morgen"
            today.minusDays(1) -> "Gestern"
            else -> selectedDate.format(DAY_FORMATTER)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            // Die runde Scheibe beschneidet die oberen Ecken. Die Pfeile rücken
            // deshalb ein Stück nach innen, statt an der Kante zu kleben.
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DayArrow(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                description = "Vorheriger Tag",
                onClick = { onMoveDay(-1) }
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = dayLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = selectedDate.format(DATE_FORMATTER),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }
            DayArrow(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                description = "Nächster Tag",
                onClick = { onMoveDay(1) }
            )
        }
        // Im Regelfall – die Uhr liest live mit – bleibt die Zeile weg. Sie
        // erscheint nur, wenn die Anzeige einen Vorbehalt hat, den man kennen
        // sollte.
        if (!isLive) {
            StatusLine(status = status)
        }
    }
}

@Composable
private fun DayArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(38.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Woher die angezeigten Daten stammen – live oder zuletzt vom Handy. */
@Composable
private fun StatusLine(status: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(top = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outline)
        )
        Text(
            text = status,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall
        )
    }
}


private val DAY_FORMATTER = DateTimeFormatter.ofPattern("EEEE")
private val DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy")
