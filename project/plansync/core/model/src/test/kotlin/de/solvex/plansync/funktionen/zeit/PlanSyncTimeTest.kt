package de.solvex.plansync.funktionen.zeit

import de.solvex.plansync.util.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class PlanSyncTimeTest {
    @Test
    fun parseTimeInput_acceptsClockAndCompactFormats() {
        assertEquals(LocalTime.of(7, 5), PlanSyncTime.parseTimeInput("7:05"))
        assertEquals(LocalTime.of(7, 5), PlanSyncTime.parseTimeInput("705"))
        assertEquals(LocalTime.of(17, 45), PlanSyncTime.parseTimeInput("1745"))
    }

    @Test
    fun parseTimeInput_rejectsInvalidTime() {
        assertNull(PlanSyncTime.parseTimeInput("25:90"))
        assertNull(PlanSyncTime.parseTimeInput("Früh"))
    }

    @Test
    fun formatTime_usesTwentyFourHourClock() {
        assertEquals("07:05", PlanSyncTime.formatTime(LocalTime.of(7, 5)))
    }
}
