package de.solvex.plansync.funktionen.farben

import de.solvex.plansync.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Die Kennfarben der Schichtarten lagen früher als Compose-Palette in der
 * Smartphone-App. Sie stehen jetzt im geteilten Modell, damit die Uhr dieselbe
 * Schicht nicht anders einfärbt. Diese Tests halten die Werte fest.
 */
class ShiftTypeColorTest {

    @Test
    fun `jede Schichtart hat eine deckende Farbe`() {
        ShiftType.entries.forEach { type ->
            val alpha = (type.colorArgb ushr 24) and 0xFF
            assertEquals("${type.name} muss voll deckend sein", 0xFFL, alpha)
        }
    }

    @Test
    fun `die Farben entsprechen der bisherigen Palette`() {
        assertEquals(0xFFBFDDF5, ShiftType.MORNING.colorArgb)
        assertEquals(0xFFB9E3E6, ShiftType.MIDDLE.colorArgb)
        assertEquals(0xFFF7D6A6, ShiftType.LATE.colorArgb)
        assertEquals(0xFFF8E7A6, ShiftType.LATE_2.colorArgb)
        assertEquals(0xFFC8C3E6, ShiftType.NIGHT.colorArgb)
        assertEquals(0xFFD7D0C8, ShiftType.DISPO.colorArgb)
        assertEquals(0xFFF1B5A7, ShiftType.EMERGENCY.colorArgb)
        assertEquals(0xFFD9B8DD, ShiftType.SCHOOL.colorArgb)
        assertEquals(0xFFE6DED5, ShiftType.FREE.colorArgb)
        assertEquals(0xFFBFD8B8, ShiftType.VACATION.colorArgb)
        assertEquals(0xFFF3C3C0, ShiftType.SICK.colorArgb)
    }

    @Test
    fun `die zweite Fruehschicht teilt die Farbe der ersten`() {
        assertEquals(ShiftType.MORNING.colorArgb, ShiftType.MORNING_2.colorArgb)
    }

    @Test
    fun `eine eigene Bezeichnung faellt auf die Farbe eines freien Tages zurueck`() {
        assertEquals(ShiftType.FREE.colorArgb, ShiftType.CUSTOM.colorArgb)
    }

    @Test
    fun `Schichtarten mit Arbeitszeit sind farblich unterscheidbar`() {
        val working = listOf(
            ShiftType.MORNING,
            ShiftType.MIDDLE,
            ShiftType.LATE,
            ShiftType.LATE_2,
            ShiftType.NIGHT
        )
        val distinct = working.map { it.colorArgb }.distinct()
        assertTrue(
            "Regulär besetzte Schichten dürfen nicht dieselbe Farbe tragen",
            distinct.size == working.size
        )
    }
}
