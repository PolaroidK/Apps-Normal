package de.solvex.bellacucina.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.solvex.bellacucina.data.FavoritenZugriff
import de.solvex.bellacucina.data.Rezept
import kotlinx.coroutines.launch

/**
 * Zustand der Rezeptkarte: Favorit und persönliche Notiz.
 *
 * Der Favoritenstatus wird nach dem Erzeugen geladen.
 * Vorher stand dort ein Datenbankzugriff im Hauptthread – bei einem Rezept mit
 * zwanzig Zutaten zwanzig einzelne Abfragen, jedes Mal beim Öffnen der Karte.
 */
class RecipeDetailViewModel(
    private val favoriten: FavoritenZugriff,
    private val rezept: Rezept
) : ViewModel() {

    private var basis by mutableStateOf(rezept)
    var portionen by mutableIntStateOf(rezept.portionen.coerceAtLeast(1))
        private set
    val angepasstesRezept: Rezept get() = de.solvex.bellacucina.data.Portionsrechner.rezept(
        basis.copy(portionen = basis.portionen.coerceAtLeast(1)), portionen)

    fun aenderePortionen(delta: Int) {
        portionen = (portionen.toLong() + delta).coerceIn(1, 9999).toInt()
    }

    fun aktualisiereRezept(neu: Rezept) {
        if (neu == basis) return
        val warOriginal = portionen == basis.portionen
        basis = neu
        if (warOriginal) portionen = neu.portionen.coerceAtLeast(1)
    }

    var isFavorite by mutableStateOf(false)
        private set

    var comment by mutableStateOf("")
    var fehler by mutableStateOf<String?>(null)
        private set
    private var speichert = false

    init {
        aktualisiereFavorit()
    }

    fun toggleFavorite() {
        // Die Anzeige springt sofort um, Speichern und Abgleich laufen danach. Ein
        // Herz, das auf die Cloud wartet, fühlt sich kaputt an.
        if (speichert) return
        val vorher = isFavorite
        isFavorite = !vorher
        speichert = true
        fehler = null
        viewModelScope.launch {
            try {
                favoriten.setzeFavorit(rezept.id, !vorher)
                isFavorite = favoriten.istFavorit(rezept.id)
            } catch (abbruch: kotlinx.coroutines.CancellationException) {
                throw abbruch
            } catch (_: Exception) {
                isFavorite = vorher
                fehler = "Favorit konnte nicht gespeichert werden. Bitte Verbindung prüfen und erneut versuchen."
            } finally {
                speichert = false
            }
        }
    }

    fun aktualisiereFavorit() {
        viewModelScope.launch {
            if (speichert) return@launch
            try {
                val aktuell = favoriten.istFavorit(rezept.id)
                if (!speichert) isFavorite = aktuell
            } catch (abbruch: kotlinx.coroutines.CancellationException) {
                throw abbruch
            } catch (_: Exception) {
                fehler = "Favoriten konnten nicht geladen werden. Bitte erneut versuchen."
            }
        }
    }

    class Factory(
        private val favoriten: FavoritenZugriff,
        private val rezept: Rezept
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(RecipeDetailViewModel::class.java)) {
                "Unbekannte ViewModel-Klasse: ${modelClass.name}"
            }
            // Die Typprüfung oben garantiert den vom Factory-Vertrag erwarteten Typ.
            @Suppress("UNCHECKED_CAST")
            return RecipeDetailViewModel(favoriten, rezept) as T
        }
    }

}
