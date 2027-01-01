package app.ultimatelauncher.online.weather

import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.util.Log
import androidx.annotation.WorkerThread
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.Sky
import com.android.launcher3.R
import java.io.IOException
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.zip.GZIPInputStream
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The weather from the app Breezy Weather, if the user has it. It comes from the app and not from the internet, for the
 * places that the user has there. Breezy can share it since version 6.1.0, and the user has to allow it.
 *
 * Breezy says that this can still change, so nothing here relies on more than what is shown.
 */
object Breezy {
    const val PACKAGE = "org.breezyweather"
    const val PERMISSION = "$PACKAGE.READ_PROVIDER"

    enum class Problem { NOT_INSTALLED, NOT_ALLOWED, OTHER_VERSION, NO_SUCH_PLACE }

    class ProblemException(val problem: Problem) : IOException(problem.name)

    private const val TAG = "Breezy"
    private val CONTENT = "content://$PACKAGE.provider.weather".toUri()

    /** Changes with this number are ones that older apps can't read. */
    private const val MAJOR_VERSION = 0
    private const val MAX_PLACES = 50

    /** In degrees, about 25 km. The same town isn't at exactly the same point everywhere. */
    private const val NEARBY = 0.23

    /** After this, what Breezy had for this hour in its forecast is better than its last measurement. */
    private const val MAX_AGE_MS = 3 * 60 * 60_000L

    private class Found(val id: String, val place: Place)

