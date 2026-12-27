package app.ultimatelauncher.glass

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import app.lawnchair.widget.notifications.NotificationsWidgetProvider
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.widgets.stack.WidgetStacks
import com.android.launcher3.widget.LauncherWidgetHolder

/** Which widgets the user wants glass for, while widgets are made of glass. */
object GlassWidgets {

    /** The launcher's other widgets have no background, and a stack only contains others. */
    fun canHaveGlass(context: Context, provider: ComponentName) = provider.packageName != context.packageName || provider == NotificationsWidgetProvider.componentName

    fun hasGlass(context: Context, id: Int, provider: ComponentName): Boolean {
        val without = UltimateSettings.get(context).widgetsWithoutGlass.value
        return getKey(context, id, provider) !in without && provider.flattenToShortString() !in without
    }

    /** The widget has to be shown again after this. */
    fun setGlass(context: Context, id: Int, provider: ComponentName, isOn: Boolean) {
        val setting = UltimateSettings.get(context).widgetsWithoutGlass
        val key = getKey(context, id, provider)
        val kind = provider.flattenToShortString()
        var without = setting.value
        if (key != kind && kind in without) {
            val others = findIds(context, provider).map { getKey(context, it, provider) }
            without = without - kind + others
        }
        setting.set(if (isOn) without - key else without + key)
    }

    /** All widgets on the home screen and in stacks. */
    fun findIds(context: Context) = listOf(LauncherWidgetHolder.APPWIDGET_HOST_ID, WidgetStacks.HOST_ID).flatMap { findIds(context, it) }

    fun findIds(context: Context, hostId: Int): List<Int> = AppWidgetHost(context, hostId).appWidgetIds.toList()

    private fun findIds(context: Context, provider: ComponentName): List<Int> {
        val manager = AppWidgetManager.getInstance(context)
        return findIds(context).filter { manager.getAppWidgetInfo(it)?.provider == provider }
    }

    /**
     * Each widget has a number, so that one of two that are the same can be without glass. Version 0.14.0 and
     * older only saved the class, for all widgets of this kind. The launcher's own widget still does it,
     * because its parts don't know their number.
     */
    private fun getKey(context: Context, id: Int, provider: ComponentName) = if (provider.packageName == context.packageName) provider.flattenToShortString() else "#$id"
}
