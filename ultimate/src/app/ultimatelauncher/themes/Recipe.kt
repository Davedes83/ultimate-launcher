package app.ultimatelauncher.themes

import androidx.annotation.ColorInt
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.PaletteStyle
import app.ultimatelauncher.dock.search.SearchBarStyle
import app.ultimatelauncher.folder.FolderIconStyle
import app.ultimatelauncher.folder.OpenFolderStyle
import app.ultimatelauncher.fonts.FlexFont
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.icons.IconShape
import app.ultimatelauncher.popup.MenuStyle
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.UltimateSettings
import kotlin.math.roundToInt

/** What a theme of the launcher itself is made of. Everything else is as after the installation. */
data class Recipe(
    /** Null for the wallpaper that is already there. */
    val art: ArtPair?,
    @param:ColorInt val accent: Int,
    val same: SameLook,
    val shape: IconShape,
    val style: PaletteStyle = PaletteStyle.BALANCED,
    /** Only in the dark mode. */
    val isBlack: Boolean = false,
    val icons: IconColors = IconColors.THEMED,
    val hasNames: Boolean = true,
    val menu: MenuStyle = MenuStyle.CARDS,
    val folder: FolderIconStyle = FolderIconStyle.GRID,
    val openFolder: OpenFolderStyle = OpenFolderStyle.GRID,
    val font: FlexFont = FlexFont(),
    val iconSize: Float = 1f,
    /** Null if everything around the dock follows [same]. */
    val setup: Setup? = null,
    /** Null for the one that the user has chosen. A [setup] has its own. */
    val glance: GlanceStyle? = null,
) {
    enum class IconColors {
        /** The icons as their apps made them. */
        OWN,

        /** In the colors of the theme. */
        THEMED,

        /** Only a symbol, without a background. */
        SYMBOLS,
    }

    fun toLook(s: UltimateSettings) = Look.build {
        // Light or dark like the phone
        s.launcherTheme to ThemeChoice.SYSTEM
        s.themeWallpapers to art
        s.pureBlack to isBlack
        s.accentColor to ColorSource.Own(accent)
        s.colorStyle to style
        s.workProfileTabBackgroundColor to ColorSource.Automatic
        s.iconShape to shape
        // A folder with an outline full of corners has no room for its apps
        if (shape.corners != null) s.folderShape to shape
        s.themedIcons to (icons != IconColors.OWN)
        s.drawerThemedIcons to (icons != IconColors.OWN)
        // An icon in its own colors would stand out
        s.forceIconMonochrome to (icons != IconColors.OWN)
        s.transparentIconBackground to (icons == IconColors.SYMBOLS)
        s.showIconLabelsOnHomeScreen to hasNames
        s.homeIconSizeFactor to iconSize
        s.folderIconStyle to folder
        s.openFolderStyle to openFolder
        s.iconMenuStyle to menu
        s.homeMenuStyle to menu
        s.mainFont to font
        s.hasSeveralFonts to false
        s.sameLook to true
        s.everywhereGlass.kind to same.kind
        s.everywhereGlass.tone to same.tone
        s.everywhereGlass.transparency to same.transparency
        s.everywhereColor to same.color
        s.dockSearchStyle to SearchBarStyle.DOCK
        s.roundedWidgets to true
        if (same.corners != null) s.widgetCorners to same.corners.roundToInt()
        // A round search bar doesn't fit into a dock with sharp corners
        if ((same.corners ?: ROUND) < ROUND) s.hotseatQsbCornerRadius to 0.2f
        same.addTo(this, s)
        if (glance != null) s.glanceStyle to glance
        setup?.addTo(this, s, same)
    }

    fun toTheme(id: String, name: String, s: UltimateSettings) = Theme(id, name, toLook(s), art?.let { ThemeWallpaper.Art(it.light) })

    private companion object {
        const val ROUND = 16f
    }
}
