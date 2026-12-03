package de.solvex.plansync.widget

import de.solvex.plansync.data.Shift
import java.time.Instant
import java.time.ZoneId

/** Ein vollständiger Stand; leere Listen ersetzen zuvor gespeicherte Schichten. */
data class WearScheduleSnapshot(
    val uid: String = "",
    val userName: String = "Ich",
    val partnerName: String = "Partner",
    val company: String = "PlanSync",
    val themeName: String = "orange",
    val shifts: List<Shift> = emptyList(),
) {
    fun upcoming(own: Boolean, at: Instant): Shift? {
        if (uid.isBlank()) return null
        return shifts.asSequence()
            .filter { (it.userId == uid) == own }
            .filter { it.startTimeEpoch > 0 && it.endTimeEpoch > it.startTimeEpoch && it.endTimeEpoch > at.epochSecond }
            .minByOrNull { it.startTimeEpoch }
    }
}

data class WearTileFrame(val startMillis: Long, val endMillis: Long)

/** Zeitgrenzen werden im Tile hinterlegt; dafür muss keine Activity geöffnet sein. */
object WearTileSchedule {
    const val FRESHNESS_MILLIS = 30 * 60 * 1000L

    fun frames(snapshot: WearScheduleSnapshot, now: Instant, zone: ZoneId): List<WearTileFrame> {
        val horizon = now.atZone(zone).plusDays(2).toInstant().toEpochMilli()
        val boundaries = sortedSetOf(now.toEpochMilli(), horizon)
        snapshot.shifts.forEach { shift ->
            if (shift.endTimeEpoch > now.epochSecond && shift.endTimeEpoch <= horizon / 1000) {
                boundaries.add(shift.endTimeEpoch * 1000)
            }
        }
        var midnight = now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone)
        while (midnight.toInstant().toEpochMilli() < horizon) {
            boundaries.add(midnight.toInstant().toEpochMilli())
            midnight = midnight.toLocalDate().plusDays(1).atStartOfDay(zone)
        }
        return boundaries.zipWithNext { start, end -> WearTileFrame(start, end) }
    }
}
