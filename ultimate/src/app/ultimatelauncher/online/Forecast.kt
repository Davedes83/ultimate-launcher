package app.ultimatelauncher.online

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.android.launcher3.R
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.Serializable

/** Somewhere to show the weather for. */
@Serializable
data class Place(
    val name: String,
    val region: String = "",
    val latitude: Double,
    val longitude: Double,
    /** Whether the user wants the weather where the phone is, so the place moves along. */
    val isHere: Boolean = false,
    /** For example "Europe/London", or empty if it isn't known. */
    val zone: String = "",
)

/** Temperatures are in degrees Celsius, wind is in km/h and chances are in percent. */
class Forecast(
    val place: Place,
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val wind: Double,
    val sky: Sky,
    val hours: List<Hour>,
    val days: List<Day>,
    val loadedAt: Long,
) {
    val today get() = days.firstOrNull()

    class Hour(val time: LocalDateTime, val temperature: Double, val rainChance: Int, val sky: Sky)

    class Day(
        val date: LocalDate,
        val high: Double,
        val low: Double,
        val rainChance: Int,
        val sky: Sky,
        val sunrise: LocalDateTime?,
        val sunset: LocalDateTime?,
    )
}

/** A weather code of the World Meteorological Organization, and whether the sun is up. */
class Sky(val code: Int, private val isDay: Boolean) {

    @get:DrawableRes
    val icon get() = when (code) {
        0, 1 -> if (isDay) R.drawable.weather_clear_day else R.drawable.weather_clear_night
        2 -> if (isDay) R.drawable.weather_partly_day else R.drawable.weather_partly_night
        45, 48, HAZE -> R.drawable.weather_fog
        in 51..67, in 80..82 -> R.drawable.weather_rain
        in 71..77, 85, 86 -> R.drawable.weather_snow
        in 95..99 -> R.drawable.weather_thunder
        else -> R.drawable.weather_cloudy
    }

    /** Whether one needs an umbrella. */
    val isWet get() = code in 51..67 || code in 71..86 || code in 95..99

    @get:StringRes
    val label get() = when (code) {
        0, 1 -> R.string.weather_clear
        2 -> R.string.weather_partly_cloudy
        45, 48 -> R.string.weather_fog
        HAZE -> R.string.weather_haze
        in 51..57 -> R.string.weather_drizzle
        in 61..67, in 80..82 -> R.string.weather_rain
        in 71..77, 85, 86 -> R.string.weather_snow
        in 95..99 -> R.string.weather_thunder
        else -> R.string.weather_cloudy
    }

    /** The codes that stand for each kind of weather, for services with codes of their own. */
    companion object {
        const val CLEAR = 0
        const val PARTLY_CLOUDY = 2
        const val CLOUDY = 3
        const val HAZE = 5
        const val FOG = 45
        const val DRIZZLE = 51
        const val RAIN = 61
        const val SNOW = 71
        const val THUNDER = 95
    }
}
