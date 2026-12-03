package de.solvex.bellacucina.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * SharedPreferences-Wrapper für lokal angelegte Kategorien.
 *
 * Zweck: Lokale Ablage für Konten ohne Schreibrecht in Firestore,
 * analog zum localStorage der Webapp.
 */
object EigeneKategorienService {
    private var prefs: SharedPreferences? = null
    private val lokaleKategorien = mutableSetOf<String>()

    fun initialize(context: Context) {
        prefs = context.getSharedPreferences("eigene_kategorien", Context.MODE_PRIVATE)
        prefs?.getStringSet("namen", emptySet())?.let {
            lokaleKategorien.addAll(it)
        }
    }

    /** Liefert alle lokal gespeicherten Kategorien. */
    fun kategorien(): List<String> = lokaleKategorien.toList()

    /** Fügt eine neue Kategorie lokal hinzu, falls sie noch nicht existiert. */
    fun hinzufuegen(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return

        // Case-insensitive Duplikatsprüfung
        if (lokaleKategorien.none { it.equals(trimmed, ignoreCase = true) }) {
            lokaleKategorien.add(trimmed)
            prefs?.edit { putStringSet("namen", lokaleKategorien) }
        }
    }
}
