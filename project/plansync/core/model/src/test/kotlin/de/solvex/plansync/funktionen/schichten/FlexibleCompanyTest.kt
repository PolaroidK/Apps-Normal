package de.solvex.plansync.funktionen.schichten

import de.solvex.plansync.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalTime

class FlexibleCompanyTest {
    @Test fun `BO Fruehschichten sind chronologisch benannt ohne DB umzubenennen`() {
        val types = listOf(ShiftType.MORNING_4, ShiftType.MORNING_3, ShiftType.MORNING, ShiftType.MORNING_2)
        assertEquals(listOf("Früh", "Früh 2", "Früh 3", "Früh 4"), types.map { it.labelForCompany(PlanSyncCompany.BO_SERVICE) })
        assertEquals(listOf(LocalTime.of(6,0), LocalTime.of(6,30), LocalTime.of(7,0), LocalTime.of(8,0)), types.map { ShiftDefaults.forCompany(PlanSyncCompany.BO_SERVICE, it)!!.start })
        assertEquals(LocalTime.of(14,30), ShiftDefaults.forCompany(PlanSyncCompany.BO_SERVICE, ShiftType.MORNING_4)!!.end)
        assertEquals("Früh 4", ShiftType.MORNING_4.labelForCompany(PlanSyncCompany.DB_SICHERHEIT))
        assertNull(ShiftDefaults.forCompany(PlanSyncCompany.DB_SICHERHEIT, ShiftType.MORNING_4))
        assertEquals("Früh", ShiftType.MORNING.labelForCompany(PlanSyncCompany.DB_SICHERHEIT))
        assertEquals(LocalTime.of(10,30), ShiftDefaults.forCompany(PlanSyncCompany.BO_SERVICE, ShiftType.MIDDLE_2)!!.start)
        assertEquals(LocalTime.of(23,0), ShiftDefaults.forCompany(PlanSyncCompany.BO_SERVICE, ShiftType.LATE_3)!!.end)
    }
    @Test fun `eigene Pause gilt auch bei spaeterem Firmenwechsel`() {
        val shift = Shift(company = "Musterteam", type = ShiftType.CUSTOM, customLabel = "Werkstatt", startTimeEpoch = 3600, endTimeEpoch = 34200, breakMinutes = 60)
        assertEquals(7.5, shift.calculateDurationHours("DB Sicherheit"), 0.001)
        assertEquals(8.5, shift.copy(breakMinutes = null).calculateDurationHours("Musterteam"), 0.001)
        assertEquals(0.0, shift.copy(breakMinutes = 900).calculateDurationHours("Musterteam"), 0.001)
    }
    @Test fun `frei benannter Urlaub bleibt Urlaub`() {
        val shift = Shift(company = "Musterteam", type = ShiftType.VACATION, customLabel = "Auszeit")
        assertEquals("Auszeit", shift.displayLabel)
        assertEquals(ShiftType.VACATION, shift.type)
        assertEquals("Früh 3", Shift(company = PlanSyncCompany.BO_SERVICE, type = ShiftType.MORNING).displayLabel)
    }
    @Test fun `Firmennamen sind eindeutig und unbekannte Firmen erben keine BO Zeiten`() {
        assertTrue(PlanSyncCompany.isValidCustomName("Musterteam"))
        assertFalse(PlanSyncCompany.isValidCustomName("  "))
        assertFalse(PlanSyncCompany.isValidCustomName("db sicherheit"))
        assertNull(ShiftDefaults.forCompany("Musterteam", ShiftType.MORNING))
    }
}
