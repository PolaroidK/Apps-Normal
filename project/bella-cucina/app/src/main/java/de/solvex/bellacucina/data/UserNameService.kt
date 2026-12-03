package de.solvex.bellacucina.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Service zur Verwaltung und Persistenz von Anzeigenamen.
 * Ermöglicht die Auflösung von E-Mail-Adressen oder IDs in lesbare Namen.
 */
object UserNameService {
    private val names = mutableMapOf<String, String>()
    private var prefs: SharedPreferences? = null

    fun initialize(context: Context) {
        prefs = context.getSharedPreferences("user_names", Context.MODE_PRIVATE)
        prefs?.all?.forEach { (key, value) ->
            if (value is String) names[key] = value
        }
    }

    fun getName(identifier: String?): String {
        if (identifier.isNullOrBlank()) return "Unbekannt"
        return names[identifier] ?: identifier.split("@").first()
    }

    fun updateName(identifier: String, name: String) {
        names[identifier] = name
        prefs?.edit { putString(identifier, name) }
    }
}
