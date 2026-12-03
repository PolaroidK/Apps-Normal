package de.solvex.bellacucina.data

/** Favoritenaktionen der Rezeptkarte, unabhängig von lokalem oder geteiltem Speicher. */
interface FavoritenZugriff {
    suspend fun istFavorit(rezeptId: Int): Boolean
    suspend fun setzeFavorit(rezeptId: Int, aktiv: Boolean)
}
