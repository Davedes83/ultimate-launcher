package app.ultimatelauncher.util

import android.app.Activity
import android.app.Application
import android.app.Application.ActivityLifecycleCallbacks
import android.os.Bundle
import android.view.Window
import com.android.launcher3.logging.FileLog
import java.util.WeakHashMap

/**
 * Keeps the launcher from crashing when it comes back on phones up to Android 15. After a change like another language,
 * Android makes an activity again in its old window. If that window was closed in the meantime, Android doesn't notice and
 * stops the app. So such a window is opened again right before.
 */
class LostWindows : ActivityLifecycleCallbacks {
    /** Those that were open at some time. A new one is opened by Android itself. */
    private val opened = WeakHashMap<Window, Unit>()

    private fun remember(window: Window): Boolean {
        val isOpen = window.peekDecorView()?.isAttachedToWindow == true
        if (isOpen) opened[window] = Unit
        return isOpen
    }

    // Android opens the window of a new activity between these two
    override fun onActivityPaused(activity: Activity) {
        remember(activity.window)
    }

    override fun onActivityResumed(activity: Activity) {
        val window = activity.window
        if (remember(window) || window !in opened || activity.isFinishing || activity.isDestroyed) return
        try {
            activity.windowManager.addView(window.decorView, window.attributes)
            FileLog.w("LostWindows", "Opened the window of ${activity.localClassName} again")
        } catch (e: RuntimeException) {
            FileLog.w("LostWindows", "The window of ${activity.localClassName} is gone", e)
        }
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    companion object {
        fun watch(app: Application) = app.registerActivityLifecycleCallbacks(LostWindows())
    }
}
