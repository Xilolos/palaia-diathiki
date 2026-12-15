package gr.bibles.oldtestament.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import gr.bibles.oldtestament.data.AccentOption
import gr.bibles.oldtestament.data.ReadingTheme

@Composable
fun OldTestamentTheme(
    readingTheme: ReadingTheme = ReadingTheme.PAPER,
    accentOption: AccentOption = AccentOption.DYNAMIC,
    content: @Composable () -> Unit
) {
    val palette = resolveReadingPalette(readingTheme, accentOption)

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.highlightSurface,
            onPrimaryContainer = palette.ink,
            secondary = palette.secondaryInk,
            secondaryContainer = palette.highlightSurface,
            onSecondaryContainer = palette.ink,
            tertiary = palette.accent,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.background,
            onSurface = palette.ink,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.secondaryInk,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceElevated,
            surfaceContainerHighest = palette.surfaceElevated,
            outline = palette.divider,
            outlineVariant = palette.divider
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.highlightSurface,
            onPrimaryContainer = palette.ink,
            secondary = palette.secondaryInk,
            secondaryContainer = palette.highlightSurface,
            onSecondaryContainer = palette.ink,
            tertiary = palette.accent,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.background,
            onSurface = palette.ink,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.secondaryInk,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surfaceElevated,
            surfaceContainerHighest = palette.surfaceElevated,
            outline = palette.divider,
            outlineVariant = palette.divider
        )
    }

    CompositionLocalProvider(LocalReadingPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
