package app.ultimatelauncher.glass

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import android.widget.TextView
import androidx.core.animation.doOnEnd
import app.ultimatelauncher.HomeScreenFade
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.home.launcherNullable
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import com.android.app.animation.Interpolators
import com.android.launcher3.folder.Folder
import com.android.launcher3.pageindicators.PageIndicatorDots
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

/** The background of a folder on the home screen, closed or open, if it's made of glass. */
class FolderGlass private constructor(private val view: View, look: GlassLook, showsWallpaper: Boolean, private val isOpen: Boolean = false) {

    private val layer = GlassLayer(view, look.fitting(), showsWallpaper) { view.invalidate() }
    private val area = RectF()

    // The shape only changes together with its size
    private var measuredWidth = 0f
    private var radius = 0f

    private val settings = UltimateSettings.get(view.context).folderGlass

    /** The view stays when its folder closes, and gets new glass when that opens again. */
    private val changes = settings.transparency.onChange(view) { settings.getLook(view.context)?.let { layer.look = it.fitting() } }

    private fun GlassLook.fitting() = if (isOpen) forManyTexts(view.context) else this

    /** Draws any shape of a closed folder. */
    fun draw(canvas: Canvas, shape: Path) {
        shape.computeBounds(area, true)
        if (area.width() != measuredWidth) {
            measuredWidth = area.width()
            radius = findRadius(shape, area)
        }
        layer.draw(canvas, shape, area, radius)
    }

    fun draw(canvas: Canvas, bounds: RectF, radius: Float) = layer.draw(canvas, bounds, radius)

    fun draw(canvas: Canvas, bounds: Rect, radius: Float) {
        area.set(bounds)
        layer.draw(canvas, area, radius)
    }

    fun release() {
        changes.close()
        layer.release()
    }

    /** Icons would shine through an open folder, so only the wallpaper stays behind it. */
    fun fadeHomeScreen(isOpen: Boolean, isAnimated: Boolean) {
        val fade = view.context.launcherNullable?.let(::HomeScreenFade) ?: return
        animator?.cancel()
        val end = if (isOpen) 0f else 1f
        if (!isAnimated) {
            fade.alpha = end
            return
        }
        animator = ValueAnimator.ofFloat(fade.alpha, end).apply {
            duration = if (isOpen) FADE_OUT else FADE_IN
            interpolator = Interpolators.LINEAR
            addUpdateListener { fade.alpha = it.animatedValue as Float }
            doOnEnd { animator = null }
            start()
        }
    }

    companion object {
        private const val FADE_OUT = 180L
        private const val FADE_IN = 220L
        private const val SHADOW_DP = 3f
        private const val SHADOW_COLOR = 0x73000000

        /** Of the home screen, so there is one for all folders. One can close while another one opens. */
        private var animator: ValueAnimator? = null

        /** Returns null if folders have their usual background. */
        @JvmStatic
        fun create(icon: View, isInAppDrawer: Boolean): FolderGlass? {
            val look = getClosedLook(icon.context) ?: return null
            // The taskbar and the previews in the settings aren't in front of the wallpaper
            return FolderGlass(icon, look, showsWallpaper = !isInAppDrawer && icon.context.launcherNullable != null)
        }

        /** Many folders are in the dock or in the drawer, where one can't see them if they have the same color. */
        private fun getClosedLook(context: Context): GlassLook? {
            val glass = UltimateSettings.get(context).folderGlass
            val look = glass.getLook(context) ?: return null
            val isSolid = SolidBackgrounds.isOn(context) && !glass.kind.value.isPlain
            return if (isSolid) look.copy(plainColor = LauncherColors.solidFolder(context, look.isDark)) else look
        }

        /** The drawer behind a folder of its own is hard to read through glass. */
        @JvmStatic
        fun createForOpen(folder: Folder): FolderGlass? {
            if (folder.isInAppDrawer || folder.context.launcherNullable == null) return null
            val look = UltimateSettings.get(folder.context).folderGlass.getLook(folder.context) ?: return null
            return FolderGlass(folder, look, showsWallpaper = true, isOpen = true)
        }

        /** What open folders on the home screen are made of, or null if that's no glass. */
        fun getOpenLook(context: Context) = UltimateSettings.get(context).folderGlass.getLook(context)?.forManyTexts(context)

        /** Makes the texts and the page dots in an open folder readable. */
        @JvmStatic
        fun applyTextColor(view: View) {
            val look = getOpenLook(view.context) ?: return
            val color = SymbolColor.findTextColor(view.context, look)
            view.applyTextColor(color)
            (view as? PageIndicatorDots)?.setPaintColor(color)
            // Parts of the wallpaper can be brighter than the rest of it
            val shadow = if (color == Color.WHITE) SHADOW_DP * view.resources.displayMetrics.density else 0f
            (view as? TextView)?.setShadowLayer(shadow, 0f, 0f, SHADOW_COLOR)
        }

        /** The radius of a rectangle with round corners that has the same size and area as the [shape]. */
        private fun findRadius(shape: Path, bounds: RectF): Float {
            val points = shape.approximate(0.5f)
            // Each point is its position on the path, x and y
            var doubleArea = 0f
            for (i in 0 until points.size - 3 step 3) {
                doubleArea += points[i + 1] * points[i + 5] - points[i + 4] * points[i + 2]
            }
            val missing = (bounds.width() * bounds.height() - abs(doubleArea) / 2).coerceAtLeast(0f)
            return sqrt(missing / (4 - PI.toFloat())).coerceAtMost(minOf(bounds.width(), bounds.height()) / 2)
        }
    }
}
