package app.ultimatelauncher.dock

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.view.isVisible
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.glass.GlassLayer
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Hotseat
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR
import com.android.launcher3.views.ActivityContext
import kotlin.math.max

/** Draws the look of the dock around its icons and search bar. */
class DockBackground(
    private val dock: Hotseat,
    private val activity: ActivityContext,
    private val pages: View,
    private val searchBar: View,
    private val style: DockStyle,
) : Drawable() {

    private val context = dock.context
    private val density = context.resources.displayMetrics.density
    private val painter = DockPainter(style, density, style.getColors(context))
    private val area = RectF()
    private val prefs = UltimateSettings.get(context)
    private val radius: Float
    private val hasShadow: Boolean
    private val opacity = SolidBackgrounds.findOpacity(context, prefs.hotseatBGAlpha.value / 100f)
    private val glass = style.glass?.let { GlassLayer(dock, prefs.dockGlass.getLook(context, it), onChange = ::invalidateSelf) }

    init {
        radius = prefs.hotseatBackgroundCornerRadius.value * density
        hasShadow = prefs.dockShadow.value
        if (style == DockStyle.PICTURE) loadPicture()
    }

    /** Call this when the dock gets another background. */
    fun release() {
        glass?.release()
    }

    private fun loadPicture() = UI_HELPER_EXECUTOR.execute {
        val picture = DockPicture.load(context)
        MAIN_EXECUTOR.execute {
            painter.picture = picture
            invalidateSelf()
            SymbolColor.update(dock)
        }
    }

    override fun draw(canvas: Canvas) {
        findArea()
        if (glass == null) painter.draw(canvas, area, radius, opacity, hasShadow) else glass.draw(canvas, area, radius, hasShadow)
    }

    /** The margins that the user chose are added to the space that the icons need. */
    private fun findArea() {
        val container = pages.parent as View
        val iconSize = activity.deviceProfile.iconSizePx
        val iconSpace = 10 * density
        val page = dock.currentPageLayout
        val firstRow = page?.shortcutsAndWidgets
        val top = container.top + pages.top + (page?.top ?: 0) + (firstRow?.top ?: 0).toFloat()
        val rowHeight = (firstRow?.height ?: pages.height).toFloat() / max(1, page?.countY ?: 1)
        val rowSpace = ((rowHeight - iconSize) / 2).coerceAtLeast(0f)
        val iconsTop = top + rowSpace
        val iconsBottom = top + (firstRow?.height ?: pages.height) - rowSpace
        // Below 0, it's closer to the edge than usual, but never outside of the screen
        val left = (prefs.hotseatBGHorizontalInsetLeft.value + SIDE * density).coerceAtLeast(0f)
        val right = dock.width - (prefs.hotseatBGHorizontalInsetRight.value + SIDE * density).coerceAtLeast(0f)
        if (style == DockStyle.SHELF) {
            val depth = iconSize * 0.42f
            area.set(left, iconsBottom - depth * 0.55f, right, iconsBottom + depth * 0.45f)
            return
        }
        val hasSearchBar = searchBar.isVisible && searchBar.height > 0
        area.set(
            left,
            iconsTop - iconSpace * 1.4f + prefs.hotseatBGVerticalInsetTop.value,
            right,
            (if (hasSearchBar) max(iconsBottom, searchBar.bottom.toFloat()) else iconsBottom) + iconSpace * 1.4f - prefs.hotseatBGVerticalInsetBottom.value,
        )
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val SIDE = 12
    }
}
