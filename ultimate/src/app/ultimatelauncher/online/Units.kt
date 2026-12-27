package app.ultimatelauncher.online

import android.content.Context
import android.text.format.DateFormat
import androidx.core.text.util.LocalePreferences
import com.android.launcher3.R
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val KM_PER_MILE = 1.609344
private val MILES_COUNTRIES = setOf("US", "GB", "LR", "MM")

/** Whether the user set Fahrenheit in Android, or else whether it's usual in their country. */
fun usesFahrenheit() = LocalePreferences.getTemperatureUnit() == LocalePreferences.TemperatureUnit.FAHRENHEIT

fun formatTemperature(celsius: Double): String = "${(if (usesFahrenheit()) celsius * 1.8 + 32 else celsius).roundToInt()}°"

fun formatWind(context: Context, kmPerHour: Double): String = if (Locale.getDefault().country in MILES_COUNTRIES) {
    context.getString(R.string.weather_mph, (kmPerHour / KM_PER_MILE).roundToInt())
} else {
    context.getString(R.string.weather_kmh, kmPerHour.roundToInt())
}

fun formatTime(context: Context, time: LocalDateTime): String = time.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"))

/** Short, for the row of hours. */
fun formatHour(context: Context, time: LocalDateTime): String = time.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h a"))
