package app.ultimatelauncher.checkup

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.content.Context
import android.os.Process
import android.os.SystemClock
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/**
 * How long the home screen took to be there with everything on it, after it had to be built from nothing. Only the times of
 * version 37 have no [version].
 */
@Serializable
data class StartTime(val millis: Int, val version: Int = 37)

/**
 * Measures each start of the launcher. Android ends an app that it needs the memory of, so that happens more often than the
 * phone starts.
 */
object StartTimer {
    private const val KEPT = 10

    /** A longer time means that the phone was asleep or locked in between. */
    private const val LONGEST = 20_000L

    /** Something else could need the launcher while the home screen isn't there, for example its settings. */
    private const val LONGEST_WAIT = 4_000L

    /** When the user began to wait for the home screen, or null if nobody waits for it. */
    private var startedAt: Long? = null

    /** Only the first home screen has to load everything. */
    private var isFirst = true

    private val isHomeReady = MutableStateFlow(false)

    fun onProcessStart() {
        val state = RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        if (state.importance == RunningAppProcessInfo.IMPORTANCE_FOREGROUND) startedAt = Process.getStartUptimeMillis()
    }

    /**
     * Android also starts the launcher for a widget, a notification or the dynamic panel in other apps. Then the wait only
     * begins here, when the user wants to see the home screen.
     */
    fun onHomeCreated() {
        if (isFirst && startedAt == null) startedAt = SystemClock.uptimeMillis()
        isFirst = false
    }

    /** Call this when the user sees all icons. Only the first time counts. */
    fun onHomeReady(context: Context) {
        isHomeReady.value = true
        val start = startedAt ?: return
        startedAt = null
        val millis = SystemClock.uptimeMillis() - start
        if (millis > LONGEST) return
        val times = UltimateSettings.get(context).startTimes
        times.set((times.value + StartTime(millis.toInt(), BuildConfig.VERSION_CODE)).takeLast(KEPT))
    }

    /** For work that shouldn't slow down the start. */
    suspend fun waitForHome() {
        if (!isHomeReady.value) withTimeoutOrNull(LONGEST_WAIT) { isHomeReady.first { it } }
    }

    /** The one in the middle of the last starts with this version, or null if there wasn't one yet. */
    fun getUsual(times: List<StartTime>): Int? {
        val own = times.filter { it.version == BuildConfig.VERSION_CODE }.map { it.millis }.sorted()
        return own.getOrNull(own.size / 2)
    }
}
