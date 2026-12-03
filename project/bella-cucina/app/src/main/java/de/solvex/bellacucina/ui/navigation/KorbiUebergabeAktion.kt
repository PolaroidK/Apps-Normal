package de.solvex.bellacucina.ui.navigation

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import de.solvex.bellacucina.data.KorbiUebergabe
import de.solvex.bellacucina.data.Rezept
import kotlinx.coroutines.launch

/** Der Launcher bleibt am App-Gerüst registriert, auch bei einem Screenwechsel. */
@Composable
fun rememberKorbiUebergabe(snackbar: SnackbarHostState): (Rezept, List<String>) -> Unit {
    val scope = rememberCoroutineScope()
    var offeneKennung by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(KorbiImportContract()) { ergebnis ->
        val erwartet = offeneKennung
        offeneKennung = null
        val meldung = when {
            ergebnis.bestaetigt && erwartet != null && ergebnis.requestId == erwartet -> "Zutaten in Korbi übernommen."
            ergebnis.abgebrochen -> "Übergabe an Korbi abgebrochen."
            else -> "Korbi hat die Übernahme nicht bestätigt. Bitte dort nachsehen, bevor du erneut sendest."
        }
        scope.launch { snackbar.showSnackbar(meldung) }
    }
    return { rezept, zutaten ->
        if (offeneKennung == null) {
            try {
                val uebergabe = KorbiUebergabe.erstellen(rezept, zutaten)
                offeneKennung = uebergabe.requestId
                launcher.launch(uebergabe)
            } catch (_: ActivityNotFoundException) {
                offeneKennung = null
                scope.launch {
                    snackbar.showSnackbar("Korbi mit Zutatenimport ist noch nicht verfügbar. Bitte Korbi installieren oder aktualisieren.")
                }
            } catch (_: SecurityException) {
                offeneKennung = null
                scope.launch { snackbar.showSnackbar("Korbi konnte nicht geöffnet werden. Bitte Korbi aktualisieren.") }
            } catch (fehler: IllegalArgumentException) {
                offeneKennung = null
                scope.launch { snackbar.showSnackbar(fehler.message ?: "Die Zutaten konnten nicht übergeben werden.") }
            }
        }
    }
}
