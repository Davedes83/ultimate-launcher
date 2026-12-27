package app.ultimatelauncher.theme

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.colors.Palette
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.Utilities

/** The look of the settings, and of everything on the home screen that's made with Compose. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UltimateTheme(isDark: Boolean = isThemeDark(), content: @Composable () -> Unit) {
    val palette = rememberPalette()
    val isBlack by ultimateSettings().pureBlack.asState()
    MaterialExpressiveTheme(
        colorScheme = remember(palette, isDark, isBlack) { palette.toColorScheme(isDark, isBlack) },
        motionScheme = MotionScheme.expressive(),
        shapes = shapes,
        typography = typography,
        content = content,
    )
}

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(22.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)

/** The palette of the launcher, also after it has changed. */
@Composable
fun rememberPalette(): Palette {
    val palettes = Palettes.get(LocalContext.current)
    var palette by remember { mutableStateOf(palettes.current) }
    DisposableEffect(palettes) {
        val listener = Palettes.Listener { palette = palettes.current }
        palettes.addListener(listener)
        // It can have changed before this
        listener.onPaletteChanged()
        onDispose { palettes.removeListener(listener) }
    }
    return palette
}

@Composable
fun isThemeDark(): Boolean {
    val choice by ultimateSettings().launcherTheme.asState()
    return when (choice) {
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
        else -> if (Utilities.ATLEAST_P) isSystemInDarkTheme() else WallpaperLook.get(LocalContext.current).isDark
    }
}

/** Rows in the settings stand out from the background. */
@Composable
fun rowColor() = with(MaterialTheme.colorScheme) { if (isThemeDark()) surfaceContainer else surfaceBright }

/** Lets the activity draw behind the bars of the phone. */
@Composable
fun ComponentActivity.EdgeToEdge() {
    val isDark = isThemeDark()
    val scrim = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f).toArgb()
    LaunchedEffect(isDark, scrim) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark },
            navigationBarStyle = if (isDark) SystemBarStyle.dark(scrim) else SystemBarStyle.light(scrim, scrim),
        )
    }
}
