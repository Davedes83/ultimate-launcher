package app.ultimatelauncher.widgets

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import androidx.core.view.children
import androidx.core.view.isVisible
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import kotlin.math.roundToInt

/**
 * The corners of a widget. Android lets a launcher cut off corners, so a widget can always become rounder than its
 * app wanted. To make it less round, the background that it draws itself has to change too.
 */
class WidgetCorners private constructor(private val host: AppWidgetHostView, private val radius: Float) {
    private val margin = MAX_MARGIN * host.resources.displayMetrics.density
    private val rounded = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, limit(radius, view.width, view.height))
    }
    private var isWaiting = false

    /** Gives everything that is as large as the widget the chosen corners. */
    fun apply() {
        if (host.width > 0) host.children.forEach { applyTo(it, 0f, 0f) }
    }

    /** The app of the widget can change it at any time. This comes right before it's drawn. */
    fun onContentChanged() {
        if (isWaiting) return
        isWaiting = true
        host.postOnAnimation {
            isWaiting = false
            apply()
        }
    }

    private fun applyTo(view: View, left: Float, top: Float) {
        // Widgets in a stack round their own corners. Two at the same view would never come to an end
        if (view is AppWidgetHostView) return
        val x = left + view.left
        val y = top + view.top
        if (!view.isVisible || !(view.id == android.R.id.background || coversWidget(x, y, view))) return
        view.background?.let(::round)
        if (view is ImageView) view.drawable?.let(::round)
        if (view.clipToOutline && view.outlineProvider !== rounded) view.outlineProvider = rounded
        if (view is ViewGroup) view.children.forEach { applyTo(it, x - view.scrollX, y - view.scrollY) }
    }

    private fun coversWidget(x: Float, y: Float, view: View) = x <= host.paddingLeft + margin &&
        y <= host.paddingTop + margin &&
        x + view.width >= host.width - host.paddingRight - margin &&
        y + view.height >= host.height - host.paddingBottom - margin

    private fun round(drawable: Drawable) {
        when (drawable) {
            is GradientDrawable -> if (drawable.shape == GradientDrawable.RECTANGLE && (drawable.cornerRadii != null || drawable.cornerRadius != radius)) {
                (drawable.mutate() as GradientDrawable).cornerRadius = radius
            }

            is LayerDrawable -> repeat(drawable.numberOfLayers) { index -> drawable.getDrawable(index)?.let(::round) }

            is DrawableWrapper -> drawable.drawable?.let(::round)
        }
    }

    companion object {
        /** The largest radius that can be chosen, in dp. */
        const val MAX = 60

        /** In dp. A background may be a bit smaller than the widget. */
        private const val MAX_MARGIN = 10

        /** The radius in dp that widgets have on this phone. */
        fun getPhoneRadius(context: Context): Int {
            val id = if (Utilities.ATLEAST_S) android.R.dimen.system_app_widget_background_radius else R.dimen.enforced_rounded_corner_max_radius
            return (context.resources.getDimension(id) / context.resources.displayMetrics.density).roundToInt().coerceIn(0, MAX)
        }

        /** In pixels, or 0 if widgets keep the shape that their app gave them. */
        @JvmStatic
        fun getRadius(context: Context): Float = with(UltimateSettings.get(context)) {
            if (roundedWidgets.value) widgetCorners.value * context.resources.displayMetrics.density else 0f
        }

        /** Whether the user wants other corners than widgets have on this phone. Then it doesn't matter what their apps want. */
        @JvmStatic
        fun isChosen(context: Context): Boolean = with(UltimateSettings.get(context)) { roundedWidgets.value && widgetCorners.isSet }

        /** Returns null if the [host] keeps the background that it has. */
        @JvmStatic
        fun create(host: AppWidgetHostView): WidgetCorners? = if (isChosen(host.context)) WidgetCorners(host, getRadius(host.context)) else null

        /** A [radius] that fits into this size. */
        @JvmStatic
        fun limit(radius: Float, width: Int, height: Int) = radius.coerceAtMost(minOf(width, height) / 2f)
    }
}
