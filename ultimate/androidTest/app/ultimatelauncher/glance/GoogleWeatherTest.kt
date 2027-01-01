package app.ultimatelauncher.glance

import app.ultimatelauncher.glance.cards.GoogleWeather.describe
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

    @Test
    fun highAndLow() {
        assertEquals("Partly cloudy, 23° / 19°", describe("Partly cloudy", "21°C", 23.2, 18.9, usesFahrenheit = false))
        assertEquals("23° / 19°", describe("", "21°", 23.2, 18.9, usesFahrenheit = false))
        assertEquals("Partly cloudy", describe("Partly cloudy", "21°C", null, null, usesFahrenheit = false))
        assertEquals("", describe("", "21°C", null, null, usesFahrenheit = false))
        // The two services don't agree
        assertEquals("25° / 19°", describe("", "25°C", 23.2, 18.9, usesFahrenheit = false))
        assertEquals("1° / -5°", describe("", "-5°C", 1.0, -2.0, usesFahrenheit = false))
    }

    @Test
    fun theUnitOfTheWidgetCounts() {
        assertEquals("73° / 66°", describe("", "70°F", 23.0, 19.0, usesFahrenheit = false))
        assertEquals("73° / 66°", describe("", "70°", 23.0, 19.0, usesFahrenheit = true))
        assertEquals("23° / 19°", describe("", "21°C", 23.0, 19.0, usesFahrenheit = true))
    }
}
