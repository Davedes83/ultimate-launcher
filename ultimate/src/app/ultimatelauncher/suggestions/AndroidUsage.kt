package app.ultimatelauncher.suggestions

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.apps.UsageAccess

/** The apps that were opened in any way, for example from a notification. Android keeps this for about a week. */
object AndroidUsage {
    /** An app that is only a short stop on the way to another one wasn't meant. */
    private const val SHORT_MS = 3_000L

    /** Calls [toApp] to find out which app belongs to a package. */
    @WorkerThread
    fun read(context: Context, since: Long, toApp: (String) -> String?): List<Launch> {
        if (!UsageAccess.isGranted(context)) return emptyList()
        val events = try {
            context.getSystemService(UsageStatsManager::class.java)?.queryEvents(since, System.currentTimeMillis())
        } catch (e: RuntimeException) {
            Log.w("AndroidUsage", "Couldn't read what was opened", e)
            null
        } ?: return emptyList()

        // Going home isn't opening an app
        val homeScreens = context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName to it.activityInfo.name }.toSet()

        class Visit(val packageName: String?, val time: Long)

        val visits = mutableListOf<Visit>()
        val event = UsageEvents.Event()
        while (events.getNextEvent(event)) {
            if (event.eventType != UsageEvents.Event.ACTIVITY_RESUMED) continue
            val packageName = event.packageName.takeIf { it to event.className !in homeScreens }
            if (packageName != visits.lastOrNull()?.packageName) visits += Visit(packageName, event.timeStamp)
        }
        return visits.mapIndexedNotNull { index, visit ->
            val end = visits.getOrNull(index + 1)?.time ?: Long.MAX_VALUE
            if (visit.packageName == null || end - visit.time < SHORT_MS) null else toApp(visit.packageName)?.let { Launch(it, Moment(visit.time)) }
        }
    }
}
