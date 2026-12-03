package de.solvex.bellacucina.data.cloud

import com.google.firebase.firestore.FirebaseFirestore
import de.solvex.bellacucina.data.Rezept
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.channels.awaitClose

/** Firestore-Rezeptquelle. Nur bestätigte Serverstände dürfen lokale Löschungen auslösen. */
object RezeptSync : de.solvex.bellacucina.data.RezeptOnlineQuelle {
    override suspend fun laden(): List<Rezept> = FirebaseFirestore.getInstance().collection("rezepte")
        .get(com.google.firebase.firestore.Source.SERVER).await().map(::parseRecipe)

    override fun beobachte() = kotlinx.coroutines.flow.callbackFlow {
        val listener = FirebaseFirestore.getInstance().collection("rezepte")
            .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snapshot, fehler ->
                if (fehler != null) { close(fehler); return@addSnapshotListener }
                if (snapshot == null || snapshot.metadata.isFromCache || snapshot.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                try { trySend(snapshot.map(::parseRecipe)) } catch (fehlerBeimLesen: Exception) {
                    close(fehlerBeimLesen)
                }
            }
        awaitClose { listener.remove() }
    }

    private fun parseRecipe(document: com.google.firebase.firestore.QueryDocumentSnapshot): Rezept {
        val id = requireNotNull(document.getLong("id")) { "Rezept ohne gültige Kennung." }.toInt()
        require(id > 0) { "Ungültige Rezeptkennung." }
        val name = document.getString("name") ?: "Unbenannt"

        @Suppress("UNCHECKED_CAST")
        val kategorienList = document.get("kategorien") as? List<String> ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val zutatenList = parseGroupedIngredients(document.get("zutatenGruppiert"))
            ?: (document.get("zutaten") as? List<String> ?: emptyList())
        @Suppress("UNCHECKED_CAST")
        val zubereitungList = document.get("zubereitung") as? List<String> ?: emptyList()
        val zubereitungZutatenList = parseStepIngredients(document.get("zubereitungZutaten"), zubereitungList.size)

        return Rezept(
            id = id,
            name = name,
            kategorien = kategorienList,
            portionen = document.getLong("portionen")?.toInt() ?: 1,
            zeit = document.getString("zeit") ?: "",
            schwierigkeit = document.getString("schwierigkeit") ?: "",
            zutaten = zutatenList,
            zubereitung = zubereitungList,
            zubereitungZutaten = zubereitungZutatenList,
            tipps = document.getString("tipps") ?: "",
            imageUrl = document.getString("imageUrl"),
        )
    }

    private fun parseStepIngredients(value: Any?, stepsCount: Int): List<List<String>> {
        val parsed = (value as? List<*>)?.map { stepValue ->
            when (stepValue) {
                is List<*> -> stepValue.mapNotNull { it as? String }
                is Map<*, *> -> (stepValue["zutaten"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                else -> emptyList()
            }
        } ?: emptyList()

        return if (parsed.size >= stepsCount) {
            parsed.take(stepsCount)
        } else {
            parsed + List(stepsCount - parsed.size) { emptyList() }
        }
    }

    private fun parseGroupedIngredients(value: Any?): List<String>? {
        val groups = value as? List<*> ?: return null
        val result = mutableListOf<String>()
        groups.forEach { groupValue ->
            val group = groupValue as? Map<*, *> ?: return@forEach
            val groupName = group["gruppe"] as? String ?: ""
            val ingredients = (group["zutaten"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            if (groupName.isNotBlank()) {
                result.add("[[GRUPPE]] $groupName")
            }
            result.addAll(ingredients)
        }
        return result.takeIf { it.isNotEmpty() }
    }
}
