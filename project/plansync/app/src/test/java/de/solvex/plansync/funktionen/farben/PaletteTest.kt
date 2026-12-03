package de.solvex.plansync.funktionen.farben

import de.solvex.plansync.ui.theme.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private val seeds = listOf(ThemeCyan, ThemeOrange, ThemeSlate, ThemeOnyx, ThemeDarkGreen, ThemeAnthracite, ThemeTaupe)

    @Test fun allPalettesHaveReadableTextAndOpaqueSurfaces() {
        for (seed in seeds) for (dark in listOf(false, true)) {
            val c = planSyncColorScheme(seed, dark)
            val pairs = listOf(
                c.onPrimary to c.primary, c.onPrimaryContainer to c.primaryContainer,
                c.onSecondary to c.secondary, c.onSecondaryContainer to c.secondaryContainer,
                c.onTertiary to c.tertiary, c.onTertiaryContainer to c.tertiaryContainer,
                c.onError to c.error, c.onErrorContainer to c.errorContainer,
                c.onBackground to c.background, c.inverseOnSurface to c.inverseSurface,
                c.onSurfaceVariant to c.surfaceVariant,
                c.onPrimaryFixed to c.primaryFixedDim,
                c.primary to c.surface, c.primary to c.background,
                c.primary to c.primaryContainer, c.primary to c.surfaceVariant,
            ) + listOf(c.surface, c.surfaceDim, c.surfaceBright, c.surfaceContainer,
                c.surfaceContainerLow, c.surfaceContainerLowest, c.surfaceContainerHigh,
                c.surfaceContainerHighest).map { c.onSurface to it }
            for ((foreground, background) in pairs) {
                val a = foreground.luminance()
                val b = background.luminance()
                val ratio = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
                assertTrue("$seed dark=$dark: $foreground on $background contrast=$ratio", ratio >= 4.5f)
                assertEquals(1f, background.alpha, 0f)
            }
        }
    }

    @Test fun everyVariantChangesTheWholePalette() {
        for (dark in listOf(false, true)) {
            val palettes = seeds.map { planSyncColorScheme(it, dark) }
            for (role in listOf<(androidx.compose.material3.ColorScheme) -> Color>(
                { it.background }, { it.surface }, { it.primary }, { it.primaryContainer },
                { it.secondaryContainer }, { it.outlineVariant }, { it.surfaceContainerHigh }
            )) assertEquals("dark=$dark colors=${palettes.map(role)}", 7, palettes.map(role).distinct().size)
        }
    }
}
