package de.solvex.plansync.funktionen.uhrkachel

import de.solvex.plansync.widget.*
import de.solvex.plansync.data.Shift
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class WearTileScheduleTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(value: String) = Instant.parse(value)
    private fun shift(id: String, start: String, end: String, uid: String = "ich") = Shift(
        id = id, userId = uid, startTimeEpoch = at(start).epochSecond, endTimeEpoch = at(end).epochSecond,
    )

    @Test fun `abgelaufene Schicht verschwindet genau am Ende`() {
        val morning = shift("früh", "2026-11-06T06:00:00Z", "2026-11-06T14:00:00Z")
        val late = shift("spät", "2026-11-06T15:00:00Z", "2026-11-06T22:00:00Z")
        val snapshot = WearScheduleSnapshot(uid = "ich", shifts = listOf(late, morning))
        assertEquals("früh", snapshot.upcoming(true, at("2026-11-06T13:59:59Z"))?.id)
        assertEquals("spät", snapshot.upcoming(true, at("2026-11-06T14:00:00Z"))?.id)
        assertNull(snapshot.upcoming(true, at("2026-11-06T22:00:00Z")))
    }

    @Test fun `Nachtschicht bleibt über Mitternacht bis zum Schichtende sichtbar`() {
        val night = shift("nacht", "2026-11-06T21:00:00Z", "2026-11-07T05:00:00Z")
        val snapshot = WearScheduleSnapshot(uid = "ich", shifts = listOf(night))
        assertEquals("nacht", snapshot.upcoming(true, at("2026-11-07T02:00:00Z"))?.id)
        assertNull(snapshot.upcoming(true, at("2026-11-07T05:00:00Z")))
    }

    @Test fun `eigene und Partnerschichten bleiben getrennt`() {
        val snapshot = WearScheduleSnapshot(uid = "ich", shifts = listOf(
            shift("eigen", "2026-11-06T10:00:00Z", "2026-11-06T14:00:00Z"),
            shift("partner", "2026-11-06T09:00:00Z", "2026-11-06T15:00:00Z", "partner"),
        ))
        assertEquals("eigen", snapshot.upcoming(true, at("2026-11-06T11:00:00Z"))?.id)
        assertEquals("partner", snapshot.upcoming(false, at("2026-11-06T11:00:00Z"))?.id)
        assertNull(snapshot.copy(uid = "").upcoming(true, at("2026-11-06T11:00:00Z")))
    }

    @Test fun `leere und ungültige Daten erzeugen keine Geisterschichten`() {
        val snapshot = WearScheduleSnapshot(uid = "ich", shifts = listOf(Shift(userId = "ich"), Shift(userId = "ich", startTimeEpoch = 100, endTimeEpoch = 50)))
        assertNull(snapshot.upcoming(true, Instant.ofEpochSecond(1)))
        assertNull(snapshot.copy(shifts = emptyList()).upcoming(false, Instant.ofEpochSecond(1)))
    }

    @Test fun `Timeline ist lückenlos und berücksichtigt Ende und Mitternacht ohne Activity`() {
        val now = at("2026-11-06T12:00:00Z")
        val end = at("2026-11-06T14:00:00Z")
        val snapshot = WearScheduleSnapshot(uid = "ich", shifts = listOf(shift("früh", "2026-11-06T06:00:00Z", end.toString())))
        val frames = WearTileSchedule.frames(snapshot, now, zone)
        assertEquals(now.toEpochMilli(), frames.first().startMillis)
        assertTrue(frames.any { it.startMillis == end.toEpochMilli() })
        assertTrue(frames.any { it.startMillis == at("2026-11-06T23:00:00Z").toEpochMilli() })
        frames.zipWithNext().forEach { (before, after) -> assertEquals(before.endMillis, after.startMillis) }
        assertTrue(frames.all { it.endMillis > it.startMillis })
    }

    @Test fun `Sommerzeitwechsel verwendet lokale Mitternacht statt fester 24 Stunden`() {
        val frames = WearTileSchedule.frames(WearScheduleSnapshot(), at("2026-10-24T22:00:00Z"), zone)
        assertTrue(frames.any { it.endMillis == at("2026-10-25T23:00:00Z").toEpochMilli() })
        assertEquals(at("2026-10-26T23:00:00Z").toEpochMilli(), frames.last().endMillis)
    }
}
