package app.ultimatelauncher.online.weather

import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.Sky
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import org.json.JSONObject

/** The weather from tomorrow.io. Its times don't tell in which time zone the place is. */
internal object TomorrowIo : WeatherApi {
    override fun load(request: WeatherRequest) = listOf(request.get("https://api.tomorrow.io/v4/weather/forecast?location=${request.position}&units=metric&apikey=${request.keyInAddress}"))

    override fun read(answers: List<String>, place: Place, loadedAt: Long): Forecast {
        val zone = place.findZone()
        val timelines = JSONObject(answers.single()).getJSONObject("timelines")
        val days = timelines.getJSONArray("daily").mapObjects {
            val values = it.getJSONObject("values")
            Forecast.Day(
                date = it.getString("time").toLocalTime(zone).toLocalDate(),
                high = values.getDouble("temperatureMax"),
                low = values.getDouble("temperatureMin"),
                rainChance = values.optInt("precipitationProbabilityMax"),
                sky = Sky(toCode(values.optInt("weatherCodeMax")), isDay = true),
                sunrise = parseSunTime(values.optString("sunriseTime"), zone),
                sunset = parseSunTime(values.optString("sunsetTime"), zone),
            )
        }.startingToday(zone)
        val hourly = timelines.getJSONArray("hourly")
        val hours = hourly.mapObjects {
            val values = it.getJSONObject("values")
            val time = it.getString("time").toLocalTime(zone)
            Forecast.Hour(time, values.getDouble("temperature"), values.optInt("precipitationProbability"), Sky(toCode(values.optInt("weatherCode")), days.isDay(time)))
        }.startingNow(zone)
        val current = hourly.getJSONObject(0).getJSONObject("values")
        return Forecast(
            place = place,
            temperature = current.getDouble("temperature"),
            feelsLike = current.getDouble("temperatureApparent"),
            humidity = current.optInt("humidity"),
            wind = current.optDouble("windSpeed", 0.0) * KMH_PER_MS,
            sky = Sky(toCode(current.optInt("weatherCode")), days.isDay(LocalDateTime.now(zone))),
            hours = hours,
            days = days,
            loadedAt = loadedAt,
        )
    }

    private fun String.toLocalTime(zone: ZoneId) = OffsetDateTime.parse(this).atZoneSameInstant(zone).toLocalDateTime()

    private fun parseSunTime(text: String, zone: ZoneId) = try {
        text.toLocalTime(zone)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun toCode(code: Int) = when (code) {
        1000, 1100 -> Sky.CLEAR

        1101, 1103, in 3000..3999 -> Sky.PARTLY_CLOUDY

        in 2000..2999 -> Sky.FOG

        4000, 6000 -> Sky.DRIZZLE

        in 4001..4999, in 6001..6999 -> Sky.RAIN

        // Snow and ice
        in 5000..5999, in 7000..7999 -> Sky.SNOW

        in 8000..8999 -> Sky.THUNDER

        else -> Sky.CLOUDY
    }
}
