package de.solvex.plansync.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import java.security.SecureRandom

/** Partneranfragen und reservierte Codes bleiben hinter derselben Daten-Schnittstelle. */
class PartnerRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {
    private val random = SecureRandom()
    private val links = PartnerLinkRepository(db, auth)
    fun validCode(code: String?) = code?.matches(Regex("^[A-Z0-9]{6}$")) == true

    fun observeIncoming(uid: String, next: (Map<String, String>?) -> Unit, error: () -> Unit): () -> Unit {
        var active = true
        val listener = db.collection("sync_requests").document(uid).addSnapshotListener { snapshot, failure ->
            if (!active || auth.currentUser?.uid != uid) return@addSnapshotListener
            if (failure != null) { error(); return@addSnapshotListener }
            next(if (snapshot?.getString("status") == "pending") mapOf(
                "fromUid" to (snapshot.getString("fromUid") ?: ""), "fromName" to (snapshot.getString("fromName") ?: "Jemand"),
                "fromCompany" to (snapshot.getString("fromCompany") ?: ""),
                "requestId" to (snapshot.getString("requestId") ?: "")) else null)
        }
        return { active = false; listener.remove() }
    }

    fun observeAccepted(uid: String, error: (String) -> Unit): () -> Unit = links.observeAccepted(uid, error)

    fun accept(uid: String, name: String, company: String, request: Map<String, String>, result: (Boolean, String) -> Unit) {
        links.accept(uid, name, company, request, result)
    }

    fun decline(uid: String, error: () -> Unit) {
        db.collection("sync_requests").document(uid).delete().addOnFailureListener { error() }
    }

    fun request(uid: String, name: String, company: String, code: String, result: (Boolean, String) -> Unit) {
        if (!validCode(code)) { result(false, "Ungültiger Code."); return }
        links.request(uid, name, company, code, result)
    }

    private class CodeOccupied : RuntimeException()
    fun code(uid: String, name: String, company: String, existing: String?, replace: Boolean = false, result: (String?) -> Unit) {
        val values = mapOf("uid" to uid, "displayName" to name, "company" to company, "status" to "active", "createdAt" to FieldValue.serverTimestamp())
        if (!replace && validCode(existing)) {
            db.collection("sync_codes").document(existing!!).set(values, SetOptions.merge())
                .addOnSuccessListener { result(existing) }.addOnFailureListener { result(null) }
            return
        }
        fun reserve(attempt: Int) {
            if (attempt >= 32 || auth.currentUser?.uid != uid) { result(null); return }
            val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
            val candidate = (1..6).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
            db.runTransaction { tx ->
                val used = db.collection("used_sync_codes").document(candidate)
                val active = db.collection("sync_codes").document(candidate)
                val profile = db.collection("users").document(uid)
                val wasUsed = tx.get(used).exists()
                val isActive = tx.get(active).exists()
                val old = tx.get(profile).getString("mySyncCode")
                if (wasUsed || isActive) throw CodeOccupied()
                if (validCode(old)) {
                    tx.set(db.collection("used_sync_codes").document(old!!), mapOf("uid" to uid, "expiredAt" to FieldValue.serverTimestamp()))
                    tx.delete(db.collection("sync_codes").document(old))
                }
                tx.set(profile, mapOf("mySyncCode" to candidate), SetOptions.merge())
                tx.set(active, values)
            }.addOnSuccessListener { result(candidate) }.addOnFailureListener { failure ->
                if (failure is CodeOccupied || failure.cause is CodeOccupied) reserve(attempt + 1) else result(null)
            }
        }
        reserve(0)
    }
}
