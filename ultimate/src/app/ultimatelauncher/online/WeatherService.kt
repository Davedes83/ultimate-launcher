package app.ultimatelauncher.online

import android.content.Context
import androidx.annotation.WorkerThread
import app.ultimatelauncher.online.weather.Breezy
import app.ultimatelauncher.online.weather.WeatherRequest
import app.ultimatelauncher.online.weather.WeatherSource
import app.ultimatelauncher.settings.UltimateSettings
import java.io.IOException
import java.time.DateTimeException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The weather from the service that the user chose. */
object WeatherService {

    private const val PLACES = "https://geocoding-api.open-meteo.com/v1/search?count=8&format=json"

    private const val MAX_AGE_MS = 30 * 60_000L

    /** Old weather is worse than none. */
    private const val MAX_OFFLINE_AGE_MS = 3 * 60 * 60_000L

    /**
     * The one in use. Until the user has given a key for the chosen one, it's the one that needs none.
     *
     * @param isOwnPlace is false for a place from the search. Breezy only knows the ones that the user has there.
     */
    fun getSource(settings: UltimateSettings, isOwnPlace: Boolean = true): WeatherSource {
        val chosen = settings.weatherSource.value
        val isUsable = if (chosen == WeatherSource.BREEZY) isOwnPlace else !chosen.needsKey || getKey(settings, chosen).isNotEmpty()
        return if (isUsable) chosen else WeatherSource.OPEN_METEO
    }

    /** Breezy Weather is on the phone, so the launcher doesn't go online for it. */
    fun isAllowed(settings: UltimateSettings) = settings.useInternet.value || getSource(settings) == WeatherSource.BREEZY

    private fun getKey(settings: UltimateSettings, source: WeatherSource) = settings.weatherKeys.value[source.name].orEmpty()

    @WorkerThread
    @Synchronized
    @Throws(IOException::class, JSONException::class)
    fun getForecast(context: Context, place: Place, isOwnPlace: Boolean): Forecast {
        val settings = UltimateSettings.get(context)
        val source = getSource(settings, isOwnPlace)
        val api = source.api ?: return Breezy.getForecast(context, place)
        val key = getKey(settings, source)
        // Two digits are about a kilometre. That's enough for the weather, and doesn't tell the address
        val latitude = Math.round(place.latitude * 100) / 100.0
        val longitude = Math.round(place.longitude * 100) / 100.0
        val cache = "weather_${source.name}_${key.hashCode()}_${latitude}_$longitude"
        fun read(answers: String, loadedAt: Long): Forecast = try {
            val list = JSONArray(answers)
            api.read((0 until list.length()).map(list::getString), place, loadedAt)
        } catch (e: DateTimeException) {
            throw JSONException("Unknown time: ${e.message}")
        }
        val answers = AnswerCache.get(context, cache, MAX_AGE_MS) ?: try {
            JSONArray(api.load(WeatherRequest(context, latitude, longitude, key))).toString().also {
                read(it, 0)
                AnswerCache.put(context, cache, it)
            }
        } catch (e: IOException) {
            AnswerCache.get(context, cache, MAX_OFFLINE_AGE_MS) ?: throw e
        }
        return read(answers, AnswerCache.getTime(context, cache))
    }

    @WorkerThread
    @Throws(IOException::class, JSONException::class)
    fun findPlaces(context: Context, name: String, language: String): List<Place> {
        val answer = Http.get(context, "$PLACES&language=${Http.encode(language)}&name=${Http.encode(name)}")
        val results = JSONObject(answer).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map { index ->
            val place = results.getJSONObject(index)
            val region = listOf(place.optString("admin1"), place.optString("country")).filter { it.isNotEmpty() }
            Place(place.getString("name"), region.distinct().joinToString(), place.getDouble("latitude"), place.getDouble("longitude"), zone = place.optString("timezone"))
        }
    }
}
