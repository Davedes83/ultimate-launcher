package app.ultimatelauncher.glance.cards

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.provider.AlarmClock
import android.text.format.DateUtils
import androidx.core.content.getSystemService
import app.ultimatelauncher.glance.GlanceCard
import app.ultimatelauncher.glance.GlanceDate
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.glance.GlanceTap
import app.ultimatelauncher.glance.everyMinute
import app.ultimatelauncher.glance.listenTo
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/** When the phone rings next. */
class AlarmCards(private val context: Context, private val settings: UltimateSettings) : GlanceSource(settings.glanceAlarm, R.string.glance_alarm, R.string.glance_alarm_description) {

    private val alarms = context.getSystemService<AlarmManager>()

    override fun getNews(): Flow<GlanceNews> = merge(everyMinute(), context.listenTo(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED))
        .map { GlanceNews(findNext()?.let(::describe)) }
        .flowOn(Dispatchers.IO)

    private fun findNext(): AlarmManager.AlarmClockInfo? {
        val next = alarms?.nextAlarmClock ?: return null
        if (next.triggerTime - System.currentTimeMillis() !in 0..AHEAD_MS) return null
        // Other apps can use this for things that don't ring, for example to be on time
        val app = next.showIntent?.creatorPackage ?: return null
        val isClock = CLOCK_ACTIONS.any { context.packageManager.resolveActivity(Intent(it).setPackage(app), 0) != null }
        return next.takeIf { isClock }
    }

    private fun describe(alarm: AlarmManager.AlarmClockInfo): GlanceCard {
        val now = System.currentTimeMillis()
        return GlanceCard(
            id = "alarm",
            rank = GlanceRank.ALARM,
            title = context.getString(R.string.glance_alarm_at, GlanceDate(context, settings).getTime(Date(alarm.triggerTime))),
            text = DateUtils.getRelativeTimeSpanString(alarm.triggerTime, now, DateUtils.MINUTE_IN_MILLIS).toString(),
            symbol = GlanceSymbol(Icon.createWithResource(context, R.drawable.glance_alarm)),
            tap = alarm.showIntent?.let(GlanceTap::send),
        )
    }

    private companion object {
        /** From the evening until the morning. */
        const val AHEAD_MS = 14 * DateUtils.HOUR_IN_MILLIS
        val CLOCK_ACTIONS = listOf(AlarmClock.ACTION_SHOW_ALARMS, AlarmClock.ACTION_SET_ALARM)
    }
}
