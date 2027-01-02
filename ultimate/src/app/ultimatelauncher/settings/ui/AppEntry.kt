package app.ultimatelauncher.settings.ui

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Process
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import app.ultimatelauncher.apps.WorkApps
import com.android.launcher3.AppFilter
import com.android.launcher3.LauncherAppState
import com.android.launcher3.icons.BitmapRenderer
import com.android.launcher3.icons.cache.CacheLookupFlag.Companion.DEFAULT_LOOKUP_FLAG
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.pm.UserCache
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.text.Collator
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/** An app that can be opened. An app with a work profile is there twice. */
class AppEntry(val key: ComponentKey, val label: String, val icon: Bitmap, val isWork: Boolean) {
    /** How it's saved in the settings. */
    val id = key.toString()
    val packageName: String get() = key.componentName.packageName
    internal val words = words(label)
}

/** All apps in the order of the alphabet, or null until they're loaded. */
@Composable
fun rememberApps(): List<AppEntry>? {
    val context = LocalContext.current.applicationContext
    val apps by produceState<List<AppEntry>?>(null) {
        // The icons can only be loaded on this thread
        value = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) { loadApps(context) }
    }
    return apps
}

private fun loadApps(context: Context): List<AppEntry> {
    val launcherApps = context.getSystemService(LauncherApps::class.java)
    val icons = LauncherAppState.getInstance(context).iconCache
    val filter = AppFilter(context)
    val work = WorkApps.getInstance(context)
    val collator = Collator.getInstance()
    return UserCache.INSTANCE.get(context).userProfiles
        .flatMap { user ->
            try {
                launcherApps.getActivityList(null, user)
            } catch (e: SecurityException) {
                // Some Android versions don't allow it for all users
                Log.w("AppEntry", "Can't get the apps of $user", e)
                emptyList<LauncherActivityInfo>()
            }
        }
        .filter { filter.shouldShowApp(it.componentName) }
        .map { activity ->
            val info = AppInfo(context, activity, activity.user)
            icons.getTitleAndIcon(info, DEFAULT_LOOKUP_FLAG)
            // The symbol of the work profile is only drawn together with the icon
            val icon = info.bitmap.icon.let { if (activity.user == Process.myUserHandle()) it else info.newIcon(context, 0).toPicture(it.width) }
            AppEntry(ComponentKey(activity.componentName, activity.user), activity.label.toString(), icon, work.isWork(activity.user))
        }
        .sortedWith(compareBy(collator) { it.label })
}

/** Icons are in the memory of the graphics chip, so nothing else can draw them. */
private fun Drawable.toPicture(size: Int): Bitmap = BitmapRenderer.createHardwareBitmap(size, size) { canvas ->
    setBounds(0, 0, size, size)
    draw(canvas)
}
