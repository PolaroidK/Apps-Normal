package de.solvex.plansync.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.tiles.RequestBuilders
import com.google.android.gms.wearable.DataMap
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.tile.tile
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class WearSnapshotIntegrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val now = Instant.parse("2026-11-06T12:00:00Z")
    private val request = RequestBuilders.TileRequest.Builder().setDeviceConfiguration(
        DeviceParametersBuilders.DeviceParameters.Builder().setScreenWidthDp(225).setScreenHeightDp(225)
            .setScreenDensity(2f).setFontScale(1f).build()
    ).build()

    @Before @After fun clear() {
        context.getSharedPreferences("wear_plan_snapshot", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun phone(count: Int = 1, uid: String = "testkonto") = DataMap().apply {
        putString("uid", uid); putString("userName", "Testkonto"); putString("partnerName", "Testpartner")
        putInt("shiftCount", count)
        repeat(count) { index ->
            putString("shift${index}Id", "test-$index"); putString("shift${index}UserId", uid)
            putString("shift${index}Type", "CUSTOM"); putString("shift${index}CustomLabel", "Testschicht$index")
            putLong("shift${index}StartTimeEpoch", now.epochSecond + 3600 * index)
            putLong("shift${index}EndTimeEpoch", now.epochSecond + 3600 * (index + 1))
        }
    }

    @Test fun backgroundSnapshotIsVisibleBeforeUpdateRequestWithoutOpeningActivity() {
        var updates = 0
        WearSnapshotStore.applyPhoneSnapshot(context, phone(), notify = {
            updates++
            assertEquals("test-0", WearSnapshotStore.read(it).upcoming(true, now)?.id)
        })
        assertEquals(1, updates)
        assertTrue(tileBytes(tile(request, context, now)).contains("Testschicht0"))
    }

    @Test fun editingDeletingAndAccountSwitchReplaceTheWholeStoredSnapshot() {
        WearSnapshotStore.applyPhoneSnapshot(context, phone(3), notify = {})
        WearSnapshotStore.applyPhoneSnapshot(context, phone().apply { putString("shift0CustomLabel", "Geändert") }, notify = {})
        assertEquals(1, WearSnapshotStore.read(context).shifts.size)
        assertFalse(context.getSharedPreferences("wear_plan_snapshot", Context.MODE_PRIVATE).contains("shift2Type"))
        assertTrue(tileBytes(tile(request, context, now)).contains("Geändert"))
        WearSnapshotStore.applyPhoneSnapshot(context, phone(0), notify = {})
        assertNull(WearSnapshotStore.read(context).upcoming(true, now))
        assertFalse(tileBytes(tile(request, context, now)).contains("Geändert"))
        WearSnapshotStore.applyPhoneSnapshot(context, phone(1, "andereskonto"), notify = {})
        assertEquals("andereskonto", WearSnapshotStore.read(context).uid)
        WearSnapshotStore.applyPhoneSnapshot(context, phone(0, ""), notify = {})
        assertEquals("", WearSnapshotStore.read(context).uid)
        assertTrue(WearSnapshotStore.read(context).shifts.isEmpty())
    }

    @Test fun authenticatedWatchDoesNotAcceptAnotherPhonesAccount() {
        WearSnapshotStore.save(context, WearScheduleSnapshot(uid = "uhrkonto"), notify = {})
        assertNull(WearSnapshotStore.applyPhoneSnapshot(context, phone(), "uhrkonto", notify = { fail("Fremder Stand darf kein Update auslösen.") }))
        assertEquals("uhrkonto", WearSnapshotStore.read(context).uid)
    }

    @Test fun liveScheduleAndUnlinkAlsoRefreshTheTile() {
        var updates = 0
        val snapshot = WearScheduleSnapshot(uid = "testkonto", shifts = listOf(Shift(
            userId = "testkonto", type = ShiftType.CUSTOM, customLabel = "Liveprobe",
            startTimeEpoch = now.epochSecond, endTimeEpoch = now.epochSecond + 3600,
        )))
        WearSnapshotStore.save(context, snapshot, notify = { updates++ })
        assertTrue(tileBytes(tile(request, context, now)).contains("Liveprobe"))
        WearSnapshotStore.clear(context, notify = { updates++; assertTrue(WearSnapshotStore.read(it).shifts.isEmpty()) })
        assertEquals(2, updates)
        assertFalse(tileBytes(tile(request, context, now)).contains("Liveprobe"))
    }

    @Test fun timelineIncludesExpirationAndAFallbackAndRequestsPeriodicFreshness() {
        WearSnapshotStore.applyPhoneSnapshot(context, phone(), notify = {})
        val result = tile(request, context, now)
        assertEquals(WearTileSchedule.FRESHNESS_MILLIS, result.freshnessIntervalMillis)
        val entries = result.tileTimeline!!.timelineEntries
        assertTrue(entries.first().validity == null)
        assertTrue(entries.any { it.validity?.startMillis == (now.epochSecond + 3600) * 1000 })
        assertFalse(tileBytes(tile(request, context, now.plusSeconds(3600))).contains("Testschicht0"))
    }

    @Test fun invalidShiftDoesNotDiscardOtherValidShiftsAndReconnectUsesLatestSnapshot() {
        val malformed = phone(2).apply { putString("shift0Type", "UNBEKANNT") }
        WearSnapshotStore.applyPhoneSnapshot(context, malformed, notify = {})
        assertEquals("test-1", WearSnapshotStore.read(context).upcoming(true, now)?.id)
        WearSnapshotStore.applyPhoneSnapshot(context, phone().apply { putString("shift0CustomLabel", "Wiederverbunden") }, notify = {})
        assertTrue(tileBytes(tile(request, context, now)).contains("Wiederverbunden"))
    }

    @Test fun unchangedVisibleDataDoesNotTriggerAnUpdateLoop() {
        var updates = 0
        val snapshot = WearScheduleSnapshot(uid = "testkonto", shifts = listOf(Shift(userId = "testkonto", note = "Nicht im Tile", startTimeEpoch = now.epochSecond, endTimeEpoch = now.epochSecond + 3600)))
        WearSnapshotStore.save(context, snapshot, notify = { updates++ })
        val revision = WearSnapshotStore.revision(context)
        WearSnapshotStore.save(context, snapshot.copy(shifts = snapshot.shifts.map { it.copy(note = "Andere Notiz") }), notify = { updates++ })
        assertEquals(1, updates)
        assertEquals(revision, WearSnapshotStore.revision(context))
    }

    private fun tileBytes(value: Any): String {
        // Die tatsächlich ausgelieferten Protobuf-Texte prüfen, ohne interne Typen zu importieren.
        val proto = value.javaClass.getMethod("toProto").invoke(value)
        return (proto.javaClass.getMethod("toByteArray").invoke(proto) as ByteArray).toString(Charsets.UTF_8)
    }
}
