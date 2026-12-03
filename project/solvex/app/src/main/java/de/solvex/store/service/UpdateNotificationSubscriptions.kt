package de.solvex.store.service

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import de.solvex.store.domain.model.AppModel
import de.solvex.store.domain.repository.AppRepository
import de.solvex.store.domain.repository.PackageRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.launch

/**
 * Hält die FCM-Themen für App-Updates am tatsächlichen Installationsbestand
 * dieses Geräts ausgerichtet. Neue Apps bleiben dagegen im globalen Topic.
 *
 * Topics sind kein Berechtigungssystem. Für eingeschränkte Apps werden weiter
 * gar keine Push-Nachrichten gesendet; die Firestore- und Storage-Regeln
 * bleiben die Zugriffsgrenze.
 */
@Singleton
interface UpdateSubscriptionSync {
    fun start()
    fun refresh()
}

class UpdateNotificationSubscriptions @Inject constructor(
    private val appRepository: AppRepository,
    private val packageRepository: PackageRepository,
    private val messaging: FirebaseMessaging
) : UpdateSubscriptionSync {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val synchronizationMutex = Mutex()

    @Volatile
    private var started = false
    private var catalogPackageNames = emptySet<String>()

    override fun start() {
        if (started) return
        synchronized(this) {
            if (started) return
            started = true
            messaging.subscribeToTopic(NotificationTopics.NEW_APP)
                .addOnFailureListener { error ->
                    Log.w(TAG, "Topic für neue Apps konnte nicht abonniert werden.", error)
                }

            appRepository.getApps()
                .map(::packageNamesOf)
                .distinctUntilChanged()
                .onEach { packageNames -> synchronizeTopics(packageNames) }
                .catch { error ->
                    // Der nächste Katalog- oder Lifecycle-Abgleich versucht es erneut.
                    Log.w(TAG, "Update-Topics konnten nicht mit dem Katalog abgeglichen werden.", error)
                }
                .launchIn(scope)
        }
    }

    /** Prüft den Installationsbestand erneut, etwa nach Paket-Events oder Resume. */
    override fun refresh() {
        start()
        scope.launch { synchronizeTopics() }
    }

    private suspend fun synchronizeTopics(currentCatalogPackages: Set<String>? = null) {
        synchronizationMutex.withLock {
            val currentPackages = currentCatalogPackages ?: catalogPackageNames
            // Beim Ausloggen liefert das Repository einen leeren Katalog. Die
            // vorher bekannten Topics müssen dann trotzdem abbestellt werden.
            val relevantPackages = catalogPackageNames + currentPackages
            val installedPackages = currentPackages.filterTo(mutableSetOf()) {
                packageRepository.isAppInstalled(it)
            }

            relevantPackages.forEach { packageName ->
                val topic = NotificationTopics.updateTopicFor(packageName) ?: return@forEach
                runCatching {
                    if (packageName in installedPackages) {
                        messaging.subscribeToTopic(topic).await()
                    } else {
                        messaging.unsubscribeFromTopic(topic).await()
                    }
                }.onFailure { error ->
                    Log.w(TAG, "Update-Topic für $packageName konnte nicht aktualisiert werden.", error)
                }
            }
            catalogPackageNames = currentPackages
        }
    }

    private fun packageNamesOf(apps: List<AppModel>): Set<String> = apps
        .map { it.packageName.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    private companion object {
        const val TAG = "UpdateNotificationTopics"
    }
}
