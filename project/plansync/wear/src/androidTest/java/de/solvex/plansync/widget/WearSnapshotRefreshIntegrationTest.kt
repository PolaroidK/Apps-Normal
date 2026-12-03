package de.solvex.plansync.widget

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
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class WearSnapshotRefreshIntegrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var app: FirebaseApp
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private val uid = "watch-testkonto"
    private val path = "groups/$uid/members/$uid/schedule/testschicht"
    private val now = Instant.now()

    @Before fun prepare() {
        app = WearRefreshTestBackend.app
        auth = WearRefreshTestBackend.auth
        db = WearRefreshTestBackend.db
        Tasks.await(db.enableNetwork(), 5, TimeUnit.SECONDS)
        Tasks.await(auth.signInWithEmailAndPassword("watch-test@example.invalid", "SynthetischerTest-2026!"), 10, TimeUnit.SECONDS)
        WearSnapshotStore.clear(context, notify = {})
        writeShift("Serverstand A")
    }

    @After fun clean() {
        WearSnapshotStore.clear(context, notify = {})
        if (::auth.isInitialized) auth.signOut()
    }

    @Test fun backgroundRequestReadsEditsAndDeletionWithoutAnActivity() {
        assertEquals("Serverstand A", WearSnapshotRefresh.refresh(context, auth, db, now).get(8, TimeUnit.SECONDS).shifts.single().customLabel)
        writeShift("Serverstand B")
        assertEquals("Serverstand B", WearSnapshotRefresh.refresh(context, auth, db, now).get(8, TimeUnit.SECONDS).shifts.single().customLabel)
        val connection = localDocument().apply { requestMethod = "DELETE" }
        try { assertEquals(200, connection.responseCode) } finally { connection.disconnect() }
        assertTrue(WearSnapshotRefresh.refresh(context, auth, db, now).get(8, TimeUnit.SECONDS).shifts.isEmpty())
    }

    @Test fun offlineRequestUsesCacheAndSignOutRemovesLiveAccountData() {
        WearSnapshotRefresh.refresh(context, auth, db, now).get(8, TimeUnit.SECONDS)
        Tasks.await(db.disableNetwork())
        assertEquals("Serverstand A", WearSnapshotRefresh.refresh(context, auth, db, now, 100).get(2, TimeUnit.SECONDS).shifts.single().customLabel)
        auth.signOut()
        assertTrue(WearSnapshotRefresh.refresh(context, auth, db, now).get(2, TimeUnit.SECONDS).shifts.isEmpty())
        assertEquals("", WearSnapshotStore.read(context).uid)
    }

    @Test fun newerPhoneSnapshotCannotBeOverwrittenByAnOlderRead() {
        val revision = WearSnapshotStore.revision(context)
        val newer = WearScheduleSnapshot(uid = uid, shifts = listOf(Shift(userId = uid, type = ShiftType.CUSTOM,
            customLabel = "Neuer Handy-Stand", startTimeEpoch = now.epochSecond, endTimeEpoch = now.epochSecond + 3600)))
        WearSnapshotStore.save(context, newer, "phone", notify = {})
        assertFalse(WearSnapshotStore.save(context, WearScheduleSnapshot(uid = uid), notify = {}, expectedRevision = revision))
        assertEquals("Neuer Handy-Stand", WearSnapshotStore.read(context).shifts.single().customLabel)
    }

    private fun localDocument(): HttpURLConnection = (URL("http://10.0.2.2:8080/v1/projects/demo-plansync-rules-test/databases/(default)/documents/$path").openConnection() as HttpURLConnection).apply {
        setRequestProperty("Authorization", "Bearer owner")
        connectTimeout = 3000; readTimeout = 3000
    }

    private fun writeShift(label: String) {
        val fields = JSONObject()
        fun string(name: String, value: String) { fields.put(name, JSONObject().put("stringValue", value)) }
        string("id", "testschicht"); string("userId", uid); string("userName", "Watchprobe")
        string("syncGroupId", uid); string("company", "DB Sicherheit"); string("type", "CUSTOM"); string("customLabel", label)
        fields.put("startTimeEpoch", JSONObject().put("integerValue", (now.epochSecond - 60).toString()))
        fields.put("endTimeEpoch", JSONObject().put("integerValue", (now.epochSecond + 3600).toString()))
        val connection = localDocument().apply { requestMethod = "PATCH"; doOutput = true; setRequestProperty("Content-Type", "application/json") }
        try {
            connection.outputStream.use { it.write(JSONObject().put("fields", fields).toString().toByteArray()) }
            assertEquals(200, connection.responseCode)
        } finally { connection.disconnect() }
    }
}

/** Die Demo-App bleibt während des gesamten Instrumentierungsprozesses gültig. */
private object WearRefreshTestBackend {
    val app: FirebaseApp = FirebaseApp.initializeApp(ApplicationProvider.getApplicationContext<Context>(),
        FirebaseOptions.Builder().setProjectId("demo-plansync-rules-test")
            .setApplicationId("1:123:android:abcdef").setApiKey("synthetic-emulator-key").build(), "wear-refresh-tests")
    val auth: FirebaseAuth = FirebaseAuth.getInstance(app).apply { useEmulator("10.0.2.2", 9099) }
    val db: FirebaseFirestore = FirebaseFirestore.getInstance(app).apply { useEmulator("10.0.2.2", 8080) }
}
