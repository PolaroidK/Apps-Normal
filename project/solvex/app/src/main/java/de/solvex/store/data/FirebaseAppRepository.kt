package de.solvex.store.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.model.latestStoreApp
import de.solvex.store.domain.repository.AppRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/** Kennung des offenen Bestands: Einträge, die jedes Konto sehen darf. */
private const val PUBLIC_AREA = ""

@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseAppRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : AppRepository {

    /** Was das angemeldete Konto sehen darf. */
    private data class AppAccess(val isAdmin: Boolean, val areas: List<String>, val signedIn: Boolean = true)

    /**
     * Firestore-Regeln filtern nicht. Eine Abfrage auf `apps` ohne Einschränkung
     * schlägt für ein Konto ohne Admin-Recht komplett fehl, sobald auch nur ein
     * Eintrag zu einem gesperrten Bereich gehört – sie liefert dann keine
     * gekürzte Liste, sondern einen Fehler.
     *
     * Deshalb wird je Bereich einzeln abgefragt: einmal der offene Bestand mit
     * dem leeren Text, dazu je Freischaltung eine weitere Abfrage. Ein Admin
     * verwaltet den gesamten Katalog und liest weiterhin ohne Einschränkung.
     */
    private fun observeAccountIds(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    private fun observeAccess(): Flow<AppAccess> = observeAccountIds().flatMapLatest { uid ->
        if (uid == null) flowOf(AppAccess(false, emptyList(), signedIn = false))
        else observeUserAccess(uid)
    }

    private fun observeUserAccess(uid: String): Flow<AppAccess> = callbackFlow {
        val subscription = firestore.collection("users").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val role = snapshot?.getString("role") ?: "user"
                val areas = (snapshot?.get("areas") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                trySend(AppAccess(isAdmin = role == "admin", areas = areas))
            }
        awaitClose { subscription.remove() }
    }

    private fun observeQuery(query: Query): Flow<List<AppModel>> = callbackFlow {
        val subscription = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                trySend(snapshot.documents.mapNotNull { it.toObject(AppModel::class.java)?.copy(id = it.id) })
            }
        }
        awaitClose { subscription.remove() }
    }

    private fun queriesFor(access: AppAccess): List<Query> {
        val apps = firestore.collection("apps")
        if (access.isAdmin) return listOf(apps)
        return (listOf(PUBLIC_AREA) + access.areas).map { areaId ->
            apps.whereEqualTo("areaId", areaId)
        }
    }

    override fun getApps(): Flow<List<AppModel>> = observeAccountIds().flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList())
        else observeUserAccess(uid).distinctUntilChanged().flatMapLatest { access ->
            val flows = queriesFor(access).map { observeQuery(it) }
            combine(flows) { lists -> lists.toList().flatten() }.onStart { emit(emptyList()) }
        }.onStart { emit(emptyList()) }
    }

    override suspend fun refreshApps() {
            // Erzwinge einen Abgleich mit dem Server. Auch hier gilt die
            // Einschränkung je Bereich; eine offene Abfrage schlüge für ein
            // Konto ohne Admin-Recht fehl.
            val access = observeAccess().first()
            check(access.signedIn) { "Kein Benutzer angemeldet" }
            queriesFor(access).forEach { query ->
                query.get(com.google.firebase.firestore.Source.SERVER).await()
            }
    }

    override suspend fun checkStoreUpdate(packageName: String): AppModel? {
        val access = observeAccess().first()
        check(access.signedIn) { "Kein Benutzer angemeldet" }
        return queriesFor(access).flatMap { query ->
            query.whereEqualTo("packageName", packageName)
                .get(com.google.firebase.firestore.Source.SERVER).await()
                .documents.mapNotNull { it.toObject(AppModel::class.java)?.copy(id = it.id) }
        }.latestStoreApp(packageName)
    }

    override suspend fun rateApp(
        appId: String,
        rating: Int,
        improvementText: String,
        displayName: String,
        email: String
    ): Result<Unit> {
        return try {
            require(rating in 1..5) { "Bewertung muss zwischen 1 und 5 liegen." }
            val uid = auth.currentUser?.uid ?: throw IllegalStateException("Kein Benutzer angemeldet")
            val cleanText = improvementText.trim().take(1200)
            val cleanName = displayName.trim().take(80)
            val cleanEmail = email.trim().take(160)

            firestore.collection("apps")
                .document(appId)
                .collection("ratings")
                .document(uid)
                .set(
                    mapOf(
                        "userId" to uid,
                        "rating" to rating,
                        "improvementText" to cleanText,
                        "displayName" to cleanName,
                        "email" to cleanEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

}
