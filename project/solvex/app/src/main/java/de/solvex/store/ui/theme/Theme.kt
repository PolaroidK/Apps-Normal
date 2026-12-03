package de.solvex.store.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFD7BBB2),
    onPrimary = Color(0xFF3D2C26),
    primaryContainer = Color(0xFF55423B),
    onPrimaryContainer = Color(0xFFECE0DB),
    secondary = Color(0xFFD7BBB2),
    onSecondary = Color(0xFF3D2C26),
    secondaryContainer = Color(0xFF55423B),
    onSecondaryContainer = Color(0xFFECE0DB),
    tertiary = Color(0xFFD7BBB2),
    onTertiary = Color(0xFF3D2C26),
    tertiaryContainer = Color(0xFF55423B),
    onTertiaryContainer = Color(0xFFECE0DB),
    surfaceTint = Color(0xFFD7BBB2),
    inversePrimary = Primary,
    outlineVariant = Color(0xFF41464D),
    surfaceContainerLowest = Color(0xFF0D1014),
    surfaceContainerLow = Color(0xFF171B20),
    surfaceContainer = SolveXDarkSurface,
    surfaceContainerHigh = SolveXDarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF30363D),
    background = SolveXDark,
    onBackground = Color(0xFFE5E7EA),
    surface = SolveXDarkSurface,
    onSurface = Color(0xFFE5E7EA),
    surfaceVariant = SolveXDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFBDC2C9),
    outline = Color(0xFF8B9199),
    error = Color(0xFFE0B1AC),
    errorContainer = Color(0xFF643C39),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    tertiaryContainer = TertiaryContainer,
    onTertiaryContainer = OnTertiaryContainer,
    surfaceTint = Primary,
    inversePrimary = Color(0xFFD7BBB2),
    outlineVariant = Color(0xFFD4D8DD),
    surfaceContainerLowest = Surface,
    surfaceContainerLow = Color(0xFFF2F3F5),
    surfaceContainer = Color(0xFFEDEFF2),
    surfaceContainerHigh = SurfaceVariant,
    surfaceContainerHighest = Color(0xFFE0E3E7),
    background = Background,
    onBackground = OnBackground,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = OnSurfaceVariant,
    outline = Outline,
    error = Error,
    onError = OnError,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

@Composable
fun SolvexTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.navigationBarColor = Color.Transparent.toArgb()
            window.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
