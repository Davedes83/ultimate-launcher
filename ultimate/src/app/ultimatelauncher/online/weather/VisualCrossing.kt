package app.ultimatelauncher.online.weather

import app.ultimatelauncher.online.Forecast
import app.ultimatelauncher.online.Place
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.json.JSONObject

/** The weather from visualcrossing.com. */
internal object VisualCrossing : WeatherApi {
    private const val ADDRESS = "https://weather.visualcrossing.com/VisualCrossingWebServices/rest/services/timeline"
    private const val ELEMENTS = "datetime,datetimeEpoch,temp,tempmax,tempmin,feelslike,humidity,windspeed,precipprob,icon,sunrise,sunset,sunriseEpoch,sunsetEpoch"

    override fun load(request: WeatherRequest) = listOf(request.get("$ADDRESS/${request.position}?unitGroup=metric&iconSet=icons2&include=current,days,hours&elements=$ELEMENTS&key=${request.keyInAddress}"))

    override fun read(answers: List<String>, place: Place, loadedAt: Long): Forecast {
        val json = JSONObject(answers.single())
        val zone = ZoneId.of(json.getString("timezone"))
        val all = json.getJSONArray("days")
        val days = all.mapObjects {
            Forecast.Day(
                date = LocalDate.parse(it.getString("datetime")),
                high = it.getDouble("tempmax"),
                low = it.getDouble("tempmin"),
                rainChance = it.optDouble("precipprob", 0.0).toPercent(),
                sky = readIcon(it.optString("icon"), isDay = true),
                sunrise = it.findTime("sunriseEpoch", zone),
                sunset = it.findTime("sunsetEpoch", zone),
            )
        }.startingToday(zone)
        val allHours = all.mapObjects { it.optJSONArray("hours") }.filterNotNull().flatMap { hours -> hours.mapObjects { it } }
        val hours = allHours.map {
            val time = it.getTime("datetimeEpoch", zone)
            Forecast.Hour(time, it.getDouble("temp"), it.optDouble("precipprob", 0.0).toPercent(), readIcon(it.optString("icon"), days.isDay(time)))
        }.startingNow(zone)
        // It's missing if no weather station is near, and a station may not measure everything
        val current = json.optJSONObject("currentConditions")
        val thisHour = allHours.lastOrNull { it.getTime("datetimeEpoch", zone) <= LocalDateTime.now(zone) }
        fun find(name: String) = listOfNotNull(current, thisHour).map { it.optDouble(name) }.firstOrNull { !it.isNaN() }
        return Forecast(
            place = place,
            temperature = find("temp") ?: hours.first().temperature,
            feelsLike = find("feelslike") ?: hours.first().temperature,
            humidity = (find("humidity") ?: 0.0).toPercent(),
            wind = find("windspeed") ?: 0.0,
            sky = current?.optString("icon")?.ifEmpty { null }?.let { readIcon(it, days.isDay(LocalDateTime.now(zone))) } ?: hours.first().sky,
            hours = hours,
            days = days,
            loadedAt = loadedAt,
        )
    }

    private fun Double.toPercent() = if (isNaN()) 0 else Math.round(this).toInt()
}
