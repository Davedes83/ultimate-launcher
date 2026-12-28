package app.ultimatelauncher

import android.view.View
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.Launcher
import com.android.launcher3.Utilities

/** Fades out the pages and the dock while something else is shown on the wallpaper. */
class HomeScreenFade(launcher: Launcher) {
    private val views: List<View> = listOfNotNull(launcher.workspace, launcher.hotseat, launcher.workspace.pageIndicator as? View, (launcher as? HomeActivity)?.sideDock?.handle)

    /** This isn't the usual alpha, which belongs to the animations of the launcher itself. */
    var alpha = if (Utilities.ATLEAST_Q) launcher.workspace.transitionAlpha else 1f
        set(value) {
            field = value
            if (Utilities.ATLEAST_Q) views.forEach { it.transitionAlpha = value }
        }
}
