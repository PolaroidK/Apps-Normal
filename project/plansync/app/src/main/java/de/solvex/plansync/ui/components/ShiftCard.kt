package de.solvex.plansync.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.ui.theme.*
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftCard(shift: Shift, isCurrentUser: Boolean, currentUserName: String = "Ich", isHoliday: Boolean = false) {
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val displayName = if (isCurrentUser) currentUserName else shift.userName
    val showTime = shift.type != ShiftType.FREE && shift.type != ShiftType.VACATION && shift.type != ShiftType.SICK
    
    val indicatorColor = getShiftColor(shift.type)
    val labelColor = readableShiftColor(indicatorColor, MaterialTheme.colorScheme.surface)
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize()) {
                Box(Modifier.fillMaxHeight().width(6.dp).background(indicatorColor))
            }

            if (isHoliday) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Feiertag",
                    tint = readableShiftColor(Color(0xFFFFD700), MaterialTheme.colorScheme.surface),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(20.dp)
                )
            }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(start = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompanyLogo(company = shift.company, width = 68.dp, height = 25.5.dp, modifier = Modifier.padding(horizontal = 8.dp))

                Column(
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ShiftLabel(
                        label = if (isHoliday) "${shift.displayLabel} (Feiertag)" else shift.displayLabel,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = labelColor,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    if (showTime) {
                        Text(
                            text = "${shift.startTime.format(timeFormatter)} - ${shift.endTime.format(timeFormatter)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val actualHours = shift.calculateDurationHours(shift.company)
                        val breakMins = shift.calculateBreakMinutes(shift.company)

                        Text(
                            text = "Netto: ${String.format(Locale.GERMAN, "%.2f", actualHours)} Std.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )

                        if (breakMins > 0) {
                            Text(
                                text = "(-$breakMins Min. Pause)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }

                    if (shift.type == ShiftType.EMERGENCY || shift.emergencyDuty || (showTime && shift.isHomeOffice)) {
                        FlowRow(
                            modifier = Modifier.padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (shift.type == ShiftType.EMERGENCY || shift.emergencyDuty) {
                                AssistChip(
                                    onClick = {},
                                    label = { Text("Notdienst") },
                                    leadingIcon = { Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        labelColor = readableShiftColor(ColorEmergency, MaterialTheme.colorScheme.surface),
                                        leadingIconContentColor = readableShiftColor(ColorEmergency, MaterialTheme.colorScheme.surface)
                                    )
                                )
                            }
                            if (showTime && shift.isHomeOffice) {
                                AssistChip(
                                    onClick = {},
                                    label = { Text("Home Office") },
                                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    colors = AssistChipDefaults.assistChipColors(
                                        labelColor = readableShiftColor(ColorDispo, MaterialTheme.colorScheme.surface),
                                        leadingIconContentColor = readableShiftColor(ColorDispo, MaterialTheme.colorScheme.surface)
                                    )
                                )
                            }
                        }
                    }

                    if (shift.note.isNotBlank()) {
                        Text(
                            text = shift.note,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
            }
        }
    }
}
