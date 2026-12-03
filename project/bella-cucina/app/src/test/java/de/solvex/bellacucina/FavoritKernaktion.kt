package de.solvex.bellacucina

import android.app.Activity
import de.solvex.androidtest.Kernaktion
import de.solvex.bellacucina.data.Datenzugang
import de.solvex.bellacucina.data.Rezept
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals

/**
 * Kernaktion für den Grundtest: ein Rezept liegt im lokalen Bestand und wird als
 * Favorit gemerkt. Ohne Anmeldung bleibt alles lokal, die Cloud wird nicht berührt.
 */
class FavoritKernaktion : Kernaktion {
    private val rezept = Rezept(
        id = 4711,
        name = "Grundtest-Risotto",
        kategorien = listOf("Hauptgericht"),
        portionen = 2,
        zeit = "30 Min.",
        schwierigkeit = "leicht",
        zutaten = listOf("200 g Risottoreis"),
        zubereitung = listOf("Reis rühren, bis er gar ist.")
    )

    override fun ausfuehren(app: Activity) = runBlocking {
        val daten = Datenzugang(app)
        daten.rezepte.speichere(rezept)
        daten.favoriten.setzeFavorit(rezept.id, aktiv = true)
    }

    override fun pruefen(app: Activity) = runBlocking {
        val favoriten = Datenzugang(app).favoriten.favoriten()
        assertEquals("Das gemerkte Rezept fehlt in den Favoriten.", listOf(rezept.name), favoriten.map { it.name })
    }
}
