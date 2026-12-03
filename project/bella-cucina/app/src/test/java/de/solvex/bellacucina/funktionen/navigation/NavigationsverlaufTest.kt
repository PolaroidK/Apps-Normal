package de.solvex.bellacucina.funktionen.navigation

import de.solvex.bellacucina.ui.navigation.*
import de.solvex.bellacucina.data.Rezept
import org.junit.Assert.*
import org.junit.Test

class NavigationsverlaufTest {
    private val rezept = Rezept(1, "Pasta", emptyList(), 2, "", "", emptyList(), emptyList())
    private fun ansicht(screen: Bildschirm, suche: String = "") =
        Navigationsverlauf.Ansicht(screen, rezept, listOf(rezept), suche, "Auswahl")

    @Test fun detailGehtZurFavoritenansichtZurueck() {
        val verlauf = Navigationsverlauf()
        verlauf.merke(ansicht(Bildschirm.START))
        verlauf.merke(ansicht(Bildschirm.FAVORITEN))
        assertEquals(Bildschirm.FAVORITEN, verlauf.zurueck()?.bildschirm)
        assertEquals(Bildschirm.START, verlauf.zurueck()?.bildschirm)
        assertNull(verlauf.zurueck())
    }

    @Test fun kochmodusGehtUeberRezeptZurGefiltertenListe() {
        val verlauf = Navigationsverlauf()
        val liste = ansicht(Bildschirm.REZEPTE, "Pasta")
        verlauf.merke(liste)
        verlauf.merke(ansicht(Bildschirm.REZEPTKARTE, "Pasta"))
        assertEquals(Bildschirm.REZEPTKARTE, verlauf.zurueck()?.bildschirm)
        assertEquals(liste, verlauf.zurueck())
    }

    @Test fun homeLeertVerlaufUndSplashWirdNichtWiederGeoeffnet() {
        val verlauf = Navigationsverlauf()
        verlauf.merke(ansicht(Bildschirm.SPLASH))
        assertNull(verlauf.zurueck())
        verlauf.merke(ansicht(Bildschirm.FAVORITEN))
        verlauf.leeren()
        assertNull(verlauf.zurueck())
    }
}
