package de.solvex.bellacucina.data

import kotlinx.coroutines.flow.Flow

/** Ausschließlich vollständige, vom Server bestätigte Bestände; niemals Offline-Teilbestände. */
interface RezeptOnlineQuelle {
    fun beobachte(): Flow<List<Rezept>>
    suspend fun laden(): List<Rezept>
}
