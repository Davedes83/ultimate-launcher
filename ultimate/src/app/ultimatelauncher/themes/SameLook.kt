package app.ultimatelauncher.themes

import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.dock.DockStyle
import app.ultimatelauncher.dock.search.SearchBarStyle
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.glass.GlassTint
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.settings.UltimateSettings
import kotlin.math.roundToInt

/**
 * One glass or color for everything on the home screen. While it's on, the settings of the single places don't offer
 * a look of their own.
 *
 * @property transparency in percent.
 * @property color only for [GlassKind.COLOR].
 * @property corners of the dock in dp, or null to leave them as they are.
 */
data class SameLook(val kind: GlassKind, val transparency: Int, val tone: GlassTone = GlassTone.AUTO, val color: ColorSource = ColorSource.Automatic, val corners: Float? = null) {

    /** Adds it for each place that has settings of its own. */
    fun addTo(look: Look.Builder, s: UltimateSettings) = with(look) {
        val isColor = kind == GlassKind.COLOR
        fun set(glass: GlassTint) {
            glass.tone to tone
            glass.transparency to transparency
        }
        set(s.widgetGlass)
        s.widgetGlass.kind to kind
        listOf(s.folderGlass, s.sideDockGlass, s.drawerGlass, s.menuGlass).forEach {
            set(it)
            // They already have a color without glass
            it.kind to if (isColor) GlassKind.NONE else kind
        }
        s.hotseatBG to true
        set(s.dockGlass)
        s.dockStyle to if (kind == GlassKind.THEME) DockStyle.THEME else DockStyle.entries.firstOrNull { it.glass == kind } ?: DockStyle.COLOR
        if (corners != null) s.hotseatBackgroundCornerRadius to corners
        val opacity = 1 - transparency / 100f
        if (kind.isPlain) s.hotseatBGAlpha to (opacity * 100).roundToInt().coerceIn(5, 100)
        if (isColor) {
            listOf(s.widgetColor, s.folderColor, s.hotseatBackgroundColor, s.sideDockColor, s.appDrawerBackgroundColor, s.menuColor).forEach { it to color }
            listOf(s.folderPreviewBackgroundOpacity, s.folderBackgroundOpacity).forEach { it to opacity }
            // The names of apps have to be readable on it
            s.drawerOpacity to opacity.coerceAtLeast(0.6f)
        }
    }

    companion object {

        /** Everything that it can change. */
        private fun places(s: UltimateSettings) = with(s) {
            val glass = listOf(widgetGlass, folderGlass, dockGlass, sideDockGlass, drawerGlass, menuGlass)
            val colors = listOf(widgetColor, folderColor, hotseatBackgroundColor, sideDockColor, appDrawerBackgroundColor, menuColor)
            val opacity = listOf(folderPreviewBackgroundOpacity, folderBackgroundOpacity, hotseatBGAlpha, drawerOpacity)
            glass.flatMap { it.settings } + colors + opacity + listOf(hotseatBG, dockStyle, hotseatBackgroundCornerRadius, dockSearchStyle)
        }

        fun turnOn(s: UltimateSettings) {
            if (s.sameLook.value) return
            s.lookBefore.set(Look.of(places(s)).toText())
            // Until the user chooses something else, everything becomes like the widgets
            if (!s.everywhereGlass.kind.isSet && s.widgetGlass.isOn) {
                s.everywhereGlass.copyFrom(s.widgetGlass)
                s.everywhereGlass.kind.set(s.widgetGlass.kind.value)
                s.everywhereColor.set(s.widgetColor.value)
            }
            s.dockSearchStyle.set(SearchBarStyle.DOCK)
            s.sameLook.set(true)
            s.hotseatBG.set(true)
            update(s)
        }

        /** Everything looks as before. */
        fun turnOff(s: UltimateSettings) {
            if (!s.sameLook.value) return
            s.sameLook.set(false)
            // There's nothing to go back to after a theme
            if (s.lookBefore.isSet) Look.parse(s.lookBefore.value)?.restore(places(s))
            s.lookBefore.reset()
        }

        /** Call this after a change of the glass or the color. The dock can still be without a background. */
        fun update(s: UltimateSettings) {
            if (!s.sameLook.value) return
            val glass = s.everywhereGlass
            // The corners that the user chose stay
            val corners = DockStyle.CORNER_RADIUS.takeIf { !glass.kind.value.isPlain && !s.hotseatBackgroundCornerRadius.isSet }
            val same = SameLook(glass.kind.value, glass.transparency.value, glass.tone.value, s.everywhereColor.value, corners)
            val look = Look.build { same.addTo(this, s) }
            look.restore(places(s).filter { it in look && it !== s.hotseatBG })
        }
    }
}
