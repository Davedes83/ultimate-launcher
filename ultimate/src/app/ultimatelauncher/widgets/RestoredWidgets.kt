package app.ultimatelauncher.widgets

import android.content.Context
import app.ultimatelauncher.backup.SavedWidgets
import com.android.launcher3.Launcher
import com.android.launcher3.model.data.LauncherAppWidgetInfo
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import com.android.launcher3.widget.LauncherWidgetHolder
import com.android.launcher3.widget.PendingAddWidgetInfo
import com.android.launcher3.widget.PendingAppWidgetHostView
import com.android.launcher3.widget.WidgetAddFlowHandler
import com.android.launcher3.widget.WidgetManagerHelper

/**
 * After a backup was restored, Android has to give the launcher each of its widgets again. If the user hasn't
 * allowed that for good, the widgets wait on the home screen until the user taps one of them.
 */
object RestoredWidgets {

    /**
     * Gives a restored widget a number of this phone if it has none yet. Android forgets numbers that aren't used
     * when the phone restarts, then it gets another one. Returns whether it has a new number.
     */
    @JvmStatic
    fun allocateId(context: Context, item: LauncherAppWidgetInfo): Boolean {
        val oldId = item.appWidgetId
        val hadNumber = item.hasRestoreFlag(LauncherAppWidgetInfo.FLAG_ID_ALLOCATED)
        val host = LauncherWidgetHolder.newInstance(context)
        try {
            if (hadNumber && oldId in host.appWidgetIds) return false
            item.appWidgetId = host.allocateAppWidgetId()
        } finally {
            host.destroy()
        }
        item.restoreStatus = item.restoreStatus or LauncherAppWidgetInfo.FLAG_ID_ALLOCATED
        if (hadNumber) {
            SavedWidgets.move(context, oldId, item.appWidgetId, item.providerName)
        } else {
            SavedWidgets.onNewId(context, oldId, item.appWidgetId, item.providerName)
        }
        return true
    }

    /** Widgets with optional settings are ready right away. */
    @JvmStatic
    fun needsSetup(widget: LauncherAppWidgetProviderInfo) = WidgetAddFlowHandler(widget).needsConfigure()

    /** The state of a [widget] that Android has just given to the launcher. */
    @JvmStatic
    fun getState(widget: LauncherAppWidgetProviderInfo) = if (needsSetup(widget)) LauncherAppWidgetInfo.FLAG_UI_NOT_READY else LauncherAppWidgetInfo.RESTORE_COMPLETED

    /** Adds all widgets that are waiting. Returns false if there are none or if Android wants to ask the user first. */
    @JvmStatic
    fun addAll(launcher: Launcher): Boolean {
        val waiting = mutableListOf<LauncherAppWidgetInfo>()
        launcher.workspace.mapOverItems { item, view ->
            if (item is LauncherAppWidgetInfo && view is PendingAppWidgetHostView && item.isWaiting()) waiting += item
            false
        }
        return waiting.count { add(launcher, it) } > 0
    }

    private fun LauncherAppWidgetInfo.isWaiting() = hasRestoreFlag(LauncherAppWidgetInfo.FLAG_ID_NOT_VALID) &&
        hasRestoreFlag(LauncherAppWidgetInfo.FLAG_ID_ALLOCATED) &&
        !hasRestoreFlag(LauncherAppWidgetInfo.FLAG_PROVIDER_NOT_READY)

    private fun add(launcher: Launcher, item: LauncherAppWidgetInfo): Boolean {
        val helper = WidgetManagerHelper(launcher)
        val widget = helper.findProvider(item.providerName, item.user) ?: return false
        val options = PendingAddWidgetInfo(widget, item.sourceContainer).apply {
            spanX = item.spanX
            spanY = item.spanY
            minSpanX = item.minSpanX
            minSpanY = item.minSpanY
        }.getDefaultSizeOptions(launcher)
        if (!helper.bindAppWidgetIdIfAllowed(item.appWidgetId, widget, options)) return false
        launcher.completeRestoreAppWidget(item.appWidgetId, getState(widget))
        return true
    }
}
