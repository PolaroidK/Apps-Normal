package de.solvex.bellacucina.data.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import de.solvex.bellacucina.data.FavoritSyncItem
import de.solvex.bellacucina.data.Rezept

/**
 * DAO für den Zugriff auf Favoriten.
 */
class FavoriteDao(private val db: SQLiteDatabase, private val recipeDao: RecipeDao) {

    fun istFavorit(rezeptId: Int): Boolean {
        val cursor = db.rawQuery("SELECT 1 FROM favoriten WHERE rezept_id = ?", arrayOf(rezeptId.toString()))
        return cursor.use { it.moveToFirst() }
    }

    fun favoritUmschalten(rezeptId: Int, addedBy: String?) {
        if (istFavorit(rezeptId)) {
            db.delete("favoriten", "rezept_id = ?", arrayOf(rezeptId.toString()))
        } else {
            val v = ContentValues().apply {
                put("rezept_id", rezeptId)
                put("added_by", addedBy)
            }
            db.insert("favoriten", null, v)
        }
    }

    fun getFavoriten(): List<Rezept> {
        val cursor = db.rawQuery("SELECT rezept_id FROM favoriten", null)
        val rezepte = mutableListOf<Rezept>()
        cursor.use {
            while (it.moveToNext()) {
                recipeDao.getRezeptById(it.getInt(0))?.let { r -> rezepte.add(r) }
            }
        }
        return rezepte
    }

    fun getSyncItems(): List<FavoritSyncItem> {
        val cursor = db.rawQuery("SELECT rezept_id, added_by FROM favoriten", null)
        val list = mutableListOf<FavoritSyncItem>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(FavoritSyncItem(it.getInt(0), it.getString(1)))
            }
        }
        return list
    }

    fun replaceAll(items: List<FavoritSyncItem>) {
        db.delete("favoriten", null, null)
        items.forEach { item ->
            val v = ContentValues().apply {
                put("rezept_id", item.rezeptId)
                put("added_by", item.addedBy)
            }
            db.insert("favoriten", null, v)
        }
    }
}
