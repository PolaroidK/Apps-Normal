package de.solvex.bellacucina.ui.navigation

import de.solvex.bellacucina.data.Rezept

/** Enthält den Zustand der vorherigen Ansichten, unabhängig von Android und Datenquellen. */
class Navigationsverlauf {
    data class Ansicht(
        val bildschirm: Bildschirm,
        val rezept: Rezept?,
        val liste: List<Rezept>,
        val suche: String,
        val titel: String?
    )
    private val ansichten = ArrayDeque<Ansicht>()
    fun merke(ansicht: Ansicht) {
        if (ansicht.bildschirm != Bildschirm.SPLASH) ansichten.addLast(ansicht)
    }
    fun zurueck(): Ansicht? = ansichten.removeLastOrNull()
    fun leeren() = ansichten.clear()
}
