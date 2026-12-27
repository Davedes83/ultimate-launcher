package app.ultimatelauncher.glass

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import app.ultimatelauncher.wallpaper.WallpaperMap
import com.android.launcher3.Utilities
import com.android.launcher3.dragndrop.DragLayer
import com.android.launcher3.dragndrop.DragView
import com.android.launcher3.popup.ArrowPopup

/**
 * The glass behind the content of a [view]. It shows the part of the wallpaper that is behind the view.
 *
 * @param showsWallpaper false if there is something else between the view and the wallpaper.
 * @param onChange has to draw the glass again.
 */
class GlassLayer(
    private val view: View,
    look: GlassLook,
    private val showsWallpaper: Boolean = true,
    private val onChange: () -> Unit,
) : View.OnAttachStateChangeListener {

    var look = look
        set(value) {
            if (field == value) return
            field = value
            // It may need another picture
            if (view.isAttachedToWindow) GlassWallpaper.add(this, view.context)
            onChange()
        }

    private var isFollowing = false

    private val painter = GlassPainter(view.resources.displayMetrics.density)

    /** How blurred the picture for it has to be, or null if it doesn't need one. */
    internal val blur
        get() = if (showsWallpaper) GlassWallpaper.Blur.of(look.kind) else null

    init {
        view.addOnAttachStateChangeListener(this)
        if (view.isAttachedToWindow) onViewAttachedToWindow(view)
    }

    override fun onViewAttachedToWindow(v: View) = GlassWallpaper.add(this, view.context)

    override fun onViewDetachedFromWindow(v: View) = GlassWallpaper.remove(this)

    /** Call this when the view doesn't need the glass any more. */
    fun release() {
        view.removeOnAttachStateChangeListener(this)
        GlassWallpaper.remove(this)
    }

    internal fun onWallpaperChanged() = onChange()

    internal fun onRelease() {
        if (blur != null && view.isShown) onChange()
    }

    fun draw(canvas: Canvas, area: RectF, radius: Float, hasShadow: Boolean = false) {
        prepare()
        painter.draw(canvas, look, area, radius, hasShadow)
    }

    /** See [GlassPainter.draw]. */
    fun draw(canvas: Canvas, shape: Path, area: RectF, radius: Float) {
        prepare()
        painter.draw(canvas, look, shape, area, radius)
    }

    private fun prepare() {
        painter.colors = GlassWallpaper.colors
        painter.picture = blur?.let(GlassWallpaper::getPicture)
        if (painter.picture != null) align()
    }

    /** A dragged widget moves without being drawn again. */
    private fun followDrag() {
        if (isFollowing) return
        isFollowing = true
        view.postOnAnimation {
            isFollowing = false
            onChange()
        }
    }

    /** Moves the picture to where the wallpaper has it. */
    private fun align() {
        val picture = painter.picture ?: return
        // Without animations, which would be over when it's drawn the next time
        var left = 0f
        var top = 0f
        var current: View = view
        while (true) {
            left += current.left
            top += current.top
            // These stay where they were moved to, or move for a long time
            if (current is DragView<*> || current is GlassWidgetView || current is ArrowPopup<*>) {
                left += current.translationX
                top += current.translationY
            }
            if (current is DragView<*>) followDrag()
            if (current is DragLayer) left += current.homeShift
            val parent = current.parent as? View ?: break
            left -= parent.scrollX
            top -= parent.scrollY
            current = parent
        }
        val root = view.rootView
        val screen = WallpaperMap.Screen(root.width.toFloat(), root.height.toFloat(), GlassWallpaper.getOffset(), Utilities.isRtl(view.resources))
        painter.pictureMatrix.apply {
            set(screen.place(picture.width, picture.height))
            postTranslate(-left, -top)
        }
    }
}
