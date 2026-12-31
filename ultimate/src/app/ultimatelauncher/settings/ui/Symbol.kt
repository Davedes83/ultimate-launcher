package app.ultimatelauncher.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.ultimatelauncher.colors.Family
import app.ultimatelauncher.theme.isThemeDark
import app.ultimatelauncher.theme.rememberPalette
import com.androidinternal.graphics.cam.Cam

/** What stands for one part of the launcher in the settings. The [hue] is from 0 to 360. */
class Symbol(val icon: ImageVector, val hue: Float) {

    /** The two ends of a gradient. A launcher without colors gets none here either. */
    @Composable
    internal fun colors(): Pair<Color, Color> {
        val palette = rememberPalette()
        val isDark = isThemeDark()
        return remember(palette, isDark, hue) {
            palette.blackOrWhite(isDark)?.let { return@remember Color(it) to Color(it) }
            val isGray = Cam.fromInt(palette[Family.PRIMARY, 500]).chroma < GRAY
            val chroma = if (isGray) 0f else CHROMA
            // White is readable on both. Only a badge that is white itself needs black, see Badge
            Color(Cam.getInt(hue, chroma, if (isDark) 52f else 56f)) to Color(Cam.getInt((hue + 22) % 360, chroma, if (isDark) 38f else 42f))
        }
    }

    private companion object {
        const val CHROMA = 56f
        const val GRAY = 6f
    }
}
