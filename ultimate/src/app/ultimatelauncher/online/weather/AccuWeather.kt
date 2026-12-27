package app.ultimatelauncher.online.weather

import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.Sky
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import org.json.JSONArray
import org.json.JSONObject

/** The weather from accuweather.com. It has a number for each place, and one address for each part of the forecast. */
internal object AccuWeather : WeatherApi {
    private const val ADDRESS = "https://dataservice.accuweather.com"

    override fun load(request: WeatherRequest): List<String> {
        val headers = mapOf("Authorization" to "Bearer ${request.key}")
        val place = request.remember("accuweather_place") {
            JSONObject(request.get("$ADDRESS/locations/v1/cities/geoposition/search?q=${request.position}", headers)).getString("Key")
        }
        // All plans have these lengths
        return listOf(
            request.get("$ADDRESS/currentconditions/v1/$place?details=true", headers),
            request.get("$ADDRESS/forecasts/v1/hourly/12hour/$place?metric=true", headers),
            request.get("$ADDRESS/forecasts/v1/daily/5day/$place?metric=true&details=true", headers),
        )
    }

    override fun read(answers: List<String>, place: Place, loadedAt: Long): Forecast {
        val current = JSONArray(answers[0]).getJSONObject(0)
        val zone = OffsetDateTime.parse(current.getString("LocalObservationDateTime")).offset
        return Forecast(
            place = place,
            temperature = current.getMetric("Temperature"),
            feelsLike = current.getMetric("RealFeelTemperature"),
            humidity = current.optInt("RelativeHumidity"),
            wind = current.getJSONObject("Wind").getMetric("Speed"),
            sky = Sky(toCode(current.getInt("WeatherIcon")), current.getBoolean("IsDayTime")),
            hours = JSONArray(answers[1]).mapObjects {
                Forecast.Hour(
                    time = it.getTime("EpochDateTime", zone),
                    temperature = it.getJSONObject("Temperature").getDouble("Value"),
                    rainChance = it.optInt("PrecipitationProbability"),
                    sky = Sky(toCode(it.getInt("WeatherIcon")), it.optBoolean("IsDaylight", true)),
                )
            },
            days = JSONObject(answers[2]).getJSONArray("DailyForecasts").mapObjects {
                val temperature = it.getJSONObject("Temperature")
                val day = it.getJSONObject("Day")
                val sun = it.optJSONObject("Sun")
                Forecast.Day(
                    date = OffsetDateTime.parse(it.getString("Date")).toLocalDate(),
                    high = temperature.getJSONObject("Maximum").getDouble("Value"),
                    low = temperature.getJSONObject("Minimum").getDouble("Value"),
                    rainChance = maxOf(day.optInt("PrecipitationProbability"), it.optJSONObject("Night")?.optInt("PrecipitationProbability") ?: 0),
                    sky = Sky(toCode(day.getInt("Icon")), isDay = true),
                    sunrise = parseSunTime(sun?.optString("Rise")),
                    sunset = parseSunTime(sun?.optString("Set")),
                )
            }.startingToday(zone),
            loadedAt = loadedAt,
        )
    }

    /** These answers have all units. */
    private fun JSONObject.getMetric(name: String) = getJSONObject(name).getJSONObject("Metric").getDouble("Value")

    private fun parseSunTime(text: String?) = try {
        text?.let { OffsetDateTime.parse(it).toLocalDateTime() }
    } catch (_: DateTimeParseException) {
        null
    }

    /** The numbers from 33 are for the night. */
    private fun toCode(icon: Int) = when (icon) {
        1, 2, 30, 33, 34 -> Sky.CLEAR
        3, 4, 6, 32, 35, 36, 38 -> Sky.PARTLY_CLOUDY
        5, 37 -> Sky.HAZE
        11 -> Sky.FOG
        12, 13, 14, 18, 26, 39, 40 -> Sky.RAIN
        15, 16, 17, 41, 42 -> Sky.THUNDER
        in 19..25, 29, 43, 44 -> Sky.SNOW
        else -> Sky.CLOUDY
    }
}
