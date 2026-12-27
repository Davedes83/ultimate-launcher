package app.ultimatelauncher.bigitems

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.LruCache
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.icons.SymbolColor
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Launcher
import com.android.launcher3.graphics.PreloadIconDrawable
import com.android.launcher3.icons.ClockDrawableWrapper
import com.android.launcher3.icons.FastBitmapDrawable
import com.android.launcher3.icons.PlaceHolderIconDrawable
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.touch.ItemClickHandler
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.MODEL_EXECUTOR

/** Draws an app icon that takes up more than one cell: a card with the logo and some shortcuts. */
class BigIconCard(private val view: BubbleTextView) :
    Drawable(),
    Drawable.Callback {

    /** A finished picture of the card. */
    class Art(val bitmap: Bitmap, val layout: CardLayout, val shortcuts: List<WorkspaceItemInfo>, val hasLogo: Boolean)

    private val profile = view.launcherProfile
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = RectF()

    private var icon: Drawable? = null
    private var art: Art? = null
    private var request = 0

    private var pressScale = 1f
    private var isPressed = false
    private var pressAnimator: ValueAnimator? = null

    fun setIcon(newIcon: Drawable) {
        icon?.callback = null
        icon = newIcon
        newIcon.callback = this
        load()
    }

    override fun onBoundsChange(bounds: Rect) {
        body.set(bounds)
        val inset = BigItems.getInset(profile)
        body.inset(inset, inset)
        art = null
        load()
    }

    /** Shows whether the shortcuts are wanted now, or loads them again when the app changed them. */
    fun load() {
        val info = view.tag as? WorkspaceItemInfo ?: return
        val icon = icon as? FastBitmapDrawable ?: return
        if (body.isEmpty) return
        val id = ++request
        val isLive = icon is PreloadIconDrawable || icon is PlaceHolderIconDrawable
        val wantsShortcuts = info.options and BigItems.FLAG_HIDE_SHORTCUTS == 0 && !info.isDisabled && !isLive
        val painter = BigIconPainter(view.context, profile, info, RectF(body), view.shouldUseTheme(), wantsShortcuts, isLive)
        val key = "${info.id}/${info.targetComponent}/${body.width()}x${body.height()}/$wantsShortcuts/$isLive"
        // The last picture bridges the moment until the new one is ready.
        if (art == null) art = cache.get(key)
        // The icon cache only works on this thread.
        MODEL_EXECUTOR.execute {
            val newArt = painter.paint()
            MAIN_EXECUTOR.execute {
                if (id == request) {
                    art = newArt
                    cache.put(key, newArt)
                    invalidateSelf()
                }
            }
        }
    }

    override fun draw(canvas: Canvas) {
        if (body.isEmpty) return
        val icon = icon ?: return
        canvas.save()
        canvas.scale(pressScale, pressScale, body.centerX(), body.centerY())
        val art = art
        if (art != null) {
            canvas.drawBitmap(art.bitmap, body.left, body.top, paint)
        } else {
            emptyPaint.color = LauncherColors.folderIcon(view.context)
            val radius = BigItems.getCornerRadius(profile, body.width(), body.height())
            canvas.drawRoundRect(body, radius, radius, emptyPaint)
        }
        if (art == null || !art.hasLogo) {
            val logo = art?.layout?.logo ?: CardLayout.create(body, 0, false).logo
            val size = (logo.width() * LIVE_LOGO_SIZE).toInt()
            val left = (logo.centerX() - size / 2).toInt()
            val top = (logo.centerY() - size / 2).toInt()
            icon.setBounds(left, top, left + size, top + size)
            SymbolColor.fit(icon, view.context, LauncherColors.folderIcon(view.context))
            icon.draw(canvas)
        }
        (icon as? FastBitmapDrawable)?.badge?.let {
            val size = (profile.iconSizePx * 0.4f).toInt()
            it.setBounds(body.right.toInt() - size, body.bottom.toInt() - size, body.right.toInt(), body.bottom.toInt())
            it.draw(canvas)
        }
        canvas.restore()
    }

    private fun shortcutAt(x: Float, y: Float): WorkspaceItemInfo? {
        val art = art ?: return null
        val slop = profile.iconSizePx * 0.06f
        val index = art.layout.shortcuts.indexOfFirst {
            x >= it.left - slop && x <= it.right + slop && y >= it.top - slop && y <= it.bottom + slop
        }
        return art.shortcuts.getOrNull(index)
    }

    /** Opens the shortcut at this place on the card. Returns false if there is none. */
    fun openShortcutAt(x: Float, y: Float): Boolean {
        val shortcut = shortcutAt(x, y) ?: return false
        ItemClickHandler.onClickAppShortcut(view, shortcut, Launcher.getLauncher(view.context))
        return true
    }

    override fun isStateful() = true

    override fun onStateChange(state: IntArray): Boolean {
        (icon as? FastBitmapDrawable)?.let {
            paint.colorFilter = if (it.isDisabled) FastBitmapDrawable.getDisabledColorFilter() else null
        }
        val nowPressed = android.R.attr.state_pressed in state
        if (nowPressed == isPressed) return false
        isPressed = nowPressed
        pressAnimator?.cancel()
        pressAnimator = ValueAnimator.ofFloat(pressScale, if (nowPressed) PRESSED_SCALE else 1f).apply {
            duration = FastBitmapDrawable.CLICK_FEEDBACK_DURATION.toLong()
            addUpdateListener {
                pressScale = it.animatedValue as Float
                invalidateSelf()
            }
            start()
        }
        return true
    }

    override fun invalidateDrawable(who: Drawable) = invalidateSelf()

    override fun scheduleDrawable(who: Drawable, what: Runnable, time: Long) = scheduleSelf(what, time)

    override fun unscheduleDrawable(who: Drawable, what: Runnable) = unscheduleSelf(what)

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(filter: ColorFilter?) {
        paint.colorFilter = filter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    companion object {
        private const val PRESSED_SCALE = 0.95f

        /** The size of a normal icon in the space for the logo. */
        const val LIVE_LOGO_SIZE = 0.8f

        private val cache = LruCache<String, Art>(16)

        fun isLive(drawable: Drawable?) = drawable is ClockDrawableWrapper
    }
}
