package de.solvex.bellacucina.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.solvex.bellacucina.data.KochTimerRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class KochTimerViewModel(private val timer: KochTimerRepository) : ViewModel() {
    val stand = timer.stand
    private val rest = MutableStateFlow(timer.sekunden())
    val sekunden = rest.asStateFlow()
    private val fehlertext = MutableStateFlow<String?>(null)
    val fehler = fehlertext.asStateFlow()

    init {
        viewModelScope.launch {
            // Nur die Anzeige wird aufgefrischt. Die Zeitmessung und der Alarm brauchen diesen Job nicht.
            while (true) {
                rest.value = timer.sekunden()
                delay(200)
            }
        }
    }

    fun starten(sekunden: Long, rezeptName: String, rezeptId: Int? = null, schrittIndex: Int? = null) =
        ausfuehren { timer.starten(sekunden, rezeptName, rezeptId, schrittIndex) }
    fun pausieren() = ausfuehren { timer.pausieren() }
    fun fortsetzen() = ausfuehren { timer.fortsetzen() }
    fun stoppen() = ausfuehren { timer.stoppen() }
    fun fehlerSchliessen() { fehlertext.value = null }

    private fun ausfuehren(aktion: () -> Unit) {
        try {
            aktion()
            rest.value = timer.sekunden()
        } catch (fehler: Exception) {
            fehlertext.value = fehler.message ?: "Der Timer konnte nicht gestartet werden. Bitte erneut versuchen."
        }
    }

    class Factory(private val timer: KochTimerRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = KochTimerViewModel(timer) as T
    }
}
