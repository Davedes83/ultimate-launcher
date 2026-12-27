package app.ultimatelauncher.themes

import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.dock.DockStyle
import app.ultimatelauncher.dock.search.SearchBarStyle
import app.ultimatelauncher.glance.GlancePosition
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.icons.IconShape
import app.ultimatelauncher.pageeffects.PageEffect
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/** How a home screen is set up around the dock. They take turns, so that random themes don't all look alike. */
enum class SetupIdea(@param:StringRes val label: Int) {
    // Nothing behind the icons of the dock

    /** Everything that floats is made of the same glass. */
    GLASS_PIECES(R.string.setup_glass_pieces),

    /** Widgets, folders and the search bar have plain colors. */
    PLAIN_PIECES(R.string.setup_plain_pieces),

    /** The search bar is only a line, and the widgets are almost invisible. */
    OUTLINES(R.string.setup_outlines),

    /** Large icons without names, and folders without a background. */
    BARE(R.string.setup_bare),

    /** Widgets, folders and the search bar have the colors of the theme next to each other. */
    COLORFUL_PIECES(R.string.setup_colorful_pieces),

    // Something behind them

    SHELF(R.string.dock_style_shelf),
    PANEL(R.string.setup_panel),

    /** One color from the icons down to the edge of the screen. */
    TRAY(R.string.setup_tray),

    /** The colors of the theme. The other gradients are the same in the light and in the dark mode. */
    GRADIENT(R.string.setup_gradient),

    /** They are behind everything, also behind the dock. */
    COLORFUL(R.string.setup_colorful),
    ;

    val hasDock get() = this in listOf(SHELF, PANEL, TRAY, GRADIENT, COLORFUL)
}

/**
 * What a theme shows besides its glass and colors.
 *
 * @property roundness of the search bar, from 0 to 1.
 * @property lineColor and [lineColorAtNight] are for [SetupIdea.OUTLINES].
 * @property folderShape null if folders have the shape of the icons.
 */
data class Setup(
    val idea: SetupIdea,
    val roundness: Float = 1f,
    @param:ColorInt val lineColor: Int = 0,
    @param:ColorInt val lineColorAtNight: Int = 0,
    val folderShape: IconShape? = null,
    val pages: PageEffect = PageEffect.SLIDE,
    val glance: GlancePosition = GlancePosition.START,
    val glanceStyle: GlanceStyle = GlanceStyle.TWO_LINES,
) {
    /** Changes what [same] has made alike. */
    fun addTo(look: Look.Builder, s: UltimateSettings, same: SameLook) = with(look) {
        s.homePageEffect to pages
        s.smartspacePosition to glance
        s.glanceStyle to glanceStyle
        s.hotseatQsbCornerRadius to roundness
        if (folderShape != null) s.folderShape to folderShape
        s.sameLook to (idea == SetupIdea.PANEL || idea == SetupIdea.TRAY || idea == SetupIdea.COLORFUL)
        s.hotseatBG to idea.hasDock
        when (idea) {
            SetupIdea.PANEL, SetupIdea.TRAY, SetupIdea.COLORFUL -> Unit

            SetupIdea.GLASS_PIECES, SetupIdea.COLORFUL_PIECES -> searchBar(s, same.kind, same.transparency)

            SetupIdea.PLAIN_PIECES -> {
                s.dockSearchStyle to SearchBarStyle.COLOR
                s.widgetGlass.kind to GlassKind.COLOR
                s.widgetGlass.transparency to 0
                s.folderGlass.kind to GlassKind.NONE
            }

            SetupIdea.OUTLINES -> {
                searchBar(s, GlassKind.CLEAR, ALMOST_CLEAR)
                s.hotseatQsbStrokeWidth to LINE
                s.strokeColorStyle to ColorSource.Own(lineColor, lineColorAtNight)
                s.widgetGlass.kind to GlassKind.CLEAR
                s.widgetGlass.transparency to ALMOST_CLEAR
                s.folderGlass.kind to GlassKind.CLEAR
            }

            SetupIdea.BARE -> {
                searchBar(s, same.kind, same.transparency)
                s.widgetGlass.kind to GlassKind.NONE
                s.folderGlass.kind to GlassKind.NONE
                s.folderPreviewBackgroundOpacity to 0f
            }

            SetupIdea.SHELF -> {
                s.dockStyle to DockStyle.SHELF
                searchBar(s, same.kind, same.transparency)
            }

            SetupIdea.GRADIENT -> {
                s.dockStyle to DockStyle.THEME
                s.dockSearchStyle to SearchBarStyle.CLEAR
                s.dockSearchGlass.transparency to CLEAR_ON_COLOR
            }
        }
    }

    private fun Look.Builder.searchBar(s: UltimateSettings, kind: GlassKind, transparency: Int) {
        s.dockSearchStyle to (SearchBarStyle.entries.firstOrNull { it.glass == kind } ?: SearchBarStyle.COLOR)
        s.dockSearchGlass.transparency to transparency
    }

    private companion object {
        /** In percent. */
        const val ALMOST_CLEAR = 95
        const val CLEAR_ON_COLOR = 60

        /** In pixels, as the setting has it. */
        const val LINE = 5f
    }
}
