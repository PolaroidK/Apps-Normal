package de.solvex.plansync.funktionen.zusammenfassung

import de.solvex.plansync.domain.*
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.util.PlanSyncTime
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class ScheduleSummaryTest {
    private val day = LocalDate.of(2026, 6, 15)
    private val profile = AccountProfile(vacationAnnual = 30.0, vacationCarryover = 0.0)
    private fun shift(user: String = "ich", type: ShiftType = ShiftType.MORNING, date: LocalDate = day) = Shift(
        id = "$user-$date", userId = user, type = type,
        startTimeEpoch = PlanSyncTime.toEpochSeconds(date.atTime(8, 0)),
        endTimeEpoch = PlanSyncTime.toEpochSeconds(date.atTime(16, 0)),
    )

    @Test fun countsOnlyOwnElapsedHours() {
        val summary = ScheduleSummary(listOf(shift(), shift("partner")), "ich", profile, day.atTime(12, 0))
        assertEquals(4.0, summary.getWorkedHoursSoFar(YearMonth.from(day)), 0.0001)
        assertEquals(8.0, summary.getTotalHoursForMonth(YearMonth.from(day)), 0.0001)
    }

    @Test fun countsVacationDatesOnce() {
        val own = shift(type = ShiftType.VACATION)
        val summary = ScheduleSummary(listOf(own, own.copy(id = "zweite-kopie"), shift("partner", ShiftType.VACATION)),
            "ich", profile, day.atTime(17, 0))
        assertEquals(1.0, summary.getVacationSummary(2026).plannedVacationDays, 0.0001)
        assertEquals(29.0, summary.getVacationSummary(2026).remaining, 0.0001)
    }

    @Test fun checksVacationCapacityAgainstExistingDates() {
        val summary = ScheduleSummary(listOf(shift(type = ShiftType.VACATION)), "ich",
            profile.copy(vacationAnnual = 1.0), LocalDateTime.of(2026, 6, 15, 17, 0))
        assertTrue(summary.hasVacationCapacity(setOf(day)))
        assertFalse(summary.hasVacationCapacity(setOf(day.plusDays(1))))
    }
}
