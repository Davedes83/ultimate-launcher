package app.ultimatelauncher.wallpaper

import android.content.Context
import app.ultimatelauncher.colors.WallpaperTextColor
import app.ultimatelauncher.dock.search.dockGlassKind
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.settings.UltimateSettings

/**
 * Whether the texts and symbols on the home screen are dark or light. It's one answer for the names on all pages, At a
 * Glance, the glass of widgets and of the dock, the dots and the status bar, so they always look the same.
 */
object HomeTone {

    /** The user can also choose it. Otherwise it's what is easy to read in most places. */
    @JvmStatic
    fun hasDarkText(context: Context): Boolean = when (UltimateSettings.get(context).workspaceTextColor.value) {
        WallpaperTextColor.LIGHT -> false

        WallpaperTextColor.DARK -> true

        WallpaperTextColor.AUTO -> with(WallpaperLook.get(context)) {
            map?.needsDarkText(WallpaperDim.getColor(context), findGlass(context)) ?: needsDarkText
        }
    }

    private fun findGlass(context: Context): List<GlassLook> = with(UltimateSettings.get(context)) {
        listOfNotNull(dockGlassKind?.let { dockGlass.getLook(context, it) }, widgetGlass.getLook(context))
    }
}
