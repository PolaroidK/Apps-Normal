package de.solvex.plansync.funktionen.arbeitszeit

import de.solvex.plansync.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class WorkTimeRuleTest {
    private val weekly=WorkTimeRule("2026-09","Musterteam","WEEKLY",30.0)
    @Test fun weeklyTargetUsesYearAverageAndAbsencesRespectWorkingDays() {
        assertEquals(30.0 * 365 / 7 / 12,weekly.targetHours(YearMonth.of(2026,9)),0.001)
        assertEquals(30.0 * 365 / 7 / 12,weekly.targetHours(YearMonth.of(2026,12)),0.001)
        assertEquals(30.0 * 366 / 7 / 12,weekly.targetHours(YearMonth.of(2028,2)),0.001)
        assertEquals(38.0 * 365 / 7 / 12,weekly.copy(weeklyHours=38.0).targetHours(YearMonth.of(2026,9)),0.001)
        assertEquals(6.0,weekly.dailyHours(LocalDate.of(2026,9,7)),0.001)
        assertEquals(0.0,weekly.dailyHours(LocalDate.of(2026,9,6)),0.001)
        assertEquals(0.0,weekly.dailyHours(LocalDate.of(2026,12,25)),0.001)
        assertEquals(18.0 * 365 / 7 / 12,weekly.copy(workingDays=listOf(1,3,5),weeklyHours=18.0).targetHours(YearMonth.of(2027,2)),0.001)
    }
    @Test fun monthlyTargetIsIndependentOfWeekdays() {
        val fixed=weekly.copy(mode="MONTHLY",monthlyHours=150.0,absenceHours=6.5)
        assertEquals(150.0,fixed.targetHours(YearMonth.of(2027,2)),0.001)
        assertEquals(150.0,fixed.targetHours(YearMonth.of(2027,3)),0.001)
        assertEquals(6.5,fixed.dailyHours(LocalDate.of(2027,2,7)),0.001)
    }
    @Test fun preservesEarlierAndScheduledModels() {
        val baseline=WorkTimeRule(company="Musterteam",weeklyHours=40.0)
        val now=LocalDate.of(2026,9,6)
        val first=WorkTimeRule.append(emptyList(),weekly,baseline,now)
        val next=WorkTimeRule.append(first,weekly.copy(effectiveFrom="2027-01",weeklyHours=20.0),baseline,now)
        assertEquals(40.0 * 365 / 7 / 12,WorkTimeRule.resolve(next,LocalDate.of(2026,8,1),baseline).targetHours(YearMonth.of(2026,8)),0.001)
        assertEquals(30.0,WorkTimeRule.resolve(next,LocalDate.of(2026,12,1),baseline).weeklyHours,0.001)
        assertEquals(20.0,WorkTimeRule.resolve(next,LocalDate.of(2027,1,1),baseline).weeklyHours,0.001)
        assertEquals(next,WorkTimeRule.parse(next.map { it.toMap() }))
        assertThrows(IllegalArgumentException::class.java) { WorkTimeRule.append(next,weekly.copy(effectiveFrom="2026-08"),baseline,now) }
    }
    @Test fun federalAndLocalHolidays() {
        assertTrue(GermanHolidays.dates(2026,"Sachsen").containsKey(LocalDate.of(2026,11,18)))
        assertFalse(GermanHolidays.dates(2026,"Bayern").containsKey(LocalDate.of(2026,8,15)))
        assertTrue(GermanHolidays.dates(2026,"Bayern",listOf("ASSUMPTION")).containsKey(LocalDate.of(2026,8,15)))
        assertTrue(GermanHolidays.dates(2026,"Brandenburg").containsKey(LocalDate.of(2026,4,5)))
    }
    @Test fun legacyModelsUseTheYearAverageToo() {
        assertEquals(38.0 * 365 / 7 / 12,WorkTimeRule(company="DB Sicherheit",weeklyHours=38.0).targetHours(YearMonth.of(2026,12)),0.001)
        assertEquals(40.0 * 365 / 7 / 12,WorkTimeRule(company="B&O Service").targetHours(YearMonth.of(2026,12)),0.001)
        assertEquals(40.0 * 366 / 7 / 12,WorkTimeRule(company="B&O Service").targetHours(YearMonth.of(2028,9)),0.001)
        assertFalse(weekly.copy(workingDays=emptyList()).valid())
    }
}
