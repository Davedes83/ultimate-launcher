package app.ultimatelauncher.dock.search

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import app.ultimatelauncher.widgets.ExtraWidgetHost
import com.android.launcher3.CheckLongPressHelper

/** A part of the search bar that shows the widget of an app. */
@SuppressLint("ViewConstructor")
class SearchWidgetPart private constructor(context: Context, widgetId: Int, info: AppWidgetProviderInfo) : FrameLayout(context) {

    private val host = getHost(context)
    private val widget: AppWidgetHostView = host.createView(context, widgetId, info)
    private val longPress = CheckLongPressHelper(this)

    init {
        addView(widget)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // The widget chooses its layout for this size
        val density = resources.displayMetrics.density
        val width = (w / density).toInt()
        val height = (h / density).toInt()
        @Suppress("DEPRECATION")
        post { widget.updateAppWidgetSize(null, width, height, width, height) }
    }

    /** Widgets don't get news while nobody sees them. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) host.startUpdates(this) else host.stopUpdates(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        longPress.cancelLongPress()
        host.stopUpdates(this)
    }

    /** The widget has its own buttons, so it's watched from here whether they are held. */
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        longPress.onTouchEvent(event)
        return longPress.hasPerformedLongPress()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        longPress.onTouchEvent(event)
        return true
    }

    companion object {
        /** A number that no other widget host of the launcher has. */
        private const val HOST_ID = 1032

        @SuppressLint("StaticFieldLeak") // It's the context of the app
        private var host: ExtraWidgetHost? = null

        fun getHost(context: Context) = host ?: ExtraWidgetHost(context.applicationContext, HOST_ID).also { host = it }

        /**
         * Adds the widget again if that's needed, for example on a new phone. The new number of it goes to [save].
         *
         * @return null if the widget can't be shown.
         */
        fun create(context: Context, target: SearchTarget.Widget, save: (SearchTarget) -> Unit): SearchWidgetPart? {
            val key = target.key ?: return null
            val host = getHost(context)
            val added = target.widgetId?.let(host::getInfo)?.takeIf { it.provider == key.componentName }
            if (added != null) return SearchWidgetPart(context, target.widgetId, added)
            val info = host.findProvider(key) ?: return null
            val widgetId = host.addSilently(info) ?: return null
            save(target.copy(widgetId = widgetId))
            return SearchWidgetPart(context, widgetId, info)
        }
    }
}
