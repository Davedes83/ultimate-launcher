package app.ultimatelauncher.glance.cards

import android.Manifest.permission.READ_CALENDAR
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.database.ContentObserver
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.text.format.DateUtils
import androidx.annotation.WorkerThread
import androidx.core.content.ContextCompat
import app.ultimatelauncher.glance.GlanceAccess
import app.ultimatelauncher.glance.GlanceCard
import app.ultimatelauncher.glance.GlanceDate
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.glance.GlanceTap
import app.ultimatelauncher.glance.everyMinute
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/** The next appointment. */
class EventCards(private val context: Context, private val settings: UltimateSettings) : GlanceSource(settings.glanceEvents, R.string.glance_events, R.string.glance_events_description, GlanceAccess.CALENDAR) {

    private class Event(val id: Long, val title: String, val place: String, val start: Long, val end: Long)

    override fun hasAccess() = ContextCompat.checkSelfPermission(context, READ_CALENDAR) == PERMISSION_GRANTED

    override fun getNews(): Flow<GlanceNews> {
        if (!hasAccess()) return flowOf(GlanceNews.NONE)
        return merge(watchCalendars(), everyMinute()).conflate()
            .map { GlanceNews(findNext()?.let(::describe)) }
            .flowOn(Dispatchers.IO)
    }

    private fun watchCalendars() = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }

    @WorkerThread
    private fun findNext(): Event? {
        val now = System.currentTimeMillis()
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now)
            ContentUris.appendId(it, now + AHEAD_MS)
        }.build()
        val columns = arrayOf(Instances.EVENT_ID, Instances.TITLE, Instances.EVENT_LOCATION, Instances.BEGIN, Instances.END)
        // What the user has declined or hidden doesn't matter
        val filter = "${Instances.VISIBLE} = 1 AND ${Instances.ALL_DAY} = 0 AND ${Instances.BEGIN} > ${now - STARTED_MS}" +
            " AND ${Instances.SELF_ATTENDEE_STATUS} != ${Attendees.ATTENDEE_STATUS_DECLINED}" +
            " AND (${Instances.STATUS} IS NULL OR ${Instances.STATUS} != ${Instances.STATUS_CANCELED})"
        return context.contentResolver.query(uri, columns, filter, null, Instances.BEGIN)?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            Event(cursor.getLong(0), cursor.getString(1).orEmpty(), cursor.getString(2).orEmpty(), cursor.getLong(3), cursor.getLong(4))
        }
    }

    private fun describe(event: Event): GlanceCard {
        val now = System.currentTimeMillis()
        val time = GlanceDate(context, settings).getTime(Date(event.start))
        val left = event.start - now
        val start = when {
            left < DateUtils.MINUTE_IN_MILLIS -> context.getString(R.string.glance_event_now)
            else -> DateUtils.getRelativeTimeSpanString(event.start, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE)
        }
        // Only the name of the place, not the address after it
        val place = event.place.lineSequence().first().substringBefore(',').trim()
        return GlanceCard(
            id = "event-${event.id}-${event.start}",
            rank = if (left < SOON_MS) GlanceRank.EVENT else GlanceRank.LATER,
            title = event.title.trim().ifEmpty { context.getString(R.string.glance_event_untitled) },
            text = listOf(start, time, place).filter { it.isNotEmpty() }.joinToString(context.getString(R.string.glance_separator)),
            symbol = GlanceSymbol(Icon.createWithResource(context, R.drawable.glance_event)),
            tap = GlanceTap.open(
                Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(Events.CONTENT_URI, event.id))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.start)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end),
            ),
        )
    }

    private companion object {
        const val AHEAD_MS = 3 * DateUtils.HOUR_IN_MILLIS
        const val SOON_MS = DateUtils.HOUR_IN_MILLIS

        /** It's still shown for a while after it has started. */
        const val STARTED_MS = 10 * DateUtils.MINUTE_IN_MILLIS
    }
}
