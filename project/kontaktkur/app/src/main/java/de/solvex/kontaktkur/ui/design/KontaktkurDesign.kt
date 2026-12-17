package de.solvex.kontaktkur.ui.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Abstände im Raster 4/8/12/16/24/32 wie im Windows-Programm; Bausteine und Seiten verwenden nur diese Werte. */
@Immutable
data class Abstaende(
    val klein: Dp = 4.dp,
    val eng: Dp = 8.dp,
    val mittel: Dp = 12.dp,
    val normal: Dp = 16.dp,
    val seite: Dp = 24.dp,
    val gross: Dp = 24.dp,
    val sehrGross: Dp = 32.dp,
)

/** Größen wiederkehrender Elemente. */
@Immutable
data class Masse(
    val marke: Dp = 56.dp,
    val fortschritt: Dp = 20.dp,
    val statuspunkt: Dp = 10.dp,
    val rahmen: Dp = 1.dp,
    val fortschrittStrich: Dp = 2.dp,
)

private val LocalAbstaende = staticCompositionLocalOf { Abstaende() }
private val LocalMasse = staticCompositionLocalOf { Masse() }
private val LocalZusatzfarben = staticCompositionLocalOf { HelleZusatzfarben }

/** Ecken wie im Windows-Programm: Felder und Schaltflächen 10 dp, Karten 16 dp. */
private val Formen = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
)

/** Schriftstufen; Grundgröße wie im Windows-Programm (Segoe UI 14 → 15 sp für Handylesbarkeit). */
private val Schrift = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
)

/** Zugriff auf die Werte des Designsystems in Bausteinen und Seiten. */
object KontaktkurDesign {
    val abstaende: Abstaende
        @Composable @ReadOnlyComposable get() = LocalAbstaende.current

    val masse: Masse
        @Composable @ReadOnlyComposable get() = LocalMasse.current

    val farben: Zusatzfarben
        @Composable @ReadOnlyComposable get() = LocalZusatzfarben.current
}

/** Rahmen jeder Oberfläche der App: Material 3 mit den Kontaktkur-Werten, hell oder dunkel nach Systemeinstellung. */
@Composable
fun KontaktkurTheme(dunkel: Boolean = isSystemInDarkTheme(), inhalt: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalAbstaende provides Abstaende(),
        LocalMasse provides Masse(),
        LocalZusatzfarben provides if (dunkel) DunkleZusatzfarben else HelleZusatzfarben,
    ) {
        MaterialTheme(
            colorScheme = if (dunkel) DunkleFarben else HelleFarben,
            typography = Schrift,
            shapes = Formen,
            content = inhalt,
        )
    }
}
