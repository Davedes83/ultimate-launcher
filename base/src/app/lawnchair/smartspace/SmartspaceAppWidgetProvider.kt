package app.lawnchair.smartspace

import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import com.android.launcher3.BuildConfig

/** At a Glance as a widget. With another name, Android would remove it from all home screens. */
class SmartspaceAppWidgetProvider : AppWidgetProvider() {
    companion object {
        @JvmField
        val componentName = ComponentName(BuildConfig.APPLICATION_ID, SmartspaceAppWidgetProvider::class.java.name)
    }
}
