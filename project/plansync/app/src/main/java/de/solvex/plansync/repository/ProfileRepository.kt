package de.solvex.plansync.repository

import de.solvex.plansync.domain.AccountProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import de.solvex.plansync.data.CompanyLogoImage
import de.solvex.plansync.data.GermanHolidays
import de.solvex.plansync.data.WorkTimeRule
import de.solvex.plansync.util.VacationMath

/** Besitzt Profilbeobachtung, Modellhistorie und die atomare Mitgliedspflege. */
class ProfileRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) {

    fun observe(uid: String, next: (AccountProfile?) -> Unit, error: () -> Unit): () -> Unit {
        var active = true
        val listener = db.collection("users").document(uid).addSnapshotListener { snapshot, failure ->
            if (!active || auth.currentUser?.uid != uid) return@addSnapshotListener
            if (failure != null) { error(); return@addSnapshotListener }
            if (snapshot == null || !snapshot.exists()) { next(null); return@addSnapshotListener }
            next(AccountProfile(
                name = snapshot.getString("name") ?: snapshot.getString("displayName") ?: auth.currentUser?.displayName ?: auth.currentUser?.email ?: "Ich",
                company = snapshot.getString("company") ?: "DB Sicherheit",
                weeklyHours = snapshot.getDouble("weeklyHours") ?: 40.0,
                workingDays = snapshot.getLong("workingDaysPerWeek")?.toInt() ?: 5,
                state = snapshot.getString("state") ?: "Berlin",
                vacationAnnual = snapshot.getDouble("vacationDaysAnnual") ?: 30.0,
                vacationCarryover = snapshot.getDouble("vacationDaysCarryover") ?: 0.0,
                vacationTaken = snapshot.getDouble("vacationDaysTakenBeforePlanSync") ?: 0.0,
                workRules = WorkTimeRule.parse(snapshot.get("workTimeRules")), companyLogo = snapshot.getString("companyLogo") ?: "",
                themeName = snapshot.getString("themeColor") ?: "cyan", darkMode = snapshot.getBoolean("isDarkMode"),
                wearLinked = snapshot.getBoolean("wearLinked") ?: false, groupId = snapshot.getString("syncGroupId"), syncCode = snapshot.getString("mySyncCode"),
            ))
        }
        return { active = false; listener.remove() }
    }

    fun update(uid: String, values: Map<String, Any?>, done: () -> Unit = {}, error: () -> Unit = {}) {
        db.collection("users").document(uid).set(values, SetOptions.merge())
            .addOnSuccessListener { done() }.addOnFailureListener { error() }
    }

    fun save(uid: String, name: String, hours: Double, days: Int, state: String, company: String,
        annual: Double, carry: Double, taken: Double, rule: WorkTimeRule?, logo: String, result: (String) -> Unit) {
        if (!hours.isFinite() || hours <= 0 || days !in 1..7 ||
            (logo.isNotEmpty() && CompanyLogoImage.decode(logo) == null)) {
            result("Bitte gültige Profildaten eingeben."); return
        }
        val user = db.collection("users").document(uid)
        db.runTransaction { tx ->
            val old = tx.get(user)
            val baseline = WorkTimeRule(company = old.getString("company") ?: company,
                weeklyHours = old.getDouble("weeklyHours") ?: 40.0,
                workingDays = (1..(old.getLong("workingDaysPerWeek")?.toInt() ?: 5).coerceIn(1, 7)).toList(),
                state = old.getString("state")?.takeIf { it in GermanHolidays.states } ?: "Berlin")
            val rules = WorkTimeRule.parse(old.get("workTimeRules"))
            val next = if (rule != null) WorkTimeRule.append(rules, rule, baseline) else rules
            val safeAnnual = VacationMath.wholeDays(annual)
            val safeCarry = VacationMath.wholeDays(carry)
            val values = mutableMapOf<String, Any>("uid" to uid, "name" to name.trim(), "displayName" to name.trim(), "company" to company,
                "weeklyHours" to (rule?.weeklyHours ?: hours), "workingDaysPerWeek" to (rule?.workingDays?.size ?: days), "state" to (rule?.state ?: state),
                "vacationDaysAnnual" to safeAnnual, "vacationDaysCarryover" to safeCarry,
                "vacationDaysTakenBeforePlanSync" to VacationMath.wholeDays(taken).coerceIn(0.0, VacationMath.accruedLimit(safeAnnual, safeCarry)),
                "companyLogo" to logo, "updatedAt" to FieldValue.serverTimestamp())
            if (next.isNotEmpty()) values["workTimeRules"] = next.map { it.toMap() }
            tx.set(user, values, SetOptions.merge())
            val groupId = old.getString("syncGroupId") ?: uid
            tx.set(db.collection("groups").document(groupId).collection("members").document(uid),
                mapOf("uid" to uid, "displayName" to name.trim(), "company" to company, "status" to "active"), SetOptions.merge())
        }.addOnSuccessListener { result("Profil gespeichert.") }
            .addOnFailureListener { result("Profil konnte nicht gespeichert werden. Bitte prüfe die Verbindung.") }
    }

    /** Der bestehende Backend-Vertrag verwendet FCM-Tokens; FID erfordert eine gemeinsame Servermigration. */
    @Suppress("DEPRECATION")
    fun synchronizePushToken(uid: String) {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            if (auth.currentUser?.uid == uid) update(uid, mapOf("fcmToken" to token, "uid" to uid))
        }
    }
}
