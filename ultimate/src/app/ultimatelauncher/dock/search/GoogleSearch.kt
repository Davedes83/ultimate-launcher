package app.ultimatelauncher.dock.search

import android.app.Activity
import android.app.ActivityOptions
import android.app.PendingIntent
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.res.Resources
import android.os.Bundle
import android.view.View
import android.view.View.MeasureSpec
import android.widget.Toast
import androidx.core.content.edit
import androidx.core.view.descendants
import androidx.core.view.isVisible
import app.ultimatelauncher.util.tapIntent
import app.ultimatelauncher.widgets.ExtraWidgetHost
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import com.android.launcher3.Utilities
import kotlinx.coroutines.delay

/**
 * Opens the search field of the Google app, together with the keyboard.
 *
 * The Google app answers other requests with its home page. So this does what a tap on Google's own search widget
 * does. That widget isn't shown anywhere, and it doesn't get any news.
 */
class GoogleSearch private constructor(private val context: Context) {

    private val prefs = LauncherPrefs.getDevicePrefs(context)
    private val host = ExtraWidgetHost(context, HOST_ID)

    /** Google can change its widgets, so that none of them has a button for the search any more. */
    private var hasNoButton = false

    init {
        // Until version 0.15.1, this could also be another widget of Google
        val old = prefs.getInt(OLD_WIDGET, -1)
        if (old != -1) {
            AppWidgetHost(context, OLD_HOST_ID).deleteAppWidgetId(old)
            prefs.edit { remove(OLD_WIDGET) }
        }
    }

    /** Adds the widget if Android allows it, so that it's ready for the first tap. */
    fun prepare() {
        if (findAdded() == null) findWidgets(context).firstOrNull()?.let(::add)
    }

    /** Returns false if it can't be opened this way. */
    suspend fun open(activity: Activity): Boolean {
        if (hasNoButton) return false
        val widgets = findWidgets(context)
        if (widgets.isEmpty()) return false
        if (findAdded() == null && add(widgets.first()) == null && !askToAdd(activity, widgets.first())) return false
        val added = findAdded()
        // The one that worked before comes first
        val button = widgets.sortedBy { it.provider != added?.provider }.firstNotNullOfOrNull { findButton(it) }
        if (button == null) {
            hasNoButton = true
            return false
        }
        press(button, activity)
        return true
    }

    private fun findAdded() = host.getInfo(prefs.getInt(WIDGET, -1))

    private fun add(info: AppWidgetProviderInfo): Int? {
        val widgetId = host.addSilently(info, SIZE) ?: return null
        save(widgetId)
        return widgetId
    }

    private fun save(widgetId: Int) {
        prefs.getInt(WIDGET, -1).takeIf { it != -1 }?.let(host::deleteWidget)
        prefs.edit { putInt(WIDGET, widgetId) }
    }

    /** Android asks whether the launcher may use widgets, if the user hasn't allowed that for all of them. */
    private suspend fun askToAdd(activity: Activity, info: AppWidgetProviderInfo): Boolean {
        if (prefs.getBoolean(WAS_ASKED, false)) return false
        prefs.edit { putBoolean(WAS_ASKED, true) }
        Toast.makeText(activity, R.string.google_search_allow_widget, Toast.LENGTH_LONG).show()
        save(host.askToAdd(activity, info, SIZE) ?: return false)
        return true
    }

    private suspend fun findButton(info: AppWidgetProviderInfo): PendingIntent? {
        val widgetId = if (findAdded()?.provider == info.provider) prefs.getInt(WIDGET, -1) else add(info) ?: return null
        // A new widget is still empty
        repeat(NEW_WIDGET_TRIES) {
            findButton(host.createView(context, widgetId, info))?.let { return it }
            delay(100)
        }
        return null
    }

    /** The search field is the largest button of the widget. The others open the home page, the voice search and the camera. */
    private fun findButton(widget: AppWidgetHostView): PendingIntent? {
        val density = context.resources.displayMetrics.density
        val width = (WIDTH * density).toInt()
        val height = (HEIGHT * density).toInt()
        widget.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        widget.layout(0, 0, width, height)
        return widget.descendants
            .filter { it.isVisible && it.tapIntent?.creatorPackage == PACKAGE }
            .filterNot { button -> OTHER_BUTTONS.any { it in getIdName(button) } }
            .maxByOrNull { it.width * it.height }
            ?.tapIntent
    }

    private fun getIdName(view: View) = try {
        view.resources.getResourceEntryName(view.id)
    } catch (_: Resources.NotFoundException) {
        ""
    }

    private fun press(button: PendingIntent, activity: Activity) {
        val options = ActivityOptions.makeBasic()
        if (Utilities.ATLEAST_U) options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        if (Utilities.ATLEAST_S && !button.isActivity) {
            button.send(activity, 0, null, null, null, null, options.toBundle())
        } else {
            activity.startIntentSender(button.intentSender, null, 0, 0, 0, options.toBundle())
        }
    }

    companion object {
        const val PACKAGE = "com.google.android.googlequicksearchbox"
        private const val HOST_ID = 1033
        private const val WIDGET = "google_search_widget"
        private const val WAS_ASKED = "google_search_widget_asked"
        private const val OLD_HOST_ID = 1028
        private const val OLD_WIDGET = "hotseatWidgetId"
        private const val NEW_WIDGET_TRIES = 25

        /** Parts of the names of buttons. */
        private val OTHER_BUTTONS = listOf("logo", "voice", "lens", "shortcut")

        /** The size of a search bar in dp. */
        private const val WIDTH = 360
        private const val HEIGHT = 56
        private val SIZE = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WIDTH)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, WIDTH)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, HEIGHT)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, HEIGHT)
        }

        /** The best ones first. There can be others, which are empty for example. */
        private val KNOWN = listOf(
            ComponentName(PACKAGE, "com.google.android.apps.gsa.staticplugins.searchwidget.GoogleSearchWidgetProvider"),
            ComponentName(PACKAGE, "com.google.android.googlequicksearchbox.SearchWidgetProvider"),
        )

        private var instance: GoogleSearch? = null

        fun getInstance(context: Context) = instance ?: GoogleSearch(context.applicationContext).also { instance = it }

        /** The widgets with a search field. */
        fun findWidgets(context: Context): List<AppWidgetProviderInfo> = AppWidgetManager.getInstance(context)
            .getInstalledProvidersForPackage(PACKAGE, null)
            .filter { it.provider in KNOWN || it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_SEARCHBOX != 0 }
            .sortedBy { info -> KNOWN.indexOf(info.provider).takeIf { it != -1 } ?: KNOWN.size }
    }
}
