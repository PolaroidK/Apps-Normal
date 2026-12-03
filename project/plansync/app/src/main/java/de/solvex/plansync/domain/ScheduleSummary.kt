package de.solvex.plansync.domain

import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.data.PlanSyncCompany
import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.data.withUniqueVacationDays
import de.solvex.plansync.util.VacationMath
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** Zeit-, Urlaubs- und Firmenregeln ohne UI, Firebase oder veränderliche Flows. */
class ScheduleSummary(
    private val shifts: List<Shift>, private val userId: String, private val profile: AccountProfile,
    private val now: LocalDateTime = LocalDateTime.now(),
) {
    private fun legacyWorkRule() = WorkTimeRule(company = profile.company, weeklyHours = profile.weeklyHours,
        workingDays = (1..profile.workingDays.coerceIn(1,7)).toList(), state = profile.state)
    fun workRule(date: LocalDate) = if (PlanSyncCompany.isFlexible(profile.company)) WorkTimeRule.resolve(profile.workRules, date, legacyWorkRule()) else legacyWorkRule()
    fun shiftHours(shift: Shift): Double = if (shift.type in listOf(ShiftType.VACATION, ShiftType.SICK, ShiftType.SCHOOL))
        workRule(shift.startTime.toLocalDate()).dailyHours(shift.startTime.toLocalDate()) else shift.calculateDurationHours(workRule(shift.startTime.toLocalDate()).company)

    fun getWorkedHoursSoFar(yearMonth: YearMonth): Double {
        val uid = userId; val company = profile.company; val instant = now
        return shifts.filter { it.userId == uid && YearMonth.from(it.startTime) == yearMonth && !it.isAdditionalShift(company) }.withUniqueVacationDays().sumOf { shift ->
            val dailyHours = workRule(shift.startTime.toLocalDate()).dailyHours(shift.startTime.toLocalDate())
            when {
                shift.type == ShiftType.SCHOOL -> {
                    when {
                        shift.endTime.isBefore(instant) || shift.endTime.isEqual(instant) -> dailyHours
                        shift.startTime.isBefore(instant) && shift.endTime.isAfter(instant) -> {
                            val totalMinutes = java.time.Duration.between(shift.startTime, shift.endTime).toMinutes().coerceAtLeast(1)
                            val workedMinutes = java.time.Duration.between(shift.startTime, instant).toMinutes().coerceIn(0, totalMinutes)
                            (workedMinutes.toDouble() / totalMinutes.toDouble()) * dailyHours
                        }
                        else -> 0.0
                    }
                }
                (shift.type == ShiftType.VACATION || shift.type == ShiftType.SICK) -> if (shift.startTime.toLocalDate().isBefore(now.toLocalDate().plusDays(1))) dailyHours else 0.0
                shift.endTime.isBefore(instant) -> shift.calculateDurationHours(company)
                shift.startTime.isBefore(instant) && shift.endTime.isAfter(instant) -> {
                    val minutesWorked = java.time.Duration.between(shift.startTime, instant).toMinutes()
                    if(PlanSyncCompany.isFlexible(shift.company)) {
                        val totalMinutes=java.time.Duration.between(shift.startTime,shift.endTime).toMinutes().coerceAtLeast(1)
                        return@sumOf minutesWorked.toDouble()/totalMinutes*shiftHours(shift)
                    }
                    val breakMinutes = if (de.solvex.plansync.data.PlanSyncCompany.isFlexible(shift.company)) shift.calculateBreakMinutes(company).toLong() else if (company == "DB Sicherheit") 0 else if (minutesWorked > 540) 45 else if (minutesWorked > 360) 30 else 0
                    ((minutesWorked - breakMinutes) / 60.0).coerceAtLeast(0.0).coerceAtMost(shift.calculateDurationHours(company))
                }
                else -> 0.0
            }
        }
    }

    fun getTotalHoursForMonth(yearMonth: YearMonth): Double {
        val uid = userId; val company = profile.company
        return shifts.filter { it.userId == uid && YearMonth.from(it.startTime) == yearMonth && !it.isAdditionalShift(company) }.withUniqueVacationDays().sumOf { shiftHours(it) }
    }

    fun getAvailableShiftsForCompany(company: String): List<ShiftType> {
        if (de.solvex.plansync.data.PlanSyncCompany.isFlexible(company)) {
            return listOf(ShiftType.CUSTOM, ShiftType.VACATION, ShiftType.SICK, ShiftType.FREE, ShiftType.SCHOOL)
        }
        return if (company == "DB Sicherheit") {
            listOf(
                ShiftType.MORNING,
                ShiftType.LATE,
                ShiftType.NIGHT,
                ShiftType.DISPO,
                ShiftType.SCHOOL,
                ShiftType.FREE,
                ShiftType.VACATION,
                ShiftType.SICK,
                ShiftType.CUSTOM
            )
        } else {
            listOf(
                ShiftType.MORNING_4,
                ShiftType.MORNING_3,
                ShiftType.MORNING,
                ShiftType.MORNING_2,
                ShiftType.MIDDLE,
                ShiftType.MIDDLE_2,
                ShiftType.LATE,
                ShiftType.LATE_2,
                ShiftType.LATE_3,
                ShiftType.EMERGENCY,
                ShiftType.FREE,
                ShiftType.VACATION,
                ShiftType.SICK,
                ShiftType.CUSTOM
            )
        }
    }

    fun getMonthlyTargetHours(yearMonth: YearMonth, weeklyHours: Double, workingDays: Int, company: String): Double {
        val fallback = WorkTimeRule(company = company, weeklyHours = weeklyHours, workingDays = (1..workingDays.coerceIn(1,7)).toList())
        return (if(PlanSyncCompany.isFlexible(company)) WorkTimeRule.resolve(profile.workRules, yearMonth.atDay(1), fallback) else fallback).targetHours(yearMonth)
    }

    fun getVacationSummary(year: Int = now.toLocalDate().year): VacationSummary {
        val uid = userId
        val ownYearShifts = shifts.filter { it.userId == uid && it.startTime.year == year }
        val plannedVacationDays = ownYearShifts.filter { it.type == ShiftType.VACATION && shiftHours(it) > 0 }.map { it.startTime.toLocalDate() }.distinct().size.toDouble()
        val totalAvailable = (profile.vacationAnnual + profile.vacationCarryover).wholeVacationDays()
        val maxTakenBefore = getMaxVacationDaysTakenBeforePlanSync(
            profile.vacationAnnual,
            profile.vacationCarryover,
            ownYearShifts.minByOrNull { it.startTimeEpoch }?.startTime?.toLocalDate()?.minusDays(1)
        )
        val takenBefore = profile.vacationTaken.wholeVacationDays().coerceIn(
            0.0,
            maxTakenBefore
        )
        val used = (takenBefore + plannedVacationDays).coerceAtMost(totalAvailable)
        return VacationSummary(
            annual = profile.vacationAnnual,
            carryover = profile.vacationCarryover,
            maxTakenBeforePlanSync = maxTakenBefore,
            plannedVacationDays = plannedVacationDays,
            remaining = (totalAvailable - used).coerceAtLeast(0.0),
            takenBeforePlanSync = takenBefore,
            totalAvailable = totalAvailable,
            used = used,
            year = year
        )
    }

    fun getAdditionalShiftSummary(yearMonth: YearMonth = YearMonth.from(now)): AdditionalShiftSummary {
        val uid = userId
        val additionalShifts = shifts.filter {
            it.userId == uid &&
                it.company == "B&O Service" &&
                it.type == ShiftType.CUSTOM &&
                YearMonth.from(it.startTime) == yearMonth
        }
        return AdditionalShiftSummary(
            count = additionalShifts.size,
            hours = additionalShifts.sumOf { it.calculateDurationHours("B&O Service") },
            yearMonth = yearMonth
        )
    }

    fun getMaxVacationDaysTakenBeforePlanSync(
        annual: Double = profile.vacationAnnual,
        carryover: Double = profile.vacationCarryover,
        untilDate: LocalDate? = null
    ): Double = VacationMath.accruedLimit(annual, carryover, untilDate, now.toLocalDate())

    fun hasVacationCapacity(targetDates: Set<LocalDate>): Boolean {
        val uid = userId
        val totalAvailable = (profile.vacationAnnual + profile.vacationCarryover).wholeVacationDays()
        return targetDates.map { it.year }.distinct().all { year ->
            val existingDates = shifts.filter { it.userId == uid && it.type == ShiftType.VACATION && it.startTime.year == year && shiftHours(it)>0 }.map { it.startTime.toLocalDate() }.toSet()
            val requested = targetDates.filter { it.year==year && workRule(it).dailyHours(it)>0 }.toSet()
            val takenBefore = if(year==now.toLocalDate().year) profile.vacationTaken.wholeVacationDays() else 0.0
            takenBefore + (existingDates + requested).size <= totalAvailable
        }
    }

}

private fun Double.wholeVacationDays(): Double = VacationMath.wholeDays(this)

private fun Shift.isAdditionalShift(currentCompany: String): Boolean =
    currentCompany == "B&O Service" && company == "B&O Service" && type == ShiftType.CUSTOM

data class VacationSummary(
    val annual: Double,
    val carryover: Double,
    val maxTakenBeforePlanSync: Double,
    val plannedVacationDays: Double,
    val remaining: Double,
    val takenBeforePlanSync: Double,
    val totalAvailable: Double,
    val used: Double,
    val year: Int
)

data class AdditionalShiftSummary(
    val count: Int,
    val hours: Double,
    val yearMonth: YearMonth
)