    fun isInstalled(context: Context) = try {
        context.packageManager.getApplicationInfo(PACKAGE, 0).enabled
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** The places that the user has in Breezy, in the same order. */
    @WorkerThread
    @Throws(IOException::class)
    fun getPlaces(context: Context): List<Place> = find(context).map { it.place }

    /** The [place] can also be one that the user chose before, for another service. */
    @WorkerThread
    @Throws(IOException::class, JSONException::class)
    fun getForecast(context: Context, place: Place): Forecast {
        val found = choose(find(context), place) ?: throw ProblemException(Problem.NO_SUCH_PLACE)
        val address = CONTENT.buildUpon().appendPath("weather")
            .appendQueryParameter("withMinutely", "false")
            .appendQueryParameter("withAlerts", "false")
            .appendQueryParameter("withNormals", "false")
            .appendQueryParameter("temperatureUnit", "c")
            .appendQueryParameter("speedUnit", "kph")
            .build()
        val answer = query(context, address, "id=${found.id}") { if (it.moveToFirst()) it.getBlob(it.getColumnIndexOrThrow("weather")) else null }
            ?: throw JSONException("No weather")
        val json = GZIPInputStream(answer.inputStream()).bufferedReader().use { it.readText() }
        return read(json, found.place, System.currentTimeMillis())
    }

    private fun choose(all: List<Found>, place: Place): Found? {
        if (place.isHere) all.firstOrNull { it.place.isHere }?.let { return it }
        return all.minByOrNull { getDistance(it.place, place) }?.takeIf { getDistance(it.place, place) < NEARBY }
    }

    private fun getDistance(first: Place, second: Place): Double {
        val sideways = Math.abs(first.longitude - second.longitude).let { minOf(it, 360 - it) }
        return hypot(first.latitude - second.latitude, sideways * cos(Math.toRadians(first.latitude)))
    }

    private fun find(context: Context): List<Found> {
        if (!isInstalled(context)) throw ProblemException(Problem.NOT_INSTALLED)
        if (ContextCompat.checkSelfPermission(context, PERMISSION) != PackageManager.PERMISSION_GRANTED) throw ProblemException(Problem.NOT_ALLOWED)
        val version = query(context, Uri.withAppendedPath(CONTENT, "version"), null) { if (it.moveToFirst()) it.getInt(it.getColumnIndexOrThrow("major")) else null }
        if (version != MAJOR_VERSION) throw ProblemException(Problem.OTHER_VERSION)
        val address = CONTENT.buildUpon().appendPath("locations").appendQueryParameter("limit", MAX_PLACES.toString()).build()
        return query(context, address, null) { places ->
            buildList { while (places.moveToNext()) add(readPlace(context, places)) }
        } ?: throw ProblemException(Problem.OTHER_VERSION)
    }

    private fun readPlace(context: Context, places: Cursor): Found {
        fun text(name: String) = places.getColumnIndex(name).takeIf { it >= 0 }?.let(places::getString).orEmpty()
        fun number(name: String) = places.getDouble(places.getColumnIndexOrThrow(name))
        val name = text("custom_name").ifBlank { text("city") }.ifBlank { context.getString(R.string.weather_my_location) }
        return Found(
            id = places.getString(places.getColumnIndexOrThrow("id")),
            place = Place(
                name = name,
                region = listOf(text("admin1"), text("country")).filter { it.isNotBlank() && it != name }.distinct().joinToString(),
                latitude = number("latitude"),
                longitude = number("longitude"),
                isHere = places.getInt(places.getColumnIndexOrThrow("is_current_position")) > 0,
                zone = text("timezone"),
            ),
        )
    }

    /** Null if Breezy has no such address, which is the case before version 6.1.0. */
    private fun <T> query(context: Context, address: Uri, selection: String?, read: (Cursor) -> T): T? = try {
        context.contentResolver.query(address, null, selection, null, null)?.use(read)
    } catch (e: SecurityException) {
        Log.w(TAG, "Not allowed", e)
        throw ProblemException(Problem.NOT_ALLOWED)
    } catch (e: RuntimeException) {
        // Everything that goes wrong in the other app ends up here, and also a column that is gone
        Log.w(TAG, "Breezy Weather can't be read", e)
        throw ProblemException(Problem.OTHER_VERSION)
    }

    // The answer

    /** @param now in milliseconds. */
    @Throws(IOException::class, JSONException::class)
    internal fun read(answer: String, place: Place, now: Long): Forecast {
        val json = JSONObject(answer)
        val zone = try {
            place.findZone()
        } catch (_: DateTimeException) {
            ZoneId.systemDefault()
        }
        val time = Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime()
        val hours = json.optJSONArray("hourly").orEmpty().mapObjects { readHour(it, zone) }.filterNotNull()
            .filter { it.time > time.minusHours(1) }.take(24)
        val days = json.optJSONArray("daily").orEmpty().mapObjects { readDay(it, zone) }.filterNotNull()
            .filter { it.date >= time.toLocalDate() }.take(7)
        val loadedAt = json.optLong("refreshTime")
        val hour = hours.firstOrNull()?.takeIf { it.time <= time }
        val current = json.optJSONObject("current")?.takeIf { now - loadedAt < MAX_AGE_MS }
        val temperature = current?.getTemperature() ?: hour?.temperature ?: throw JSONException("No temperature")
        return Forecast(
            place = place,
            temperature = temperature,
            feelsLike = current?.optJSONObject("temperature")?.let { it.getDegrees("sourceFeelsLike") ?: it.getDegrees("computedApparent") } ?: temperature,
            humidity = current?.getValue("relativeHumidity")?.toInt() ?: 0,
            wind = current?.optJSONObject("wind")?.getValue("speed", "kph") ?: 0.0,
            sky = current?.findSky(hour?.sky?.isDay ?: isDay(time)) ?: hour?.sky ?: throw JSONException("No sky"),
            hours = hours,
            days = days,
            loadedAt = loadedAt,
        )
    }

    private fun JSONArray?.orEmpty() = this ?: JSONArray()

    private fun isDay(time: LocalDateTime) = time.hour in 7..18

    private fun readHour(hour: JSONObject, zone: ZoneId): Forecast.Hour? = Forecast.Hour(
        time = hour.getMoment(zone),
        temperature = hour.getTemperature() ?: return null,
        rainChance = hour.getRainChance(),
        sky = hour.findSky(hour.optBoolean("isDaylight", true)) ?: return null,
    )

    private fun readDay(day: JSONObject, zone: ZoneId): Forecast.Day? {
        val light = day.optJSONObject("day") ?: return null
        val night = day.optJSONObject("night") ?: return null
        val temperatures = listOf(light.getTemperature() ?: return null, night.getTemperature() ?: return null)
        return Forecast.Day(
            date = day.getMoment(zone).toLocalDate(),
            // In winter, the night can be warmer than the day
            high = temperatures.max(),
            low = temperatures.min(),
            rainChance = max(light.getRainChance(), night.getRainChance()),
            sky = light.findSky(true) ?: night.findSky(true) ?: return null,
            sunrise = null,
            sunset = null,
        )
    }

    private fun JSONObject.getMoment(zone: ZoneId) = Instant.ofEpochMilli(getLong("date")).atZone(zone).toLocalDateTime()

    private fun JSONObject.getTemperature() = optJSONObject("temperature")?.getDegrees("temperature")

    private fun JSONObject.getDegrees(name: String) = getValue(name, "c")

    private fun JSONObject.getRainChance() = optJSONObject("precipitationProbability")?.getValue("total")?.toInt() ?: 0

    /** Every value comes with its unit. Breezy may not know the one that was asked for any more. */
    private fun JSONObject.getValue(name: String, unit: String? = null): Double? {
        val value = optJSONObject(name)?.takeIf { it.has("value") && !it.isNull("value") } ?: return null
        if (unit != null && value.optString("unit") != unit) throw ProblemException(Problem.OTHER_VERSION)
        return value.getDouble("value")
    }

    private fun JSONObject.findSky(isDay: Boolean): Sky? = when (optString("weatherCode")) {
        "" -> null
        "clear" -> Sky.CLEAR
        "partly_cloudy", "wind" -> Sky.PARTLY_CLOUDY
        "rain" -> Sky.RAIN
        "snow", "sleet", "hail" -> Sky.SNOW
        "fog" -> Sky.FOG
        "haze" -> Sky.HAZE
        "thunder", "thunderstorm" -> Sky.THUNDER
        else -> Sky.CLOUDY
    }?.let { Sky(it, isDay) }
}
