package de.solvex.store.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class MaintenanceNotice(
    val title: String = DEFAULT_TITLE,
    val message: String = DEFAULT_MESSAGE,
    val expectedEnd: String = ""
) {
    companion object {
        const val DEFAULT_TITLE = "Solvex wird gerade verbessert"
        const val DEFAULT_MESSAGE =
            "Wegen wichtiger Wartungsarbeiten ist Solvex vorübergehend nicht verfügbar. Bitte versuche es später erneut."
    }
}

internal fun maintenanceAdminHash(uid: String): String = MessageDigest.getInstance("SHA-256")
    .digest(uid.toByteArray(Charsets.UTF_8))
    .joinToString("") { byte -> "%02x".format(byte) }

internal fun hasMaintenanceAccess(uid: String?, allowedAdminHashes: Set<String>): Boolean =
    uid?.let(::maintenanceAdminHash)?.let(allowedAdminHashes::contains) == true

sealed interface MaintenanceState {
    data object Checking : MaintenanceState
    data object Disabled : MaintenanceState
    data class Enabled(val notice: MaintenanceNotice) : MaintenanceState
}

@Singleton
class MaintenanceRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    fun observe(): Flow<MaintenanceState> = callbackFlow {
        var currentSnapshot: DocumentSnapshot? = null

        fun publish(snapshot: DocumentSnapshot?) {
            if (snapshot?.getBoolean("enabled") != true) {
                trySend(MaintenanceState.Disabled)
                return
            }

            val allowedAdminHashes = (snapshot.get("allowedAdminHashes") as? List<*>)
                .orEmpty()
                .filterIsInstance<String>()
                .toSet()
            if (hasMaintenanceAccess(auth.currentUser?.uid, allowedAdminHashes)) {
                trySend(MaintenanceState.Disabled)
                return
            }

            trySend(
                MaintenanceState.Enabled(
                    MaintenanceNotice(
                        title = snapshot.getString("title")
                            ?.trim()
                            ?.takeIf(String::isNotEmpty)
                            ?: MaintenanceNotice.DEFAULT_TITLE,
                        message = snapshot.getString("message")
                            ?.trim()
                            ?.takeIf(String::isNotEmpty)
                            ?: MaintenanceNotice.DEFAULT_MESSAGE,
                        expectedEnd = snapshot.getString("expectedEnd").orEmpty().trim()
                    )
                )
            )
        }

        val authListener = FirebaseAuth.AuthStateListener {
            currentSnapshot?.let(::publish)
        }
        auth.addAuthStateListener(authListener)

        val registration = firestore.collection(CONFIG_COLLECTION)
            .document(MAINTENANCE_DOCUMENT)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    // Die Wartungskonfiguration darf einen regulären App-Start bei
                    // einem vorübergehenden Firebase-Fehler nicht dauerhaft sperren.
                    trySend(MaintenanceState.Disabled)
                    return@addSnapshotListener
                }
                currentSnapshot = snapshot
                publish(snapshot)
            }
        awaitClose {
            registration.remove()
            auth.removeAuthStateListener(authListener)
        }
    }

    private companion object {
        const val CONFIG_COLLECTION = "system"
        const val MAINTENANCE_DOCUMENT = "maintenance"

    }
}
