package app.ultimatelauncher.widgets.popup

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.core.content.edit
import app.ultimatelauncher.widgets.ExtraWidgetHost
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.util.ComponentKey

/**
 * The widgets that pop up from an icon or a gesture. Each widget is added once and then used again
 * every time.
 */
class PopupWidgets private constructor(context: Context) {

    private val prefs = LauncherPrefs.getDevicePrefs(context)

    val host = ExtraWidgetHost(context, HOST_ID)

    /** Returns the id of the widget if it was added before and still works. */
    fun getWidgetId(key: ComponentKey): Int? = prefs.getInt(prefKey(key), AppWidgetManager.INVALID_APPWIDGET_ID)
        .takeIf { it != AppWidgetManager.INVALID_APPWIDGET_ID }
        ?.takeIf { host.getInfo(it)?.provider == key.componentName }

    /** See [ExtraWidgetHost.addWidget]. */
    suspend fun addWidget(activity: Activity, key: ComponentKey, info: AppWidgetProviderInfo): Int? {
        val widgetId = host.addWidget(activity, info) ?: return null
        prefs.edit { putInt(prefKey(key), widgetId) }
        return widgetId
    }

    private fun prefKey(key: ComponentKey) = "popup_widget:$key"

    companion object {
        private const val HOST_ID = 1029

        @Volatile
        private var instance: PopupWidgets? = null

        fun getInstance(context: Context): PopupWidgets = instance ?: synchronized(this) {
            instance ?: PopupWidgets(context.applicationContext).also { instance = it }
        }
    }
}
