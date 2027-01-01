package app.ultimatelauncher.online

import android.app.LocaleManager
import android.content.Context
import android.text.format.DateFormat
import androidx.core.text.util.LocalePreferences
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val KM_PER_MILE = 1.609344
private val MILES_COUNTRIES = setOf("US", "GB", "LR", "MM")

enum class TemperatureUnit { AUTOMATIC, CELSIUS, FAHRENHEIT }

/**
 * The language of the phone, with the country and the units that the user set in Android. If the launcher has a language
 * of its own, [Locale.getDefault] is only this language, and English alone counts as the USA.
 */
private fun getPhoneLocale(context: Context): Locale {
    val locales = if (Utilities.ATLEAST_T) context.getSystemService(LocaleManager::class.java)?.systemLocales else null
    return locales?.get(0) ?: Locale.getDefault()
}

/** If the user didn't choose a unit here, it's the one they set in Android, or else the usual one in their country. */
fun usesFahrenheit(context: Context) = when (UltimateSettings.get(context).temperatureUnit.value) {
    TemperatureUnit.AUTOMATIC -> LocalePreferences.getTemperatureUnit(getPhoneLocale(context)) == LocalePreferences.TemperatureUnit.FAHRENHEIT
    TemperatureUnit.CELSIUS -> false
    TemperatureUnit.FAHRENHEIT -> true
}

fun formatTemperature(context: Context, celsius: Double): String = "${(if (usesFahrenheit(context)) toFahrenheit(celsius) else celsius).roundToInt()}°"

fun toFahrenheit(celsius: Double) = celsius * 1.8 + 32

fun formatWind(context: Context, kmPerHour: Double): String = if (getPhoneLocale(context).country in MILES_COUNTRIES) {
    context.getString(R.string.weather_mph, (kmPerHour / KM_PER_MILE).roundToInt())
} else {
    context.getString(R.string.weather_kmh, kmPerHour.roundToInt())
}

fun formatTime(context: Context, time: LocalDateTime): String = time.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"))

/** Short, for the row of hours. */
fun formatHour(context: Context, time: LocalDateTime): String = time.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h a"))
