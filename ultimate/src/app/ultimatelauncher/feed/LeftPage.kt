package app.ultimatelauncher.feed

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Process
import android.util.Log
import android.view.MotionEvent
import android.view.ViewConfiguration
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.lock.AppLock
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.systemui.plugins.shared.LauncherOverlayManager
import com.android.systemui.plugins.shared.LauncherOverlayManager.LauncherOverlayCallbacks
import com.android.systemui.plugins.shared.LauncherOverlayManager.LauncherOverlayTouchProxy
import java.io.PrintWriter

/**
 * The page left of the first home page. It slides in with the finger if its app draws it for this
 * launcher. Otherwise the swipe opens the app. No app is contacted while the page is turned off.
 */
class LeftPage(private val launcher: HomeActivity) :
    LauncherOverlayManager,
    FeedWindow.Listener {

    private val settings = UltimateSettings.get(launcher)
    private val home = HomeSlide(launcher)
    private var page: String? = null
    private var window: FeedWindow? = null
    private var isStarted = false
    private var isResumed = false
    private var isAttached = false

    /** Follows the settings. Call this once the home screen exists. */
    fun start() {
        val update = Runnable { setPage(if (settings.enableFeed.value) LeftPages.getChosen(settings.feedProvider.value) else null) }
        settings.enableFeed.onChange(launcher, update)
        settings.feedProvider.onChange(launcher, update)
        update.run()
    }

    private fun setPage(page: String?) {
        if (page == this.page) return
        this.page = page
        home.setPage(null)
        window?.close()
        window = null
        if (page != null && LeftPages.canSlideIn(launcher, page)) {
            LeftPages.findWindowVersion(launcher, page)?.let { version ->
                window = FeedWindow(launcher, page, version, this).also { it.open(isStarted, isResumed, isAttached) }
            }
        }
        onReadyChange(false)
    }

    override fun onReadyChange(isReady: Boolean) {
        val page = page
        val window = window
        val slidesIn = isReady && window != null
        val opens = !slidesIn && page != null && LeftPages.getOpenIntent(launcher, page) != null
        home.setPage(if (opens) page else null)
        launcher.setLauncherOverlay(
            when {
                slidesIn -> SlidingPage(window)
                opens -> OpeningSwipe(page)
                else -> null
            },
        )
    }

    override fun onProgress(progress: Float) = launcher.workspace.onOverlayScrollChanged(progress)

    /** Also works while the swipe to it is turned off. */
    fun openByAction() {
        val window = window
        if (window != null && launcher.workspace.hasOverlay()) window.show() else open(page ?: LeftPages.getChosen(settings.feedProvider.value))
    }

    override fun openOverlay() {
        window?.show()
    }

    override fun hideOverlay(duration: Int) {
        window?.hide(duration)
        home.comeBack()
    }

    override fun onDeviceProvideChanged() {
        window?.redraw()
    }

    override fun onAttachedToWindow() {
        isAttached = true
        window?.setAttached(true)
    }

    override fun onDetachedFromWindow() {
        isAttached = false
        window?.setAttached(false)
    }

    override fun onActivityStarted() {
        isStarted = true
        window?.setStarted(true)
    }

    override fun onActivityResumed() {
        isResumed = true
        window?.setResumed(true)
        if (!home.isLeaving) home.comeBack()
    }

    override fun onActivityPaused() {
        isResumed = false
        window?.setResumed(false)
    }

    override fun onActivityStopped() {
        isStarted = false
        window?.setStarted(false)
        home.reset()
    }

    override fun onActivityDestroyed() {
        home.hold()
        window?.close()
        window = null
    }

    override fun dump(prefix: String, w: PrintWriter) {
        w.println("${prefix}LeftPage: page=$page, slidesIn=${window != null}")
    }

    /** The app draws the page and moves it. */
    private class SlidingPage(private val window: FeedWindow) : LauncherOverlayTouchProxy {
        override fun onFlingVelocity(velocity: Float) = Unit

        override fun onOverlayMotionEvent(ev: MotionEvent, scrollProgress: Float) = when (ev.action) {
            MotionEvent.ACTION_DOWN -> window.startScroll()
            MotionEvent.ACTION_MOVE -> window.scroll(scrollProgress)
            else -> window.endScroll()
        }
    }

    /** The home screen moves away with the finger, and the app opens when the finger is lifted. */
    private inner class OpeningSwipe(private val page: String) : LauncherOverlayTouchProxy {
        private val minVelocity = ViewConfiguration.get(launcher).scaledMinimumFlingVelocity * 4
        private val isRtl = Utilities.isRtl(launcher.resources)
        private var progress = 0f
        private var velocity = 0f

        /** Comes before the finger is lifted. */
        override fun onFlingVelocity(velocity: Float) {
            this.velocity = if (isRtl) -velocity else velocity
        }

        override fun onOverlayMotionEvent(ev: MotionEvent, scrollProgress: Float) {
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    home.hold()
                    velocity = 0f
                }

                MotionEvent.ACTION_MOVE -> {
                    progress = scrollProgress.coerceIn(0f, 1f)
                    home.moveTo(progress)
                }

                else -> {
                    val opens = velocity > minVelocity || velocity > -minVelocity && progress > MIN_PROGRESS
                    if (opens) open(page) else home.comeBack()
                }
            }
        }
    }

    private fun open(page: String) {
        val intent = LeftPages.getOpenIntent(launcher, page)
        val user = Process.myUserHandle()
        when {
            intent == null -> home.comeBack()

            page == LeftPages.INFO || !AppLock.isLocked(launcher, page, user) -> open(page, intent)

            else -> {
                home.comeBack()
                AppLock.runUnlocked(launcher, page, user) { open(page, intent) }
            }
        }
    }

    private fun open(page: String, intent: Intent) {
        // Android ignores the animation for other apps, and lets them grow out of the page that is in their place then
        val animation = ActivityOptions.makeCustomAnimation(launcher, R.anim.page_fade_in, R.anim.page_stay).toBundle()
        val start = {
            try {
                launcher.startActivity(intent, animation)
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "$page can't be opened", e)
                home.comeBack()
            } catch (e: SecurityException) {
                Log.w(TAG, "$page doesn't allow this launcher", e)
                home.comeBack()
            }
        }
        // There is nothing to see of the way if a gesture opens the page from another app
        if (isStarted) home.leave(start) else start()
    }

    private companion object {
        const val TAG = "LeftPage"

        /** How far to pull for it to open, as a part of the width of the screen. */
        const val MIN_PROGRESS = 0.25f
    }
}
