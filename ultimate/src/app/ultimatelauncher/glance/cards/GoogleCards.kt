package app.ultimatelauncher.glance.cards

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.view.View
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.view.descendants
import app.ultimatelauncher.dock.search.GoogleSearch
import app.ultimatelauncher.glance.GlanceAccess
import app.ultimatelauncher.glance.GlanceCard
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.glance.GlanceTap
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glance.GlanceWeather
import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.usesFahrenheit
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.tapIntent
import app.ultimatelauncher.widgets.ExtraWidgetHost
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** Reads what Google's own At a Glance widget shows. That widget isn't on the screen. */
class GoogleCards(private val context: Context, private val settings: UltimateSettings, private val forecasts: Forecasts) : GlanceSource(settings.smartspaceAagWidget, R.string.weather_from_google, R.string.weather_from_google_description, GlanceAccess.GOOGLE_WIDGET) {

    private val info = findWidget(context)
    private val slot = WidgetSlot(context, HOST_ID, LauncherPrefs.getDevicePrefs(context), "smartspaceWidgetId")

    override val isAvailable get() = info != null

    override fun hasAccess() = info != null && slot.add(info) != null

    /** Shows Android's question to allow widgets. */
    suspend fun askForAccess(activity: Activity) {
        if (info != null) slot.askToAdd(activity, info)
    }

    override fun getNews(): Flow<GlanceNews> {
        val info = info ?: return flowOf(GlanceNews.NONE)
        val widgetId = slot.add(info) ?: return flowOf(GlanceNews.NONE)
        val widget = callbackFlow {
            val host = Host(context) { trySend(read(it)) }
            host.startListening()
            trySend(read(host.createView(context, widgetId, info)))
            awaitClose { host.stopListening() }
        }
        return combine(widget, getToday(), settings.temperatureUnit.flow) { news, today, _ -> GlanceNews(news.cards, news.weather?.let { addDetails(it, today) }) }
    }

    /** Google's widget only knows how warm it is now. Only one style has room for more. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun getToday(): Flow<Forecast.Day?> = settings.glanceStyle.flow.flatMapLatest { style ->
        if (style == GlanceStyle.WEATHER) forecasts.flow.map { it?.today }.onStart { emit(null) } else flowOf(null)
    }

    private fun addDetails(weather: GlanceWeather, today: Forecast.Day?) = GlanceWeather(
        text = weather.text,
        details = GoogleWeather.describe(weather.label, weather.text, today?.high, today?.low, usesFahrenheit(context)),
        label = weather.label.ifEmpty { context.getString(R.string.weather_label) },
        symbol = weather.symbol,
        tap = weather.tap,
    )

    private fun read(widget: View): GlanceNews {
        val views = (widget as AppWidgetHostView).descendants
        val texts = views.filterIsInstance<TextView>().filter { !it.text.isNullOrBlank() }.toList()
        val pictureViews = views.filterIsInstance<ImageView>().filter { (it.drawable as? BitmapDrawable)?.bitmap != null }.toList()
        val pictures = pictureViews.map { (it.drawable as BitmapDrawable).bitmap }
        val temperature = texts.lastOrNull { TEMPERATURE.containsMatchIn(it.text) }
        val others = texts - setOfNotNull(temperature)
        return GlanceNews(
            cards = listOfNotNull(
                // The date is one line. Anything longer is news
                if (others.size < 2) {
                    null
                } else {
                    GlanceCard(
                        id = "google",
                        rank = GlanceRank.EVENT,
                        title = others.first().text.toString(),
                        text = others.drop(1).joinToString(context.getString(R.string.glance_separator)) { it.text },
                        symbol = (if (temperature == null) pictures else pictures.dropLast(1)).firstOrNull()?.let { GlanceSymbol(Icon.createWithBitmap(it)) },
                        tap = others.first().findTap(),
                    )
                },
            ),
            weather = if (temperature == null || pictures.isEmpty()) {
                null
            } else {
                GlanceWeather(
                    text = temperature.text.toString().trim(),
                    details = "",
                    label = findWords(widget, pictureViews.last(), temperature),
                    symbol = GlanceSymbol(Icon.createWithBitmap(pictures.last()), isColored = true),
                    tap = temperature.findTap(),
                )
            },
        )
    }

    /** What the picture shows, for example "Partly cloudy", or an empty text. Google only tells it for screen readers. */
    private fun findWords(widget: View, picture: View, temperature: TextView): String {
        val around = generateSequence<View>(temperature) { it.parent as? View }.takeWhile { it !== widget }
        return (sequenceOf(picture) + around).map { GoogleWeather.findWords(it.contentDescription?.toString().orEmpty()) }
            .firstOrNull { it.isNotEmpty() && !it.equals(context.getString(R.string.weather_label), ignoreCase = true) }.orEmpty()
    }

    /** The button is one of the views around the text. */
    private fun View.findTap() = generateSequence(this) { it.parent as? View }.firstNotNullOfOrNull { it.tapIntent }?.let(GlanceTap::send)

    private class Host(context: Context, private val onChange: (View) -> Unit) : AppWidgetHost(context, HOST_ID) {
        override fun onCreateView(context: Context, widgetId: Int, info: AppWidgetProviderInfo?): AppWidgetHostView = object : AppWidgetHostView(context) {
            override fun updateAppWidget(news: RemoteViews?) {
                super.updateAppWidget(news)
                onChange(this)
            }
        }
    }

    companion object {
        private const val HOST_ID = 1028
        private const val WIDGET = "com.google.android.apps.gsa.staticplugins.smartspace.widget.SmartspaceWidgetProvider"
        private val TEMPERATURE = Regex("""\d\s*°""")

        /** Google's At a Glance. Returns null if the Google app is missing, or if it doesn't have the widget. */
        fun findWidget(context: Context): AppWidgetProviderInfo? = AppWidgetManager.getInstance(context)
            .getInstalledProvidersForPackage(GoogleSearch.PACKAGE, null)
            .firstOrNull { it.provider.className == WIDGET }
    }
}

/** The place for one widget that isn't among the other ones on the home screen. Its number is saved in [prefs]. */
class WidgetSlot(context: Context, hostId: Int, private val prefs: android.content.SharedPreferences, private val key: String) {
    val host = ExtraWidgetHost(context, hostId)

    /** Returns the number of the widget, or null if the user first has to allow it. */
    fun add(info: AppWidgetProviderInfo): Int? {
        val old = prefs.getInt(key, -1)
        if (host.getInfo(old)?.provider == info.provider) return old
        return host.addSilently(info)?.also(::save)
    }

    suspend fun askToAdd(activity: Activity, info: AppWidgetProviderInfo): Int? = add(info) ?: host.askToAdd(activity, info)?.also(::save)

    private fun save(widgetId: Int) {
        prefs.getInt(key, -1).takeIf { it != -1 }?.let(host::deleteWidget)
        prefs.edit { putInt(key, widgetId) }
    }
}
