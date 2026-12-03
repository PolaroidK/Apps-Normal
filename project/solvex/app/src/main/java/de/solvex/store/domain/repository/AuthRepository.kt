package de.solvex.store.domain.repository

import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val isUserLoggedIn: Flow<Boolean>
    val isAdmin: Flow<Boolean>
    val currentUserEmail: String?
    suspend fun login(email: String, password: String): Result<Unit>
    suspend fun createUser(email: String, password: String, role: String, name: String): Result<Unit>
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>
    suspend fun bootstrapAdmin()
    suspend fun logout()
}
