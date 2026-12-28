package app.ultimatelauncher.online.weather

import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.Sky
import java.time.ZoneId
import org.json.JSONObject

/** The weather from pirateweather.net, in the format that Dark Sky had. */
internal object PirateWeather : WeatherApi {
    override fun load(request: WeatherRequest) = // "ca" is Celsius with km/h
        listOf(request.get("https://api.pirateweather.net/forecast/${request.keyInAddress}/${request.position}?units=ca&exclude=minutely,alerts"))

    override fun read(answers: List<String>, place: Place, loadedAt: Long): Forecast {
        val json = JSONObject(answers.single())
        val zone = ZoneId.of(json.getString("timezone"))
        val current = json.getJSONObject("currently")
        return Forecast(
            place = place,
            temperature = current.getDouble("temperature"),
            feelsLike = current.getDouble("apparentTemperature"),
            humidity = current.getChance("humidity"),
            wind = current.getDouble("windSpeed"),
            sky = readIcon(current.getString("icon")),
            hours = json.getJSONObject("hourly").getJSONArray("data").mapObjects {
                Forecast.Hour(it.getTime("time", zone), it.getDouble("temperature"), it.getChance("precipProbability"), readIcon(it.getString("icon")))
            }.startingNow(zone),
            days = json.getJSONObject("daily").getJSONArray("data").mapObjects {
                Forecast.Day(
                    date = it.getTime("time", zone).toLocalDate(),
                    high = it.getDouble("temperatureHigh"),
                    low = it.getDouble("temperatureLow"),
                    rainChance = it.getChance("precipProbability"),
                    sky = readIcon(it.getString("icon"), isDay = true),
                    sunrise = it.findTime("sunriseTime", zone),
                    sunset = it.findTime("sunsetTime", zone),
                )
            }.startingToday(zone),
            loadedAt = loadedAt,
        )
    }
}

/** Dark Sky had names for its pictures that other services also use. Only the ones for a clear sky tell day from night. */
internal fun readIcon(name: String, isDay: Boolean? = null) = Sky(
    code = when {
        name.startsWith("thunder") -> Sky.THUNDER
        name.startsWith("snow") || name == "sleet" || name == "hail" -> Sky.SNOW
        name.startsWith("rain") || name.startsWith("showers") -> Sky.RAIN
        name == "fog" -> Sky.FOG
        name.startsWith("clear") -> Sky.CLEAR
        name.startsWith("partly-cloudy") || name == "wind" -> Sky.PARTLY_CLOUDY
        else -> Sky.CLOUDY
    },
    isDay = isDay ?: !name.endsWith("-night"),
)
