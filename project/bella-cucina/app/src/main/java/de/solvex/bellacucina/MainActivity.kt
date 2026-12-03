package de.solvex.bellacucina

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import de.solvex.bellacucina.data.Datenzugang
import de.solvex.bellacucina.data.EigeneKategorienService
import de.solvex.bellacucina.data.UserNameService
import de.solvex.bellacucina.ui.navigation.BellaCucinaApp
import de.solvex.bellacucina.ui.theme.BellaCucinaTheme

class MainActivity : ComponentActivity() {
    private var timerOeffnen by mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == de.solvex.bellacucina.data.lokal.AndroidKochTimer.AKTION_OEFFNEN) timerOeffnen++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Namens-Cache und lokale Kategorien initialisieren
        UserNameService.initialize(this)
        EigeneKategorienService.initialize(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        WindowCompat.setDecorFitsSystemWindows(window, false)

        super.onCreate(savedInstanceState)
        if (intent.action == de.solvex.bellacucina.data.lokal.AndroidKochTimer.AKTION_OEFFNEN) timerOeffnen++

        window.addFlags(
            WindowManager.LayoutParams
                .FLAG_KEEP_SCREEN_ON
        )

        // Einmal angelegt und an die Oberflaeche gegeben: die Repositories sollen
        // sich eine Datenbankverbindung teilen, nicht je Bildschirm eine eigene.
        val datenzugang = Datenzugang(this)

        setContent {
            BellaCucinaTheme {
                BellaCucinaApp(datenzugang = datenzugang, timerOeffnen = timerOeffnen)
            }
        }
    }
}
