package app.ultimatelauncher.widgets

import android.annotation.SuppressLint
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.LauncherApps
import com.android.launcher3.Utilities
import com.android.launcher3.model.WidgetItem
import com.android.launcher3.model.data.PackageItemInfo
import com.android.launcher3.widget.WidgetSections

/** What the list of widgets shows for apps that the user doesn't know, or that hide their widgets. */
object WidgetList {

    /** The app behind Now brief. It also has a widget that stays empty outside of Samsung's own home screen. */
    private const val SAMSUNG_SUGGESTIONS = "com.samsung.android.smartsuggestions"

    /**
     * Whether a widget is only there for the phone's own home screen. The list shows widgets that hide, since
     * most of them work. But one without a name and a preview isn't meant to be chosen by anyone.
     */
    @SuppressLint("NewApi")
    @JvmStatic
    fun isInternal(context: Context, item: WidgetItem): Boolean {
        val info = item.widgetInfo ?: return false
        val isSamsung = info.provider.packageName == SAMSUNG_SUGGESTIONS
        val isHidden = info.getWidgetFeatures() and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0
        if (!isHidden && !isSamsung) return false
        val hasPreview = Utilities.ATLEAST_S && info.previewLayout != 0 || info.previewImage != 0 && info.previewImage != info.icon
        if (hasPreview && !isSamsung) return false
        val appName = info.getApplicationInfo()?.loadLabel(context.packageManager)?.toString()?.trim()
        return item.label.isNullOrBlank() || item.label.trim() == appName
    }

    /**
     * The name above the [widgets] of an app, or null for the name of the app. An app that isn't in the app
     * drawer means nothing to the user, so its only widget is the better name.
     */
    @JvmStatic
    fun getTitle(context: Context, app: PackageItemInfo, widgets: List<WidgetItem>): String? {
        if (app.widgetCategory != WidgetSections.NO_CATEGORY) return null
        val name = widgets.singleOrNull()?.label?.trim()
        if (name.isNullOrEmpty()) return null
        val isInDrawer = context.getSystemService(LauncherApps::class.java).getActivityList(app.packageName, app.user).isNotEmpty()
        return name.takeUnless { isInDrawer }
    }
}
