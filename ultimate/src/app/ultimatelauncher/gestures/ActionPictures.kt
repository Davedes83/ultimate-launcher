package app.ultimatelauncher.gestures

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.toBitmap
import app.ultimatelauncher.colors.LauncherColors
import com.android.launcher3.LauncherAppState
import com.android.launcher3.icons.cache.CacheLookupFlag.Companion.DEFAULT_LOOKUP_FLAG
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

object ActionPictures {
    /** The icon of the app that the action opens, or null if it opens none. */
    suspend fun loadApp(context: Context, action: Action): Bitmap? = when (action) {
        is OpenApp -> action.app
        is OpenShortcut -> action.app
        else -> null
    }?.let { load(context, it) }

    // Icons can only be loaded on this thread
    private suspend fun load(context: Context, app: ComponentKey) = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) {
        val activity = context.getSystemService(LauncherApps::class.java).resolveActivity(AppInfo.makeLaunchIntent(app.componentName), app.user)
        activity?.let {
            val info = AppInfo(context, it, app.user)
            LauncherAppState.getInstance(context).iconCache.getTitleAndIcon(info, DEFAULT_LOOKUP_FLAG)
            info.bitmap.icon
        }
    }

    /** For an icon on the home screen that runs the action. */
    suspend fun loadIcon(context: Context, action: Action): Icon {
        loadApp(context, action)?.let { return Icon.createWithBitmap(it) }
        val symbol = AppCompatResources.getDrawable(context, action.icon)!!.mutate()
        symbol.setTint(LauncherColors.accent(context))
        return Icon.createWithBitmap(symbol.toBitmap())
    }
}
