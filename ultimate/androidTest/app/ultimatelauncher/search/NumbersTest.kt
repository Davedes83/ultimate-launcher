package app.ultimatelauncher.search

import app.ultimatelauncher.search.commands.CurrencyParser
import app.ultimatelauncher.search.commands.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumbersTest {
    private fun miles(query: String, separator: Char = '.') = UnitConverter.convert(query, separator)?.to

    private fun euros(query: String, separator: Char = '.') = CurrencyParser.parse(query, "EUR", separator)?.amount

    @Test
    fun thousandsInEnglish() {
        for (query in listOf("1,000 km in miles", "1 000 km in miles", "1000 km", "convert 1,000.0 km to miles")) assertEquals(query, "621.371 mi", miles(query))
        assertEquals("767.083 mi", miles("1,234.5 km"))
        assertEquals("0.932057 mi", miles("1,5 km"))
        assertEquals("0.621371 mi", miles("1.000 km"))
        assertNull(miles("1.2.3 km"))
    }

    @Test
    fun thousandsInGerman() {
        assertEquals("621.371 mi", miles("1.000 km", ','))
        assertEquals("767.083 mi", miles("1.234,5 km", ','))
        assertEquals("0.621371 mi", miles("1,000 km", ','))
        assertEquals("0.932057 mi", miles("1.5 km", ','))
    }

    @Test
    fun negativeTemperatures() {
        assertEquals("14 °F", UnitConverter.convert("-10 c")?.to)
        assertEquals("-10 °C", UnitConverter.convert("-10 c")?.from)
    }

    @Test
    fun money() {
        assertEquals(1000.0, euros("1,000 usd")!!, 0.0)
        assertEquals(1000.0, euros("$1 000")!!, 0.0)
        assertEquals(1234.5, euros("usd 1,234.50")!!, 0.0)
        assertEquals(1.5, euros("1,5 usd")!!, 0.0)
        assertEquals(1000.0, euros("1.000 usd", ',')!!, 0.0)
        assertEquals(1234.5, euros("1.234,50 usd in eur", ',')!!, 0.0)
    }

    @Test
    fun calculations() {
        assertEquals("2000", Calculator('.').calculate("1,000*2")?.toPlainString())
        assertEquals("2000", Calculator(',').calculate("1.000*2")?.toPlainString())
        assertEquals("3", Calculator(',').calculate("1,5*2")?.toPlainString())
    }
}
