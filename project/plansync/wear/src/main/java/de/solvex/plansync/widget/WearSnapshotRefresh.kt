package de.solvex.plansync.widget

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.google.common.util.concurrent.SettableFuture
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import de.solvex.plansync.data.Shift
import java.time.Instant
import java.time.ZoneId

/** Liest für ein angefordertes Tile, unabhängig vom Lebenszyklus der Activity. */
object WearSnapshotRefresh {
    fun refresh(
        context: Context,
        auth: FirebaseAuth = FirebaseAuth.getInstance(),
        db: FirebaseFirestore = FirebaseFirestore.getInstance(),
        now: Instant = Instant.now(),
        timeoutMillis: Long = 3500,
    ): ListenableFuture<WearScheduleSnapshot> {
        val uid = auth.currentUser?.uid
        val cached = WearSnapshotStore.read(context)
        if (uid == null) {
            if (WearSnapshotStore.isLiveSnapshot(context)) WearSnapshotStore.clear(context, notify = {})
            return Futures.immediateFuture(WearSnapshotStore.read(context))
        }
        if (cached.uid.isNotBlank() && cached.uid != uid) WearSnapshotStore.clear(context, notify = {})
        val revision = WearSnapshotStore.revision(context)
        val result = SettableFuture.create<WearScheduleSnapshot>()
        val handler = Handler(Looper.getMainLooper())
        val deadline = Runnable { result.set(WearSnapshotStore.read(context)) }
        handler.postDelayed(deadline, timeoutMillis)
        result.addListener({ handler.removeCallbacks(deadline) }, MoreExecutors.directExecutor())
        fun complete() { result.set(WearSnapshotStore.read(context)) }
        fun store(snapshot: WearScheduleSnapshot) {
            if (auth.currentUser?.uid != uid) { complete(); return }
            if (result.isDone) {
                // Nur ein tatsächlich geänderter später Stand löst ein weiteres Tile an.
                WearSnapshotStore.save(context, snapshot, expectedRevision = revision)
            } else {
                WearSnapshotStore.save(context, snapshot, notify = {}, expectedRevision = revision)
            }
            complete()
        }
        db.collection("users").document(uid).get(Source.SERVER)
            .addOnFailureListener { complete() }
            .addOnSuccessListener { profile ->
                if (auth.currentUser?.uid != uid) { complete(); return@addOnSuccessListener }
                if (!profile.exists()) { store(WearScheduleSnapshot()); return@addOnSuccessListener }
                val groupId = profile.getString("syncGroupId") ?: uid
                val rangeStart = now.atZone(ZoneId.systemDefault()).toLocalDate().minusDays(14).atStartOfDay(ZoneId.systemDefault()).toEpochSecond()
                db.collectionGroup("schedule").whereEqualTo("syncGroupId", groupId)
                    .whereGreaterThanOrEqualTo("startTimeEpoch", rangeStart).orderBy("startTimeEpoch").limit(100)
                    .get(Source.SERVER)
                    .addOnFailureListener { complete() }
                    .addOnSuccessListener { documents ->
                        val shifts = documents.documents.mapNotNull { document ->
                            runCatching { document.toObject(Shift::class.java)?.copy(id = document.id) }.getOrNull()
                        }
                        store(WearScheduleSnapshot(
                            uid, profile.getString("name") ?: "Ich", shifts.firstOrNull { it.userId != uid }?.userName ?: "Partner",
                            profile.getString("company") ?: "PlanSync", profile.getString("themeColor") ?: "orange", shifts,
                        ))
                    }
            }
        return result
    }
}
