package app.ultimatelauncher.glance

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import app.ultimatelauncher.glance.view.GlanceContent
import app.ultimatelauncher.glance.view.GlancePage
import app.ultimatelauncher.glance.view.GlancePart
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.util.Date

/** Puts the date and the news into the lines of a [style]. */
class GlanceContents(private val context: Context, settings: UltimateSettings, private val style: GlanceStyle) {
    private val date = GlanceDate(context, settings)

    fun create(now: Date, news: GlanceNews): GlanceContent {
        val weather = news.weather
        val head = when (style) {
            GlanceStyle.TWO_LINES, GlanceStyle.ONE_LINE -> null
            GlanceStyle.CLOCK -> GlancePart(date.getShortTime(now), tap = GlanceTap.open(Intent(AlarmClock.ACTION_SHOW_ALARMS)), label = date.getTime(now))
            GlanceStyle.DAY -> GlancePart(date.getDayNumber(now), tap = openCalendar(now), label = date.getDate(now))
            GlanceStyle.WEATHER -> weather?.toPart()
        }
        val (after, before) = news.cards.partition { it.rank < GlanceRank.DATE }
        return GlanceContent(head, before.map(::createPage) + createDatePage(now, weather) + after.map(::createPage))
    }

    private fun createDatePage(now: Date, weather: GlanceWeather?): GlancePage {
        fun date(text: String) = GlancePart(text, tap = openCalendar(now))
        val lines = when (style) {
            GlanceStyle.TWO_LINES -> listOf(listOf(date(date.getTitle(now))), listOfNotNull(weather?.toPart()))
            GlanceStyle.ONE_LINE -> listOf(listOfNotNull(date(date.getTitle(now)), weather?.toPart()))
            GlanceStyle.CLOCK -> listOf(listOfNotNull(date(date.getDate(now)), weather?.toPart()))
            GlanceStyle.DAY -> listOf(listOf(date(date.getDayName(now))), listOfNotNull(date(date.getMonth(now)), weather?.toPart()))
            GlanceStyle.WEATHER -> listOf(listOf(date(date.getTitle(now))), listOfNotNull(weather?.takeIf { it.details.isNotEmpty() }?.let { GlancePart(it.details, tap = it.tap) }))
        }
        return GlancePage("date", lines.filter { it.isNotEmpty() })
    }

    private fun GlanceWeather.toPart() = GlancePart(text, symbol, tap, "$label, $text")

    private fun createPage(card: GlanceCard): GlancePage {
        val lines = when {
            card.text.isEmpty() -> listOf(GlancePart(card.title, card.symbol, card.tap))
            style.lines == 1 -> listOf(GlancePart(card.title + context.getString(R.string.glance_separator) + card.text, card.symbol, card.tap))
            else -> listOf(GlancePart(card.title, tap = card.tap), GlancePart(card.text, card.symbol, card.tap))
        }
        return GlancePage(card.id, lines.map(::listOf), card.buttons)
    }

    private fun openCalendar(now: Date) = GlanceTap.open(
        Intent(Intent.ACTION_VIEW, ContentUris.appendId(CalendarContract.CONTENT_URI.buildUpon().appendPath("time"), now.time).build())
            .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
    )
}
