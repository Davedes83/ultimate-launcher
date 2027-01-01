package app.ultimatelauncher.search.commands

import app.ultimatelauncher.search.NumberReader
import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale

/** Reads conversions such as "10 km in miles" or "72 f". It doesn't use Android. */
object UnitConverter {

    data class Result(val from: String, val to: String)

    private enum class Kind { LENGTH, MASS, VOLUME, SPEED, AREA, DATA, TIME, ENERGY, PRESSURE, TEMPERATURE }

    /** [factor] is how many of the kind's base unit it is. The [other] unit is used if the user doesn't choose. */
    private class Unit(val symbol: String, val kind: Kind, val factor: Double, val other: String, vararg val names: String)

    private val UNITS = listOf(
        Unit("mm", Kind.LENGTH, 0.001, "in", "millimeter", "millimeters", "millimetre", "millimetres"),
        Unit("cm", Kind.LENGTH, 0.01, "in", "centimeter", "centimeters", "centimetre", "centimetres"),
        Unit("m", Kind.LENGTH, 1.0, "ft", "meter", "meters", "metre", "metres"),
        Unit("km", Kind.LENGTH, 1000.0, "mi", "kilometer", "kilometers", "kilometre", "kilometres", "kms"),
        Unit("in", Kind.LENGTH, 0.0254, "cm", "inch", "inches", "\""),
        Unit("ft", Kind.LENGTH, 0.3048, "m", "foot", "feet"),
        Unit("yd", Kind.LENGTH, 0.9144, "m", "yard", "yards"),
        Unit("mi", Kind.LENGTH, 1609.344, "km", "mile", "miles"),
        Unit("nmi", Kind.LENGTH, 1852.0, "km", "nautical mile", "nautical miles"),

        Unit("mg", Kind.MASS, 0.000001, "g", "milligram", "milligrams"),
        Unit("g", Kind.MASS, 0.001, "oz", "gram", "grams"),
        Unit("kg", Kind.MASS, 1.0, "lb", "kilogram", "kilograms", "kilo", "kilos", "kgs"),
        Unit("t", Kind.MASS, 1000.0, "lb", "ton", "tons", "tonne", "tonnes"),
        Unit("oz", Kind.MASS, 0.028349523125, "g", "ounce", "ounces"),
        Unit("lb", Kind.MASS, 0.45359237, "kg", "lbs", "pound", "pounds"),
        Unit("st", Kind.MASS, 6.35029318, "kg", "stone", "stones"),

        Unit("ml", Kind.VOLUME, 0.001, "fl oz", "milliliter", "milliliters", "millilitre", "millilitres"),
        Unit("l", Kind.VOLUME, 1.0, "gal", "liter", "liters", "litre", "litres"),
        Unit("tsp", Kind.VOLUME, 0.00492892159375, "ml", "teaspoon", "teaspoons"),
        Unit("tbsp", Kind.VOLUME, 0.01478676478125, "ml", "tablespoon", "tablespoons"),
        Unit("cup", Kind.VOLUME, 0.2365882365, "ml", "cups"),
        Unit("fl oz", Kind.VOLUME, 0.0295735295625, "ml", "fluid ounce", "fluid ounces", "floz"),
        Unit("pt", Kind.VOLUME, 0.473176473, "l", "pint", "pints"),
        Unit("gal", Kind.VOLUME, 3.785411784, "l", "gallon", "gallons"),

        Unit("km/h", Kind.SPEED, 1 / 3.6, "mph", "kmh", "kph", "kmph"),
        Unit("mph", Kind.SPEED, 0.44704, "km/h", "mi/h"),
        Unit("m/s", Kind.SPEED, 1.0, "km/h", "mps"),
        Unit("kn", Kind.SPEED, 1852.0 / 3600, "km/h", "knot", "knots"),

        Unit("m²", Kind.AREA, 1.0, "ft²", "m2", "sqm", "square meters", "square metres"),
        Unit("km²", Kind.AREA, 1_000_000.0, "mi²", "km2", "sqkm", "square kilometers", "square kilometres"),
        Unit("ft²", Kind.AREA, 0.09290304, "m²", "ft2", "sqft", "sq ft", "square feet"),
        Unit("mi²", Kind.AREA, 2_589_988.110336, "km²", "mi2", "square miles"),
        Unit("ha", Kind.AREA, 10_000.0, "acres", "hectare", "hectares"),
        Unit("acres", Kind.AREA, 4046.8564224, "ha", "acre"),

        Unit("KB", Kind.DATA, 1e3, "MB", "kb", "kilobyte", "kilobytes"),
        Unit("MB", Kind.DATA, 1e6, "GB", "mb", "megabyte", "megabytes"),
        Unit("GB", Kind.DATA, 1e9, "MB", "gb", "gigabyte", "gigabytes"),
        Unit("TB", Kind.DATA, 1e12, "GB", "tb", "terabyte", "terabytes"),

        Unit("seconds", Kind.TIME, 1.0, "minutes", "second", "sec", "secs", "s"),
        Unit("minutes", Kind.TIME, 60.0, "hours", "minute", "min", "mins"),
        Unit("hours", Kind.TIME, 3600.0, "minutes", "hour", "hr", "hrs", "h"),
        Unit("days", Kind.TIME, 86_400.0, "hours", "day"),
        Unit("weeks", Kind.TIME, 604_800.0, "days", "week"),

        Unit("kcal", Kind.ENERGY, 4184.0, "kJ", "calories", "cal"),
        Unit("kJ", Kind.ENERGY, 1000.0, "kcal", "kj", "kilojoule", "kilojoules"),
        Unit("kWh", Kind.ENERGY, 3_600_000.0, "kJ", "kwh"),

        Unit("bar", Kind.PRESSURE, 100_000.0, "psi", "bars"),
        Unit("psi", Kind.PRESSURE, 6894.757293168, "bar"),
        Unit("kPa", Kind.PRESSURE, 1000.0, "psi", "kpa"),

        Unit("°C", Kind.TEMPERATURE, 1.0, "°F", "c", "celsius", "°c", "degrees c", "degrees celsius"),
        Unit("°F", Kind.TEMPERATURE, 1.0, "°C", "f", "fahrenheit", "°f", "degrees f", "degrees fahrenheit"),
        Unit("K", Kind.TEMPERATURE, 1.0, "°C", "kelvin"),
    )

