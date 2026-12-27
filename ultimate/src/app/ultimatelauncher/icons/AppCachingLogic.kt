package app.ultimatelauncher.icons

import android.content.Context
import android.content.pm.LauncherActivityInfo
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.icons.cache.CachingLogic
import com.android.launcher3.icons.cache.LauncherActivityCachingLogic
import com.android.launcher3.util.ComponentKey

/** Saves an app's icon the way that Google's code does, but with the name that the user gave it. */
class AppCachingLogic private constructor(context: Context) : CachingLogic<LauncherActivityInfo> by LauncherActivityCachingLogic {

    private val names = UltimateSettings.get(context).customAppName

    override fun getLabel(item: LauncherActivityInfo): CharSequence? = names[ComponentKey(item.componentName, item.user)]?.takeIf { it.isNotEmpty() } ?: item.label

    companion object {
        @Volatile
        private var instance: AppCachingLogic? = null

        @JvmStatic
        fun get(context: Context) = instance ?: AppCachingLogic(context).also { instance = it }
    }
}
