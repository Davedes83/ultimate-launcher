package app.ultimatelauncher.online.weather

import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.Sky
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import org.json.JSONArray
import org.json.JSONObject

/**
 * The weather from open-meteo.com. It works without a key, but only for apps that don't earn money, so a paid
 * launcher needs a contract with them or another service. Users with a plan of their own have another address.
 */
internal object OpenMeteo : WeatherApi {
    private const val PARAMETERS = "current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code,is_day" +
        "&hourly=temperature_2m,precipitation_probability,weather_code,is_day" +
        "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset" +
        "&forecast_days=7&forecast_hours=24&timezone=auto"

    override fun load(request: WeatherRequest): List<String> {
        val host = if (request.key.isEmpty()) "api.open-meteo.com" else "customer-api.open-meteo.com"
        val key = if (request.key.isEmpty()) "" else "&apikey=${request.keyInAddress}"
        return listOf(request.get("https://$host/v1/forecast?$PARAMETERS&latitude=${request.latitude}&longitude=${request.longitude}$key"))
    }

    override fun read(answers: List<String>, place: Place, loadedAt: Long): Forecast {
        val json = JSONObject(answers.single())
        val current = json.getJSONObject("current")
        val hourly = json.getJSONObject("hourly")
        val hours = hourly.getJSONArray("time").mapTexts { index, time ->
            Forecast.Hour(
                time = LocalDateTime.parse(time),
                temperature = hourly.getJSONArray("temperature_2m").getDouble(index),
                rainChance = hourly.getJSONArray("precipitation_probability").optInt(index),
                sky = Sky(hourly.getJSONArray("weather_code").getInt(index), hourly.getJSONArray("is_day").getInt(index) == 1),
            )
        }
        val daily = json.getJSONObject("daily")
        val days = daily.getJSONArray("time").mapTexts { index, date ->
            Forecast.Day(
                date = LocalDate.parse(date),
                high = daily.getJSONArray("temperature_2m_max").getDouble(index),
                low = daily.getJSONArray("temperature_2m_min").getDouble(index),
                rainChance = daily.getJSONArray("precipitation_probability_max").optInt(index),
                sky = Sky(daily.getJSONArray("weather_code").getInt(index), isDay = true),
                sunrise = parseSunTime(daily.optJSONArray("sunrise")?.optString(index)),
                sunset = parseSunTime(daily.optJSONArray("sunset")?.optString(index)),
            )
        }
        return Forecast(
            place = place,
            temperature = current.getDouble("temperature_2m"),
            feelsLike = current.getDouble("apparent_temperature"),
            humidity = current.optInt("relative_humidity_2m"),
            wind = current.optDouble("wind_speed_10m", 0.0),
            sky = Sky(current.getInt("weather_code"), current.getInt("is_day") == 1),
            hours = hours,
            days = days,
            loadedAt = loadedAt,
        )
    }

    /** Near the poles the sun may not rise at all. */
    private fun parseSunTime(text: String?): LocalDateTime? = try {
        text?.let(LocalDateTime::parse)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun <T> JSONArray.mapTexts(transform: (Int, String) -> T): List<T> = (0 until length()).map { transform(it, getString(it)) }
}
