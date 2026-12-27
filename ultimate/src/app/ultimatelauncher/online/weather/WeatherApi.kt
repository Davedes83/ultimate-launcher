package app.ultimatelauncher.online.weather

import android.content.Context
import app.ultimatelauncher.online.AnswerCache
import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Http
import app.ultimatelauncher.online.Place
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Where the weather is wanted, and the [key] of the user for the service, or an empty one. */
internal class WeatherRequest(private val context: Context, val latitude: Double, val longitude: Double, val key: String) {
    /** For example "51.51,-0.13". */
    val position = "$latitude,$longitude"
    val keyInAddress: String = Http.encode(key)

    @Throws(IOException::class)
    fun get(address: String, headers: Map<String, String> = emptyMap()): String = Http.get(context, address, headers)

    /** For something about the place that never changes. */
    fun remember(name: String, load: () -> String): String {
        val file = "${name}_${latitude}_$longitude"
        return AnswerCache.get(context, file, MAX_AGE_MS) ?: load().also { AnswerCache.put(context, file, it) }
    }

    private companion object {
        const val MAX_AGE_MS = 90L * 24 * 60 * 60_000
    }
}

/**
 * How one of the weather services works. Loading and reading are apart, so that the answers can be kept for a while
 * without knowing what is in them.
 */
internal interface WeatherApi {
    /** Gets the answers that [read] needs. */
    @Throws(IOException::class, JSONException::class)
    fun load(request: WeatherRequest): List<String>

    @Throws(JSONException::class)
    fun read(answers: List<String>, place: Place, loadedAt: Long): Forecast
}

// What several services have in common

internal const val KMH_PER_MS = 3.6

internal fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> = (0 until length()).map { transform(getJSONObject(it)) }

internal fun JSONObject.getTime(name: String, zone: ZoneId): LocalDateTime = Instant.ofEpochSecond(getLong(name)).atZone(zone).toLocalDateTime()

/** Near the poles the sun may not rise at all. */
internal fun JSONObject.findTime(name: String, zone: ZoneId): LocalDateTime? = if (optLong(name) > 0) getTime(name, zone) else null

/** A chance between 0 and 1 as percent. */
internal fun JSONObject.getChance(name: String): Int = optDouble(name, 0.0).let { if (it.isNaN()) 0 else Math.round(it * 100).toInt() }

/** Some services start at midnight, but only the next 24 hours are shown. */
internal fun List<Forecast.Hour>.startingNow(zone: ZoneId): List<Forecast.Hour> {
    val now = LocalDateTime.now(zone).truncatedTo(ChronoUnit.HOURS)
    return filter { it.time >= now }.take(24)
}

internal fun List<Forecast.Day>.startingToday(zone: ZoneId): List<Forecast.Day> {
    val today = LocalDate.now(zone)
    return filter { it.date >= today }.take(7)
}

/** For services that don't tell if it's night. */
internal fun List<Forecast.Day>.isDay(time: LocalDateTime): Boolean {
    val day = firstOrNull { it.date == time.toLocalDate() }
    if (day?.sunrise == null || day.sunset == null) return time.hour in 7..18
    return time >= day.sunrise && time < day.sunset
}

/** For services that don't tell the time zone. Places that were saved by older versions don't have one either. */
internal fun Place.findZone(): ZoneId {
    if (zone.isNotEmpty()) return ZoneId.of(zone)
    val ofPhone = ZoneId.systemDefault()
    // The sun is at the same height again after 15 degrees for each hour
    val solarHours = longitude / 15
    val phoneHours = ofPhone.rules.getOffset(Instant.now()).totalSeconds / 3600.0
    return if (isHere || Math.abs(solarHours - phoneHours) < 2.5) ofPhone else ZoneOffset.ofHours(Math.round(solarHours).toInt().coerceIn(-12, 14))
}
