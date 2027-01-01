package app.ultimatelauncher.widgets

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import androidx.core.view.descendants
import androidx.core.view.isVisible
import app.ultimatelauncher.colors.ColorLook
import app.ultimatelauncher.colors.Readable
import app.ultimatelauncher.glass.WidgetGlass
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.WallpaperBehind
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.Utilities
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Keeps the texts and symbols of a widget readable. Its app chooses their colors, but it doesn't know what the launcher
 * has put behind them, or how bright the wallpaper is there.
 *
 * What is right on the wallpaper or on the glass looks like all other texts on the home screen. On a background of the
 * widget itself, only what has almost the same color as that changes. Everything gets its own color back as soon as
 * that fits.
 */
class ReadableTexts private constructor(private val host: AppWidgetHostView, private val glass: WidgetGlass?) :
    View.OnAttachStateChangeListener,
    ViewTreeObserver.OnPreDrawListener,
    WallpaperLook.Listener {

    /** @property changed is what the launcher made of the [original] one. */
    private class TextState(val original: Int, val changed: Int, val shadow: Shadow?, val originalText: CharSequence?, val changedText: CharSequence?)

    private class Shadow(val radius: Float, val x: Float, val y: Float, val color: Int)

    /** @property color of the symbol itself, or null if it's a picture with several colors. */
    private class SymbolState(val picture: Drawable, val level: Int, val original: ColorFilter?, val color: Int?, val changed: ColorFilter?)

    /** Something that the widget draws, and where. */
    private class Layer(val drawable: Drawable, val area: RectF, val opacity: Float, val matrix: Matrix?, val left: Int, val top: Int)

    private val behind = WallpaperBehind(host.context)
    private val texts = WeakHashMap<TextView, TextState>()
    private val symbols = WeakHashMap<ImageView, SymbolState>()
    private val layers = mutableListOf<Layer>()
    private var observer: ViewTreeObserver? = null
    private var isOutdated = true
    private var isChecking = false
    private var isWaiting = false
    private var lastCheck = 0L

    /** The color of the wallpaper behind the whole widget. */
    private var wallpaper = Color.GRAY

    /** Whether the texts on the glass or on the wallpaper are dark. It's the same for all of them. */
    private var hasDarkText = false

    /** @property isOwn is false if the widget hasn't drawn it itself. */
    private class Background(val color: Int, val isOwn: Boolean)

    init {
        host.addOnAttachStateChangeListener(this)
        if (host.isAttachedToWindow) onViewAttachedToWindow(host)
    }

    override fun onViewAttachedToWindow(v: View) {
        observer = host.viewTreeObserver.also { it.addOnPreDrawListener(this) }
        WallpaperLook.get(host.context).addListener(this)
        isOutdated = true
    }

    override fun onViewDetachedFromWindow(v: View) {
        observer?.takeIf { it.isAlive }?.removeOnPreDrawListener(this)
        observer = null
        WallpaperLook.get(host.context).removeListener(this)
    }

    override fun onWallpaperChanged() {
        isOutdated = true
        host.invalidate()
    }

    /** Call this when the widget has another place or size, or when its app has changed something. */
    fun onContentChanged() {
        if (!isChecking) isOutdated = true
    }

    /** Before anything of a change is on the screen, so nothing flashes. */
    override fun onPreDraw(): Boolean {
        if (!isOutdated || host.width == 0 || !host.isShown) return true
        isOutdated = false
        val wait = lastCheck + LEAST_TIME - SystemClock.uptimeMillis()
        // Something that moves all the time, for example while music plays, doesn't need this in each frame
        if (wait > 0 && !hasNewTexts()) checkLater(wait) else check()
        return true
    }

    private fun hasNewTexts() = host.descendants.any { it is TextView && canFit(it) && texts[it]?.changed != it.currentTextColor && it.isShown && isOpaqueEnough(it) }

    /** [visit] leaves out what nobody can see. */
    private fun isOpaqueEnough(view: View): Boolean {
        var opacity = 1f
        var current: View? = view
        while (current != null && current !== host) {
            opacity *= findOpacity(current)
            current = current.parent as? View
        }
        return opacity >= LEAST_OPACITY
    }

    private fun findOpacity(view: View) = view.alpha * (if (Utilities.ATLEAST_Q) view.transitionAlpha else 1f)

    private fun checkLater(wait: Long) {
        if (isWaiting) return
        isWaiting = true
        host.postDelayed({
            isWaiting = false
            if (host.isAttachedToWindow && host.isShown) check()
        }, wait)
    }

    private fun check() {
        lastCheck = SystemClock.uptimeMillis()
        isChecking = true
        wallpaper = behind.getColor(host)
        hasDarkText = findTone()
        host.children.forEach { visit(it, 0f, 0f, 1f) }
        layers.clear()
        isChecking = false
    }

    private fun findTone(): Boolean {
        val look = glass?.look ?: return Readable.fitTone(ColorLook.of(host.context).hasDarkText, wallpaper)
        return Readable.fitTone(!SymbolColor.needsLightText(host.context, look), ColorUtils.setAlphaComponent(look.over(wallpaper), 255))
    }

    private fun Background?.fit(@ColorInt color: Int) = when {
        this == null -> color
        isOwn -> Readable.fit(color, this.color)
        else -> Readable.fit(color, this.color, hasDarkText)
    }

    /** Goes through everything in the order in which it's drawn, so [layers] always has what is behind the [view]. */
    private fun visit(view: View, left: Float, top: Float, opacityOfParent: Float) {
        if (!view.isVisible) return
        val opacity = opacityOfParent * findOpacity(view)
        if (opacity < LEAST_OPACITY) return
        val x = left + view.left + view.translationX
        val y = top + view.top + view.translationY
        val area = RectF(x, y, x + view.width, y + view.height)
        view.background?.let { layers += Layer(it, area, opacity, null, 0, 0) }
        when (view) {
            is TextView -> fitText(view, x, y)

            is ImageView -> view.drawable?.let {
                fitSymbol(view, it, area)
                layers += Layer(it, area, opacity, view.imageMatrix, view.paddingLeft, view.paddingTop)
            }

            is ViewGroup -> view.children.forEach { visit(it, x - view.scrollX, y - view.scrollY, opacity) }
        }
    }

    // Texts

    /** A text with a gradient doesn't use its color. */
    private fun canFit(view: TextView) = !view.text.isNullOrBlank() && view.width != 0 && view.paint.shader == null

    private fun fitText(view: TextView, x: Float, y: Float) {
        if (!canFit(view)) return
        val old = texts[view]
        val color = view.currentTextColor
        val original = if (old != null && old.changed == color) old.original else color
        val background = findColor(findTextArea(view, x, y))
        val new = background.fit(original)
        if (new != color) view.setTextColor(new)
        val shadow = fitShadow(view, old?.shadow, isChanged = new != original && Color.red(new) < Color.red(original))
        val originalText = if (old?.changedText != null && old.changedText === view.text) old.originalText else view.text
        texts[view] = TextState(original, new, shadow, originalText, fitSpans(view, originalText, background))
    }

    private fun findTextArea(view: TextView, x: Float, y: Float): RectF {
        val left = x + view.totalPaddingLeft
        val top = y + view.totalPaddingTop
        val layout = view.layout ?: return RectF(x, y, x + view.width, y + view.height)
        val lines = 0 until min(layout.lineCount, view.maxLines.takeIf { it > 0 } ?: Int.MAX_VALUE)
        val start = lines.minOfOrNull { layout.getLineLeft(it) } ?: 0f
        val end = lines.maxOfOrNull { layout.getLineRight(it) } ?: 0f
        return RectF(
            (left + start).coerceIn(x, x + view.width),
            top.coerceIn(y, y + view.height),
            (left + end).coerceIn(x, x + view.width),
            (top + layout.height).coerceIn(y, y + view.height),
        )
    }

    /** A dark shadow makes dark text hard to read. Returns the shadow that the text had before. */
    private fun fitShadow(view: TextView, old: Shadow?, isChanged: Boolean): Shadow? {
        if (isChanged) {
            if (view.shadowRadius == 0f) return old
            val shadow = Shadow(view.shadowRadius, view.shadowDx, view.shadowDy, view.shadowColor)
            view.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            return shadow
        }
        if (old != null && view.shadowRadius == 0f) view.setShadowLayer(old.radius, old.x, old.y, old.color)
        return null
    }

    /** Parts of a text can have their own color. Returns the text of the [view] if it isn't the [original] one now. */
    private fun fitSpans(view: TextView, original: CharSequence?, background: Background?): CharSequence? {
        val spans = (original as? Spanned)?.getSpans(0, original.length, ForegroundColorSpan::class.java).orEmpty()
        val changes = spans.associateWith { background.fit(it.foregroundColor) }.filter { (span, color) -> span.foregroundColor != color }
        if (changes.isEmpty()) {
            if (view.text !== original) view.text = original
            return null
        }
        val new = SpannableString(original)
        changes.forEach { (span, color) ->
            val (start, end, flags) = Triple(new.getSpanStart(span), new.getSpanEnd(span), new.getSpanFlags(span))
            new.removeSpan(span)
            new.setSpan(ForegroundColorSpan(color), start, end, flags)
        }
        if (view.text.toString() != new.toString() || !hasSameColors(view.text, new)) view.text = new
        return view.text
    }

    private fun hasSameColors(first: CharSequence, second: Spanned): Boolean {
        fun colorsOf(text: CharSequence) = (text as? Spanned)?.getSpans(0, text.length, ForegroundColorSpan::class.java).orEmpty().map { it.foregroundColor }.toSet()
        return colorsOf(first) == colorsOf(second)
    }

    // Symbols

    private fun fitSymbol(view: ImageView, drawable: Drawable, area: RectF) {
        // Without a size, nobody can say whether it's a symbol, and the answer would stay
        if (view.width == 0 || view.height == 0) return
        val picture = drawable.current
        var state = symbols[view]
        val filter = view.colorFilter
        val isOwnFilter = state?.changed != null && state.changed === filter
        val original = if (isOwnFilter) state?.original else filter
        if (state == null || state.picture !== picture || state.level != drawable.level || state.original !== original) {
            // The filter of the launcher would hide which color it has itself
            if (isOwnFilter) view.colorFilter = original
            state = SymbolState(picture, drawable.level, original, findSymbolColor(view, drawable), null)
        }
        val background = if (state.color == null) null else findColor(area)
        val new = state.color?.let { background.fit(it) }?.takeIf { it != state.color }
        val changed = new?.let { PorterDuffColorFilter(it or Color.BLACK, PorterDuff.Mode.SRC_IN) }
        when {
            changed == null -> if (view.colorFilter !== original) view.colorFilter = original

            // It would be drawn again for nothing
            changed == view.colorFilter -> {
                symbols[view] = SymbolState(state.picture, state.level, original, state.color, view.colorFilter)
                return
            }

            else -> view.colorFilter = changed
        }
        symbols[view] = SymbolState(state.picture, state.level, original, state.color, changed)
    }

    /** Returns null if this isn't a symbol with one color. */
    private fun findSymbolColor(view: ImageView, drawable: Drawable): Int? {
        val layer = Layer(drawable, RectF(0f, 0f, view.width.toFloat(), view.height.toFloat()), 1f, view.imageMatrix, view.paddingLeft, view.paddingTop)
        if (!draw(listOf(layer), layer.area)) return null
        val visible = pixels.filter { Color.alpha(it) > 96 }
        // An area with one color is the background of something
        if (visible.size < 4 || visible.size > pixels.size * MOST_OF_SYMBOL) return null
        val color = visible.maxBy { Color.alpha(it) }
        return color.takeIf { visible.all { other -> isAlike(it, color) } }
    }

    private fun isAlike(first: Int, second: Int) = max(max(abs(Color.red(first) - Color.red(second)), abs(Color.green(first) - Color.green(second))), abs(Color.blue(first) - Color.blue(second))) < 40

    // What is behind them

    /** Returns null if that's a photo or something else that doesn't have one color. */
    private fun findColor(area: RectF): Background? {
        if (area.width() < 1 || area.height() < 1) return null
        if (!draw(layers.filter { RectF.intersects(it.area, area) }, area)) return null
        val behindWidget = findWallpaper(area)
        val isKnown = glass != null || behind.isExact
        val opacity = pixels.sumOf { Color.alpha(it) } / pixels.size
        if (!isKnown && opacity < 200) return null
        val bottom = ColorUtils.setAlphaComponent(glass?.getColorOver(behindWidget) ?: behindWidget, 255)
        val colors = pixels.map { ColorUtils.compositeColors(it, bottom) }
        val brightness = colors.map { ColorUtils.calculateLuminance(it) }
        if (brightness.max() - brightness.min() > MOST_DIFFERENCE) return null
        val average = Color.rgb(colors.sumOf(Color::red) / colors.size, colors.sumOf(Color::green) / colors.size, colors.sumOf(Color::blue) / colors.size)
        return Background(average, isOwn = opacity > MOST_OPACITY)
    }

    /** All texts of a widget look the same as long as the wallpaper behind it is similar everywhere. */
    private fun findWallpaper(area: RectF): Int {
        if (!behind.isExact || !area.intersects(0f, 0f, host.width.toFloat(), host.height.toFloat())) return wallpaper
        val here = behind.getColor(host, area)
        return if (abs(ColorUtils.calculateLuminance(here) - ColorUtils.calculateLuminance(wallpaper)) < SIMILAR) wallpaper else here
    }

    /** Draws a small picture of the [area] and reads its [pixels]. Returns false if that's not possible. */
    private fun draw(content: List<Layer>, area: RectF): Boolean = try {
        sample.eraseColor(Color.TRANSPARENT)
        content.forEach { layer ->
            val count = if (layer.opacity < 1f) canvas.saveLayerAlpha(null, (layer.opacity * 255).toInt()) else canvas.save()
            canvas.scale(SIZE / area.width(), SIZE / area.height())
            canvas.translate(layer.area.left - area.left, layer.area.top - area.top)
            canvas.clipRect(0f, 0f, layer.area.width(), layer.area.height())
            if (layer.matrix != null) {
                canvas.translate(layer.left.toFloat(), layer.top.toFloat())
                canvas.concat(layer.matrix)
            } else if (layer.drawable.bounds.isEmpty) {
                // The view does the same right before it draws it
                layer.drawable.setBounds(0, 0, layer.area.width().toInt(), layer.area.height().toInt())
            }
            layer.drawable.draw(canvas)
            canvas.restoreToCount(count)
        }
        sample.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        true
    } catch (e: RuntimeException) {
        // Some pictures are only in the memory of the graphics chip
        Log.d(TAG, "Can't look at a picture of the widget", e)
        canvas.restoreToCount(1)
        false
    }

    companion object {
        private const val TAG = "ReadableTexts"
        private const val SIZE = 16
        private const val LEAST_TIME = 250L
        private const val LEAST_OPACITY = 0.05f

        /** Of 255. The widget only makes the glass a bit darker or lighter with less than this. */
        private const val MOST_OPACITY = 110

        /** How much of its area a symbol can cover. */
        private const val MOST_OF_SYMBOL = 0.7f

        /** Of the luminance, which goes from 0 to 1. */
        private const val MOST_DIFFERENCE = 0.45
        private const val SIMILAR = 0.25

        // Only used on the main thread
        private val sample by lazy { Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888) }
        private val canvas by lazy { Canvas(sample) }
        private val pixels = IntArray(SIZE * SIZE)

        /** Returns null if the widget stays as its app made it. */
        @JvmStatic
        fun create(host: AppWidgetHostView, info: AppWidgetProviderInfo?, glass: WidgetGlass?): ReadableTexts? {
            // The launcher's own widgets know what they're on
            if (info == null || info.provider.packageName == host.context.packageName) return null
            return if (UltimateSettings.get(host.context).readableWidgetTexts.value) ReadableTexts(host, glass) else null
        }
    }
}
