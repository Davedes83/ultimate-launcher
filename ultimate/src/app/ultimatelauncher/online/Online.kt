package app.ultimatelauncher.online

import android.content.Context
import android.util.Log
import app.ultimatelauncher.online.weather.Breezy
import app.ultimatelauncher.online.weather.WeatherSource
import app.ultimatelauncher.settings.UltimateSettings
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.json.JSONException

/** What the launcher gets from the internet: suggestions, exchange rates, the weather and the newest version. */
object Online {

    private const val TAG = "Online"

    fun isOn(context: Context) = UltimateSettings.get(context).useInternet.value

    suspend fun getSuggestions(context: Context, engine: String, query: String): List<String> {
        if (engine.isEmpty() || query.isBlank() || !isOn(context)) return emptyList()
        return load { Suggestions.get(context, engine, query) }.orEmpty()
    }

    suspend fun convert(context: Context, amount: Double, from: String, to: String): ExchangeRates.Result? {
        if (!isOn(context) || !UltimateSettings.get(context).showExchangeRates.value) return null
        return load { ExchangeRates.convert(context, amount, from, to) }
    }

    /** The weather where the user is, or where they chose to see it. */
    suspend fun getForecast(context: Context): Forecast? = if (WeatherService.isAllowed(UltimateSettings.get(context))) loadForecast(context).getOrNull() else null

    suspend fun getForecast(context: Context, place: Place): Forecast? = loadForecast(context, place).getOrNull()

    /** Like [getForecast], but also tells why it didn't work. */
    suspend fun loadForecast(context: Context): Result<Forecast> {
        val prefs = UltimateSettings.get(context)
        val place = prefs.weatherPlace.value ?: return Result.failure(IOException("There's no place"))
        // Breezy Weather finds out itself where the phone is
        val isMoving = place.isHere && WeatherService.getSource(prefs) != WeatherSource.BREEZY
        val current = if (isMoving) MyLocation.update(context, place) else place
        if (current != place) prefs.weatherPlace.set(current)
        return tryToLoad { WeatherService.getForecast(context, current, isOwnPlace = true) }
    }

    suspend fun loadForecast(context: Context, place: Place): Result<Forecast> = tryToLoad { WeatherService.getForecast(context, place, isOwnPlace = false) }

    /** What the user has in the app Breezy Weather. */
    suspend fun loadBreezyPlaces(context: Context): Result<List<Place>> = tryToLoad { Breezy.getPlaces(context) }

    /** Null if it didn't work, empty if there is no such place. */
    suspend fun findPlaces(context: Context, name: String, language: String): List<Place>? = load { WeatherService.findPlaces(context, name, language) }

    suspend fun findNewestVersion(context: Context): String? = load { Updates.load(context) }

    private suspend fun <T> load(block: () -> T): T? = tryToLoad(block).getOrNull()

    /** Being offline is normal for a phone, so nothing here may crash or be loud. */
    private suspend fun <T> tryToLoad(block: () -> T): Result<T> = try {
        Result.success(runInterruptible(Dispatchers.IO) { block() })
    } catch (e: IOException) {
        Log.w(TAG, "No answer: ${e.javaClass.simpleName} ${(e as? HttpException)?.code ?: ""}")
        Result.failure(e)
    } catch (e: JSONException) {
        Log.w(TAG, "Unknown answer", e)
        Result.failure(e)
    }
}
