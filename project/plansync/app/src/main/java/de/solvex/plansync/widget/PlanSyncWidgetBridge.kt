package de.solvex.plansync.widget

import androidx.core.content.edit
import android.content.Context
import de.solvex.plansync.data.Shift
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object PlanSyncWidgetBridge {
    private const val PREFS = "plansync_widget_snapshot"
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun publishSnapshot(
        context: Context,
        uid: String,
        userName: String,
        company: String,
        shifts: List<Shift>
    ) {
        if (uid.isBlank() || uid == "unknown") return

        val today = LocalDate.now()
        val ownUpcomingShifts = shifts
            .filter { it.userId == uid && !it.startTime.toLocalDate().isBefore(today) }
            .sortedBy { it.startTimeEpoch }

        val todayShift = ownUpcomingShifts.firstOrNull { it.startTime.toLocalDate() == today }
        val nextShift = ownUpcomingShifts.firstOrNull { it.startTime.toLocalDate().isAfter(today) }
        val displayShift = todayShift ?: nextShift

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString("userName", userName.ifBlank { "Ich" })
            putString("company", company.ifBlank { "PlanSync" })
            putString("title", if (todayShift != null) "Heute" else "Nächste Schicht")
            putString("shiftType", displayShift?.displayLabel ?: "Keine Schicht")
            putString("shiftDate", displayShift?.startTime?.toLocalDate()?.format(DateTimeFormatter.ofPattern("dd.MM.")) ?: "")
            putString("shiftTime", displayShift?.let { "${it.startTime.format(timeFormatter)} - ${it.endTime.format(timeFormatter)}" } ?: "")
            putBoolean("homeOffice", displayShift?.isHomeOffice == true)
        }

        PlanSyncWidgetProvider.updateAll(context)
    }
}