    private val UNITS_BY_NAME = UNITS.flatMap { unit ->
        (unit.names.toList() + unit.symbol).map { it.lowercase(Locale.ROOT) to unit }
    }.toMap()

    private val QUERY = Regex("""(?:convert\s+)?(-?)(${NumberReader.PATTERN})\s*(.+?)(?:\s+(?:in|to|into|as|=)\s+(.+))?""")

    fun convert(query: String, decimalSeparator: Char = '.'): Result? {
        val match = QUERY.matchEntire(query.trim().lowercase(Locale.ROOT)) ?: return null
        val (sign, number, fromName, toName) = match.destructured
        val value = NumberReader.read(number, decimalSeparator)?.toDouble()?.let { if (sign.isEmpty()) it else -it } ?: return null
        val from = UNITS_BY_NAME[fromName.trim()] ?: return null
        val to = UNITS_BY_NAME[toName.trim().ifEmpty { from.other }.lowercase(Locale.ROOT)] ?: return null
        if (from.kind != to.kind || from === to) return null
        // "10 m" can be many things, so one letter needs the other unit as well
        if (toName.isEmpty() && fromName.length == 1 && from.kind != Kind.TEMPERATURE) return null

        val converted = if (from.kind == Kind.TEMPERATURE) {
            fromCelsius(toCelsius(value, from.symbol), to.symbol)
        } else {
            value * from.factor / to.factor
        }
        return Result("${format(value)} ${from.symbol}", "${format(converted)} ${to.symbol}")
    }

    private fun toCelsius(value: Double, symbol: String) = when (symbol) {
        "°F" -> (value - 32) / 1.8
        "K" -> value - 273.15
        else -> value
    }

    private fun fromCelsius(value: Double, symbol: String) = when (symbol) {
        "°F" -> value * 1.8 + 32
        "K" -> value + 273.15
        else -> value
    }

    /** Up to six digits, but never fewer than there are before the point. */
    private fun format(value: Double): String {
        val number = BigDecimal(value)
        val digits = maxOf(6, number.precision() - number.scale())
        val rounded = number.round(MathContext(digits)).stripTrailingZeros()
        return if (rounded.signum() == 0) "0" else rounded.toPlainString()
    }
}
