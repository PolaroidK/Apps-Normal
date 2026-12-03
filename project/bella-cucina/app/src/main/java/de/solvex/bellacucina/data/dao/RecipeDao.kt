package de.solvex.bellacucina.data.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import de.solvex.bellacucina.data.Rezept

/**
 * Status einer Upsert-Operation.
 */
enum class UpsertStatus { NEU, AKTUALISIERT, UNVERAENDERT }

/**
 * DAO für rezeptbezogene Datenbankzugriffe.
 */
class RecipeDao(private val db: SQLiteDatabase) {
    private val groupPrefix = "[[GRUPPE]] "

    fun getKategorien(): List<String> {
        val cursor = db.rawQuery("SELECT name FROM kategorien ORDER BY name ASC", null)
        val list = mutableListOf<String>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(it.getString(0))
            }
        }
        return list
    }

    fun getAlleRezepte(): List<Rezept> {
        val cursor = db.rawQuery("SELECT id, name, portionen, zeit, schwierigkeit, tipps, imageUrl FROM rezepte ORDER BY name ASC", null)
        val rezepte = mutableListOf<Rezept>()
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getInt(0)
                rezepte.add(Rezept(
                    id = id,
                    name = it.getString(1) ?: "",
                    kategorien = getKategorienByRezept(id),
                    portionen = it.getInt(2),
                    zeit = it.getString(3) ?: "",
                    schwierigkeit = it.getString(4) ?: "",
                    zutaten = getZutatenByRezept(id),
                    zubereitung = getZubereitungByRezept(id),
                    zubereitungZutaten = getZubereitungZutatenByRezept(id),
                    tipps = it.getString(5),
                    imageUrl = it.getString(6)
                ))
            }
        }
        return rezepte
    }

    fun getKategorienByRezept(rezeptId: Int): List<String> {
        val cursor = db.rawQuery(
            "SELECT k.name FROM kategorien k JOIN rezept_kategorien rk ON k.id = rk.kategorie_id WHERE rk.rezept_id = ?",
            arrayOf(rezeptId.toString())
        )
        val list = mutableListOf<String>()
        cursor.use { while (it.moveToNext()) list.add(it.getString(0)) }
        return list
    }

    fun getRezepteByKategorie(kategorie: String): List<Rezept> {
        val cursor = db.rawQuery(
            "SELECT r.id, r.name, r.portionen, r.zeit, r.schwierigkeit, r.tipps, r.imageUrl " +
            "FROM rezepte r JOIN rezept_kategorien rk ON r.id = rk.rezept_id " +
            "JOIN kategorien k ON rk.kategorie_id = k.id WHERE k.name = ? ORDER BY r.name ASC",
            arrayOf(kategorie)
        )
        val rezepte = mutableListOf<Rezept>()
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getInt(0)
                rezepte.add(Rezept(
                    id = id,
                    name = it.getString(1) ?: "",
                    kategorien = getKategorienByRezept(id),
                    portionen = it.getInt(2),
                    zeit = it.getString(3) ?: "",
                    schwierigkeit = it.getString(4) ?: "",
                    zutaten = getZutatenByRezept(id),
                    zubereitung = getZubereitungByRezept(id),
                    zubereitungZutaten = getZubereitungZutatenByRezept(id),
                    tipps = it.getString(5),
                    imageUrl = it.getString(6)
                ))
            }
        }
        return rezepte
    }

    fun getZutatenByRezept(rezeptId: Int): List<String> {
        val cursor = db.rawQuery(
            "SELECT menge, einheit, z.name, COALESCE(rz.gruppe, ''), rz.originaltext FROM rezept_zutaten rz JOIN zutaten z ON rz.zutat_id = z.id WHERE rezept_id = ? ORDER BY rz.id ASC",
            arrayOf(rezeptId.toString())
        )
        val list = mutableListOf<String>()
        var aktuelleGruppe = ""
        cursor.use {
            while (it.moveToNext()) {
                val menge = it.getString(0) ?: ""
                val einheit = it.getString(1) ?: ""
                val name = it.getString(2) ?: ""
                val gruppe = it.getString(3) ?: ""
                if (gruppe.isNotBlank() && gruppe != aktuelleGruppe) {
                    list.add("$groupPrefix$gruppe")
                    aktuelleGruppe = gruppe
                } else if (gruppe.isBlank()) {
                    aktuelleGruppe = ""
                }
                list.add(it.getString(4) ?: "${menge.trim()} ${einheit.trim()} ${name.trim()}".trim())
            }
        }
        return list
    }

    fun getZubereitungByRezept(rezeptId: Int): List<String> {
        val cursor = db.rawQuery(
            "SELECT beschreibung FROM zubereitungsschritte WHERE rezept_id = ? ORDER BY schritt_nr ASC",
            arrayOf(rezeptId.toString())
        )
        val list = mutableListOf<String>()
        cursor.use { while (it.moveToNext()) list.add(it.getString(0)) }
        return list
    }

    fun getZubereitungZutatenByRezept(rezeptId: Int): List<List<String>> {
        val result = MutableList(getZubereitungByRezept(rezeptId).size) { mutableListOf<String>() }
        val cursor = db.rawQuery(
            "SELECT schritt_nr, zutat_text FROM zubereitung_zutaten WHERE rezept_id = ? ORDER BY schritt_nr ASC, sortierung ASC, id ASC",
            arrayOf(rezeptId.toString())
        )
        cursor.use {
            while (it.moveToNext()) {
                val index = it.getInt(0) - 1
                if (index in result.indices) {
                    result[index].add(it.getString(1) ?: "")
                }
            }
        }
        return result
    }

    fun getRezeptById(id: Int): Rezept? {
        val cursor = db.rawQuery("SELECT id, name, portionen, zeit, schwierigkeit, tipps, imageUrl FROM rezepte WHERE id = ?", arrayOf(id.toString()))
        return cursor.use {
            if (it.moveToFirst()) {
                Rezept(
                    id = it.getInt(0),
                    name = it.getString(1) ?: "",
                    kategorien = getKategorienByRezept(id),
                    portionen = it.getInt(2),
                    zeit = it.getString(3) ?: "",
                    schwierigkeit = it.getString(4) ?: "",
                    zutaten = getZutatenByRezept(id),
                    zubereitung = getZubereitungByRezept(id),
                    zubereitungZutaten = getZubereitungZutatenByRezept(id),
                    tipps = it.getString(5),
                    imageUrl = it.getString(6)
                )
            } else null
        }
    }

    fun upsertRezept(rezept: Rezept): UpsertStatus {
        val altes = getRezeptById(rezept.id)
        // Reihenfolge, Mengen und Schreibweise gehören zum Inhalt und dürfen nicht
        // wegnormalisiert werden. addedBy wird von der Favoritenverwaltung geführt.
        fun Rezept.vergleichbar() = copy(
            addedBy = null,
            zubereitungZutaten = List(zubereitung.size) { zubereitungZutaten.getOrNull(it).orEmpty() }
        )
        if (altes?.vergleichbar() == rezept.vergleichbar()) return UpsertStatus.UNVERAENDERT

        val v = ContentValues().apply {
            put("id", rezept.id); put("name", rezept.name); put("portionen", rezept.portionen)
            put("zeit", rezept.zeit); put("schwierigkeit", rezept.schwierigkeit); put("tipps", rezept.tipps)
            put("imageUrl", rezept.imageUrl)
        }
        db.insertWithOnConflict("rezepte", null, v, SQLiteDatabase.CONFLICT_REPLACE)

        db.delete("rezept_zutaten", "rezept_id = ?", arrayOf(rezept.id.toString()))
        var aktuelleGruppe = ""
        rezept.zutaten.forEach { z ->
            if (z.startsWith(groupPrefix)) {
                aktuelleGruppe = z.removePrefix(groupPrefix).trim()
                return@forEach
            }
            val m = """^(\d+(?:[.,]\d+)?)\s*([a-zA-ZäöüÄÖÜß]+)?\s*(.*)$""".toRegex().find(z)
            val qty = m?.groupValues?.get(1) ?: ""; val unit = m?.groupValues?.get(2) ?: ""; val name = m?.groupValues?.get(3) ?: z
            var zId = -1; val c = db.rawQuery("SELECT id FROM zutaten WHERE name = ?", arrayOf(name))
            if (c.moveToFirst()) zId = c.getInt(0) else { zId = db.insert("zutaten", null, ContentValues().apply { put("name", name) }).toInt() }
            c.close()
            db.insert("rezept_zutaten", null, ContentValues().apply {
                put("rezept_id", rezept.id)
                put("zutat_id", zId)
                put("menge", qty)
                put("einheit", unit)
                put("gruppe", aktuelleGruppe)
                put("originaltext", z)
            })
        }

        db.delete("zubereitungsschritte", "rezept_id = ?", arrayOf(rezept.id.toString()))
        db.delete("zubereitung_zutaten", "rezept_id = ?", arrayOf(rezept.id.toString()))
        rezept.zubereitung.forEachIndexed { i, s ->
            db.insert("zubereitungsschritte", null, ContentValues().apply { put("rezept_id", rezept.id); put("schritt_nr", i + 1); put("beschreibung", s) })
        }
        rezept.zubereitungZutaten.forEachIndexed { stepIndex, stepIngredients ->
            stepIngredients.forEachIndexed { sortIndex, zutat ->
                db.insert("zubereitung_zutaten", null, ContentValues().apply {
                    put("rezept_id", rezept.id)
                    put("schritt_nr", stepIndex + 1)
                    put("zutat_text", zutat)
                    put("sortierung", sortIndex)
                })
            }
        }

        db.delete("rezept_kategorien", "rezept_id = ?", arrayOf(rezept.id.toString()))
        rezept.kategorien.forEach { k ->
            if (k.isNotBlank()) {
                var kId = -1; val c = db.rawQuery("SELECT id FROM kategorien WHERE name = ?", arrayOf(k))
                if (c.moveToFirst()) kId = c.getInt(0) else kId = db.insert("kategorien", null, ContentValues().apply { put("name", k) }).toInt()
                c.close()
                db.insert("rezept_kategorien", null, ContentValues().apply { put("rezept_id", rezept.id); put("kategorie_id", kId) })
            }
        }

        return if (altes == null) UpsertStatus.NEU else UpsertStatus.AKTUALISIERT
    }

    fun deleteRecipe(rezeptId: Int) {
        db.delete("rezept_bilder", "rezept_id = ?", arrayOf(rezeptId.toString()))
        db.delete("rezepte", "id = ?", arrayOf(rezeptId.toString()))
        db.delete("rezept_zutaten", "rezept_id = ?", arrayOf(rezeptId.toString()))
        db.delete("rezept_kategorien", "rezept_id = ?", arrayOf(rezeptId.toString()))
        db.delete("zubereitungsschritte", "rezept_id = ?", arrayOf(rezeptId.toString()))
        db.delete("zubereitung_zutaten", "rezept_id = ?", arrayOf(rezeptId.toString()))
        db.delete("favoriten", "rezept_id = ?", arrayOf(rezeptId.toString()))
    }

    fun cleanupOrphans() {
        db.execSQL("DELETE FROM zutaten WHERE id NOT IN (SELECT zutat_id FROM rezept_zutaten)")
        db.execSQL("DELETE FROM kategorien WHERE id NOT IN (SELECT kategorie_id FROM rezept_kategorien)")
    }
}
