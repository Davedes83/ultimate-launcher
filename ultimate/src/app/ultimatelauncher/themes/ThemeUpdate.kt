package app.ultimatelauncher.themes

import android.content.Context
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.OwnWallpaper

/** Until version 0.17.0, a theme was always light or always dark. The one that's in use gets both once. */
object ThemeUpdate {

    suspend fun run(context: Context) {
        val s = UltimateSettings.get(context)
        if (s.hasThemesWithModes.value) return
        s.hasThemesWithModes.set(true)
        val saved = SavedThemes.get(context)
        val isUnchanged = saved.isLastThemeInUse()
        val recipe = ReadyThemes.find(s.accentColor.value)
        if (recipe != null && s.launcherTheme.value != ThemeChoice.SYSTEM) addMode(context, s, recipe)
        if ((recipe != null || isUnchanged) && (s.themedIcons.value || s.drawerThemedIcons.value)) s.forceIconMonochrome.set(true)
        if (isUnchanged) saved.rememberNext()
    }

    private fun addMode(context: Context, s: UltimateSettings, recipe: Recipe) {
        val art = recipe.art
        if (art != null && OwnWallpaper.find(context) != null && OwnWallpaper.findName(context) == null) {
            OwnWallpaper.setName(context, ThemeWallpapers.nameOf(art[s.launcherTheme.value == ThemeChoice.DARK]))
            s.themeWallpapers.set(art)
        }
        val color = recipe.same.color
        if (color is ColorSource.Own) (s.colors + s.everywhereColor).distinct().filter { it.value == ColorSource.Own(color.color) }.forEach { it.set(color) }
        s.launcherTheme.set(ThemeChoice.SYSTEM)
    }
}
