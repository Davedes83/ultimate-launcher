package app.ultimatelauncher.pairs

import android.app.Activity
import android.app.ActivityOptions
import android.content.pm.LauncherApps
import android.os.Process
import android.widget.Toast
import app.ultimatelauncher.lock.AppLock
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.pages.pickApp
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.AppPairInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AppPairs {

    /** Android opens apps of a work profile only by themselves. */
    fun isPossibleFor(app: ComponentKey) = app.user == Process.myUserHandle()

    /** Asks for the second app, then puts the icon on the home screen. */
    fun create(launcher: Launcher, first: ComponentKey) {
        MainScope().launch {
            val second = pickApp(launcher, Route.PickAppForPair)?.app ?: return@launch
            if (launcher.isDestroyed) return@launch
            if (second == first || second.user != first.user) {
                Toast.makeText(launcher, R.string.app_pair_same_app, Toast.LENGTH_LONG).show()
                return@launch
            }
            val apps = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) {
                listOf(first, second).mapNotNull { load(launcher, it) }
            }
            if (apps.size < 2 || launcher.isDestroyed) return@launch
            val pair = AppPairInfo(apps.onEachIndexed { index, app -> app.rank = index })
            pair.generateTitle(launcher)
            if (!launcher.accessibilityDelegate.addToWorkspace(pair, false, null)) {
                Toast.makeText(launcher, R.string.out_of_space, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun load(launcher: Launcher, key: ComponentKey): WorkspaceItemInfo? {
        val activity = launcher.getSystemService(LauncherApps::class.java)
            .resolveActivity(AppInfo.makeLaunchIntent(key.componentName), key.user) ?: return null
        val app = AppInfo(launcher, activity, key.user)
        LauncherAppState.getInstance(launcher).iconCache.getTitleAndIcon(app, app.matchingLookupFlag)
        return app.makeWorkspaceItem(launcher)
    }

    /** Opens both apps in split screen, the first one on top or on the left. */
    fun launch(launcher: Launcher, pair: AppPairInfo) {
        val first = pair.getFirstApp().targetComponent ?: return
        val second = pair.getSecondApp().targetComponent ?: return
        val user = pair.getFirstApp().user
        AppLock.runUnlocked(launcher, first.packageName, user) {
            AppLock.runUnlocked(launcher, second.packageName, user) {
                launcher.startActivity(
                    SplitActivity.createIntent(launcher, first, second),
                    ActivityOptions.makeCustomAnimation(launcher, 0, 0).toBundle(),
                )
            }
        }
    }
}
