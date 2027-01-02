package app.ultimatelauncher.home

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.AnyThread
import androidx.annotation.UiThread
import androidx.lifecycle.Lifecycle
import app.ultimatelauncher.crash.Trouble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Starts the home screen again after a change of the theme, the colors or some settings. Often several things ask for it
 * at almost the same time, and each start loads everything again. So this waits until nothing else changes, and does it
 * once for all of them.
 *
 * If there's a reason for another start right after each one, the breaks between them get longer. The home screen would
 * be empty all the time otherwise.
 */
@UiThread
object HomeRestarts {
    /** Long enough for everything that belongs to one change. */
    private const val PAUSE = 60L

    /** Nobody sees the home screen then, so there's time for more changes. */
    private const val PAUSE_BEHIND_APPS = 500L

    /** Another start this soon wasn't the wish of the user. */
    private const val SOON = 5_000L

    /** Android can tell about the colors of a new wallpaper in several steps. */
    private const val MOST_IN_A_ROW = 3
    private const val FIRST_BREAK = 4_000L
    private const val LONGEST_BREAK = 120_000L

    private val handler = Handler(Looper.getMainLooper())

    /** The home screen that has to start again. A newer one already knows about the change. */
    private var waiting: HomeActivity? = null

    /** The one that Android replaces right now. That takes a moment. */
    private var ending: HomeActivity? = null
    private var last = -SOON
    private var inARow = 0
    private var holds = 0

    /** Whether the home screen that is there now will soon be replaced. */
    val isWaiting get() = waiting != null || ending != null || holds > 0

    fun request(home: HomeActivity) {
        if (waiting == null) inARow = if (SystemClock.uptimeMillis() - last < SOON) inARow + 1 else 0
        waiting = home
        Trouble.noteRequest()
        plan(if (home.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) PAUSE else PAUSE_BEHIND_APPS)
    }

    /** Call this before the [home] screen gets visible. The user has changed something in the settings and wants to see it. */
    fun onReturn(home: HomeActivity) {
        if (waiting !== home) return
        inARow = 0
        plan(PAUSE)
    }

    fun onDestroy(home: HomeActivity) {
        if (waiting === home) waiting = null
        if (ending === home) ending = null
    }

    /** Runs a [change] that would need several starts, and does it once afterwards. */
    @AnyThread
    suspend fun <T> holdBack(change: suspend () -> T): T = withContext(Dispatchers.Main.immediate) {
        holds++
        try {
            change()
        } finally {
            holds--
            // The user wants to see this change now, whatever happened before
            inARow = 0
            if (waiting != null) plan(PAUSE)
        }
    }

    private fun plan(pause: Long) {
        handler.removeCallbacksAndMessages(null)
        if (holds == 0) handler.postDelayed(::restart, maxOf(pause, last + findBreak() - SystemClock.uptimeMillis()))
    }

    private fun findBreak() = if (inARow <= MOST_IN_A_ROW) 0 else (FIRST_BREAK shl (inARow - MOST_IN_A_ROW - 1).coerceAtMost(8)).coerceAtMost(LONGEST_BREAK)

    private fun restart() {
        val home = waiting ?: return
        waiting = null
        if (home.isDestroyed || home.isFinishing) return
        last = SystemClock.uptimeMillis()
        Trouble.note("home screen starts again, $inARow in a row")
        ending = home
        home.recreateNow()
    }
}
