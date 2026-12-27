package app.ultimatelauncher.ease

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Launcher

/**
 * What screen readers offer for the home screen itself. They use swipes for something else, so there has to be another
 * way to everything that needs one.
 */
object HomeAccess {

    fun getActions(context: Context) = listOfNotNull(
        SimpleAction.SEARCH_APPS,
        SimpleAction.APP_DRAWER,
        SimpleAction.SIDE_DOCK.takeIf { UltimateSettings.get(context).sideDock.value },
    )

    @JvmStatic
    fun addActions(info: AccessibilityNodeInfo, context: Context) = getActions(context).forEach {
        info.addAction(AccessibilityAction(it.label, context.getString(it.label)))
    }

    /** Returns whether the [id] is one of these actions. */
    @JvmStatic
    fun run(launcher: Launcher, id: Int): Boolean {
        val action = getActions(launcher).firstOrNull { it.label == id } ?: return false
        (launcher as HomeActivity).gestures.run(action)
        return true
    }
}
