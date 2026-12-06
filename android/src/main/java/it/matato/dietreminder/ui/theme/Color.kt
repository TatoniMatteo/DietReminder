package it.matato.dietreminder.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

fun colorSchemeFromSeed(seed: Color, isDark: Boolean): ColorScheme {
    if (seed == Color(0xFF246A42)) return brandColorScheme(isDark)
    val base = brandColorScheme(isDark)
    val target = if (isDark) Color.White else Color.Black
    val container = Color(ColorUtils.blendARGB(seed.toArgb(), base.surface.toArgb(), 0.84f))
    var primary = Color(ColorUtils.blendARGB(seed.toArgb(), target.toArgb(), if (isDark) 0.55f else 0.16f))
    repeat(50) {
        if (ColorUtils.calculateContrast(primary.toArgb(), base.surface.toArgb()) < 4.5 ||
            ColorUtils.calculateContrast(primary.toArgb(), container.toArgb()) < 4.5) {
            primary = Color(ColorUtils.blendARGB(primary.toArgb(), target.toArgb(), 0.08f))
        }
    }
    return base.copy(
        primary = primary,
        onPrimary = getContrastColor(primary),
        primaryContainer = container,
        onPrimaryContainer = getContrastColor(container),
        secondary = primary,
        onSecondary = getContrastColor(primary),
    )
}

private fun getContrastColor(color: Color): Color =
    if (ColorUtils.calculateContrast(Color.White.toArgb(), color.toArgb()) >=
        ColorUtils.calculateContrast(Color.Black.toArgb(), color.toArgb())) Color.White else Color.Black

/** Shared with web theme.css: neutral surfaces, apple green accents. */
fun brandColorScheme(dark: Boolean): ColorScheme = if (dark) darkColorScheme(
    primary = Color(0xFFA6D99E), onPrimary = Color(0xFF173C1A),
    primaryContainer = Color(0xFF284B2A), onPrimaryContainer = Color(0xFFC9EBC5),
    secondary = Color(0xFF8DD5C5), onSecondary = Color(0xFF20372A),
    secondaryContainer = Color(0xFF2B3D33), onSecondaryContainer = Color(0xFFD5EBDD),
    tertiary = Color(0xFFFFD166), onTertiary = Color(0xFF1F2937),
    error = Color(0xFFFFB4AB), tertiaryContainer = Color(0xFF2B4038),
    background = Color(0xFF111711), onBackground = Color(0xFFE4ECE2),
    surface = Color(0xFF1B231B), onSurface = Color(0xFFE4ECE2),
    surfaceContainerLowest = Color(0xFF111711), surfaceContainerLow = Color(0xFF1B231B),
    surfaceContainer = Color(0xFF1B231B), surfaceContainerHigh = Color(0xFF253025),
    surfaceContainerHighest = Color(0xFF2E392E), surfaceVariant = Color(0xFF253025),
    onSurfaceVariant = Color(0xFFB2C0B1), outline = Color(0xFFB2C0B1), outlineVariant = Color(0xFF39463B),
    surfaceTint = Color.Transparent,
) else lightColorScheme(
    primary = Color(0xFF2E7D32), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEEDB), onPrimaryContainer = Color(0xFF245C28),
    secondary = Color(0xFF00695C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0EDDF), onSecondaryContainer = Color(0xFF20372A),
    tertiary = Color(0xFFFFB300), onTertiary = Color(0xFF1F2937),
    error = Color(0xFFB3261E), tertiaryContainer = Color(0xFFD5EEE3),
    background = Color(0xFFF6F9F4), onBackground = Color(0xFF1F2937),
    surface = Color.White, onSurface = Color(0xFF1F2937),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFEDF2EA),
    surfaceContainerHighest = Color(0xFFE5EDE2), surfaceVariant = Color(0xFFEDF2EA),
    onSurfaceVariant = Color(0xFF526052), outline = Color(0xFF526052), outlineVariant = Color(0xFFDFE5DC),
    surfaceTint = Color.Transparent,
)
