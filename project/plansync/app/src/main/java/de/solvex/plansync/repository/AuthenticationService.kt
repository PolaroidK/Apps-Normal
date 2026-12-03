package de.solvex.plansync.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions

/** Anmeldeformulare kennen weder Firebase-Clients noch Datenbankpfade. */
object AuthenticationService {
    private val auth get() = FirebaseAuth.getInstance()
    fun signIn(email: String, password: String, result: (Boolean) -> Unit) {
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result(true) }.addOnFailureListener { result(false) }
    }
    fun resetPassword(email: String, result: (Boolean) -> Unit) {
        auth.sendPasswordResetEmail(email.trim()).addOnSuccessListener { result(true) }.addOnFailureListener { result(false) }
    }
    fun register(email: String, password: String, name: String, company: String, hours: Double, days: Int, result: (Boolean, String?) -> Unit) {
        auth.createUserWithEmailAndPassword(email.trim(), password).addOnSuccessListener { account ->
            val uid = account.user?.uid
            if (uid == null) { result(false, "Das Konto konnte nicht bestätigt werden."); return@addOnSuccessListener }
            val values = mapOf("uid" to uid, "email" to email.trim(), "name" to name.trim(), "displayName" to name.trim(),
                "company" to company, "weeklyHours" to hours, "workingDaysPerWeek" to days, "role" to "employee", "status" to "active",
                "themeColor" to "cyan", "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
            FirebaseFirestore.getInstance().collection("users").document(uid).set(values, SetOptions.merge())
                .addOnSuccessListener { result(true, null) }
                .addOnFailureListener { result(false, "Das Konto wurde angelegt, aber das Profil konnte nicht gespeichert werden. Bitte erneut anmelden und das Profil vervollständigen.") }
        }.addOnFailureListener { result(false, "Registrierung nicht möglich. Bitte prüfe deine Angaben und die Verbindung.") }
    }
}
