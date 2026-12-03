package de.solvex.plansync.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import de.solvex.plansync.data.Shift
import de.solvex.plansync.data.ShiftType
import de.solvex.plansync.util.PlanSyncTime
import java.time.LocalDate

/** Ein Abonnement besitzt alle Mitglieds-Listener und verwirft entfernte oder verspätete Antworten. */
class ScheduleRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    private fun schedule(group: String, uid: String) = db.collection("groups").document(group).collection("members").document(uid).collection("schedule")

    fun observe(group: String?, uid: String, next: (List<Shift>, Boolean) -> Unit, error: (String) -> Unit): () -> Unit {
        var active = true
        val members = mutableMapOf<String, ListenerRegistration?>()
        val leases = mutableMapOf<String, Any>()
        val cache = mutableMapOf<String, List<Shift>>()
        val groupId = group ?: uid
        fun publish(fromCache: Boolean) { if (active) next(cache.values.flatten().sortedBy { it.startTimeEpoch }, fromCache) }
        fun observeMember(member: String) {
            if (member in leases) return
            val lease = Any()
            leases[member] = lease
            members[member] = schedule(groupId, member).orderBy("startTimeEpoch")
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
                    if (!active || leases[member] !== lease) return@addSnapshotListener
                    if (failure != null) { error("Ein Dienstplan konnte nicht geladen werden."); return@addSnapshotListener }
                    // Je Dokument lesen: Ein Eintrag mit einer dieser App noch unbekannten
                    // Schichtart (etwa von einer neueren Web-App) darf nicht den ganzen
                    // Dienstplan zu Fall bringen, sondern wird übersprungen.
                    cache[member] = snapshot?.documents.orEmpty().mapNotNull { document ->
                        runCatching { document.toObject(Shift::class.java) }
                            .onFailure { Log.w("ScheduleRepository", "Schicht ${document.id} konnte nicht gelesen werden.", it) }
                            .getOrNull()
                    }
                    publish(snapshot?.metadata?.isFromCache == true)
                }
        }
        observeMember(uid)
        val groupListener = if (group != null) db.collection("groups").document(groupId).collection("members")
            .addSnapshotListener { snapshot, failure ->
                if (!active) return@addSnapshotListener
                if (failure != null) {
                    leases.keys.filter { it != uid }.forEach { member ->
                        leases.remove(member); members.remove(member)?.remove(); cache.remove(member)
                    }
                    publish(true)
                    error("Gruppenmitglieder konnten nicht geladen werden.")
                    return@addSnapshotListener
                }
                val ids = snapshot?.documents.orEmpty().map { it.id }.toSet() + uid
                leases.keys.filter { it !in ids }.forEach { member ->
                    leases.remove(member); members.remove(member)?.remove(); cache.remove(member)
                }
                ids.forEach(::observeMember)
                publish(snapshot?.metadata?.isFromCache == true)
            } else null
        return {
            active = false; groupListener?.remove(); members.values.forEach { it?.remove() }
            members.clear(); leases.clear(); cache.clear()
        }
    }

    fun save(shift: Shift, error: () -> Unit) {
        val path = schedule(shift.syncGroupId, shift.userId)
        val documentId = if (shift.type == ShiftType.CUSTOM) "${shift.startTime.toLocalDate()}-${shift.id}" else shift.startTime.toLocalDate().toString()
        path.whereEqualTo("id", shift.id).get().addOnSuccessListener { existing ->
            val batch = db.batch()
            existing.documents.filter { it.id != documentId }.forEach { batch.delete(it.reference) }
            batch.set(path.document(documentId), shift)
            batch.commit().addOnFailureListener { error() }
        }.addOnFailureListener { error() }
    }

    fun saveRange(shifts: List<Shift>, error: () -> Unit) {
        if (shifts.isEmpty()) return
        if (shifts.size > 500) { error(); return }
        val batch = db.batch()
        shifts.forEach { shift ->
            val id = if (shift.type == ShiftType.CUSTOM) "${shift.startTime.toLocalDate()}-${shift.id}" else shift.startTime.toLocalDate().toString()
            batch.set(schedule(shift.syncGroupId, shift.userId).document(id), shift)
        }
        batch.commit().addOnFailureListener { error() }
    }

    fun delete(uid: String, group: String, id: String, error: () -> Unit) {
        schedule(group, uid).whereEqualTo("id", id).get().addOnSuccessListener { snapshot ->
            val batch = db.batch(); snapshot.documents.forEach { batch.delete(it.reference) }
            batch.commit().addOnFailureListener { error() }
        }.addOnFailureListener { error() }
    }

    fun deleteRange(uid: String, group: String, start: LocalDate, end: LocalDate, error: () -> Unit) {
        schedule(group, uid).whereGreaterThanOrEqualTo("startTimeEpoch", PlanSyncTime.dayStartEpoch(start))
            .whereLessThan("startTimeEpoch", PlanSyncTime.dayStartEpoch(end.plusDays(1))).get().addOnSuccessListener { snapshot ->
                val batch = db.batch(); snapshot.documents.forEach { batch.delete(it.reference) }
                batch.commit().addOnFailureListener { error() }
            }.addOnFailureListener { error() }
    }
}
