package de.solvex.plansync.repository

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.Transaction
import de.solvex.plansync.domain.PartnerLinkFailure
import de.solvex.plansync.domain.PartnerLinkPolicy
import java.util.UUID

/** Prüft die vorhandenen Pfade vor der Kopplung; der abschließende Wechsel ist atomar. */
internal class PartnerLinkRepository(private val db: FirebaseFirestore, private val auth: FirebaseAuth) {
    private fun profile(uid: String) = db.collection("users").document(uid)
    private fun group(id: String) = db.collection("groups").document(id)
    private fun member(id: String, uid: String) = group(id).collection("members").document(uid)
    private fun schedule(id: String, uid: String) = member(id, uid).collection("schedule")
    private fun identifier(value: String?): String = value?.takeIf { it.isNotBlank() && '/' !in it }
        ?: throw PartnerLinkFailure("Die Verbindungsanfrage ist ungültig. Bitte sende eine neue Anfrage.")
    private fun current(uid: String) {
        if (auth.currentUser?.uid != uid) throw PartnerLinkFailure("Bitte melde dich erneut an.")
    }
    private fun source(uid: String, snapshot: DocumentSnapshot) =
        identifier(PartnerLinkPolicy.group(uid, snapshot.getString("syncGroupId")))
    private fun message(failure: Exception, fallback: String): String =
        generateSequence<Throwable>(failure) { it.cause }.filterIsInstance<PartnerLinkFailure>().firstOrNull()?.message ?: fallback

    private fun visiblePlan(uid: String, source: String, target: String): Task<Boolean> =
        if (source == target) Tasks.forResult(true) else schedule(source, uid).limit(1).get(Source.SERVER).continueWith {
            PartnerLinkPolicy.requireVisiblePlan(source, target, !it.result.isEmpty)
            true
        }

    fun request(uid: String, name: String, company: String, code: String, result: (Boolean, String) -> Unit) {
        val codeRef = db.collection("sync_codes").document(code)
        val requestId = UUID.randomUUID().toString()
        Tasks.whenAllSuccess<DocumentSnapshot>(codeRef.get(Source.SERVER), profile(uid).get(Source.SERVER))
            .onSuccessTask { documents ->
                current(uid)
                val partner = identifier(documents[0].getString("uid"))
                if (partner == uid) throw PartnerLinkFailure("Ungültiger oder eigener Code.")
                val fromGroup = source(uid, documents[1])
                schedule(fromGroup, uid).limit(1).get(Source.SERVER).onSuccessTask { shifts ->
                    db.runTransaction<Void> { tx ->
                        current(uid)
                        val freshCode = tx.get(codeRef)
                        val freshProfile = tx.get(profile(uid))
                        if (freshCode.getString("uid") != partner || source(uid, freshProfile) != fromGroup) {
                            throw PartnerLinkFailure("Die Verbindung hat sich geändert. Bitte sende eine neue Anfrage.")
                        }
                        tx.set(db.collection("sync_requests").document(partner), mapOf(
                            "fromUid" to uid, "fromName" to name, "fromCompany" to company,
                            "toUid" to partner, "toName" to (freshCode.getString("displayName") ?: "Partner"),
                            "toCompany" to (freshCode.getString("company") ?: ""), "status" to "pending",
                            "requestId" to requestId, "fromGroupId" to fromGroup, "fromHasSchedules" to !shifts.isEmpty,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ))
                        null
                    }
                }
            }.addOnSuccessListener { result(true, "Anfrage gesendet!") }
            .addOnFailureListener { result(false, message(it, "Anfrage konnte nicht gesendet werden. Bitte prüfe die Verbindung.")) }
    }

    private data class Acceptance(val source: String, val pending: DocumentSnapshot)

    private fun pending(snapshot: DocumentSnapshot, partner: String, requestId: String?) {
        if (snapshot.getString("status") != "pending" || snapshot.getString("fromUid") != partner ||
            (requestId != null && snapshot.getString("requestId") != requestId)) {
            throw PartnerLinkFailure("Diese Anfrage ist nicht mehr aktuell. Bitte sende eine neue Anfrage.")
        }
    }

