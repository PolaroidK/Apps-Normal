package de.solvex.kontaktkur.ui.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Farbwerte von Kontaktkur: Indigo-Navy als Marke, Violett für Aktionen, Lavendel als Akzent. Dieselben Werte stehen
 * im Windows-Programm in Styles/Farben.Hell.xaml und Styles/Farben.Dunkel.xaml; Änderungen gelten für beide.
 */
@Immutable
data class Farbwerte(
    val primaer: Color,
    val aufPrimaer: Color,
    val primaerText: Color,
    val akzent: Color,
    val hintergrund: Color,
    val oberflaeche: Color,
    val oberflaecheErhoeht: Color,
    val text: Color,
    val textSekundaer: Color,
    val linie: Color,
    val auswahl: Color,
    val erfolg: Color,
    val erfolgFlaeche: Color,
    val warnung: Color,
    val fehler: Color,
    val fehlerFlaeche: Color,
)

internal val Hell = Farbwerte(
    primaer = Color(0xFF5949D7),
    aufPrimaer = Color(0xFFFFFFFF),
    primaerText = Color(0xFF5949D7),
    akzent = Color(0xFF8E88FF),
    hintergrund = Color(0xFFF5F5FB),
    oberflaeche = Color(0xFFFFFFFF),
    oberflaecheErhoeht = Color(0xFFFFFFFF),
    text = Color(0xFF20234A),
    textSekundaer = Color(0xFF60647B),
    linie = Color(0xFFDEE0EE),
    auswahl = Color(0xFFEBE9FF),
    erfolg = Color(0xFF1D7A50),
    erfolgFlaeche = Color(0xFFE3F4EB),
    warnung = Color(0xFF9A5B00),
    fehler = Color(0xFFB4233A),
    fehlerFlaeche = Color(0xFFFBE6E9),
)

internal val Dunkel = Farbwerte(
    primaer = Color(0xFF8E88FF),
    aufPrimaer = Color(0xFF121326),
    primaerText = Color(0xFFB4AFFF),
    akzent = Color(0xFF8E88FF),
    hintergrund = Color(0xFF121326),
    oberflaeche = Color(0xFF1D1F36),
    oberflaecheErhoeht = Color(0xFF292B47),
    text = Color(0xFFF7F6FF),
    textSekundaer = Color(0xFFA7A9C0),
    linie = Color(0xFF363852),
    auswahl = Color(0xFF34315B),
    erfolg = Color(0xFF5BD69A),
    erfolgFlaeche = Color(0xFF1B3A2D),
    warnung = Color(0xFFF2B54A),
    fehler = Color(0xFFFF8A98),
    fehlerFlaeche = Color(0xFF45202A),
)

/** Farbrollen über Material hinaus, die Kontaktkur selbst verwendet. */
@Immutable
data class Zusatzfarben(
    val linie: Color,
    val textGedaempft: Color,
    val warnung: Color,
    val erfolg: Color,
    val erfolgFlaeche: Color,
    val auswahl: Color,
)

private fun schema(f: Farbwerte, dunkel: Boolean): ColorScheme {
    val basis = if (dunkel) darkColorScheme() else lightColorScheme()
    return basis.copy(
        primary = f.primaer,
        onPrimary = f.aufPrimaer,
        primaryContainer = f.auswahl,
        onPrimaryContainer = f.text,
        secondary = f.akzent,
        onSecondary = f.aufPrimaer,
        background = f.hintergrund,
        onBackground = f.text,
        surface = f.hintergrund,
        onSurface = f.text,
        surfaceVariant = f.auswahl,
        onSurfaceVariant = f.textSekundaer,
        surfaceContainerLowest = f.oberflaeche,
        surfaceContainerLow = f.oberflaeche,
        surfaceContainer = f.oberflaeche,
        surfaceContainerHigh = f.oberflaecheErhoeht,
        surfaceContainerHighest = f.oberflaecheErhoeht,
        outline = f.linie,
        outlineVariant = f.linie,
        error = f.fehler,
        errorContainer = f.fehlerFlaeche,
    )
}

private fun zusatz(f: Farbwerte) = Zusatzfarben(
    linie = f.linie,
    textGedaempft = f.textSekundaer,
    warnung = f.fehler,
    erfolg = f.erfolg,
    erfolgFlaeche = f.erfolgFlaeche,
    auswahl = f.auswahl,
)

internal val HelleFarben: ColorScheme = schema(Hell, dunkel = false)
internal val DunkleFarben: ColorScheme = schema(Dunkel, dunkel = true)
internal val HelleZusatzfarben = zusatz(Hell)
internal val DunkleZusatzfarben = zusatz(Dunkel)
