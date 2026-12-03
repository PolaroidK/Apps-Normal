package de.solvex.plansync.funktionen.freietage

import de.solvex.plansync.util.*
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SharedFreeDayTest {
    private val day = LocalDate.of(2026, 9, 12)
    private fun entry(uid: String, type: ShiftType, date: LocalDate = day, start: Int = 0, end: Int = 23) = Shift(
        userId = uid, type = type, startTimeEpoch = PlanSyncTime.toEpochSeconds(date.atTime(start, 0)),
        endTimeEpoch = PlanSyncTime.toEpochSeconds(date.atTime(end, 0)))
    private fun result(entries: List<Shift>) = nextSharedFreeDay(entries, setOf("a", "b"), day)

    @Test fun explicitFreeDayAndLaterDay() {
        val entries = listOf(entry("a", ShiftType.FREE), entry("b", ShiftType.FREE))
        assertEquals(day, result(entries))
        assertNull(nextSharedFreeDay(entries, setOf("a", "b"), day.plusDays(1)))
    }
    @Test fun missingPartnerAndAbsencesAreNotFree() {
        assertNull(result(listOf(entry("a", ShiftType.FREE))))
        for (type in listOf(ShiftType.SICK, ShiftType.VACATION, ShiftType.CUSTOM)) {
            assertNull(result(listOf(entry("a", ShiftType.FREE), entry("b", type))))
        }
    }
    @Test fun conflictingShiftAndEmergencyBlockDay() {
        val entries = listOf(entry("a", ShiftType.FREE), entry("b", ShiftType.FREE))
        assertNull(result(entries + entry("a", ShiftType.MORNING, start = 8, end = 16)))
        assertNull(result(entries.map { if (it.userId == "a") it.copy(emergencyDuty = true) else it }))
    }
    @Test fun previousNightBlocksOnlyWhenItOverlaps() {
        val entries = listOf(entry("a", ShiftType.FREE), entry("b", ShiftType.FREE))
        val night = entry("a", ShiftType.NIGHT, day.minusDays(1), 22).copy(endTimeEpoch = PlanSyncTime.toEpochSeconds(day.atTime(6, 0)))
        assertNull(result(entries + night))
        assertEquals(day, result(entries + night.copy(endTimeEpoch = PlanSyncTime.dayStartEpoch(day))))
    }
    @Test fun allMembersMustHaveFreeEntries() {
        val entries = listOf(entry("a", ShiftType.FREE), entry("b", ShiftType.FREE))
        assertNull(nextSharedFreeDay(entries, setOf("a", "b", "c"), day))
        assertNull(nextSharedFreeDay(entries, setOf("a"), day))
    }
}
