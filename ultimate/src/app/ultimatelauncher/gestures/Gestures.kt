package app.ultimatelauncher.gestures

import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.home.RecentsProvider
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.util.DisplayController
import com.android.launcher3.util.MSDLPlayerWrapper
import com.android.launcher3.util.NavigationMode
import com.google.android.msdl.data.model.MSDLToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Does what the user chose for the gestures on the home screen. */
class Gestures(private val launcher: HomeActivity) {

    private val settings = UltimateSettings.get(launcher)

    /** Whether fingers that move down start an action right now. The search comes from the top then. */
    var isSwipingDown = false
        private set

    fun onDoubleTap() = run(settings.doubleTapAction)

    fun onBackPressed() = run(settings.backAction, vibrates = false)

    /** With gesture navigation, a home press on the home screen is a swipe up from the bottom edge. */
    fun onHomePressed() {
        val isSwipe = DisplayController.getNavigationMode(launcher) == NavigationMode.NO_BUTTON
        run(if (isSwipe) settings.bottomEdgeAction else settings.homeAction, vibrates = RecentsProvider.isActive)
    }

    fun run(setting: Setting<Action>, vibrates: Boolean = true) = run(setting.value, vibrates = vibrates)

    /** Runs the [action] of a swipe down. */
    fun runDown(action: Action, vibrates: Boolean = true) {
        // It starts before this returns
        isSwipingDown = true
        run(action, vibrates = vibrates)
        isSwipingDown = false
    }

    /** @param source the icon that was swiped, if there is one. */
    @JvmOverloads
    fun run(action: Action, source: View? = null, vibrates: Boolean = false) {
        if (action == SimpleAction.NOTHING) return
        if (vibrates) MSDLPlayerWrapper.INSTANCE.get(launcher).playToken(MSDLToken.SWIPE_THRESHOLD_INDICATOR)
        launcher.lifecycleScope.launch {
            try {
                action.run(launcher, source)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Mostly an app or a screen of the settings that this phone doesn't have
                Log.w("Gestures", "$action failed", e)
                Toast.makeText(launcher, R.string.action_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
