package de.solvex.plansync.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Reale Repository-Aufrufe, Regeln und Listener; kein produktives Firebase-Projekt. */
@RunWith(AndroidJUnit4::class)
class PartnerReconnectionIntegrationTest {
    private class Client(val uid: String) {
        val app = FirebaseApp.initializeApp(ApplicationProvider.getApplicationContext<Context>(),
            FirebaseOptions.Builder().setProjectId("demo-plansync")
                .setApplicationId("1:123:android:abcdef").setApiKey("synthetic-emulator-key").build(), uid)
        val auth = FirebaseAuth.getInstance(app).apply { useEmulator("10.0.2.2", 9099) }
        val db = FirebaseFirestore.getInstance(app).apply { useEmulator("10.0.2.2", 8080) }
        val repository = PartnerRepository(db, auth)
        fun profile() = db.collection("users").document(uid)
        fun group(): String? = await(profile().get(Source.SERVER)).getString("syncGroupId")
        init { await(auth.signInWithEmailAndPassword(uid + "@example.invalid", "SynthetischerTest-2026!")) }
    }

    private val clients = mutableListOf<Client>()
    private val stops = mutableListOf<() -> Unit>()
    private fun pair(scenario: String) = listOf("owner", "guest").map { role ->
        Client("link-" + scenario + "-" + role).also { clients.add(it) }
    }

    @After fun close() {
        stops.forEach { it() }
        // Firebase Auth teilt pro Prozess Emulator-Zustand. Die Demo-Apps bleiben
        // wie RepositoryTestBackend bis zum Ende des Instrumentierungsprozesses gültig.
        clients.forEach { it.auth.signOut() }
    }

    private fun outcome(action: ((Boolean, String) -> Unit) -> Unit): Pair<Boolean, String> {
        val done = CountDownLatch(1)
        val result = AtomicReference<Pair<Boolean, String>>()
        action { ok, message -> result.set(ok to message); done.countDown() }
        assertTrue("Repository-Rückmeldung fehlt.", done.await(30, TimeUnit.SECONDS))
        return result.get()
    }

    private fun invite(sender: Client, recipient: Client): Map<String, String> {
        val done = CountDownLatch(1)
        val code = AtomicReference<String>()
        recipient.repository.code(recipient.uid, "Testperson", "Testbetrieb", null) { code.set(it); done.countDown() }
        assertTrue(done.await(20, TimeUnit.SECONDS))
        assertNotNull(code.get())
        val result = outcome { sender.repository.request(sender.uid, "Testperson", "Testbetrieb", code.get(), it) }
        assertTrue(result.second, result.first)
        val request = await(recipient.db.collection("sync_requests").document(recipient.uid).get(Source.SERVER))
        assertEquals(sender.group() ?: sender.uid, request.getString("fromGroupId"))
        return mapOf("fromUid" to sender.uid, "requestId" to requireNotNull(request.getString("requestId")))
    }

    private fun connect(sender: Client, recipient: Client, target: String) {
        val request = invite(sender, recipient)
        val errors = AtomicReference<String>()
        val stop = sender.repository.observeAccepted(sender.uid) { errors.set(it) }.also { stops.add(it) }
        val result = outcome { recipient.repository.accept(recipient.uid, "Testperson", "Testbetrieb", request, it) }
        assertTrue(result.second, result.first)
        val requestRef = recipient.db.collection("sync_requests").document(recipient.uid)
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
        while (await(requestRef.get(Source.SERVER)).exists() && errors.get() == null && System.nanoTime() < deadline) Thread.sleep(50)
        stop()
        assertNull(errors.get())
        assertFalse("Annahme wurde nicht abgeschlossen.", await(requestRef.get(Source.SERVER)).exists())
        assertEquals(target, sender.group())
        assertEquals(target, recipient.group())
    }

    private fun plan(client: Client, group: String, uid: String) =
        await(client.db.collection("groups").document(group).collection("members").document(uid).collection("schedule").get(Source.SERVER))
            .documents.associate { it.id to it.data }

