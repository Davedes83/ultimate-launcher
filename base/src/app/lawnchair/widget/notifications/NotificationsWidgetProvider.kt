package app.lawnchair.widget.notifications

import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import app.ultimatelauncher.widgets.notifications.NotificationsWidgetView
import com.android.launcher3.BuildConfig

/** The widget that a user adds to the home screen. The launcher shows a [NotificationsWidgetView] for it. With another name, Android would remove it from all home screens. */
class NotificationsWidgetProvider : AppWidgetProvider() {

    companion object {
        @JvmField
        val componentName = ComponentName(BuildConfig.APPLICATION_ID, NotificationsWidgetProvider::class.java.name)
    }
}
