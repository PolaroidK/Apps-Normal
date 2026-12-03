package de.solvex.plansync.funktionen.feiertage

import de.solvex.plansync.util.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidaysTest {

    @Test
    fun `Ostersonntag stimmt mit bekannten Jahren ueberein`() {
        assertEquals(LocalDate.of(2024, 3, 31), Holidays.easterSunday(2024))
        assertEquals(LocalDate.of(2025, 4, 20), Holidays.easterSunday(2025))
        assertEquals(LocalDate.of(2026, 4, 5), Holidays.easterSunday(2026))
        assertEquals(LocalDate.of(2027, 3, 28), Holidays.easterSunday(2027))
    }

    @Test
    fun `Ostersonntag ist immer ein Sonntag`() {
        (2020..2040).forEach { jahr ->
            assertEquals(
                "Ostern $jahr liegt nicht auf einem Sonntag",
                java.time.DayOfWeek.SUNDAY,
                Holidays.easterSunday(jahr).dayOfWeek
            )
        }
    }

    @Test
    fun `bewegliche Feiertage haengen am Ostersonntag`() {
        val feiertage = Holidays.berlin(2026)
        assertEquals("Karfreitag", feiertage[LocalDate.of(2026, 4, 3)])
        assertEquals("Ostermontag", feiertage[LocalDate.of(2026, 4, 6)])
        assertEquals("Christi Himmelfahrt", feiertage[LocalDate.of(2026, 5, 14)])
        assertEquals("Pfingstmontag", feiertage[LocalDate.of(2026, 5, 25)])
    }

    @Test
    fun `feste Feiertage sind vollstaendig`() {
        val feiertage = Holidays.berlin(2026)
        assertEquals("Neujahr", feiertage[LocalDate.of(2026, 1, 1)])
        assertEquals("Internationaler Frauentag", feiertage[LocalDate.of(2026, 3, 8)])
        assertEquals("Tag der Arbeit", feiertage[LocalDate.of(2026, 5, 1)])
        assertEquals("Tag der Deutschen Einheit", feiertage[LocalDate.of(2026, 10, 3)])
        assertEquals("1. Weihnachtstag", feiertage[LocalDate.of(2026, 12, 25)])
        assertEquals("2. Weihnachtstag", feiertage[LocalDate.of(2026, 12, 26)])
        assertEquals(10, feiertage.size)
    }

    @Test
    fun `mehrere Jahre werden aufsteigend zusammengefasst`() {
        val feiertage = Holidays.berlin(2025..2027)
        assertEquals(30, feiertage.size)

        val daten = feiertage.keys.toList()
        assertEquals(daten.sorted(), daten)
        assertTrue(feiertage.containsKey(LocalDate.of(2025, 1, 1)))
        assertTrue(feiertage.containsKey(LocalDate.of(2027, 12, 26)))
    }

    @Test
    fun `ein Arbeitstag ist kein Feiertag`() {
        val feiertage = Holidays.berlin(2026)
        assertEquals(null, feiertage[LocalDate.of(2026, 7, 29)])
    }
}
