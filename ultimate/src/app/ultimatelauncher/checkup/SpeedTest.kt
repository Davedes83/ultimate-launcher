package app.ultimatelauncher.checkup

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.view.FrameMetrics
import android.view.Window
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BuildConfig
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.Executors
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/** How many of the pictures of a movement came too late, so that one could see it stutter. */
@Serializable
data class Smoothness(val frames: Int = 0, val late: Int = 0) {
    /** From 0 to 100, or null if nothing moved. */
    val percent get() = if (frames == 0) null else ((frames - late) * 100f / frames).roundToInt()

    operator fun plus(other: Smoothness) = Smoothness(frames + other.frames, late + other.late)
}

/**
 * What a test found out at the [time]. Only results of version 0.23.0 have no [version], and no [costs], which are the ids
 * of each [Cost] that was on.
 */
@Serializable
data class SpeedResult(
    val time: Long,
    val pages: Smoothness,
    val drawer: Smoothness,
    val folders: Smoothness,
    val version: String = "0.23.0",
    val costs: List<String>? = null,
) {
    val all get() = pages + drawer + folders
}

/**
 * Turns the pages of the home screen, and opens the app drawer and a folder a few times. Meanwhile it counts how many pictures
 * came too late. Nothing measures them outside of this test.
 */
class SpeedTest private constructor(private val launcher: HomeActivity) {
    private var counted = Smoothness()

    private val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        // The first picture of a window isn't a part of a movement
        if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
        val isLate = metrics.getMetric(FrameMetrics.TOTAL_DURATION) > metrics.getTimeLimit()
        synchronized(this) { counted += Smoothness(1, if (isLate) 1 else 0) }
    }

    private val frameNanos = (NANOS / (launcher.display?.refreshRate ?: 60f)).toLong()

    private fun FrameMetrics.getTimeLimit() = if (Utilities.ATLEAST_S) getMetric(FrameMetrics.DEADLINE) else frameNanos

    private fun takeCounted() = synchronized(this) { counted.also { counted = Smoothness() } }

    private suspend fun run() {
        val state = launcher.stateManager
        val window = launcher.window ?: return
        // Android may have closed the home screen while the settings were open
        withTimeoutOrNull(LONGEST_WAIT) { while (launcher.isWorkspaceLoading) delay(PAUSE) }
        AbstractFloatingView.closeAllOpenViews(launcher, false)
        state.goToState(LauncherState.NORMAL, false)
        delay(PAUSE)
        window.addOnFrameMetricsAvailableListener(listener, Handler(Executors.UI_HELPER_EXECUTOR.looper))
        try {
            takeCounted()
            val pages = measurePages()
            val drawer = measureDrawer()
            val folders = measureFolder()
            val results = UltimateSettings.get(launcher).speedResults
            val result = SpeedResult(System.currentTimeMillis(), pages, drawer, folders, BuildConfig.VERSION_NAME, Costs.find(launcher).map { it.id })
            results.set((results.value + result).takeLast(KEPT))
        } finally {
            window.removeOnFrameMetricsAvailableListener(listener)
        }
        launcher.startActivity(SettingsActivity.createIntent(launcher, Route.Checkup))
    }

    private suspend fun measurePages(): Smoothness {
        val workspace = launcher.workspace
        val first = workspace.currentPage
        if (workspace.childCount < 2) return Smoothness()
        val other = if (first + 1 < workspace.childCount) first + 1 else first - 1
        repeat(ROUNDS) {
            workspace.snapToPage(other)
            delay(MOVEMENT)
            workspace.snapToPage(first)
            delay(MOVEMENT)
        }
        return takeCounted()
    }

    private suspend fun measureDrawer(): Smoothness {
        repeat(ROUNDS) {
            launcher.stateManager.goToState(LauncherState.ALL_APPS)
            delay(MOVEMENT)
            val list = launcher.appsView.activeRecyclerView
            list.smoothScrollBy(0, list.height)
            delay(MOVEMENT)
            launcher.stateManager.goToState(LauncherState.NORMAL)
            delay(MOVEMENT)
        }
        return takeCounted()
    }

    private suspend fun measureFolder(): Smoothness {
        val folder = launcher.workspace.getFirstMatch { _: ItemInfo?, view -> view is FolderIcon } as? FolderIcon ?: return Smoothness()
        repeat(ROUNDS) {
            folder.folder.animateOpen()
            delay(MOVEMENT)
            folder.folder.close(true)
            delay(MOVEMENT)
        }
        return takeCounted()
    }

    companion object {
        private const val NANOS = 1_000_000_000f

        /** The oldest result goes away with a new one. */
        const val KEPT = 10
        private const val ROUNDS = 3
        private const val PAUSE = 800L
        private const val MOVEMENT = 700L
        private const val LONGEST_WAIT = 10_000L

        private var isWanted = false
        private var running: Job? = null

        /** Shows the home screen and starts there. */
        fun start(context: Context) {
            isWanted = true
            val home = Intent(context, HomeActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            context.startActivity(home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        /** Runs the test if the user started it in the settings. */
        fun runWaiting(launcher: HomeActivity) {
            if (!isWanted) return
            isWanted = false
            Toast.makeText(launcher, R.string.speed_test_running, Toast.LENGTH_SHORT).show()
            running = launcher.lifecycleScope.launch { SpeedTest(launcher).run() }
        }

        /** The user does something else. */
        fun stop() {
            running?.cancel()
            running = null
        }
    }
}
