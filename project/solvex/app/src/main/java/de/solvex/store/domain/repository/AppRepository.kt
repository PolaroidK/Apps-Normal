package de.solvex.store.domain.repository

import de.solvex.store.domain.model.AppModel
import kotlinx.coroutines.flow.Flow

interface AppRepository {
    fun getApps(): Flow<List<AppModel>>
    suspend fun refreshApps()
    /** Server-only check; failures must propagate instead of reporting an up-to-date app. */
    suspend fun checkStoreUpdate(packageName: String): AppModel?
    suspend fun rateApp(
        appId: String,
        rating: Int,
        improvementText: String,
        displayName: String,
        email: String
    ): Result<Unit>
}
