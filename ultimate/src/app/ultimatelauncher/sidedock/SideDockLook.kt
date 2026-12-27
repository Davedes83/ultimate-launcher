package app.ultimatelauncher.sidedock

import android.content.Context
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.R

/** The side of the screen that the dynamic panel comes from. */
enum class SideDockEdge(@param:StringRes val label: Int) {
    LEFT(R.string.side_dock_left),
    RIGHT(R.string.side_dock_right),
}

enum class SideDockShape(@param:StringRes val label: Int) {
    /** It's black or white and grows out of the edge of the screen. See [SideDockNotch]. */
    EDGE(R.string.side_dock_shape_edge),

    /** A little away from the edge, made of glass or of any color. */
    FLOATING(R.string.side_dock_shape_floating),
}

/**
 * What the dynamic panel looks like now.
 *
 * @property isOnWallpaper false if another app is behind it. Then nothing is known about what is there, so hardly
 * anything of it shines through.
 */
class SideDockLook(context: Context, val isOnWallpaper: Boolean) {
    private val s = UltimateSettings.get(context)
    private val isDark = GlassTone.AUTO.isDark(context)

    val isAtEdge = s.sideDockShape.value == SideDockShape.EDGE

    val glass: GlassLook? = s.sideDockGlass.getLook(context)?.takeUnless { isAtEdge }?.let {
        if (isOnWallpaper) it else it.copy(kind = if (it.kind.isPlain) it.kind else GlassKind.FROSTED, transparency = 0f)
    }

    /** The color of the dock without glass, or about the one that the glass has. */
    @ColorInt
    val color: Int = when {
        isAtEdge -> if (isDark) Color.BLACK else Color.WHITE
        glass != null -> glass.over(WallpaperLook.get(context).colors.firstOrNull() ?: Color.GRAY)
        else -> s.sideDockColor.value.getColor(context).takeIf { it != 0 } ?: if (isDark) LauncherColors.floatingBackground(context) else Color.WHITE
    }

    @ColorInt
    val textColor: Int = when {
        glass == null -> listOf(Color.WHITE, DARK_TEXT).maxBy { ColorUtils.calculateContrast(it, ColorUtils.setAlphaComponent(color, 255)) }
        isOnWallpaper -> SymbolColor.findTextColor(context, glass)
        else -> glass.textColor
    }

    val iconSize = s.sideDockIconSize.value
    val columns = s.sideDockColumns.value
    val hasNames = s.sideDockNames.value

    private companion object {
        const val DARK_TEXT = 0xFF17191C.toInt()
    }
}
