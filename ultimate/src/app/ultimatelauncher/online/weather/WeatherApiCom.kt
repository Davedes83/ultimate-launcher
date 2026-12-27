package app.ultimatelauncher.online.weather

import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.Sky
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import org.json.JSONObject

/** The weather from weatherapi.com. How many days it has depends on the plan of the user. */
internal object WeatherApiCom : WeatherApi {
    private val SUN_TIME = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

    override fun load(request: WeatherRequest) = listOf(request.get("https://api.weatherapi.com/v1/forecast.json?key=${request.keyInAddress}&q=${request.position}&days=7&aqi=no&alerts=no"))

    override fun read(answers: List<String>, place: Place, loadedAt: Long): Forecast {
        val json = JSONObject(answers.single())
        val zone = ZoneId.of(json.getJSONObject("location").getString("tz_id"))
        val current = json.getJSONObject("current")
        val days = json.getJSONObject("forecast").getJSONArray("forecastday")
        return Forecast(
            place = place,
            temperature = current.getDouble("temp_c"),
            feelsLike = current.getDouble("feelslike_c"),
            humidity = current.getInt("humidity"),
            wind = current.getDouble("wind_kph"),
            sky = readSky(current),
            hours = days.mapObjects { it.getJSONArray("hour") }.flatMap { hours ->
                hours.mapObjects { Forecast.Hour(it.getTime("time_epoch", zone), it.getDouble("temp_c"), getChanceOfRain(it, "chance_of_rain", "chance_of_snow"), readSky(it)) }
            }.startingNow(zone),
            days = days.mapObjects {
                val date = LocalDate.parse(it.getString("date"))
                val day = it.getJSONObject("day")
                val sun = it.getJSONObject("astro")
                Forecast.Day(
                    date = date,
                    high = day.getDouble("maxtemp_c"),
                    low = day.getDouble("mintemp_c"),
                    rainChance = getChanceOfRain(day, "daily_chance_of_rain", "daily_chance_of_snow"),
                    sky = readSky(day, isDay = true),
                    sunrise = parseSunTime(date, sun.optString("sunrise")),
                    sunset = parseSunTime(date, sun.optString("sunset")),
                )
            }.startingToday(zone),
            loadedAt = loadedAt,
        )
    }

    private fun getChanceOfRain(json: JSONObject, rain: String, snow: String) = maxOf(json.optInt(rain), json.optInt(snow))

    /** For example "07:58 AM", or a sentence if the sun doesn't rise. */
    private fun parseSunTime(date: LocalDate, text: String): LocalDateTime? = try {
        LocalTime.parse(text, SUN_TIME).atDate(date)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun readSky(json: JSONObject, isDay: Boolean? = null) = Sky(toCode(json.getJSONObject("condition").getInt("code")), isDay ?: (json.optInt("is_day", 1) == 1))

    private fun toCode(code: Int) = when (code) {
        1000 -> Sky.CLEAR

        1003 -> Sky.PARTLY_CLOUDY

        1006, 1009 -> Sky.CLOUDY

        1030, 1135, 1147 -> Sky.FOG

        in 1012..1048 -> Sky.HAZE

        1072, in 1150..1171 -> Sky.DRIZZLE

        1063, in 1180..1201, in 1240..1246 -> Sky.RAIN

        1087, in 1273..1282 -> Sky.THUNDER

        // Snow, sleet and ice
        1066, 1069, 1114, 1117, in 1204..1237, in 1249..1264 -> Sky.SNOW

        else -> Sky.CLOUDY
    }
}
