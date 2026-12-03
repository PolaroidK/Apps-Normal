package de.solvex.plansync.util

import java.time.LocalDate
import kotlin.math.floor

/**
 * Urlaubsrechnung ohne Android- und Firebase-Bezug, damit sie prüfbar bleibt.
 * Die WebApp rechnet dasselbe in `web/src/summary-utils.js`.
 */
object VacationMath {

    /** Urlaub wird in ganzen Tagen geführt; negative Eingaben zählen als null. */
    fun wholeDays(value: Double): Double = floor(value.coerceAtLeast(0.0))

    /**
     * Obergrenze der vor der PlanSync-Nutzung verbrauchten Urlaubstage.
     *
     * Der Jahresanspruch wächst anteilig mit den verstrichenen Tagen des
     * laufenden Jahres; der Resturlaub aus dem Vorjahr steht sofort vollständig
     * zur Verfügung. Mehr als Anspruch plus Resturlaub ist nie möglich.
     *
     * @param untilDate Stichtag; `null` bedeutet heute. Ein Datum aus einem
     *   früheren Jahr zählt als Jahresbeginn, eines aus einem späteren als
     *   Jahresende.
     */
    fun accruedLimit(
        annual: Double,
        carryover: Double,
        untilDate: LocalDate? = null,
        today: LocalDate = LocalDate.now()
    ): Double {
        val cappedDate = when {
            untilDate == null -> today
            untilDate.year < today.year -> LocalDate.of(today.year, 1, 1).minusDays(1)
            untilDate.year > today.year -> LocalDate.of(today.year, 12, 31)
            else -> untilDate
        }
        val yearLength = today.lengthOfYear().toDouble()
        val elapsedDays = if (cappedDate.year < today.year) 0.0 else cappedDate.dayOfYear.toDouble()
        val safeAnnual = annual.coerceAtLeast(0.0)
        val safeCarryover = carryover.coerceAtLeast(0.0)

        return (safeCarryover + safeAnnual * (elapsedDays / yearLength))
            .coerceAtMost(safeAnnual + safeCarryover)
            .let { floor(it) }
    }
}
