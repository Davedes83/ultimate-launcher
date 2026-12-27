package app.ultimatelauncher.glass

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import androidx.annotation.ColorInt
import androidx.core.view.children
import androidx.core.view.isVisible
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.widgets.WidgetCorners
import com.android.launcher3.Utilities
import com.android.launcher3.widget.RoundedCornerEnforcement
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.max

/**
 * Puts glass behind a widget, in place of the background that the widget has itself.
 *
 * Android draws widgets from a description that their app sends, so there is no switch for the background.
 * It's found by its size: it's what lies under everything else and is as large as the widget.
 */
class WidgetGlass private constructor(private val host: AppWidgetHostView, look: GlassLook, private val cornerRadius: Float) {

    /** The user wants these corners, no matter which ones the widget has. */
    private val isChosen = WidgetCorners.isChosen(host.context)
    private val replacesBackground = UltimateSettings.get(host.context).replaceWidgetBackground.value
    private val layer = GlassLayer(host, look) { background.invalidateSelf() }
    private val background = Background()

    /** What the widget had as its background. It isn't drawn any more, but it still has the right size. */
    private var ownBackground = WeakReference<View>(null)
    private var ownRadius = 0f
    private var isWaiting = false
    private var isRemoving = false

    private val area = RectF()
    private val rect = Rect()