    private fun groups(uid: String, candidates: Set<String>, partner: String): Task<List<PartnerLinkPolicy.Group>> =
        Tasks.whenAllSuccess(candidates.map { id ->
            member(id, uid).get(Source.SERVER).onSuccessTask { own ->
                if (!own.exists()) Tasks.forResult(PartnerLinkPolicy.Group(id, emptySet())) else
                    group(id).collection("members").get(Source.SERVER).onSuccessTask { members ->
                        Tasks.whenAllSuccess<QuerySnapshot>(schedule(id, uid).limit(1).get(Source.SERVER),
                            schedule(id, partner).limit(1).get(Source.SERVER)).continueWith {
                            PartnerLinkPolicy.Group(id, members.documents.map { document -> document.id }.toSet(),
                                it.result.any { shifts -> !shifts.isEmpty })
                        }
                    }
            }
        })

    /** Nur eigene Mitgliedspfade sind auch ohne Mitgliedschaft lesbar. */
    private fun freshGroups(tx: Transaction, uid: String, partner: String, known: List<PartnerLinkPolicy.Group>) =
        known.map { candidate ->
            val own = tx.get(member(candidate.id, uid))
            val ids = if (!own.exists()) emptySet() else
                (candidate.members + partner).filter { it != uid }.filter { tx.get(member(candidate.id, it)).exists() }.toSet() + uid
            PartnerLinkPolicy.Group(candidate.id, ids, candidate.hasSchedules)
        }

