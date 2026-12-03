package de.solvex.plansync.ui.screens.main

import de.solvex.plansync.ui.screens.ViewMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private fun LocalDate.monday(): LocalDate = minusDays((dayOfWeek.value - 1).toLong())

internal fun calendarPageForDate(mode: ViewMode, anchor: LocalDate, date: LocalDate): Int {
    val offset = when (mode) {
        ViewMode.DAY -> ChronoUnit.DAYS.between(anchor, date)
        ViewMode.WEEK -> ChronoUnit.WEEKS.between(anchor.monday(), date.monday())
        ViewMode.MONTH -> ChronoUnit.MONTHS.between(YearMonth.from(anchor), YearMonth.from(date))
    }
    return (5000 + offset).toInt().coerceIn(0, 9999)
}

internal fun calendarFocusDate(
    mode: ViewMode, anchor: LocalDate, dayPage: Int, weekPage: Int, monthPage: Int, selectedDate: LocalDate
): LocalDate = when (mode) {
    ViewMode.DAY -> anchor.plusDays((dayPage - 5000).toLong())
    ViewMode.WEEK -> anchor.monday().plusWeeks((weekPage - 5000).toLong()).let { monday ->
        selectedDate.takeIf { !it.isBefore(monday) && it.isBefore(monday.plusDays(7)) } ?: monday
    }
    ViewMode.MONTH -> YearMonth.from(anchor).plusMonths((monthPage - 5000).toLong()).let { month ->
        selectedDate.takeIf { YearMonth.from(it) == month } ?: month.atDay(1)
    }
}
