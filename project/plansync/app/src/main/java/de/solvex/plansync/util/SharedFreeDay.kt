package de.solvex.plansync.util

import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import java.time.LocalDate

/** Only explicitly planned free days qualify; missing schedules and sick leave do not. */
fun nextSharedFreeDay(shifts: List<Shift>, userIds: Set<String>, from: LocalDate): LocalDate? {
    if (userIds.size < 2 || userIds.any { it.isBlank() }) return null
    val relevant = shifts.filter { it.userId in userIds }
    return relevant.asSequence().filter { it.type == ShiftType.FREE }
        .map { it.startTime.toLocalDate() }.filter { it >= from }.distinct().sorted()
        .firstOrNull { day ->
            userIds.all { uid ->
                val own = relevant.filter { it.userId == uid }
                own.any { it.type == ShiftType.FREE && it.startTime.toLocalDate() == day } &&
                    own.none { shift ->
                        (shift.startTime.toLocalDate() == day && (shift.type != ShiftType.FREE || shift.emergencyDuty)) ||
                            (shift.type !in setOf(ShiftType.FREE, ShiftType.VACATION, ShiftType.SICK) &&
                                shift.startTime < day.plusDays(1).atStartOfDay() && shift.endTime > day.atStartOfDay())
                    }
            }
        }
}
