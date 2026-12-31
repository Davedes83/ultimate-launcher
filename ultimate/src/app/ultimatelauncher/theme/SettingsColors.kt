package app.ultimatelauncher.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import app.ultimatelauncher.colors.Family
import app.ultimatelauncher.colors.Family.NEUTRAL
import app.ultimatelauncher.colors.Family.NEUTRAL_VARIANT
import app.ultimatelauncher.colors.Family.PRIMARY
import app.ultimatelauncher.colors.Family.SECONDARY
import app.ultimatelauncher.colors.Family.TERTIARY
import app.ultimatelauncher.colors.Palette

/** The colors of the settings and of the sheets on the home screen. */
internal fun Palette.toColorScheme(isDark: Boolean, isBlack: Boolean): ColorScheme = when {
    !isDark -> toLightScheme()
    isBlack -> toDarkScheme().toBlack(this)
    else -> toDarkScheme()
}.withBlackAndWhite(this, isDark)

private fun Palette.toLightScheme() = lightColorScheme(
    primary = color(PRIMARY, 600),
    onPrimary = color(PRIMARY, 0),
    primaryContainer = color(PRIMARY, 100),
    onPrimaryContainer = color(PRIMARY, 900),
    inversePrimary = color(PRIMARY, 200),
    secondary = color(SECONDARY, 600),
    onSecondary = color(SECONDARY, 0),
    secondaryContainer = color(SECONDARY, 100),
    onSecondaryContainer = color(SECONDARY, 900),
    tertiary = color(TERTIARY, 600),
    onTertiary = color(TERTIARY, 0),
    tertiaryContainer = color(TERTIARY, 100),
    onTertiaryContainer = color(TERTIARY, 900),
    background = tone(94f),
    onBackground = color(NEUTRAL_VARIANT, 900),
    surface = tone(94f),
    onSurface = color(NEUTRAL_VARIANT, 900),
    surfaceVariant = color(NEUTRAL_VARIANT, 100),
    onSurfaceVariant = color(NEUTRAL_VARIANT, 700),
    inverseSurface = color(NEUTRAL, 800),
    inverseOnSurface = color(NEUTRAL, 50),
    outline = color(NEUTRAL_VARIANT, 500),
    outlineVariant = color(NEUTRAL_VARIANT, 200),
    scrim = Color.Black,
    surfaceBright = tone(98f),
    surfaceDim = tone(87f),
    surfaceContainerHighest = color(NEUTRAL, 100),
    surfaceContainerHigh = tone(92f),
    surfaceContainer = tone(98f),
    surfaceContainerLow = tone(96f),
    surfaceContainerLowest = Color.White,
    surfaceTint = color(PRIMARY, 600),
)

private fun Palette.toDarkScheme() = darkColorScheme(
    primary = color(PRIMARY, 200),
    onPrimary = color(PRIMARY, 800),
    primaryContainer = color(PRIMARY, 700),
    onPrimaryContainer = color(PRIMARY, 100),
    inversePrimary = color(PRIMARY, 600),
    secondary = color(SECONDARY, 200),
    onSecondary = color(SECONDARY, 800),
    secondaryContainer = color(SECONDARY, 700),
    onSecondaryContainer = color(SECONDARY, 100),
    tertiary = color(TERTIARY, 200),
    onTertiary = color(TERTIARY, 800),
    tertiaryContainer = color(TERTIARY, 700),
    onTertiaryContainer = color(TERTIARY, 100),
    background = tone(6f),
    onBackground = color(NEUTRAL, 100),
    surface = tone(6f),
    onSurface = color(NEUTRAL, 100),
    surfaceVariant = color(NEUTRAL_VARIANT, 700),
    onSurfaceVariant = color(NEUTRAL_VARIANT, 200),
    inverseSurface = color(NEUTRAL, 100),
    inverseOnSurface = color(NEUTRAL, 800),
    outline = color(NEUTRAL_VARIANT, 400),
    outlineVariant = color(NEUTRAL_VARIANT, 700),
    scrim = Color.Black,
    surfaceBright = tone(24f),
    surfaceDim = tone(6f),
    surfaceContainerHighest = tone(22f),
    surfaceContainerHigh = tone(17f),
    surfaceContainer = tone(12f),
    surfaceContainerLow = color(NEUTRAL_VARIANT, 900),
    surfaceContainerLowest = tone(4f),
    surfaceTint = color(PRIMARY, 200),
)

private fun ColorScheme.toBlack(palette: Palette) = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = palette.tone(6f),
    surfaceContainer = palette.tone(9f),
    surfaceContainerHigh = palette.tone(14f),
    surfaceContainerHighest = palette.tone(19f),
)

/** Only changes something if the [palette] is black and white. */
private fun ColorScheme.withBlackAndWhite(palette: Palette, isDark: Boolean): ColorScheme {
    val main = Color(palette.blackOrWhite(isDark) ?: return this)
    val onMain = Color(palette.blackOrWhite(!isDark) ?: return this)
    return copy(
        primary = main,
        onPrimary = onMain,
        onPrimaryContainer = main,
        inversePrimary = onMain,
        secondary = main,
        onSecondary = onMain,
        onSecondaryContainer = main,
        tertiary = main,
        onTertiary = onMain,
        onTertiaryContainer = main,
    )
}

private fun Palette.color(family: Family, shade: Int) = Color(this[family, shade])

private fun Palette.tone(lightness: Float) = Color(getTone(NEUTRAL, lightness))
