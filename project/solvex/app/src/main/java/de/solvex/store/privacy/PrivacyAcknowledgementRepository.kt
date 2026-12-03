package de.solvex.store.privacy

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/** Kenntnisnahme pro Konto; eine lokale Bestätigung wird nie auf ein anderes Konto übertragen. */
class PrivacyAcknowledgementRepository internal constructor(
    private val preferences: SharedPreferences,
    private val readRemote: suspend (String) -> Long?,
    private val writeRemote: suspend (String, Int) -> Unit
) {
    constructor(context: Context, firestore: FirebaseFirestore) : this(
        context.applicationContext.getSharedPreferences("privacy", Context.MODE_PRIVATE),
        { userId -> firestore.collection("users").document(userId).get().await().getLong("privacyVersion") },
        { userId, version -> firestore.collection("users").document(userId).set(mapOf("privacyVersion" to version), SetOptions.merge()).await(); Unit }
    )

    private var activeUserId: String? = null
    private val _acknowledged = MutableStateFlow(false)
    val acknowledged: StateFlow<Boolean> = _acknowledged.asStateFlow()

    suspend fun syncWithAccount(userId: String) {
        activeUserId = userId
        val local = localVersion(userId)
        _acknowledged.value = local >= PRIVACY_VERSION
        try {
            val remote = readRemote(userId) ?: 0L
            if (activeUserId != userId) return
            if (remote >= PRIVACY_VERSION) markLocally(userId, remote.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            else if (local >= PRIVACY_VERSION) writeRemote(userId, local)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.d("Privacy", "Kontostand nicht erreichbar; lokale Kenntnisnahme gilt.", error)
        }
    }

    suspend fun acknowledge(userId: String?) {
        if (userId == null || userId != activeUserId) return
        val version = maxOf(PRIVACY_VERSION, localVersion(userId))
        markLocally(userId, version)
        try {
            writeRemote(userId, version)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("Privacy", "Kenntnisnahme lokal gespeichert; Kontoabgleich folgt beim nächsten Start.", error)
        }
    }

    private fun markLocally(userId: String, version: Int) {
        preferences.edit { putInt(key(userId), version) }
        if (activeUserId == userId) _acknowledged.value = version >= PRIVACY_VERSION
    }
    private fun localVersion(userId: String) = preferences.getInt(key(userId), 0)
    private fun key(userId: String) = "acknowledged_version:$userId"

    companion object {
        // Inhaltlich korrigierte Erklärung: einmalige Wiedervorlage, unabhängig von der App-Version.
        const val PRIVACY_VERSION = 2
    }
}
