package de.solvex.plansync.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

/**
 * Akzentfarben der wählbaren Themes. Sie entsprechen den Werten der
 * Smartphone-Fassung; die Uhr übernimmt über den Snapshot nur den Namen des
 * Themes und schlägt die Farbe hier nach.
 */
private val ThemeAccents = mapOf(
    "cyan" to Color(0xFFA7C7E7),
    "orange" to Color(0xFFF4B183),
    "slate" to Color(0xFFB8C7D9),
    "onyx" to Color(0xFF8B7D73),
    "darkGreen" to Color(0xFFA8C3A0),
    "anthracite" to Color(0xFFC8A2C8),
    "taupe" to Color(0xFFB8A394)
)

private val FallbackAccent = Color(0xFFF4B183)

/** Warme Grautöne der Marke, aus denen sich die Flächen der Uhr aufbauen. */
private val SurfaceLow = Color(0xFF16130F)
private val Surface = Color(0xFF211D1A)
private val SurfaceHigh = Color(0xFF3A332B)
private val TextMuted = Color(0xFFD7CCC8)
private val OutlineSoft = Color(0xFF6D6156)

fun accentForTheme(themeName: String): Color = ThemeAccents[themeName] ?: FallbackAccent

/**
 * Farbschema der Uhr. Der Hintergrund bleibt reines Schwarz: Auf dem OLED der
 * Uhr bleiben unbeleuchtete Flächen dunkel, was den Kontrast der Karten erhöht
 * und Strom spart.
 */
private fun planSyncColorScheme(accent: Color) = ColorScheme(
    primary = accent,
    primaryDim = accent.copy(alpha = 0.75f),
    primaryContainer = SurfaceHigh,
    onPrimary = Color(0xFF2B2118),
    onPrimaryContainer = accent,
    secondary = TextMuted,
    secondaryDim = Color(0xFFB3A69E),
    secondaryContainer = Surface,
    onSecondary = Color(0xFF2B2118),
    onSecondaryContainer = TextMuted,
    tertiary = accent,
    tertiaryDim = accent.copy(alpha = 0.75f),
    tertiaryContainer = SurfaceHigh,
    onTertiary = Color(0xFF2B2118),
    onTertiaryContainer = accent,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceHigh,
    onSurface = Color.White,
    onSurfaceVariant = TextMuted,
    outline = OutlineSoft,
    outlineVariant = Color(0xFF4A423C),
    background = Color.Black,
    onBackground = Color.White,
    error = Color(0xFFFFB4AB),
    errorDim = Color(0xFFCF6679),
    errorContainer = Color(0xFF8C1D18),
    onError = Color(0xFF601410),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun PlanSyncTheme(
    themeName: String = "orange",
    content: @Composable () -> Unit
) {
    val colorScheme = remember(themeName) { planSyncColorScheme(accentForTheme(themeName)) }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