    fun accept(uid: String, name: String, company: String, expected: Map<String, String>, result: (Boolean, String) -> Unit) {
        val partner = expected["fromUid"]?.takeIf { it.isNotBlank() && it != uid && '/' !in it }
        if (partner == null) { result(false, "Ungültige Verbindungsanfrage."); return }
        val requestRef = db.collection("sync_requests").document(uid)
        Tasks.whenAllSuccess<DocumentSnapshot>(profile(uid).get(Source.SERVER), requestRef.get(Source.SERVER))
            .onSuccessTask { documents ->
                current(uid)
                pending(documents[1], partner, expected["requestId"]?.takeIf { it.isNotBlank() })
                val context = Acceptance(source(uid, documents[0]), documents[1])
                val fromGroup = context.pending.getString("fromGroupId")?.let(::identifier)
                val candidates = setOfNotNull(context.source, uid, partner, fromGroup)
                groups(uid, candidates, partner).onSuccessTask { known ->
                    val target = PartnerLinkPolicy.select(uid, partner, context.source, fromGroup, known)
                    if (context.pending.getBoolean("fromHasSchedules") == true) {
                        PartnerLinkPolicy.requireVisiblePlan(identifier(fromGroup), target, true)
                    }
                    visiblePlan(uid, context.source, target).onSuccessTask {
                        db.runTransaction<Void> { tx ->
                            current(uid)
                            val freshProfile = tx.get(profile(uid))
                            val freshRequest = tx.get(requestRef)
                            pending(freshRequest, partner, expected["requestId"]?.takeIf { it.isNotBlank() })
                            if (freshRequest.data != context.pending.data || source(uid, freshProfile) != context.source) {
                                throw PartnerLinkFailure("Die Verbindung hat sich geändert. Bitte sende eine neue Anfrage.")
                            }
                            val fresh = freshGroups(tx, uid, partner, known)
                            if (PartnerLinkPolicy.select(uid, partner, context.source, fromGroup, fresh) != target) {
                                throw PartnerLinkFailure("Die Verbindung hat sich geändert. Bitte versuche es erneut.")
                            }
                            val members = fresh.first { candidate -> candidate.id == target }.members
                            val existingGroup = if (uid in members) tx.get(group(target)) else null
                            // Vorhandene Gruppen und fremde Mitgliedsdokumente bleiben unverändert.
                            if (existingGroup?.exists() != true) {
                                tx.set(group(target), mapOf("createdBy" to uid, "createdAt" to FieldValue.serverTimestamp(),
                                    "status" to "active", "uid" to target), SetOptions.merge())
                            }
                            val ownValues = mutableMapOf<String, Any>("uid" to uid, "displayName" to name, "company" to company,
                                "role" to "employee", "status" to "active", "syncGroupId" to target)
                            if (uid !in members) ownValues["joinedAt"] = FieldValue.serverTimestamp()
                            tx.set(member(target, uid), ownValues, SetOptions.merge())
                            if (partner !in members) {
                                tx.set(member(target, partner), mapOf("uid" to partner,
                                    "displayName" to (freshRequest.getString("fromName") ?: "Partner"),
                                    "company" to (freshRequest.getString("fromCompany") ?: ""), "role" to "employee",
                                    "status" to "active", "syncGroupId" to target, "joinedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
                            }
                            tx.set(profile(uid), mapOf("syncGroupId" to target, "uid" to uid), SetOptions.merge())
                            tx.update(requestRef, mapOf("status" to "accepted", "groupId" to target))
                            null
                        }
                    }
                }
            }.addOnSuccessListener { result(true, "Anfrage angenommen. Die Verbindung wird abgeglichen.") }
            .addOnFailureListener { result(false, message(it, "Verbindung konnte nicht hergestellt werden. Bitte prüfe die Verbindung.")) }
    }

    private fun complete(uid: String, accepted: DocumentSnapshot, isActive: () -> Boolean): Task<Void> =
        profile(uid).get(Source.SERVER).onSuccessTask { own ->
            current(uid)
            val target = identifier(accepted.getString("groupId"))
            val previous = source(uid, own)
            val origin = accepted.getString("fromGroupId")?.let(::identifier)
            PartnerLinkPolicy.requireCurrentRequest(origin, previous, target)
            visiblePlan(uid, previous, target).onSuccessTask {
                db.runTransaction<Void> { tx ->
                    current(uid)
                    if (!isActive()) throw PartnerLinkFailure("Die Verbindung wurde beendet.")
                    val freshProfile = tx.get(profile(uid))
                    val freshRequest = tx.get(accepted.reference)
                    val ownMember = tx.get(member(target, uid))
                    val partnerMember = if (ownMember.exists()) tx.get(member(target, accepted.id)) else null
                    if (freshRequest.data != accepted.data || freshRequest.getString("status") != "accepted" ||
                        freshRequest.getString("fromUid") != uid || source(uid, freshProfile) != previous ||
                        !ownMember.exists() || partnerMember?.exists() != true) {
                        throw PartnerLinkFailure("Diese Anfrage ist nicht mehr aktuell. Dein Dienstplan bleibt unverändert.")
                    }
                    PartnerLinkPolicy.requireCurrentRequest(origin, source(uid, freshProfile), target)
                    tx.set(profile(uid), mapOf("syncGroupId" to target, "uid" to uid), SetOptions.merge())
                    tx.delete(accepted.reference)
                    null
                }
            }
        }

    fun observeAccepted(uid: String, error: (String) -> Unit): () -> Unit {
        var active = true
        val inFlight = mutableSetOf<DocumentReference>()
        fun isActive() = active && auth.currentUser?.uid == uid
        val listener = db.collection("sync_requests").whereEqualTo("fromUid", uid).addSnapshotListener { snapshot, failure ->
            if (!isActive()) return@addSnapshotListener
            if (failure != null) { error("Sync-Anfragen konnten nicht geladen werden."); return@addSnapshotListener }
            snapshot?.documents.orEmpty().filter { it.getString("status") == "accepted" }.forEach { request ->
                if (inFlight.add(request.reference)) {
                    complete(uid, request, ::isActive).addOnCompleteListener { completion ->
                        inFlight.remove(request.reference)
                        if (!completion.isSuccessful && isActive()) {
                            error(message(completion.exception ?: IllegalStateException(), "Sync-Gruppe konnte nicht übernommen werden. Bitte prüfe die Verbindung."))
                        }
                    }
                }
            }
        }
        return { active = false; listener.remove() }
    }
}