    private val outline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            area.round(rect)
            outline.setRoundRect(rect, getRadius())
        }
    }

    val replacedBackground: View? get() = ownBackground.get()?.takeIf { it.isAttachedToWindow && host.isParentOf(it) }

    init {
        // The one that it had shows the focus
        host.background = LayerDrawable(listOfNotNull(background, host.background).toTypedArray())
        val s = UltimateSettings.get(host.context)
        s.widgetGlass.transparency.onChange(host) { s.widgetGlass.getLook(host.context)?.let { layer.look = it } }
    }

    private fun getRadius() = (if (isChosen) cornerRadius else max(cornerRadius, ownRadius)).coerceAtMost(minOf(area.width(), area.height()) / 2)

    /** Call this when the widget has its size. Also cuts off what is outside of the round corners. */
    fun onLayout() {
        removeBackground()
        host.outlineProvider = outline
        host.invalidateOutline()
    }

    /** The app of the widget can change it at any time. This comes right before it's drawn. */
    fun onContentChanged() {
        if (isWaiting || isRemoving || !replacesBackground) return
        isWaiting = true
        host.postOnAnimation {
            isWaiting = false
            removeBackground()
        }
    }

    fun onRelease() = background.invalidateSelf()

    val look get() = layer.look

    /** About the color that one sees if this [wallpaper] is behind the widget. */
    @ColorInt
    fun getColorOver(@ColorInt wallpaper: Int) = layer.look.over(wallpaper)

    private fun removeBackground() {
        if (host.width == 0 || host.childCount == 0) return
        isRemoving = true
        findArea()
        if (replacesBackground) host.children.forEach { removeFrom(it, 0f, 0f, isLowest = true) }
        isRemoving = false
    }

    /** The glass is as large as the background of the widget, or as the whole widget if it had none. */
    private fun findArea() {
        val known = replacedBackground
        val view = known ?: RoundedCornerEnforcement.findBackground(host)
        area.set(host.paddingLeft.toFloat(), host.paddingTop.toFloat(), (host.width - host.paddingRight).toFloat(), (host.height - host.paddingBottom).toFloat())
        if (view == null || view === host) return
        RoundedCornerEnforcement.computeRoundedRectangle(host, view, rect)
        // Something small is a part of the content
        if (rect.width() < area.width() * MIN_SHARE || rect.height() < area.height() * MIN_SHARE_OF_HEIGHT) return
        area.set(rect)
        if (known == null) {
            ownBackground = WeakReference(view)
            ownRadius = view.findRadius()
        }
    }

    private fun View.findRadius(): Float {
        val shape = Outline()
        background?.getOutline(shape)
        return shape.radius.coerceAtLeast(0f)
    }

    /** [isLowest] is true as long as nothing else of the widget is under the [view]. */
    private fun removeFrom(view: View, left: Float, top: Float, isLowest: Boolean) {
        val x = left + view.left
        val y = top + view.top
        val isBackground = view.id == android.R.id.background
        if (!view.isVisible || !(isBackground || coversArea(x, y, view))) return
        view.background?.let { own -> if (!own.isPicture()) removeBackgroundOf(view, own) }
        if (view !is ViewGroup) {
            if (isLowest && view.isOnlyBackground()) view.setInvisible()
            return
        }
        view.children.forEachIndexed { index, child -> removeFrom(child, x - view.scrollX, y - view.scrollY, isLowest && index == 0) }
    }

    private fun coversArea(x: Float, y: Float, view: View): Boolean {
        val margin = MAX_MARGIN * view.resources.displayMetrics.density
        return x <= area.left + margin &&
            y <= area.top + margin &&
            x + view.width >= area.right - margin &&
            y + view.height >= area.bottom - margin
    }

    private fun removeBackgroundOf(view: View, own: Drawable) {
        if (own !is RippleDrawable) {
            view.background = null
            return
        }
        // It also shows touches. The mask has the shape for that
        val content = (0 until own.numberOfLayers).filter { own.getId(it) != android.R.id.mask && own.getDrawable(it) !is Empty }
        if (content.isEmpty()) return
        val changed = own.mutate() as RippleDrawable
        content.forEach { changed.setDrawable(it, Empty()) }
        view.invalidate()
    }

    /** An image that is as large as the widget is its background if it lies under something else. */
    private fun View.isOnlyBackground(): Boolean {
        val isUnderOthers = (parent as? ViewGroup)?.let { it.childCount > 1 && it.getChildAt(0) === this } == true
        if (!isUnderOthers && id != android.R.id.background) return false
        return when (this) {
            is ImageView -> drawable?.isPicture() == false
            else -> javaClass == View::class.java
        }
    }

    /** The app of a widget can't undo this by accident, because it can't change this kind of alpha. */
    private fun View.setInvisible() {
        if (Utilities.ATLEAST_Q) {
            if (transitionAlpha != 0f) transitionAlpha = 0f
        } else if (alpha != 0f) {
            alpha = 0f
        }
    }

    /** Many apps draw a plain background into a bitmap, but a photo has to stay. */
    private fun Drawable.isPicture(): Boolean {
        val bitmap = (this as? BitmapDrawable)?.bitmap ?: return false
        return !bitmap.isPlain()
    }

    private fun Bitmap.isPlain(): Boolean {
        if (Utilities.ATLEAST_O && config == Bitmap.Config.HARDWARE) return false
        val colors = List(9) { getPixel((width * (0.2f + 0.3f * (it % 3))).toInt(), (height * (0.2f + 0.3f * (it / 3))).toInt()) }
        return colors.all { color -> (0..24 step 8).all { shift -> abs((color shr shift and 0xFF) - (colors[0] shr shift and 0xFF)) <= MAX_DIFFERENCE } }
    }

    private fun ViewGroup.isParentOf(view: View): Boolean {
        var parent = view.parent
        while (parent != null) {
            if (parent === this) return true
            parent = parent.parent
        }
        return false
    }

    private inner class Background : Empty() {
        override fun draw(canvas: Canvas) {
            if (area.isEmpty) return
            layer.draw(canvas, area, getRadius())
        }
    }

    private open class Empty : Drawable() {
        override fun draw(canvas: Canvas) = Unit

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSPARENT
    }

    /** Loads what widgets are made of for a light or dark background, whatever the phone has. */
    private class ToneContext(base: Context, isDark: Boolean) : ContextWrapper(base) {
        private val mode = if (isDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO

        private val changed by lazy { base.withMode().resources }

        /** It's only known later which widget this is for. */
        var isActive = false

        /** Newer versions of Android give the configuration of these to the widget. */
        override fun getResources(): Resources = if (isActive) changed else super.getResources()

        /** Older ones load the widget with the configuration of this. */
        override fun createApplicationContext(application: ApplicationInfo?, flags: Int): Context {
            val context = super.createApplicationContext(application, flags)
            return if (isActive) context.withMode() else context
        }

        private fun Context.withMode(): Context {
            val configuration = Configuration(resources.configuration)
            configuration.uiMode = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or mode
            return createConfigurationContext(configuration)
        }
    }

    companion object {
        private const val MIN_SHARE = 0.75f
        private const val MIN_SHARE_OF_HEIGHT = 0.5f

        /** In dp. A background may be a bit smaller than the widget. */
        private const val MAX_MARGIN = 10
        private const val MAX_DIFFERENCE = 6

        private fun isWanted(context: Context, id: Int, info: AppWidgetProviderInfo?): Boolean = UltimateSettings.get(context).widgetGlass.isOn &&
            info != null &&
            // The launcher's own widgets have nothing to replace, and a stack contains others
            info.provider.packageName != context.packageName &&
            GlassWidgets.hasGlass(context, id, info.provider)

        /** The context for the view of a widget, which gives it the colors that fit to the glass. */
        @JvmStatic
        fun createContext(context: Context): Context {
            val look = UltimateSettings.get(context).widgetGlass.getLook(context) ?: return context
            val isDark = SymbolColor.needsLightText(context, look)
            // The widget has the colors of the phone anyway
            if (isDark == GlassTone.isPhoneDark(context)) return context
            return ToneContext(context, isDark)
        }

        /** Returns null if this widget stays as it is. The context of [host] has to be from [createContext]. */
        @JvmStatic
        fun create(host: AppWidgetHostView, info: AppWidgetProviderInfo?): WidgetGlass? {
            if (!isWanted(host.context, host.appWidgetId, info)) return null
            val look = UltimateSettings.get(host.context).widgetGlass.getLook(host.context) ?: return null
            (host.context as? ToneContext)?.isActive = true
            // Some widgets have another version with dark texts, for a light background
            if (Utilities.ATLEAST_Q) host.setOnLightBackground(!SymbolColor.needsLightText(host.context, look))
            val radius = RoundedCornerEnforcement.computeEnforcedRadius(host.context)
            return WidgetGlass(host, look, radius)
        }
    }
}
