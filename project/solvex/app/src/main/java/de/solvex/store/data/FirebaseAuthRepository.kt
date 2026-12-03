package de.solvex.store.data

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import de.solvex.store.domain.repository.AuthRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class FirebaseAuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    @ApplicationContext private val context: Context
) : AuthRepository {

    private val accountCreation = Mutex()

    override val isUserLoggedIn: Flow<Boolean> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener {
            trySend(it.currentUser != null)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override val isAdmin: Flow<Boolean> = isUserLoggedIn.flatMapLatest { loggedIn ->
        if (loggedIn) {
            val uid = auth.currentUser?.uid
            if (uid != null) {
                callbackFlow {
                    val subscription = firestore.collection("users").document(uid)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                trySend(false)
                                return@addSnapshotListener
                            }
                            val role = snapshot?.getString("role") ?: "user"
                            trySend(role == "admin")
                        }
                    awaitClose { subscription.remove() }
                }
            } else {
                flowOf(false)
            }
        } else {
            flowOf(false)
        }
    }

    override val currentUserEmail: String?
        get() = auth.currentUser?.email

    override suspend fun login(email: String, password: String): Result<Unit> {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun createUser(email: String, password: String, role: String, name: String): Result<Unit> =
        accountCreation.withLock {
            // Auth und Firestore müssen ihren Schreibvorgang auch beim Verlassen des Formulars abschließen.
            withContext(NonCancellable) {
                runCatching {
                    require(role == "admin" || role == "user") { "Ungültige Rolle" }
                    val internalName = name.trim()
                    require(internalName.length <= 80) { "Der interne Name darf höchstens 80 Zeichen lang sein." }
                    val adminUid = checkNotNull(auth.currentUser?.uid) { "Bitte erneut anmelden." }

                    // Eine eigene Auth-Instanz hält die laufende Admin-Sitzung aufrecht.
                    val tempApp = FirebaseApp.initializeApp(context, auth.app.options, "temp_user_creation")
                    val tempAuth = FirebaseAuth.getInstance(tempApp)
                    try {
                        val newUser = checkNotNull(tempAuth.createUserWithEmailAndPassword(email, password).await().user)
                        try {
                            // Die Online-Transaktion legt den internen Namen nicht in die lokale Schreibwarteschlange.
                            firestore.runTransaction { transaction ->
                                check(auth.currentUser?.uid == adminUid) { "Die Admin-Sitzung hat sich geändert." }
                                transaction.set(
                                    firestore.collection("users").document(newUser.uid),
                                    mapOf("uid" to newUser.uid, "email" to email, "role" to role),
                                    SetOptions.merge()
                                )
                                if (internalName.isNotEmpty()) {
                                    transaction.set(
                                        firestore.collection("adminUserLabels").document(newUser.uid),
                                        mapOf(
                                            "name" to internalName,
                                            "updatedAt" to FieldValue.serverTimestamp(),
                                            "updatedBy" to adminUid
                                        )
                                    )
                                }
                                Unit
                            }.await()
                        } catch (error: Exception) {
                            try {
                                newUser.delete().await()
                            } catch (cleanupError: Exception) {
                                throw IllegalStateException(
                                    "Das Konto konnte nicht vollständig angelegt oder zurückgenommen werden.",
                                    error
                                ).apply { addSuppressed(cleanupError) }
                            }
                            throw error
                        }
                    } finally {
                        tempAuth.signOut()
                        tempApp.delete()
                    }
                }
            }
        }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Kein Benutzer angemeldet")
            val email = user.email ?: throw IllegalStateException("E-Mail-Adresse nicht gefunden")
            val credential = EmailAuthProvider.getCredential(email, currentPassword)
            user.reauthenticate(credential).await()
            user.updatePassword(newPassword).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        auth.signOut()
    }

    override suspend fun bootstrapAdmin() {
        // Admin-Konten werden aus Sicherheitsgruenden nicht mehr mit hardcodierten
        // Zugangsdaten aus der App erzeugt. Rollen muessen in Firebase/Auth oder
        // ueber ein geschuetztes Admin-Tool vergeben werden.
    }
}
