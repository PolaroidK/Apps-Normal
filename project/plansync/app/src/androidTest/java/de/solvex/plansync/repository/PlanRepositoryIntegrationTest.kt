package de.solvex.plansync.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.data.PlanSyncCompany
import de.solvex.plansync.util.PlanSyncTime
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Prüft die tatsächlichen Android-Datenzugriffe ausschließlich gegen lokale Demo-Emulatoren. */
@RunWith(AndroidJUnit4::class)
class PlanRepositoryIntegrationTest {
    private lateinit var app: FirebaseApp
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private val uid = "app-testkonto"

    @Before fun prepare() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        app = RepositoryTestBackend.app
        auth = RepositoryTestBackend.auth
        db = RepositoryTestBackend.db
        Tasks.await(db.enableNetwork(), 5, TimeUnit.SECONDS)
        Tasks.await(auth.signInWithEmailAndPassword("app-test@example.invalid", "SynthetischerTest-2026!"), 20, TimeUnit.SECONDS)
    }

    @After fun close() {
        if (::auth.isInitialized) auth.signOut()
    }

    @Test fun rangeDeletionPreservesTheFollowingMidnight() {
        val day = LocalDate.of(2026, 6, 15)
        val schedule = db.collection("groups").document(uid).collection("members").document(uid).collection("schedule")
        val first = Shift(id = "heute", userId = uid, syncGroupId = uid,
            startTimeEpoch = PlanSyncTime.dayStartEpoch(day), endTimeEpoch = PlanSyncTime.dayStartEpoch(day) + 3600)
        val next = first.copy(id = "morgen", startTimeEpoch = PlanSyncTime.dayStartEpoch(day.plusDays(1)),
            endTimeEpoch = PlanSyncTime.dayStartEpoch(day.plusDays(1)) + 3600)
        Tasks.await(schedule.document("heute").set(first), 10, TimeUnit.SECONDS)
        Tasks.await(schedule.document("morgen").set(next), 10, TimeUnit.SECONDS)
        val failed = AtomicBoolean(false)
        ScheduleRepository(db).deleteRange(uid, uid, day, day) { failed.set(true) }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (Tasks.await(schedule.document("heute").get(), 5, TimeUnit.SECONDS).exists() && System.nanoTime() < deadline) Thread.sleep(100)
        assertFalse(failed.get())
        assertFalse(Tasks.await(schedule.document("heute").get(), 5, TimeUnit.SECONDS).exists())
        assertTrue(Tasks.await(schedule.document("morgen").get(), 5, TimeUnit.SECONDS).exists())
    }

    @Test fun renewingPartnerCodeReservesTheNewCodeAndExpiresThePreviousCode() {
        val repository = PartnerRepository(db, auth)
        fun request(existing: String?, replace: Boolean): String {
            val done = CountDownLatch(1)
            var value: String? = null
            repository.code(uid, "Appprobe", "DB Sicherheit", existing, replace) { value = it; done.countDown() }
            assertTrue(done.await(20, TimeUnit.SECONDS))
            return requireNotNull(value)
        }
        val first = request(null, false)
        val second = request(first, true)
        assertTrue(repository.validCode(first))
        assertTrue(repository.validCode(second))
        assertNotEquals(first, second)
        assertFalse(Tasks.await(db.collection("sync_codes").document(first).get(), 5, TimeUnit.SECONDS).exists())
        assertTrue(Tasks.await(db.collection("used_sync_codes").document(first).get(), 5, TimeUnit.SECONDS).exists())
        assertEquals(uid, Tasks.await(db.collection("sync_codes").document(second).get(), 5, TimeUnit.SECONDS).getString("uid"))
        assertEquals(second, Tasks.await(db.collection("users").document(uid).get(), 5, TimeUnit.SECONDS).getString("mySyncCode"))
    }

    @Test fun newMorningAndRenamedMorningLoadBesideAnUnknownFutureType() {
        val day = LocalDate.of(2026, 12, 1)
        val zone = java.time.ZoneId.systemDefault()
        val schedule = db.collection("groups").document(uid).collection("members").document(uid).collection("schedule")
        val morning = Shift(id = "neue-fruehschicht", userId = uid, syncGroupId = uid,
            company = PlanSyncCompany.BO_SERVICE, type = ShiftType.MORNING_4,
            startTimeEpoch = day.atTime(6, 0).atZone(zone).toEpochSecond(),
            endTimeEpoch = day.atTime(14, 30).atZone(zone).toEpochSecond())
        val morningTwo = morning.copy(id = "frueh-zwei", type = ShiftType.MORNING_3,
            startTimeEpoch = day.plusDays(1).atTime(6, 30).atZone(zone).toEpochSecond(),
            endTimeEpoch = day.plusDays(1).atTime(15, 0).atZone(zone).toEpochSecond())
        Tasks.await(schedule.document(morning.id).set(morning), 10, TimeUnit.SECONDS)
        Tasks.await(schedule.document(morningTwo.id).set(morningTwo), 10, TimeUnit.SECONDS)
        val future = Tasks.await(schedule.document(morning.id).get(), 5, TimeUnit.SECONDS).data!!.toMutableMap()
        future["id"] = "unbekannte-zukunftsschicht"
        future["type"] = "FUTURE_SHIFT_TYPE"
        Tasks.await(schedule.document("unbekannte-zukunftsschicht").set(future), 10, TimeUnit.SECONDS)
        val loaded = AtomicReference<List<Shift>>()
        val failure = AtomicReference<String>()
        val done = CountDownLatch(1)
        val stop = ScheduleRepository(db).observe(null, uid, { shifts, fromCache ->
            if (!fromCache && shifts.any { it.id == morning.id } && shifts.any { it.id == morningTwo.id }) {
                loaded.set(shifts)
                done.countDown()
            }
        }, { failure.set(it); done.countDown() })
        try {
            assertTrue("Dienstplan nicht vollständig vom Emulator geladen", done.await(20, TimeUnit.SECONDS))
            assertNull(failure.get())
            val shifts = requireNotNull(loaded.get())
            val actual = shifts.single { it.id == morning.id }
            assertEquals(ShiftType.MORNING_4, actual.type)
            assertEquals("Früh", actual.displayLabel)
            assertEquals(java.time.LocalTime.of(6, 0), actual.startTime.toLocalTime())
            assertEquals(java.time.LocalTime.of(14, 30), actual.endTime.toLocalTime())
            assertEquals("Früh 2", shifts.single { it.id == morningTwo.id }.displayLabel)
            assertFalse(shifts.any { it.id == "unbekannte-zukunftsschicht" })
        } finally {
            stop()
            for (id in listOf(morning.id, morningTwo.id, "unbekannte-zukunftsschicht")) {
                Tasks.await(schedule.document(id).delete(), 10, TimeUnit.SECONDS)
            }
        }
    }
}

/** Die Demo-App bleibt während des gesamten Instrumentierungsprozesses gültig. */
private object RepositoryTestBackend {
    val app: FirebaseApp = FirebaseApp.initializeApp(ApplicationProvider.getApplicationContext<Context>(),
        FirebaseOptions.Builder().setProjectId("demo-plansync")
            .setApplicationId("1:123:android:abcdef").setApiKey("synthetic-emulator-key").build(), "plan-repository-tests")
    val auth: FirebaseAuth = FirebaseAuth.getInstance(app).apply { useEmulator("10.0.2.2", 9099) }
    val db: FirebaseFirestore = FirebaseFirestore.getInstance(app).apply { useEmulator("10.0.2.2", 8080) }
}
