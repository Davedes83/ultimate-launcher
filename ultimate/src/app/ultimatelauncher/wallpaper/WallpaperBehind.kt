package app.ultimatelauncher.wallpaper

import android.content.Context
import android.graphics.RectF
import android.view.View
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.glass.GlassWallpaper
import app.ultimatelauncher.icons.SymbolColor
import com.android.launcher3.Launcher
import com.android.launcher3.Utilities
import com.android.launcher3.Workspace
import com.android.launcher3.views.ActivityContext

/** The color of the wallpaper behind something on the home screen, when its page is the one that is visible. */
class WallpaperBehind(private val context: Context) {
    private val launcher: Launcher? = ActivityContext.lookupContextNoThrow(context)

    /** Whether the launcher knows the color of each part. Otherwise it's always the average. */
    val isExact get() = launcher != null && WallpaperLook.get(context).map != null

    /** @param part of the [view], or null for all of it. */
    @ColorInt
    fun getColor(view: View, part: RectF? = null): Int {
        val map = WallpaperLook.get(context).map
        if (launcher == null || map == null) return SymbolColor.findWallpaper(context)
        val area = part?.let(::RectF) ?: RectF(0f, 0f, view.width.toFloat(), view.height.toFloat())
        var offset = GlassWallpaper.getOffset()
        var current = view
        while (true) {
            area.offset(current.left.toFloat(), current.top.toFloat())
            val parent = current.parent as? View ?: break
            if (parent is Workspace<*>) {
                // As if the page wouldn't move
                val page = parent.indexOfChild(current)
                area.offset(-parent.getScrollForPage(page).toFloat(), 0f)
                offset = parent.getWallpaperOffsetForPage(page)
            } else {
                area.offset(-parent.scrollX.toFloat(), -parent.scrollY.toFloat())
            }
            current = parent
        }
        return withDim(map.getColor(area, getScreen(view.rootView, offset)))
    }

    /** The color of this [area] of the screen, or null if only the average is known. */
    @ColorInt
    fun getColorOnScreen(area: RectF): Int? {
        val root = launcher?.rootView ?: return null
        val map = WallpaperLook.get(context).map ?: return null
        return withDim(map.getColor(area, getScreen(root, GlassWallpaper.getOffset())))
    }

    private fun getScreen(root: View, offset: Float) = WallpaperMap.Screen(root.width.toFloat(), root.height.toFloat(), offset, Utilities.isRtl(context.resources))

    private fun withDim(color: Int) = ColorUtils.compositeColors(WallpaperDim.getColor(context), color)
}
