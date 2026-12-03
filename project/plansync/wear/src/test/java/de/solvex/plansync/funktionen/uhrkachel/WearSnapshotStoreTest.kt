package de.solvex.plansync.funktionen.uhrkachel

import de.solvex.plansync.widget.*
import de.solvex.plansync.data.ShiftType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WearSnapshotStoreTest {

    @Test
    fun `Beschriftungen stammen aus dem gemeinsamen Modell`() {
        ShiftType.entries.forEach { art ->
            assertEquals("Beschriftung für $art weicht ab", art.label, WearSnapshotStore.labelFor(art.name))
        }
    }

    @Test
    fun `Berufsschule heisst auf der Uhr wie in der App`() {
        assertEquals("Berufsschule", WearSnapshotStore.labelFor("SCHOOL"))
    }

    @Test
    fun `eigener Text erscheint statt der Schichtart`() {
        assertEquals("Rufbereitschaft", WearSnapshotStore.labelFor("CUSTOM", "Rufbereitschaft"))
        assertEquals("Eigener Text", WearSnapshotStore.labelFor("CUSTOM", ""))
    }

    @Test
    fun `unbekannte Schichtart wird unveraendert durchgereicht`() {
        assertEquals("GIBT_ES_NICHT", WearSnapshotStore.labelFor("GIBT_ES_NICHT"))
    }

    @Test
    fun `ohne Zeiten bleibt die Zeitzeile leer`() {
        assertEquals("", WearShiftSnapshot("Früh", 0, 0, homeOffice = false, emergencyDuty = false).timeText)
        assertEquals("", WearShiftSnapshot("Früh", 1751356800, 0, homeOffice = false, emergencyDuty = false).timeText)
    }

    @Test
    fun `mit Zeiten entsteht eine lesbare Zeitspanne`() {
        val zeile = WearShiftSnapshot(
            type = "Früh",
            startEpoch = 1751356800,
            endEpoch = 1751385600,
            homeOffice = false,
            emergencyDuty = false
        ).timeText

        assertTrue("Unerwartetes Format: $zeile", Regex("""^\d{2}:\d{2} - \d{2}:\d{2}$""").matches(zeile))
    }
}
