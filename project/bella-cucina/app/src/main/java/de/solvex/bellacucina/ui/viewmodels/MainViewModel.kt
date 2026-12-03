package de.solvex.bellacucina.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.solvex.bellacucina.data.RezeptRepository
import de.solvex.bellacucina.data.Rezept
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.retryWhen
import de.solvex.bellacucina.ui.navigation.Bildschirm

/**
 * Zentrales ViewModel für die App-Steuerung und Navigation.
 */
class MainViewModel(private val rezepte: RezeptRepository) : ViewModel() {
    private val verlauf = de.solvex.bellacucina.ui.navigation.Navigationsverlauf()

    private fun merkeAnsicht() = verlauf.merke(
        de.solvex.bellacucina.ui.navigation.Navigationsverlauf.Ansicht(
            currentScreen, selectedRecipe, recipeList, searchQuery, cardTitle
        )
    )

    var currentScreen by mutableStateOf(Bildschirm.SPLASH)
    var selectedRecipe by mutableStateOf<Rezept?>(null)
    var recipeList by mutableStateOf<List<Rezept>>(emptyList())
    var categories by mutableStateOf<List<String>>(emptyList())
    var allRecipes by mutableStateOf<List<Rezept>>(emptyList())
    var searchQuery by mutableStateOf("")
    var cardTitle by mutableStateOf<String?>(null)

    var offlineBestand by mutableStateOf("Lokaler Speicher wird gelesen…")
        private set
    private var lokalGeladen = false

    var kochRezept by mutableStateOf<Rezept?>(null)
    var synchronisationsHinweis by mutableStateOf<String?>(null)
        private set

    /** Lokaler Start hat keine Netzwerkabhängigkeit. Live-Abgleich folgt im Vordergrund. */
    suspend fun beobachteRezepte() {
        aktualisiereLokalenStand()
        if (currentScreen == Bildschirm.SPLASH) currentScreen = Bildschirm.START
        kotlinx.coroutines.coroutineScope {
            launch { rezepte.bilder.beobachteBestand().collect { bestand ->
                offlineBestand = "${bestand.rezepte} Rezepte · ${bestand.bilder} Bilder offline (${bestand.bytes / (1024 * 1024)} MB)"
            } }
            launch { rezepte.aenderungen.collect { aktualisiereLokalenStand() } }
            rezepte.beobachteOnline().retryWhen { ursache, _ ->
                if (ursache is kotlinx.coroutines.CancellationException) throw ursache
                synchronisationsHinweis = "Offline: gespeicherte Rezepte und Bilder bleiben verfügbar."
                kotlinx.coroutines.delay(30_000)
                true
            }.collect { synchronisationsHinweis = null }
        }
    }

    private suspend fun aktualisiereLokalenStand() {
        val neu = rezepte.alleRezepte().sortedBy { it.name }
        val ids = recipeList.map { it.id }.toSet()
        val gesamteListe = ids == allRecipes.map { it.id }.toSet()
        lokalGeladen = true
        allRecipes = neu
        categories = rezepte.kategorien()
        recipeList = if (gesamteListe) neu else neu.filter { it.id in ids }
        selectedRecipe?.let { alt ->
            selectedRecipe = neu.find { it.id == alt.id }
            if (selectedRecipe == null && currentScreen in listOf(Bildschirm.REZEPTKARTE, Bildschirm.KOCHMODUS)) {
                kochRezept = null
                currentScreen = Bildschirm.REZEPTE
            }
        }
        favoritenGeaendert()
    }

    /**
     * Zähler, der bei jeder Änderung der Favoriten von außen hochgeht.
     *
     * Die Favoriten liegen in SQLite, und eine Datenbankänderung löst von sich aus
     * keine Neuzeichnung aus. Der Listener in `BellaCucinaApp` zählt hier hoch,
     * damit der Favoritenbildschirm neu liest, wenn die WebApp etwas geändert hat.
     */
    var favoritenStand by mutableIntStateOf(0)
        private set

    fun favoritenGeaendert() {
        favoritenStand++
    }

    fun navigateTo(screen: Bildschirm) {
        if (screen == currentScreen) return
        merkeAnsicht()
        currentScreen = screen
    }

    fun zurueck() {
        val vorher = verlauf.zurueck()
        if (vorher == null) {
            if (searchQuery.isNotEmpty()) searchQuery = "" else nachHause()
            return
        }
        currentScreen = vorher.bildschirm
        selectedRecipe = if (lokalGeladen) allRecipes.find { it.id == vorher.rezept?.id } else vorher.rezept
        recipeList = if (lokalGeladen) vorher.liste.mapNotNull { alt -> allRecipes.find { it.id == alt.id } } else vorher.liste
        if (selectedRecipe == null && currentScreen in listOf(Bildschirm.REZEPTKARTE, Bildschirm.KOCHMODUS)) currentScreen = Bildschirm.REZEPTE
        searchQuery = vorher.suche
        cardTitle = vorher.titel
    }

    fun nachHause() {
        verlauf.leeren()
        currentScreen = Bildschirm.START
        selectedRecipe = null
        searchQuery = ""
        cardTitle = null
    }

    fun openRecipe(rezept: Rezept, title: String? = null) {
        merkeAnsicht()
        selectedRecipe = rezept
        cardTitle = title
        currentScreen = Bildschirm.REZEPTKARTE
    }

    /**
     * Liest Rezepte und Kategorien aus der lokalen Datenbank.
     *
     * Die **eine** Stelle dafür. Vorher stand dieser Ablauf viermal ausgeschrieben –
     * im Splashbildschirm zweimal und im NavHost zweimal – und war dabei
     * auseinandergelaufen: nach einem fehlerfreien Start waren die Kategorien
     * unsortiert, nach einem Fehler sortiert. Wer die App zweimal startete, sah
     * zwei verschiedene Reihenfolgen.
     *
     * Filtern und Sortieren der Kategorien übernimmt das Repository.
     */
    fun ladeAusDatenbank() {
        viewModelScope.launch { aktualisiereLokalenStand() }
    }

    /** Lädt die Rezepte einer Kategorie in die Liste und zeigt sie an. */
    fun zeigeKategorie(kategorie: String) {
        viewModelScope.launch {
            recipeList = rezepte.rezepteInKategorie(kategorie)
            navigateTo(Bildschirm.REZEPTE)
        }
    }

    class Factory(private val rezepte: RezeptRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java)) {
                "Unbekannte ViewModel-Klasse: ${modelClass.name}"
            }
            // Die Typprüfung oben garantiert den vom Factory-Vertrag erwarteten Typ.
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(rezepte) as T
        }
    }
}
