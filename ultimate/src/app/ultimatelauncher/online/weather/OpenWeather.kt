package app.ultimatelauncher.online.weather

import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.HttpException
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.Sky
import java.time.ZoneId
import java.time.ZoneOffset
import org.json.JSONObject

/**
 * The weather from openweathermap.org. Its best service needs a subscription of its own, so a key can be right and
 * still not work there. Then the older services are asked, which every key can use.
 */
internal object OpenWeather : WeatherApi {
    private const val ADDRESS = "https://api.openweathermap.org/data"

    override fun load(request: WeatherRequest): List<String> {
        val parameters = "lat=${request.latitude}&lon=${request.longitude}&units=metric&appid=${request.keyInAddress}"
        return try {
            listOf(request.get("$ADDRESS/3.0/onecall?exclude=minutely,alerts&$parameters"))
        } catch (e: HttpException) {
            if (e.code != 401 && e.code != 403) throw e
            listOf(request.get("$ADDRESS/2.5/weather?$parameters"), request.get("$ADDRESS/2.5/forecast?$parameters"))
        }
    }

    override fun read(answers: List<String>, place: Place, loadedAt: Long): Forecast {
        val first = JSONObject(answers[0])
        return if (answers.size == 1) readOneCall(first, place, loadedAt) else readOlder(first, JSONObject(answers[1]), place, loadedAt)
    }

    private fun readOneCall(json: JSONObject, place: Place, loadedAt: Long): Forecast {
        val zone = ZoneId.of(json.getString("timezone"))
        val current = json.getJSONObject("current")
        return Forecast(
            place = place,
            temperature = current.getDouble("temp"),
            feelsLike = current.getDouble("feels_like"),
            humidity = current.getInt("humidity"),
            wind = current.getDouble("wind_speed") * KMH_PER_MS,
            sky = readSky(current),
            hours = json.getJSONArray("hourly").mapObjects { Forecast.Hour(it.getTime("dt", zone), it.getDouble("temp"), it.getChance("pop"), readSky(it)) }.startingNow(zone),
            days = json.getJSONArray("daily").mapObjects {
                val temperature = it.getJSONObject("temp")
                Forecast.Day(
                    date = it.getTime("dt", zone).toLocalDate(),
                    high = temperature.getDouble("max"),
                    low = temperature.getDouble("min"),
                    rainChance = it.getChance("pop"),
                    sky = readSky(it, isDay = true),
                    sunrise = it.findTime("sunrise", zone),
                    sunset = it.findTime("sunset", zone),
                )
            }.startingToday(zone),
            loadedAt = loadedAt,
        )
    }

    /** These have one time for every three hours, and no days. */
    private fun readOlder(now: JSONObject, forecast: JSONObject, place: Place, loadedAt: Long): Forecast {
        val zone = ZoneOffset.ofTotalSeconds(now.getInt("timezone"))
        val current = now.getJSONObject("main")
        val sun = now.getJSONObject("sys")
        val hours = forecast.getJSONArray("list").mapObjects {
            Forecast.Hour(it.getTime("dt", zone), it.getJSONObject("main").getDouble("temp"), it.getChance("pop"), readSky(it))
        }
        val days = hours.groupBy { it.time.toLocalDate() }.toSortedMap().entries.mapIndexed { index, (date, times) ->
            Forecast.Day(
                date = date,
                high = times.maxOf { it.temperature },
                low = times.minOf { it.temperature },
                rainChance = times.maxOf { it.rainChance },
                // The one nearest to the early afternoon
                sky = Sky(times.minBy { Math.abs(it.time.hour - 13) }.sky.code, isDay = true),
                sunrise = if (index == 0) sun.findTime("sunrise", zone) else null,
                sunset = if (index == 0) sun.findTime("sunset", zone) else null,
            )
        }
        return Forecast(
            place = place,
            temperature = current.getDouble("temp"),
            feelsLike = current.getDouble("feels_like"),
            humidity = current.getInt("humidity"),
            wind = now.getJSONObject("wind").getDouble("speed") * KMH_PER_MS,
            sky = readSky(now),
            hours = hours.take(8),
            days = days.startingToday(zone),
            loadedAt = loadedAt,
        )
    }

    /** The name of the picture ends with "d" by day and with "n" at night. */
    private fun readSky(json: JSONObject, isDay: Boolean? = null): Sky {
        val weather = json.getJSONArray("weather").getJSONObject(0)
        return Sky(toCode(weather.getInt("id")), isDay ?: weather.getString("icon").endsWith("d"))
    }

    private fun toCode(id: Int) = when (id) {
        in 200..299 -> Sky.THUNDER
        in 300..399 -> Sky.DRIZZLE
        in 500..599 -> Sky.RAIN
        in 600..699 -> Sky.SNOW
        701, 741 -> Sky.FOG
        771, 781 -> Sky.CLOUDY
        in 700..799 -> Sky.HAZE
        800 -> Sky.CLEAR
        801, 802 -> Sky.PARTLY_CLOUDY
        else -> Sky.CLOUDY
    }
}
