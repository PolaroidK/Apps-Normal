package de.solvex.plansync.funktionen.schichten

import de.solvex.plansync.data.*
import org.junit.Assert.assertEquals
import org.junit.Test

class ShiftBreakTest {
    @Test fun `Vorbelegung respektiert beide Grenzen und DB`() {
        for (company in listOf(PlanSyncCompany.BO_SERVICE, "Musterteam")) {
            for ((minutes, expected) in listOf(0L to 0, 300L to 0, 360L to 0, 361L to 30, 540L to 30, 541L to 45, 600L to 45)) {
                assertEquals("$company bei $minutes Minuten", expected, ShiftBreakDefaults.minutes(company, minutes))
            }
        }
        assertEquals(0, ShiftBreakDefaults.minutes(PlanSyncCompany.DB_SICHERHEIT, 600))
    }

    @Test fun `Gespeicherte BO Pause hat Vorrang auch mit null Minuten`() {
        val shift = Shift(company = PlanSyncCompany.BO_SERVICE, startTimeEpoch = 0, endTimeEpoch = 36000, breakMinutes = 60)
        assertEquals(9.0, shift.calculateDurationHours(shift.company), 0.001)
        assertEquals(10.0, shift.copy(breakMinutes = 0).calculateDurationHours(shift.company), 0.001)
        assertEquals(9.25, shift.copy(breakMinutes = null).calculateDurationHours(shift.company), 0.001)
    }

    @Test fun `DB bleibt ohne Pausenabzug`() {
        val shift = Shift(company = PlanSyncCompany.DB_SICHERHEIT, startTimeEpoch = 0, endTimeEpoch = 36000, breakMinutes = 60)
        assertEquals(10.0, shift.calculateDurationHours(shift.company), 0.001)
    }
}
