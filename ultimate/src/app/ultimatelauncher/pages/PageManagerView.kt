package app.ultimatelauncher.pages

import android.content.Context
import android.graphics.Color
import android.view.MotionEvent
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import app.ultimatelauncher.HomeScreenFade
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.theme.UltimateTheme
import com.android.app.animation.Interpolators.EMPHASIZED_DECELERATE
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.views.BaseDragLayer

/** Shows all pages of the home screen at once, to move, hide, add or delete them. */
class PageManagerView private constructor(private val launcher: Launcher) : AbstractFloatingView(launcher, null) {
    private val state = PageManagerState(launcher)
    private val fade = HomeScreenFade(launcher)
    private var openPage: ManagedPage? = null
    private var isSaved = false

    init {
        layoutParams = BaseDragLayer.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { ignoreInsets = true }
        setBackgroundColor(if (Utilities.ATLEAST_Q) BACKGROUND else Color.BLACK)
        val compose = ComposeView(launcher)
        addView(compose, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        compose.setContent {
            UltimateTheme(isDark = true) {
                PageManager(state, launcher.deviceProfile.insets, onOpen = ::open, onDone = { close(true) })
            }
        }
    }

    private fun open(page: ManagedPage) {
        openPage = page
        close(true)
    }

    private fun show() {
        launcher.dragLayer.addView(this)
        mIsOpen = true
        alpha = 0f
        animate().alpha(1f).setDuration(DURATION).setInterpolator(EMPHASIZED_DECELERATE)
            .setUpdateListener { fade.alpha = 1 - alpha }
    }

    override fun handleClose(animate: Boolean) {
        if (!mIsOpen) return
        mIsOpen = false
        save()
        if (animate) {
            animate().alpha(0f).setDuration(DURATION).setInterpolator(EMPHASIZED_DECELERATE)
                .setUpdateListener { fade.alpha = 1 - alpha }
                .withEndAction { launcher.dragLayer.removeView(this) }
        } else {
            animate().cancel()
            launcher.dragLayer.removeView(this)
        }
    }

    private fun save() {
        if (isSaved) return
        isSaved = true
        state.save(openPage)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        fade.alpha = 1f
        mIsOpen = false
        // The launcher can also go away on its own, for example when the phone gets another theme
        save()
    }

    override fun isOfType(type: Int) = type and TYPE_COMPOSE_VIEW != 0

    override fun onControllerInterceptTouchEvent(ev: MotionEvent) = false

    companion object {
        private const val DURATION = 300L
        private const val BACKGROUND = 0x73000000

        /** Phones that show two pages next to each other have their pages in pairs. */
        fun isAvailable(context: Context) = !Launcher.getLauncher(context).deviceProfile.deviceProperties.isTwoPanels

        fun show(launcher: Launcher) {
            if (!isAvailable(launcher) || launcher.isWorkspaceLoading) return
            if (UltimateSettings.get(launcher).lockHomeScreen.value) {
                Toast.makeText(launcher, R.string.home_screen_locked, Toast.LENGTH_SHORT).show()
                return
            }
            // This also finishes a deletion that could still be undone
            closeAllOpenViews(launcher, false)
            if (!launcher.isInState(LauncherState.NORMAL)) launcher.stateManager.goToState(LauncherState.NORMAL, false)
            PageManagerView(launcher).show()
        }
    }
}
