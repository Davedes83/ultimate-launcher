package app.ultimatelauncher.drawer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.glass.GlassLayer
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.settings.UltimateSettings

/** The glass between the wallpaper and the apps in the drawer. The [scrim] is as large as the screen. */
class DrawerGlass private constructor(scrim: View, look: GlassLook) {
    private val layer = GlassLayer(scrim, look) { scrim.invalidate() }

    init {
        UltimateSettings.get(scrim.context).drawerGlass.transparency.onChange(scrim) { getLook(scrim.context)?.let { layer.look = it } }
    }

    fun draw(canvas: Canvas, shape: Path, area: RectF, radius: Float) = layer.draw(canvas, shape, area, radius)

    companion object {
        /** Returns null if the drawer has one color. */
        @JvmStatic
        fun create(scrim: View): DrawerGlass? = getLook(scrim.context)?.let { DrawerGlass(scrim, it) }

        /** Such a drawer shows the wallpaper as it is, so nothing may darken that. */
        @JvmStatic
        fun isClearAndLight(context: Context) = getLook(context)?.let { it.kind == GlassKind.CLEAR && !it.isDark } ?: false

        fun getLook(context: Context): GlassLook? = UltimateSettings.get(context).drawerGlass.getLook(context)?.forManyTexts(context)
    }
}
