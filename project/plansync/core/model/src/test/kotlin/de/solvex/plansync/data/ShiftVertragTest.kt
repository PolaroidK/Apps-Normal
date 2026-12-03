package de.solvex.plansync.data

import de.solvex.plansync.TestVertrag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prüft die Android-Seite gegen den gemeinsamen Vertrag unter `project/plansync/docs/`.
 * Dieselben Dateien prüfen die WebApp und die Cloud Functions. Weicht eine
 * Seite ab, schlägt genau ihr Test fehl.
 */
class ShiftVertragTest {

    @Test
    fun `Schichtarten stimmen mit dem gemeinsamen Vertrag ueberein`() {
        val erwartet = TestVertrag.schichtarten()
            .associate { it.getValue("id") to it.getValue("bezeichnung") }
        val vorhanden = ShiftType.entries.associate { it.name to it.label }

        assertEquals("Schichtarten weichen vom Vertrag ab", erwartet, vorhanden)
    }

    @Test
    fun `Arbeitszeit wird wie im Vertrag beschrieben gerechnet`() {
        val toleranz = TestVertrag.toleranzStunden()

        TestVertrag.arbeitszeitFaelle().forEach { fall ->
            val schicht = Shift(
                company = fall.getValue("unternehmen"),
                type = ShiftType.valueOf(fall.getValue("typ")),
                startTimeEpoch = fall.getValue("startEpoch").toLong(),
                endTimeEpoch = fall.getValue("endEpoch").toLong()
            )

            assertEquals(
                fall.getValue("name"),
                fall.getValue("erwarteteStunden").toDouble(),
                schicht.calculateDurationHours(fall.getValue("unternehmen")),
                toleranz
            )
        }
    }

    @Test
    fun `Vertragsdatei enthaelt Faelle`() {
        assertTrue("Ohne Prüffälle prüft der Vertragstest nichts", TestVertrag.arbeitszeitFaelle().size >= 5)
        assertTrue("Ohne Schichtarten prüft der Vertragstest nichts", TestVertrag.schichtarten().size >= 5)
    }

    @Test
    fun `Eigener Text nutzt die freie Bezeichnung`() {
        val schicht = Shift(type = ShiftType.CUSTOM, customLabel = "Rufbereitschaft")
        assertEquals("Rufbereitschaft", schicht.displayLabel)

        val ohneText = Shift(type = ShiftType.CUSTOM, customLabel = "  ")
        assertEquals(ShiftType.CUSTOM.label, ohneText.displayLabel)

        val fruehschicht = Shift(type = ShiftType.MORNING, customLabel = "wird ignoriert")
        assertEquals(ShiftType.MORNING.label, fruehschicht.displayLabel)
    }
}
