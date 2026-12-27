package app.lawnchair.widget.stack

import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import app.ultimatelauncher.widgets.stack.WidgetStackView
import app.ultimatelauncher.widgets.stack.WidgetStacks
import com.android.launcher3.BuildConfig

/** The widget that a user adds to the home screen. The launcher shows a [WidgetStackView] for it. With another name, Android would remove it from all home screens. */
class WidgetStackProvider : AppWidgetProvider() {

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach(WidgetStacks.getInstance(context)::remove)
    }

    companion object {
        @JvmField
        val componentName = ComponentName(BuildConfig.APPLICATION_ID, WidgetStackProvider::class.java.name)
    }
}
