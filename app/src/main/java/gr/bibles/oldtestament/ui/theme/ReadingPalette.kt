package gr.bibles.oldtestament.ui.theme

import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import gr.bibles.oldtestament.data.AccentOption
import gr.bibles.oldtestament.data.ReadingTheme

@Immutable
data class ReadingPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val ink: Color,
    val secondaryInk: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color,
    val highlightSurface: Color,
    val isDark: Boolean
)

val PaperPalette = ReadingPalette(
    background = Color(0xFFFAF7F2),
    surface = Color(0xFFF2ECE1),
    surfaceElevated = Color(0xFFFFFFFF),
    ink = Color(0xFF1F1D1A),
    secondaryInk = Color(0xFF6B655C),
    divider = Color(0xFFE5DDD0),
    accent = Color(0xFF8C2D2D),
    onAccent = Color(0xFFFFFFFF),
    highlightSurface = Color(0xFFF3E3DE),
    isDark = false
)

val SepiaPalette = ReadingPalette(
    background = Color(0xFFF4ECD8),
    surface = Color(0xFFE9DFC6),
    surfaceElevated = Color(0xFFF9F3E4),
    ink = Color(0xFF2C241B),
    secondaryInk = Color(0xFF736452),
    divider = Color(0xFFDDD0B3),
    accent = Color(0xFF7D3520),
    onAccent = Color(0xFFFFFFFF),
    highlightSurface = Color(0xFFE8D2C3),
    isDark = false
)

val NightPalette = ReadingPalette(
    background = Color(0xFF161618),
    surface = Color(0xFF202024),
    surfaceElevated = Color(0xFF28282E),
    ink = Color(0xFFE6E2DA),
    secondaryInk = Color(0xFF9A948A),
    divider = Color(0xFF2E2E35),
    accent = Color(0xFFD98272),
    onAccent = Color(0xFF161618),
    highlightSurface = Color(0xFF332524),
    isDark = true
)

val AmoledPalette = ReadingPalette(
    background = Color(0xFF000000),
    surface = Color(0xFF111113),
    surfaceElevated = Color(0xFF1A1A1E),
    ink = Color(0xFFDEDAD2),
    secondaryInk = Color(0xFF8E8980),
    divider = Color(0xFF222228),
    accent = Color(0xFFD98272),
    onAccent = Color(0xFF000000),
    highlightSurface = Color(0xFF2A1D1C),
    isDark = true
)

fun ReadingTheme.toPalette(): ReadingPalette = when (this) {
    ReadingTheme.PAPER -> PaperPalette
    ReadingTheme.SEPIA -> SepiaPalette
    ReadingTheme.NIGHT -> NightPalette
    ReadingTheme.AMOLED -> AmoledPalette
}

@Composable
fun resolveReadingPalette(
    readingTheme: ReadingTheme,
    accentOption: AccentOption
): ReadingPalette {
    val base = readingTheme.toPalette()
    if (accentOption == AccentOption.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        val dyn = if (base.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        val accent = dyn.primary
        val onAccent = dyn.onPrimary
        val highlight = accent.copy(alpha = if (base.isDark) 0.22f else 0.14f)
            .compositeOver(base.surfaceElevated)
        return base.copy(
            accent = accent,
            onAccent = onAccent,
            highlightSurface = highlight
        )
    }

    if (accentOption == AccentOption.BURGUNDY || accentOption == AccentOption.DYNAMIC) {
        return base
    }

    val accent = Color(if (base.isDark) accentOption.darkHex else accentOption.lightHex)
    val onAccent = if (base.isDark) Color(0xFF141416) else Color.White
    val highlight = accent.copy(alpha = if (base.isDark) 0.22f else 0.13f)
        .compositeOver(base.surfaceElevated)
    return base.copy(
        accent = accent,
        onAccent = onAccent,
        highlightSurface = highlight
    )
}

@Composable
fun previewAccentColor(option: AccentOption, isDark: Boolean): Color {
    if (option == AccentOption.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        return if (isDark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
    }
    return Color(if (isDark) option.darkHex else option.lightHex)
}

val LocalReadingPalette = staticCompositionLocalOf { PaperPalette }
