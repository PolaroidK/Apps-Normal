package de.solvex.bellacucina.util

import java.util.Locale

/**
 * Normalisiert einen String für den Vergleich (Kleinbuchstaben, Umlaute-Ersatz, Filterung).
 */
fun String.smartNorm(): String {
    return this.lowercase()
        .replace("ü", "ue")
        .replace("ä", "ae")
        .replace("ö", "oe")
        .replace("ß", "ss")
        .filter { it.isLetterOrDigit() }
}


/**
 * Formatiert eine Double-Zahl als String, entfernt .0 falls vorhanden.
 */
fun Double.formatQuantity(): String {
    return if (this % 1.0 == 0.0) {
        this.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", this)
    }
}
