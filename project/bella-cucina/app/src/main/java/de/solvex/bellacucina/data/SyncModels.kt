package de.solvex.bellacucina.data

/**
 * Die Formen, in denen persönliche Daten in Firestore stehen.
 *
 * Die Feldnamen sind ein Vertrag: Firestore liest [PersonalSyncState] über
 * `toObject`, und die WebApp schreibt dieselben Felder. Umbenennen heißt hier,
 * gespeicherte Daten unlesbar zu machen – siehe `project/bella-cucina/docs/DATENFORMAT.md`.
 */

/** Ein Favorit, wie er in Firestore liegt. */
data class FavoritSyncItem(
    val rezeptId: Int = 0,
    val addedBy: String? = null
)

/** Favoriten aus users/{uid}/bellaCucina/personalData. Alt-Felder werden ignoriert. */
@com.google.firebase.firestore.IgnoreExtraProperties
data class PersonalSyncState(
    val favoriten: List<FavoritSyncItem> = emptyList(),
)

/** Was ein Rezeptabgleich verändert hat. */
data class SyncResult(val neu: Int, val aktualisiert: Int, val gelöscht: Int)
