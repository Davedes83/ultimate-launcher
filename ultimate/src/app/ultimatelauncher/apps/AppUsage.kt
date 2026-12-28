package app.ultimatelauncher.apps

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.text.format.DateUtils
import android.util.Log
import androidx.annotation.WorkerThread
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import java.time.LocalDate
import java.time.ZoneId

/** How long and how often an app was open. */
data class AppUsage(val timeMs: Long, val opens: Int) {

    companion object {
        private const val TAG = "AppUsage"

        /** Apps that were opened again within this time count as opened once. */
        private const val SAME_OPEN_MS = 2_000L

        /** Returns today's usage by package, or nothing without usage access. */
        @WorkerThread
        fun getToday(context: Context): Map<String, AppUsage> {
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            return get(context, start, System.currentTimeMillis())
        }

        @WorkerThread
        fun get(context: Context, start: Long, end: Long): Map<String, AppUsage> {
            if (!UsageAccess.isGranted(context)) return emptyMap()
            val manager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
            val events = try {
                manager.queryEvents(start, end)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Couldn't read the app usage", e)
                null
            } ?: return emptyMap()

            val times = mutableMapOf<String, Long>()
            val opens = mutableMapOf<String, Int>()
            // An app can have several activities open at once, for example during a transition
            val resumedActivities = mutableMapOf<String, MutableSet<String>>()
            val resumedSince = mutableMapOf<String, Long>()
            val pausedAt = mutableMapOf<String, Long>()

            fun pause(packageName: String, time: Long) {
                val since = resumedSince.remove(packageName) ?: return
                times.merge(packageName, time - since, Long::plus)
                pausedAt[packageName] = time
            }

            val event = UsageEvents.Event()
            while (events.getNextEvent(event)) {
                val packageName = event.packageName ?: continue
                val activities = resumedActivities.getOrPut(packageName) { mutableSetOf() }
                val activity = event.className.orEmpty()
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        activities += activity
                        if (packageName !in resumedSince) {
                            resumedSince[packageName] = event.timeStamp
                            if (event.timeStamp - (pausedAt[packageName] ?: 0L) > SAME_OPEN_MS) {
                                opens.merge(packageName, 1, Int::plus)
                            }
                        }
                    }

                    UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                        activities -= activity
                        if (activities.isEmpty()) pause(packageName, event.timeStamp)
                    }

                    UsageEvents.Event.DEVICE_SHUTDOWN -> {
                        resumedSince.keys.toList().forEach { pause(it, event.timeStamp) }
                        resumedActivities.clear()
                    }
                }
            }
            resumedSince.keys.toList().forEach { pause(it, end) }
            return times.mapValues { (packageName, time) -> AppUsage(time, opens[packageName] ?: 0) }
        }
    }
}

/** For example "You opened it 3 times today, for 12 min." */
@Composable
fun AppUsage.describe(): String {
    if (opens == 0) return text(R.string.speed_bump_not_used)
    val minutes = (timeMs / DateUtils.MINUTE_IN_MILLIS).toInt()
    val time = when {
        minutes < 1 -> text(R.string.speed_bump_less_than_minute)
        minutes < 60 -> text(R.string.speed_bump_minutes, minutes)
        else -> text(R.string.speed_bump_hours, minutes / 60, minutes % 60)
    }
    return pluralStringResource(R.plurals.speed_bump_usage, opens, opens, time)
}
