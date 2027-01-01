package app.ultimatelauncher.online.weather

/**
 * A service that the launcher can get the weather from. Most of them need a key, which people get from the
 * service when they sign up there. What they pay for is between them and the service.
 *
 * @property api is null for what comes from another app and not from the internet.
 * @property website explains how to get a key.
 */
enum class WeatherSource(val label: String, internal val api: WeatherApi?, val website: String? = null) {
    OPEN_METEO("Open-Meteo", OpenMeteo),
    BREEZY("Breezy Weather", null),
    ACCU_WEATHER("AccuWeather", AccuWeather, "https://developer.accuweather.com/"),
    OPEN_METEO_PLAN("Open-Meteo API", OpenMeteo, "https://open-meteo.com/en/pricing"),
    OPEN_WEATHER("OpenWeather", OpenWeather, "https://openweathermap.org/api"),
    PIRATE_WEATHER("Pirate Weather", PirateWeather, "https://pirateweather.net/"),
    TOMORROW_IO("Tomorrow.io", TomorrowIo, "https://www.tomorrow.io/weather-api/"),
    VISUAL_CROSSING("Visual Crossing", VisualCrossing, "https://www.visualcrossing.com/weather-api/"),
    WEATHER_API("WeatherAPI.com", WeatherApiCom, "https://www.weatherapi.com/"),
    ;

    val needsKey get() = website != null
}
