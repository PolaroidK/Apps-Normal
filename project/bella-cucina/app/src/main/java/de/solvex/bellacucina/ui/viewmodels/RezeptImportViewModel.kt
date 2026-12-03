package de.solvex.bellacucina.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.solvex.bellacucina.data.ImportRepository
import de.solvex.bellacucina.data.RezeptImportDaten
import de.solvex.bellacucina.data.StandardKategorien
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Steuert Erkennung, Prüfung und Speicherung für genau eine Kontositzung. */
class RezeptImportViewModel(private val repository: ImportRepository) : ViewModel() {
    var adresse by mutableStateOf("")
    var vName by mutableStateOf("")
    var vAdresse by mutableStateOf("")
    var vNotiz by mutableStateOf("")
    var bild by mutableStateOf<ByteArray?>(null)
    var fehler by mutableStateOf<String?>(null)
    var ergebnis by mutableStateOf<RezeptImportDaten.Ergebnis?>(null)
        private set
    var laeuft by mutableStateOf(false)
        private set
    var istImporteur by mutableStateOf(false)
        private set
    var bereit by mutableStateOf(false)
        private set
    var vorschlaege by mutableStateOf<List<RezeptImportDaten.Vorschlag>>(emptyList())
        private set
    var kategorien by mutableStateOf(StandardKategorien)
        private set
    var gespeichert by mutableStateOf<String?>(null)
        private set
    private var aktion: Job? = null
    private var generation = 0
    private var beobachtung: Job? = null

    init { starten() }

    fun starten() {
        if (beobachtung?.isActive == true) return
        beobachtung = viewModelScope.launch {
            repository.konto.collectLatest { konto ->
                generation++
                aktion?.cancel()
                laeuft = false
                bereit = false
                verwerfen()
                vName = ""
                vAdresse = ""
                vNotiz = ""
                vorschlaege = emptyList()
                kategorien = StandardKategorien
                gespeichert = null
                istImporteur = konto?.istImporteur == true
                if (konto == null) {
                    fehler = "Bitte anmelden, um Rezepte vorzuschlagen oder zu importieren."
                } else {
                    try {
                        kategorien = repository.kategorien()
                        vorschlaege = repository.vorschlaege(istImporteur)
                    } catch (abbruch: CancellationException) {
                        throw abbruch
                    } catch (ursache: Exception) {
                        fehler = ursache.message ?: "Die Importdaten konnten nicht geladen werden."
                    } finally {
                        currentCoroutineContext().ensureActive()
                        bereit = true
                    }
                }
            }
        }
    }

    private fun ausfuehren(block: suspend () -> Unit) {
        if (laeuft || !bereit) return
        laeuft = true
        fehler = null
        val auftragGeneration = generation
        aktion = viewModelScope.launch {
            try {
                block()
            } catch (abbruch: CancellationException) {
                throw abbruch
            } catch (ursache: Exception) {
                fehler = ursache.message ?: "Die Aktion ist fehlgeschlagen. Bitte erneut versuchen."
            } finally {
                // Ein abgebrochener Auftrag darf keinen neuen Auftrag freigeben.
                if (generation == auftragGeneration) laeuft = false
            }
        }
    }

    fun erkennen(quelle: RezeptImportDaten.Quelle) {
        if (!istImporteur) return
        ausfuehren {
            val neu = repository.erkennen(quelle, kategorien)
            currentCoroutineContext().ensureActive()
            ergebnis = neu
            bild = neu.bildvorschlag ?: (quelle as? RezeptImportDaten.Quelle.Bild)?.daten
        }
    }

    fun speichern(rezept: RezeptImportDaten.ErkanntesRezept) {
        if (!istImporteur || gespeichert != null) return
        ausfuehren {
            val id = repository.speichern(rezept, bild)
            currentCoroutineContext().ensureActive()
            gespeichert = "„${rezept.name}“ ist als Rezept $id gespeichert."
        }
    }

    fun vorschlagen() = ausfuehren {
        repository.vorschlagen(vName, vAdresse, vNotiz)
        currentCoroutineContext().ensureActive()
        vName = ""
        vAdresse = ""
        vNotiz = ""
        vorschlaege = repository.vorschlaege(istImporteur)
    }

    fun vorschlagBearbeiten(id: String, aktion: ImportRepository.VorschlagAktion) = ausfuehren {
        repository.vorschlagBearbeiten(id, aktion)
        currentCoroutineContext().ensureActive()
        vorschlaege = repository.vorschlaege(istImporteur)
    }

    fun kategorieSpeichern(name: String) = ausfuehren {
        repository.kategorieSpeichern(name)
        currentCoroutineContext().ensureActive()
        kategorien = (kategorien + name).distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }

    fun verwerfen() {
        ergebnis = null
        bild = null
        adresse = ""
        fehler = null
    }

    fun verlassen() {
        beobachtung?.cancel()
        generation++
        aktion?.cancel()
        laeuft = false
        verwerfen()
        gespeichert = null
    }

    class Factory(private val repository: ImportRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(RezeptImportViewModel::class.java))
            @Suppress("UNCHECKED_CAST")
            return RezeptImportViewModel(repository) as T
        }
    }
}
