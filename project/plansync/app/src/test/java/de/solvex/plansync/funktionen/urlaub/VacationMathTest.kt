package de.solvex.plansync.funktionen.urlaub

import de.solvex.plansync.util.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class VacationMathTest {

    private val genauigkeit = 0.0001

    @Test
    fun `Urlaub wird auf ganze Tage abgerundet`() {
        assertEquals(12.0, VacationMath.wholeDays(12.7), genauigkeit)
        assertEquals(12.0, VacationMath.wholeDays(12.0), genauigkeit)
        assertEquals(0.0, VacationMath.wholeDays(0.9), genauigkeit)
    }

    @Test
    fun `negative Eingaben zaehlen als null`() {
        assertEquals(0.0, VacationMath.wholeDays(-3.5), genauigkeit)
    }

    @Test
    fun `am Jahresende steht der volle Anspruch zur Verfuegung`() {
        val jahresende = LocalDate.of(2026, 12, 31)
        assertEquals(
            35.0,
            VacationMath.accruedLimit(annual = 30.0, carryover = 5.0, untilDate = jahresende, today = jahresende),
            genauigkeit
        )
    }

    @Test
    fun `zur Jahresmitte ist der Anspruch anteilig`() {
        // 182 von 365 Tagen sind vergangen: 30 * 182 / 365 = 14,96 -> 14 ganze Tage.
        assertEquals(
            14.0,
            VacationMath.accruedLimit(
                annual = 30.0,
                carryover = 0.0,
                untilDate = LocalDate.of(2026, 7, 1),
                today = LocalDate.of(2026, 12, 31)
            ),
            genauigkeit
        )
    }

    @Test
    fun `Resturlaub aus dem Vorjahr steht sofort bereit`() {
        assertEquals(
            5.0,
            VacationMath.accruedLimit(
                annual = 30.0,
                carryover = 5.0,
                untilDate = LocalDate.of(2025, 6, 1),
                today = LocalDate.of(2026, 7, 1)
            ),
            genauigkeit
        )
    }

    @Test
    fun `ein spaeteres Jahr wird auf das laufende Jahresende begrenzt`() {
        assertEquals(
            30.0,
            VacationMath.accruedLimit(
                annual = 30.0,
                carryover = 0.0,
                untilDate = LocalDate.of(2030, 5, 1),
                today = LocalDate.of(2026, 7, 1)
            ),
            genauigkeit
        )
    }

    @Test
    fun `mehr als Anspruch und Resturlaub ist nie moeglich`() {
        val jahresende = LocalDate.of(2026, 12, 31)
        assertEquals(
            10.0,
            VacationMath.accruedLimit(annual = 10.0, carryover = 0.0, untilDate = jahresende, today = jahresende),
            genauigkeit
        )
    }

    @Test
    fun `negative Vorgaben ergeben keinen Anspruch`() {
        assertEquals(
            0.0,
            VacationMath.accruedLimit(
                annual = -30.0,
                carryover = -5.0,
                untilDate = LocalDate.of(2026, 7, 1),
                today = LocalDate.of(2026, 7, 1)
            ),
            genauigkeit
        )
    }

    @Test
    fun `Schaltjahre werden korrekt geteilt`() {
        // 2028 hat 366 Tage; am 1. Juli sind 183 vergangen: 30 * 183 / 366 = 15.
        assertEquals(
            15.0,
            VacationMath.accruedLimit(
                annual = 30.0,
                carryover = 0.0,
                untilDate = LocalDate.of(2028, 7, 1),
                today = LocalDate.of(2028, 12, 31)
            ),
            genauigkeit
        )
    }
}