    @Test fun repeatedAndReversedInvitesPreserveBothFullPlansAndMemberships() {
        val (owner, guest) = pair("repeat")
        val before = listOf(plan(owner, owner.uid, owner.uid), plan(owner, owner.uid, guest.uid))
        before.forEach { assertEquals(334, it.size); assertTrue(it.containsKey("2026-01-01")); assertTrue(it.containsKey("2026-11-30")) }
        val groupRef = owner.db.collection("groups").document(owner.uid)
        val groupBefore = await(groupRef.get(Source.SERVER)).data
        val membersBefore = await(groupRef.collection("members").get(Source.SERVER)).documents.associate { it.id to it.data }
        repeat(2) { connect(owner, guest, owner.uid); connect(guest, owner, owner.uid) }
        assertEquals(before, listOf(plan(guest, owner.uid, owner.uid), plan(guest, owner.uid, guest.uid)))
        assertEquals(groupBefore, await(groupRef.get(Source.SERVER)).data)
        assertEquals(membersBefore.mapValues { it.value?.get("joinedAt") },
            await(groupRef.collection("members").get(Source.SERVER)).documents.associate { it.id to it.get("joinedAt") })
    }

    @Test fun unlinkedProfilesReuseTheFormerSharedGroup() {
        val (owner, guest) = pair("unlinked")
        assertNull(owner.group()); assertNull(guest.group())
        connect(guest, owner, owner.uid)
        connect(owner, guest, owner.uid)
        assertEquals(334, plan(guest, owner.uid, guest.uid).size)
        assertEquals(334, plan(guest, owner.uid, owner.uid).size)
    }

    @Test fun separateOccupiedPlansAbortWithoutChangingEitherProfile() {
        val (owner, guest) = pair("separate")
        val request = invite(guest, owner)
        val result = outcome { owner.repository.accept(owner.uid, "Testperson", "Testbetrieb", request, it) }
        assertFalse(result.first)
        assertTrue(result.second.contains("Dienstpläne"))
        assertEquals(owner.uid, owner.group()); assertEquals(guest.uid, guest.group())
        assertEquals(334, plan(owner, owner.uid, owner.uid).size)
        assertEquals(334, plan(guest, guest.uid, guest.uid).size)
        assertEquals("pending", await(owner.db.collection("sync_requests").document(owner.uid).get(Source.SERVER)).getString("status"))
    }

    @Test fun staleAcceptanceCannotReplaceANewerProfileGroup() {
        val (owner, guest) = pair("stale")
        val request = invite(guest, owner)
        assertTrue(outcome { owner.repository.accept(owner.uid, "Testperson", "Testbetrieb", request, it) }.first)
        await(guest.profile().update("syncGroupId", guest.uid))
        val error = CountDownLatch(1)
        stops.add(guest.repository.observeAccepted(guest.uid) { error.countDown() })
        assertTrue(error.await(20, TimeUnit.SECONDS))
        assertEquals(guest.uid, guest.group())
        assertEquals("accepted", await(owner.db.collection("sync_requests").document(owner.uid).get(Source.SERVER)).getString("status"))
    }

    @Test fun replacedRequestCannotBeAcceptedFromAnOldDialog() {
        val (owner, guest) = pair("replaced")
        val old = invite(guest, owner)
        val fresh = invite(guest, owner)
        assertNotEquals(old["requestId"], fresh["requestId"])
        val result = outcome { owner.repository.accept(owner.uid, "Testperson", "Testbetrieb", old, it) }
        assertFalse(result.first)
        assertEquals(owner.uid, owner.group()); assertEquals(owner.uid, guest.group())
        assertEquals(fresh["requestId"], await(owner.db.collection("sync_requests").document(owner.uid).get(Source.SERVER)).getString("requestId"))
    }

    @Test fun firstConnectionOfEmptyAccountsStillWorks() {
        val (owner, guest) = pair("first")
        connect(guest, owner, owner.uid)
        assertTrue(plan(guest, owner.uid, guest.uid).isEmpty())
    }

    @Test fun offlineAcceptanceCannotQueueAGroupChangeFromCachedData() {
        val (owner, guest) = pair("offline")
        val request = invite(guest, owner)
        await(owner.db.disableNetwork())
        try {
            val result = outcome { owner.repository.accept(owner.uid, "Testperson", "Testbetrieb", request, it) }
            assertFalse(result.first)
        } finally {
            await(owner.db.enableNetwork())
        }
        assertEquals(owner.uid, owner.group()); assertEquals(owner.uid, guest.group())
        assertEquals("pending", await(owner.db.collection("sync_requests").document(owner.uid).get(Source.SERVER)).getString("status"))
    }

    companion object {
        private fun <T> await(task: Task<T>): T = Tasks.await(task, 30, TimeUnit.SECONDS)
    }
}
