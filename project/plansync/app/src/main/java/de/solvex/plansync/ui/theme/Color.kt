package de.solvex.plansync.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import de.solvex.plansync.data.ShiftType

val PS_CyanAccent = Color(0xFFA7C7E7)
val PS_BlueSecondary = Color(0xFFB8C7D9)
val PS_DarkNavy = Color(0xFF2F2924)
val PS_LightGreyBg = Color(0xFFFBF6EE)
val PS_White = Color(0xFFFFFDF8)
val PS_TextMain = Color(0xFF3A332B)
val PS_TextSecondary = Color(0xFF7A6F64)
val PS_SurfaceVariant = Color(0xFFF1E7DA)
val PS_OutlineSoft = Color(0xFFDED2C3)

val ThemeCyan = Color(0xFFA7C7E7)
val ThemeEmerald = Color(0xFFA8C3A0)
val ThemeOrange = Color(0xFFF4B183)
val ThemeSlate = Color(0xFF7895AA)
val ThemeOnyx = Color(0xFF85888F)
val ThemeDarkGreen = Color(0xFFA8C3A0)
val ThemeAnthracite = Color(0xFFC8A2C8)
val ThemeTaupe = Color(0xFFCBB18B)

// Für Kennzeichnungen, die eine Schichtart benennen, ohne eine Schicht zu sein
// (etwa der Notdienst-Chip an einer regulären Schicht).
val ColorEmergency = Color(ShiftType.EMERGENCY.colorArgb)
val ColorDispo = Color(ShiftType.DISPO.colorArgb)

/**
 * Kennfarbe einer Schichtart. Die Werte stehen in [ShiftType] im geteilten
 * `core/model`, damit Handy und Uhr dieselbe Schicht nie unterschiedlich
 * einfärben.
 */
@Composable
fun getShiftColor(type: ShiftType): Color = Color(type.colorArgb)

/** Preserve the shift hue while providing at least 5:1 text contrast on its actual surface. */
fun readableShiftColor(color: Color, background: Color): Color {
    fun contrast(candidate: Color): Float {
        val a = candidate.luminance()
        val b = background.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }
    if (contrast(color) >= 5f) return color
    val target = if (contrast(Color.Black) > contrast(Color.White)) Color.Black else Color.White
    var low = 0f
    var high = 1f
    repeat(16) {
        val middle = (low + high) / 2f
        if (contrast(lerp(color, target, middle)) >= 5f) high = middle else low = middle
    }
    return lerp(color, target, high)
}
