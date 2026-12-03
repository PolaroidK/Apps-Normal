package de.solvex.plansync.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Complete, opaque palettes: dialogs and default Material controls share the same roles. */
fun planSyncColorScheme(seed: Color, dark: Boolean): ColorScheme {
    // Interpolate surface channels in sRGB; perceptual interpolation towards black
    // would collapse these subtle dark layers to almost identical black pixels.
    fun light(amount: Float) = Color(
        seed.red + (1f - seed.red) * amount,
        seed.green + (1f - seed.green) * amount,
        seed.blue + (1f - seed.blue) * amount,
    )
    fun shade(amount: Float) = Color(seed.red * (1f - amount), seed.green * (1f - amount), seed.blue * (1f - amount))
    val background = if (dark) shade(.90f) else light(.92f)
    val surface = if (dark) shade(.85f) else light(.96f)
    val variant = if (dark) shade(.68f) else light(.72f)
    val text = if (dark) light(.93f) else shade(.84f)
    val muted = readableShiftColor(if (dark) light(.55f) else shade(.48f), variant)
    val container = if (dark) shade(.57f) else light(.58f)
    // Accent text also appears inside tinted cards, not only on the base surface.
    val primary = readableShiftColor(if (dark) light(.28f) else seed, container)
    val secondaryContainer = if (dark) shade(.70f) else light(.76f)
    val secondary = readableShiftColor(lerp(seed, text, .35f), surface)
    val fixed = light(.55f)
    val fixedText = readableShiftColor(shade(.75f), seed)
    val error = if (dark) Color(0xFFFFB4AB) else Color(0xFF9D2927)
    val errorContainer = if (dark) Color(0xFF5C1918) else Color(0xFFFFDAD6)
    return ColorScheme(
        primary = primary,
        onPrimary = readableShiftColor(if (dark) shade(.90f) else Color.White, primary),
        primaryContainer = container,
        onPrimaryContainer = readableShiftColor(text, container),
        inversePrimary = if (dark) readableShiftColor(seed, Color.White) else light(.28f),
        secondary = secondary,
        onSecondary = readableShiftColor(background, secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = readableShiftColor(text, secondaryContainer),
        tertiary = primary,
        onTertiary = readableShiftColor(background, primary),
        tertiaryContainer = container,
        onTertiaryContainer = readableShiftColor(text, container),
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = variant,
        onSurfaceVariant = muted,
        surfaceTint = primary,
        inverseSurface = if (dark) light(.92f) else shade(.85f),
        inverseOnSurface = if (dark) shade(.84f) else light(.93f),
        error = error,
        onError = readableShiftColor(background, error),
        errorContainer = errorContainer,
        onErrorContainer = readableShiftColor(error, errorContainer),
        outline = readableShiftColor(if (dark) light(.35f) else shade(.36f), surface),
        outlineVariant = if (dark) shade(.48f) else light(.38f),
        scrim = Color.Black,
        surfaceBright = if (dark) shade(.64f) else light(.99f),
        surfaceDim = if (dark) background else light(.78f),
        surfaceContainer = if (dark) shade(.80f) else light(.88f),
        surfaceContainerHigh = if (dark) shade(.74f) else light(.82f),
        surfaceContainerHighest = variant,
        surfaceContainerLow = if (dark) shade(.86f) else light(.94f),
        surfaceContainerLowest = if (dark) shade(.94f) else Color.White,
        primaryFixed = fixed,
        primaryFixedDim = seed,
        onPrimaryFixed = fixedText,
        onPrimaryFixedVariant = fixedText,
        secondaryFixed = fixed,
        secondaryFixedDim = seed,
        onSecondaryFixed = fixedText,
        onSecondaryFixedVariant = fixedText,
        tertiaryFixed = fixed,
        tertiaryFixedDim = seed,
        onTertiaryFixed = fixedText,
        onTertiaryFixedVariant = fixedText,
    )
}
