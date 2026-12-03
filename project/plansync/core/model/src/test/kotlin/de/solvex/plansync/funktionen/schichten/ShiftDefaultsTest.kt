package de.solvex.plansync.funktionen.schichten

import de.solvex.plansync.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ShiftDefaultsTest {

    @Test
    fun `DB Sicherheit bekommt seine eigenen Zeiten`() {
        val frueh = ShiftDefaults.forCompany(PlanSyncCompany.DB_SICHERHEIT, ShiftType.MORNING)
        assertEquals(LocalTime.of(6, 0), frueh?.start)
        assertEquals(LocalTime.of(14, 0), frueh?.end)
    }

    @Test
    fun `B und O Service bekommt seine eigenen Zeiten`() {
        val frueh = ShiftDefaults.forCompany(PlanSyncCompany.BO_SERVICE, ShiftType.MORNING)
        assertEquals(LocalTime.of(7, 0), frueh?.start)
        assertEquals(LocalTime.of(15, 30), frueh?.end)
    }

    @Test
    fun `Nachtschicht endet am Folgetag`() {
        val nacht = ShiftDefaults.forCompany(PlanSyncCompany.DB_SICHERHEIT, ShiftType.NIGHT)
        assertEquals(LocalTime.of(20, 30), nacht?.start)
        assertEquals(LocalTime.of(6, 30), nacht?.end)
        assertTrue("Die Nachtschicht muss über Mitternacht laufen", nacht!!.end.isBefore(nacht.start))
    }

    @Test
    fun `Abwesenheit ist ganztaegig ohne Uhrzeit`() {
        listOf(ShiftType.FREE, ShiftType.VACATION, ShiftType.SICK).forEach { art ->
            PlanSyncCompany.all.forEach { unternehmen ->
                val zeiten = ShiftDefaults.forCompany(unternehmen, art)
                assertEquals("$unternehmen/$art beginnt nicht um Mitternacht", LocalTime.MIDNIGHT, zeiten?.start)
                assertEquals("$unternehmen/$art endet nicht um Mitternacht", LocalTime.MIDNIGHT, zeiten?.end)
            }
        }
    }

    @Test
    fun `Schichtarten ohne Vorbelegung liefern nichts`() {
        assertNull(ShiftDefaults.forCompany(PlanSyncCompany.DB_SICHERHEIT, ShiftType.MORNING_2))
        assertNull(ShiftDefaults.forCompany(PlanSyncCompany.BO_SERVICE, ShiftType.NIGHT))
        assertNull(ShiftDefaults.forCompany(PlanSyncCompany.DB_SICHERHEIT, ShiftType.CUSTOM))
    }

    @Test
    fun `unbekanntes Unternehmen faellt nicht auf die Nase`() {
        val zeiten = ShiftDefaults.forCompany("Neue Firma", ShiftType.MORNING)
        assertNull(zeiten)
    }

    @Test
    fun `jede vorbelegte Schichtart hat sinnvolle Zeiten`() {
        PlanSyncCompany.all.forEach { unternehmen ->
            ShiftDefaults.forCompany(unternehmen).forEach { (art, zeiten) ->
                assertTrue(
                    "$unternehmen/$art hat keine gültige Startzeit",
                    zeiten.start.hour in 0..23 && zeiten.start.minute in 0..59
                )
            }
        }
    }
}
