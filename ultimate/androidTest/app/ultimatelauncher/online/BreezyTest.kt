package app.ultimatelauncher.online

import app.ultimatelauncher.online.weather.Breezy
import java.time.LocalDateTime
import java.time.ZoneId
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BreezyTest {
    private val zone = "Asia/Tokyo"
    private val place = Place("Tokyo", latitude = 35.7, longitude = 139.7, zone = zone)

    private fun millis(time: String) = LocalDateTime.parse(time).atZone(ZoneId.of(zone)).toInstant().toEpochMilli()

    private fun degrees(value: Double, unit: String = "c") = """{"temperature":{"value":$value,"unit":"$unit"}}"""

    private fun answer(refreshed: String, unit: String = "c") = """{
        "refreshTime": ${millis(refreshed)}, "new": {"something": 1},
        "current": {"weatherCode": "partly_cloudy", "temperature": ${degrees(21.4, unit)}, "wind": {"speed": {"value": 12.0, "unit": "kph"}}, "relativeHumidity": {"value": 55.0, "unit": "%"}},
        "hourly": [
            {"date": ${millis("2027-01-01T11:00")}, "weatherCode": "clear", "temperature": ${degrees(20.0)}},
            {"date": ${millis("2027-01-01T12:00")}, "weatherCode": "rain", "temperature": ${degrees(22.0)}, "precipitationProbability": {"total": {"value": 70.0}}},
            {"date": ${millis("2027-01-01T13:00")}, "weatherCode": "rain", "isDaylight": false},
            {"date": ${millis("2027-01-01T20:00")}, "weatherCode": "thunder", "isDaylight": false, "temperature": ${degrees(15.0)}}],
        "daily": [
            {"date": ${millis("2026-12-31T00:00")}, "day": {"weatherCode": "clear", "temperature": ${degrees(1.0)}}, "night": {"weatherCode": "clear", "temperature": ${degrees(0.0)}}},
            {"date": ${millis("2027-01-01T00:00")}, "day": {"weatherCode": "snow", "temperature": ${degrees(23.0)}}, "night": {"weatherCode": "clear", "temperature": ${degrees(14.0)}, "precipitationProbability": {"total": {"value": 30.0}}}},
            {"date": ${millis("2027-01-02T00:00")}, "day": {"weatherCode": "snow", "temperature": ${degrees(-2.0)}}, "night": {"weatherCode": "rain", "temperature": ${degrees(1.0)}}}]
    }"""

    @Test
    fun readsWhatIsShown() {
        val forecast = Breezy.read(answer("2027-01-01T11:30"), place, millis("2027-01-01T12:20"))
        assertEquals(21.4, forecast.temperature, 0.0)
        assertEquals(21.4, forecast.feelsLike, 0.0)
        assertEquals(55, forecast.humidity)
        assertEquals(12.0, forecast.wind, 0.0)
        assertEquals(Sky.PARTLY_CLOUDY, forecast.sky.code)
        assertEquals(listOf(12, 20), forecast.hours.map { it.time.hour })
        assertEquals(70, forecast.hours[0].rainChance)
        assertEquals(listOf(23.0 to 14.0, 1.0 to -2.0), forecast.days.map { it.high to it.low })
        assertEquals(30, forecast.today?.rainChance)
    }

    @Test
    fun oldWeatherComesFromTheForecast() {
        val forecast = Breezy.read(answer("2027-01-01T06:00"), place, millis("2027-01-01T12:20"))
        assertEquals(22.0, forecast.temperature, 0.0)
        assertEquals(Sky.RAIN, forecast.sky.code)
    }

    @Test
    fun nothingIsBetterThanWrong() {
        // Days later
        assertThrows(JSONException::class.java) { Breezy.read(answer("2027-01-01T11:30"), place, millis("2027-01-05T12:00")) }
        // Breezy has no weather for the place yet
        assertThrows(JSONException::class.java) { Breezy.read("null", place, millis("2027-01-01T12:20")) }
        assertThrows(Breezy.ProblemException::class.java) { Breezy.read(answer("2027-01-01T11:30", unit = "f"), place, millis("2027-01-01T12:20")) }
    }
}
