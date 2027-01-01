package app.ultimatelauncher.search.sources

import android.content.Context
import android.telephony.TelephonyManager
import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Online
import app.ultimatelauncher.online.formatTemperature
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.commands.CurrencyParser
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json

/** Answers "45 usd in zar" and "weather" or "weather in paris" in the search. */
class OnlineAnswerSource : SearchSource {
    override val isLocal get() = false

    override fun isOn(settings: UltimateSettings) = settings.useInternet.value && settings.searchResultCommands.value

    override suspend fun find(request: SearchRequest): List<Section> {
        val context = request.launcher
        val weather = WEATHER.matchEntire(request.query)
        val conversion = CurrencyParser.parse(request.query, getHomeCurrency(context), DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator)
        if (weather == null && conversion == null) return emptyList()
        delay(TYPING_MS)
        val row = withTimeoutOrNull(TIMEOUT) {
            if (weather != null) getWeather(context, weather.groupValues[1].trim()) else conversion?.let { convert(request, it) }
        }
        return listOf(Section(Place.ANSWERS, listOfNotNull(row)))
    }

    /** The weather in [name], or at the user's own place if it's empty. */
    private suspend fun getWeather(context: Context, name: String): RowResult? {
        if (name.isEmpty()) {
            if (UltimateSettings.get(context).weatherPlace.value == null) return createSetup(context)
            return Online.getForecast(context)?.let { createWeather(context, it, isOwnPlace = true) }
        }
        val place = Online.findPlaces(context, name, Locale.getDefault().language)?.firstOrNull() ?: return null
        return Online.getForecast(context, place)?.let { createWeather(context, it, isOwnPlace = false) }
    }

    private fun createSetup(context: Context) = RowResult(
        key = "weather",
        title = context.getString(R.string.weather_choose_place),
        subtitle = context.getString(R.string.weather_choose_place_description),
        icon = ResultIcon.Drawing(R.drawable.weather_partly_day),
        action = ResultAction.Open(SettingsActivity.createIntent(context, Route.Weather())),
    )

    private fun createWeather(context: Context, forecast: Forecast, isOwnPlace: Boolean): RowResult {
        val today = forecast.today
        val now = context.getString(R.string.weather_now, formatTemperature(context, forecast.temperature), context.getString(forecast.sky.label))
        return RowResult(
            key = "weather",
            title = context.getString(R.string.weather_in_place, forecast.place.name, now),
            subtitle = if (today == null) null else context.getString(R.string.weather_high_low, formatTemperature(context, today.high), formatTemperature(context, today.low)),
            icon = ResultIcon.Drawing(forecast.sky.icon),
            action = ResultAction.Open(SettingsActivity.createIntent(context, if (isOwnPlace) Route.Weather() else Route.Weather(Json.encodeToString(forecast.place)))),
        )
    }

    private suspend fun convert(request: SearchRequest, conversion: CurrencyParser.Query): RowResult? {
        val result = Online.convert(request.launcher, conversion.amount, conversion.from, conversion.to) ?: return null
        val date = runCatching { LocalDate.parse(result.date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }.getOrDefault(result.date)
        return AnswerSource.createAnswer(
            request = request,
            answer = format(result.amount, conversion.to),
            question = request.getString(R.string.currency_from, format(conversion.amount, conversion.from), date),
        )
    }

    /** The currency where the phone is, so it also fits while travelling. */
    private fun getHomeCurrency(context: Context): String {
        val network = context.getSystemService(TelephonyManager::class.java)?.networkCountryIso.orEmpty()
        val country = network.ifEmpty { Locale.getDefault().country }
        return runCatching { Currency.getInstance(Locale("", country))?.currencyCode }.getOrNull() ?: "USD"
    }

    private fun format(amount: Double, code: String): String {
        val currency = Currency.getInstance(code)
        val digits = if (amount in 0.0..0.1) 4 else currency.defaultFractionDigits
        val number = NumberFormat.getNumberInstance().apply {
            maximumFractionDigits = digits
            minimumFractionDigits = if (amount % 1 == 0.0) 0 else digits
        }
        return "${number.format(amount)} $code"
    }

    private companion object {
        /** Don't ask for each letter while the user is still typing. */
        const val TYPING_MS = 250L
        val TIMEOUT = 5.seconds
        val WEATHER = Regex("""(?:weather|forecast)(?:\s+(?:in|for|at))?(?:\s+(.*))?""", RegexOption.IGNORE_CASE)
    }
}
