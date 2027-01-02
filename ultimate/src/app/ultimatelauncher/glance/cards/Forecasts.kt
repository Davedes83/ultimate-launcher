package app.ultimatelauncher.glance.cards

import android.content.Context
import android.graphics.drawable.Icon
import app.ultimatelauncher.glance.GlanceCard
import app.ultimatelauncher.glance.GlanceDate
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.glance.GlanceTap
import app.ultimatelauncher.glance.GlanceWeather
import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Online
import app.ultimatelauncher.online.Sky
import app.ultimatelauncher.online.WeatherService
import app.ultimatelauncher.online.formatTemperature
import app.ultimatelauncher.online.usesFahrenheit
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.transformLatest

/** The weather at the place that the user chose, for everything here that needs it. */
class Forecasts(context: Context, settings: UltimateSettings) {

    /** Null if there's no place, or if it can't be loaded. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val flow: SharedFlow<Forecast?> = combine(settings.weatherPlace.flow, settings.useInternet.flow, settings.weatherSource.flow, settings.weatherKeys.flow) { place, _, _, keys ->
        // It's loaded again if any of these is another one
        Triple(place.takeIf { WeatherService.isAllowed(settings) }, WeatherService.getSource(settings), keys)
    }.distinctUntilChanged().transformLatest { (place) ->
        if (place == null) {
            emit(null)
            return@transformLatest
        }
        while (true) {
            val forecast = Online.getForecast(context)
            emit(forecast)
            delay(if (forecast == null) RETRY_MS else REFRESH_MS)
        }
    }.shareIn(MainScope(), SharingStarted.WhileSubscribed(), replay = 1)

    private companion object {
        const val REFRESH_MS = 30 * 60_000L
        const val RETRY_MS = 5 * 60_000L
    }
}

private fun openWeather(context: Context) = GlanceTap.open(SettingsActivity.createIntent(context, Route.Weather()))

private fun Sky.toSymbol(context: Context) = GlanceSymbol(Icon.createWithResource(context, icon), isColored = true)

/** The weather next to the date. */
class WeatherNews(private val context: Context, private val settings: UltimateSettings, private val forecasts: Forecasts) : GlanceSource(settings.smartspaceWeather, R.string.weather_label, R.string.smartspace_weather_description) {

    override val needsPlace get() = settings.weatherPlace.value == null || !WeatherService.isAllowed(settings)

    override fun getNews(): Flow<GlanceNews> = combine(forecasts.flow, settings.temperatureUnit.flow) { forecast, _ -> GlanceNews(weather = forecast?.let(::describe)) }

    private fun describe(forecast: Forecast): GlanceWeather {
        val sky = context.getString(forecast.sky.label)
        val today = forecast.today
        return GlanceWeather(
            text = formatTemperature(context, forecast.temperature) + if (usesFahrenheit(context)) "F" else "C",
            details = if (today == null) sky else context.getString(R.string.glance_weather_details, sky, formatTemperature(context, today.high), formatTemperature(context, today.low)),
            label = sky,
            symbol = forecast.sky.toSymbol(context),
            tap = openWeather(context),
        )
    }
}

/** Tells when rain or snow starts or ends. Not together with the weather of Google, which may say something else. */
class RainCards(private val context: Context, private val settings: UltimateSettings, private val forecasts: Forecasts) : GlanceSource(settings.glanceRain, R.string.glance_rain, R.string.glance_rain_description) {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getNews(): Flow<GlanceNews> = combine(settings.smartspaceAagWidget.flow, settings.smartspaceWeather.flow) { google, own ->
        GoogleCards.isWeatherShown(context, google, own)
    }.flatMapLatest { isFromGoogle -> if (isFromGoogle) flowOf(GlanceNews.NONE) else forecasts.flow.map { GlanceNews(it?.let(::find)) } }

    private fun find(forecast: Forecast): GlanceCard? {
        val zone = runCatching { ZoneId.of(forecast.place.zone) }.getOrDefault(ZoneId.systemDefault())
        val now = LocalDateTime.now(zone)
        val hours = forecast.hours.filter { it.time > now && it.time <= now.plusHours(HOURS_AHEAD) }
        val isWet = forecast.sky.isWet
        // The next time that it's different from now
        val change = hours.firstOrNull { it.isWet() != isWet } ?: return null
        val sky = if (isWet) forecast.sky else change.sky.takeIf { it.isWet } ?: Sky(Sky.RAIN, true)
        val time = GlanceDate(context, settings).getTime(Date.from(change.time.atZone(ZoneId.systemDefault()).toInstant()))
        val highest = hours.filter { it.isWet() }.maxOfOrNull { it.rainChance } ?: 0
        return GlanceCard(
            id = "rain",
            rank = if (change.time <= now.plusMinutes(SOON_MINUTES)) GlanceRank.RAIN else GlanceRank.LATER,
            title = context.getString(if (isWet) R.string.glance_rain_until else R.string.glance_rain_from, context.getString(sky.label), time),
            text = if (isWet) context.getString(R.string.glance_rain_dry) else context.getString(R.string.glance_rain_chance, highest),
            symbol = sky.toSymbol(context),
            tap = openWeather(context),
        )
    }

    private fun Forecast.Hour.isWet() = rainChance >= LIKELY || sky.isWet && rainChance >= POSSIBLE

    private companion object {
        const val HOURS_AHEAD = 6L
        const val SOON_MINUTES = 60L

        /** In percent. */
        const val LIKELY = 60
        const val POSSIBLE = 40
    }
}
