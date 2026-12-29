package app.ultimatelauncher.online

import app.ultimatelauncher.context
import app.ultimatelauncher.settings.UltimateSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** The unit that the user chose for temperatures. */
class UnitsTest {
    private val unit = UltimateSettings.get(context).temperatureUnit

    @After
    fun reset() = unit.reset()

    @Test
    fun theChosenUnitCounts() {
        unit.set(TemperatureUnit.CELSIUS)
        assertEquals("10°", formatTemperature(context, 10.0))
        unit.set(TemperatureUnit.FAHRENHEIT)
        assertEquals("50°", formatTemperature(context, 10.0))
        assertEquals("-4°", formatTemperature(context, -20.0))
    }
}
