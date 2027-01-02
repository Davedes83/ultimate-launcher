package app.ultimatelauncher.glance

import app.ultimatelauncher.glance.cards.GoogleWeather.findWords
import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleWeatherTest {
    @Test
    fun wordsWithoutTheTemperature() {
        assertEquals("Partly cloudy", findWords("Partly cloudy"))
        assertEquals("Partly cloudy", findWords("Partly cloudy, 21°C"))
        assertEquals("Snow", findWords("-3° Snow"))
        assertEquals("", findWords("21 °C"))
        assertEquals("", findWords(""))
    }
}
