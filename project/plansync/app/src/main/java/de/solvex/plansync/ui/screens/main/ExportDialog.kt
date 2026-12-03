package de.solvex.plansync.ui.screens.main

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.solvex.plansync.data.Shift
import de.solvex.plansync.domain.AdditionalShiftSummary
import de.solvex.plansync.ui.viewmodel.ShiftViewModel
import de.solvex.plansync.domain.VacationSummary
import de.solvex.plansync.util.PdfExporter
import de.solvex.plansync.util.YearlyMonthlySummary
import java.time.YearMonth

@Composable
fun ExportDialog(
    month: YearMonth,
    name: String,
    onNameChange: (String) -> Unit,
    company: String,
    shifts: List<Shift>,
    vm: ShiftViewModel,
    worked: Double,
    total: Double,
    target: Double,
    vac: VacationSummary,
    add: AdditionalShiftSummary,
    weekly: Double,
    working: Int,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val primaryColor = MaterialTheme.colorScheme.primary.toArgb()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PDF Export") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Vor- und Nachname für das PDF:")
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Vor- und Nachname") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text("Welchen Export möchtest du für ${month.year} erstellen?", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                PdfExporter.exportMonth(
                    context = context,
                    userName = name,
                    company = company,
                    month = month,
                    shifts = shifts.filter { YearMonth.from(it.startTime) == month && it.userId == vm.getCurrentUserId() },
                    targetHours = target,
                    workedHours = worked,
                    totalPlannedHours = total,
                    vacationSummary = vac,
                    additionalShiftSummary = add,
                    shiftHours = { vm.shiftHours(it) },
                    companyLogo = vm.companyLogo.value,
                    primaryColor = primaryColor
                )
            }) {
                Text("Monatsnachweis")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onDismiss()
                val year = month.year
                val monthlySummaries = (1..12).map { m ->
                    val ym = YearMonth.of(year, m)
                    YearlyMonthlySummary(
                        month = ym,
                        targetHours = vm.getMonthlyTargetHours(ym, weekly, working, company),
                        workedHours = vm.getWorkedHoursSoFar(ym),
                        totalPlannedHours = vm.getTotalHoursForMonth(ym),
                        additionalHours = vm.getAdditionalShiftSummary(ym).hours
                    )
                }
                PdfExporter.exportYear(
                    context = context,
                    userName = name,
                    company = company,
                    year = year,
                    vacationSummary = vm.getVacationSummary(year),
                    monthlySummaries = monthlySummaries,
                    companyLogo = vm.companyLogo.value,
                    primaryColor = primaryColor
                )
            }) {
                Text("Jahresarbeitszeit")
            }
        }
    )
}
