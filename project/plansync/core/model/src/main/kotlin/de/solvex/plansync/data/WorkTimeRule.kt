package de.solvex.plansync.data

import java.time.LocalDate
import java.time.YearMonth

/** Versioned personal agreement; ISO weekdays Monday=1, Sunday=7. */
data class WorkTimeRule(
    val effectiveFrom: String = "0001-01",
    val company: String = "",
    val mode: String = "LEGACY",
    val weeklyHours: Double = 40.0,
    val workingDays: List<Int> = listOf(1, 2, 3, 4, 5),
    val monthlyHours: Double = 160.0,
    val absenceHours: Double = 8.0,
    val state: String = "Berlin",
    val holidaysReduceTarget: Boolean = true,
    val regionalHolidays: List<String> = emptyList()
) {
    fun holiday(date: LocalDate) = GermanHolidays.dates(date.year, state, regionalHolidays).containsKey(date)
    fun scheduledDay(date: LocalDate) = date.dayOfWeek.value in workingDays && !(holidaysReduceTarget && holiday(date))
    fun dailyHours(date: LocalDate): Double = when (mode) {
        "WEEKLY" -> if (scheduledDay(date)) weeklyHours / workingDays.size.coerceAtLeast(1) else 0.0
        "MONTHLY" -> absenceHours
        else -> weeklyHours / workingDays.size.coerceAtLeast(1)
    }
    fun targetHours(month: YearMonth): Double = when (mode) {
        "MONTHLY" -> monthlyHours
        else -> weeklyHours * month.lengthOfYear() / 7.0 / 12.0
    }
    fun toMap(): Map<String, Any> = mapOf("effectiveFrom" to effectiveFrom, "company" to company, "mode" to mode,
        "weeklyHours" to weeklyHours, "workingDays" to workingDays, "monthlyHours" to monthlyHours,
        "absenceHours" to absenceHours, "state" to state, "holidaysReduceTarget" to holidaysReduceTarget, "regionalHolidays" to regionalHolidays)

    fun valid(): Boolean = runCatching {
        YearMonth.parse(effectiveFrom)
        mode in listOf("LEGACY", "WEEKLY", "MONTHLY") && weeklyHours.isFinite() && weeklyHours > 0 && weeklyHours <= 168 &&
            monthlyHours.isFinite() && monthlyHours > 0 && monthlyHours <= 744 && absenceHours.isFinite() && absenceHours > 0 && absenceHours <= 24 &&
            workingDays.isNotEmpty() && workingDays.distinct().size == workingDays.size && workingDays.all { it in 1..7 } &&
            state in GermanHolidays.states && regionalHolidays.all { it in listOf("CORPUS", "ASSUMPTION", "AUGSBURG") }
    }.getOrDefault(false)

    companion object {
        fun fromMap(map: Map<*, *>): WorkTimeRule = WorkTimeRule(
            effectiveFrom = map["effectiveFrom"] as? String ?: "0001-01", company = map["company"] as? String ?: "",
            mode = map["mode"] as? String ?: "LEGACY", weeklyHours = (map["weeklyHours"] as? Number)?.toDouble() ?: 40.0,
            workingDays = (map["workingDays"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: listOf(1,2,3,4,5),
            monthlyHours = (map["monthlyHours"] as? Number)?.toDouble() ?: 160.0, absenceHours = (map["absenceHours"] as? Number)?.toDouble() ?: 8.0,
            state = map["state"] as? String ?: "Berlin", holidaysReduceTarget = map["holidaysReduceTarget"] as? Boolean ?: true,
            regionalHolidays = (map["regionalHolidays"] as? List<*>)?.filterIsInstance<String>() ?: emptyList())
        fun parse(value: Any?): List<WorkTimeRule> = (value as? List<*>)?.mapNotNull { (it as? Map<*, *>)?.let(::fromMap) }?.filter { it.valid() } ?: emptyList()
        fun resolve(rules: List<WorkTimeRule>, date: LocalDate, fallback: WorkTimeRule): WorkTimeRule =
            rules.filter { it.effectiveFrom <= YearMonth.from(date).toString() }.maxByOrNull { it.effectiveFrom } ?: fallback
        fun append(rules: List<WorkTimeRule>, rule: WorkTimeRule, baseline: WorkTimeRule, today: LocalDate = LocalDate.now()): List<WorkTimeRule> {
            require(rules.size < 120 || rules.any { it.effectiveFrom == rule.effectiveFrom }) { "Zu viele geplante Arbeitszeitmodelle." }
            require(rule.valid() && rule.mode != "LEGACY" && PlanSyncCompany.isValidCustomName(rule.company)) { "Arbeitszeitmodell bitte vollständig ausfüllen." }
            require(YearMonth.parse(rule.effectiveFrom) >= YearMonth.from(today)) { "Das neue Modell darf frühestens im aktuellen Monat beginnen." }
            return (rules.ifEmpty { listOf(baseline.copy(effectiveFrom = "0001-01", mode = "LEGACY")) }.filter { it.effectiveFrom != rule.effectiveFrom } + rule).sortedBy { it.effectiveFrom }
        }
    }
}

/** Duplicate imports must not credit the same vacation date twice. */
fun List<Shift>.withUniqueVacationDays(): List<Shift> {
    val seen=mutableSetOf<Pair<String, LocalDate>>()
    return filter { it.type != ShiftType.VACATION || seen.add(it.userId to it.startTime.toLocalDate()) }
}
