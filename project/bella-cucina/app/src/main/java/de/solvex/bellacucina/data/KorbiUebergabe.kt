package de.solvex.bellacucina.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Verlustfreier, versionierter Export. Korbi übernimmt Mengenzerlegung und Listenführung. */
data class KorbiUebergabe(val requestId: String, val json: String) {
    companion object {
        const val MAX_BYTES = 65536
        const val MAX_ITEMS = 200

        fun erstellen(
            rezept: Rezept,
            zutaten: List<String>,
            requestId: String = UUID.randomUUID().toString()
        ): KorbiUebergabe {
            require(requestId.isNotBlank()) { "Die Übergabekennung fehlt." }
            val auswahl = zutaten.filter { it.isNotBlank() && !it.trimStart().startsWith("[[GRUPPE]]") }
            require(auswahl.isNotEmpty()) { "Es sind keine Zutaten ausgewählt." }
            require(auswahl.size <= MAX_ITEMS) { "Bitte höchstens 200 Zutaten auf einmal übergeben." }
            require(auswahl.all { it in rezept.zutaten }) { "Die Zutat gehört nicht zum Rezept." }
            val json = JSONObject()
                .put("schema", "com.yvesproductivity.korbi.ingredients")
                .put("version", 1)
                .put("requestId", requestId)
                .put("source", JSONObject().put("app", "de.solvex.bellacucina").put("platform", "android"))
                .put("recipe", JSONObject()
                    .put("id", rezept.id.toString())
                    .put("name", rezept.name)
                    .put("yieldCount", rezept.portionen)
                    .put("yieldUnit", mengenart(rezept.kategorien).wort(rezept.portionen)))
                .put("items", JSONArray().apply {
                    auswahl.forEach { put(JSONObject().put("text", it)) }
                }).toString()
            require(json.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) {
                "Die Zutaten sind zu umfangreich. Bitte weniger auf einmal übergeben."
            }
            return KorbiUebergabe(requestId, json)
        }
    }
}
