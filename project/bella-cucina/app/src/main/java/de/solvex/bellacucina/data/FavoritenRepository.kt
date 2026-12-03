package de.solvex.bellacucina.data

import com.google.firebase.firestore.ListenerRegistration
import de.solvex.bellacucina.data.cloud.PersoenlicheDatenSync
import de.solvex.bellacucina.data.dao.FavoriteDao
import de.solvex.bellacucina.data.dao.RecipeDao
import de.solvex.bellacucina.data.lokal.Datenbank
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Favoriten – lokal geführt, laufend mit der Cloud abgeglichen.
 *
 * Der Abgleich gehört hierher: nach jeder Änderung muss gesichert werden, sonst
 * überschreibt der nächste Start die Änderung mit dem Cloudstand. Vorher lag dieser
 * Zusammenhang im ViewModel der Detailansicht – die Favoritenliste kannte ihn nicht
 * und zeigte deshalb veraltete Daten.
 */
class FavoritenRepository(
    private val datenbank: Datenbank
) : FavoritenZugriff {

    private fun <T> lokal(block: (FavoriteDao) -> T): T =
        datenbank.zugriff { block(FavoriteDao(it, RecipeDao(it))) }

    suspend fun favoriten(): List<Rezept> = withContext(Dispatchers.IO) {
        lokal { it.getFavoriten() }
    }

    override suspend fun istFavorit(rezeptId: Int): Boolean = withContext(Dispatchers.IO) {
        lokal { it.istFavorit(rezeptId) }
    }

    /**
     * Schaltet einen Favoriten um und sichert den neuen Stand.
     *
     * Angemeldet wird zuerst die Cloud aktualisiert. Fehler erreichen den State
     * Holder, damit er die optimistische Anzeige zurücknehmen kann.
     */
    override suspend fun setzeFavorit(rezeptId: Int, aktiv: Boolean) = withContext(Dispatchers.IO) {
        val konto = KontoRepository.angemeldet
        konto?.uid?.let { uid ->
            PersoenlicheDatenSync.setzeFavorit(uid, rezeptId, aktiv, konto.email)
        }
        lokal { if (it.istFavorit(rezeptId) != aktiv) it.favoritUmschalten(rezeptId, konto?.email) }
    }

    /** Ersetzt die Favoriten mit einem Stand aus der Cloud. */
    suspend fun uebernimm(favoriten: List<FavoritSyncItem>) = withContext(Dispatchers.IO) {
        lokal { it.replaceAll(favoriten) }
    }

    suspend fun syncItems(): List<FavoritSyncItem> = withContext(Dispatchers.IO) {
        lokal { it.getSyncItems() }
    }

    /**
     * Beobachtet die Favoriten in der Cloud und übernimmt Änderungen lokal.
     *
     * Nötig, damit ein in der WebApp gesetzter Favorit in der App ankommt, ohne sie
     * neu zu starten.
     */
    suspend fun beobachte(uid: String, beiAenderung: () -> Unit): ListenerRegistration =
        PersoenlicheDatenSync.beobachteFavoriten(uid) { favoriten ->
            datenbank.zugriff { FavoriteDao(it, RecipeDao(it)).replaceAll(favoriten) }
            beiAenderung()
        }
}
