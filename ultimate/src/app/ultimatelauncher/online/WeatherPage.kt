package app.ultimatelauncher.online

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.online.weather.Breezy
import app.ultimatelauncher.online.weather.WeatherSource
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.TextDialog
import app.ultimatelauncher.settings.ui.WarningRow
import app.ultimatelauncher.settings.ui.growWithText
import app.ultimatelauncher.settings.ui.hasLargeText
import app.ultimatelauncher.settings.ui.openWebsite
import app.ultimatelauncher.settings.ui.rememberPermission
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

private sealed interface WeatherState {
    data object Loading : WeatherState
    class Failed(val error: Throwable) : WeatherState
    class Loaded(val forecast: Forecast) : WeatherState
}

/** The forecast for the chosen place, or for [otherPlace] from the search. */
@Composable
fun WeatherPage(otherPlace: Place?) {
    val context = LocalContext.current
    val prefs = ultimateSettings()
    val placeSetting = prefs.weatherPlace
    val ownPlace = placeSetting.asState().value
    val isOn = prefs.useInternet.asState().value
    val place = otherPlace ?: ownPlace
    var state by remember { mutableStateOf<WeatherState>(WeatherState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }

    // With the service or the key, also the one in use can be another one
    prefs.weatherSource.asState().value
    val keys = prefs.weatherKeys.asState().value
    val source = WeatherService.getSource(prefs, isOwnPlace = otherPlace == null)
    val isBreezy = source == WeatherSource.BREEZY
    val breezy = rememberPermission(Breezy.PERMISSION)

    LaunchedEffect(place, isOn, source, keys, breezy.isGranted, attempt) {
        if (place == null || !isOn && !isBreezy) return@LaunchedEffect
        state = WeatherState.Loading
        val forecast = if (otherPlace == null) Online.loadForecast(context) else Online.loadForecast(context, place)
        state = forecast.fold({ WeatherState.Loaded(it) }, { WeatherState.Failed(it) })
    }

    PageFrame(title = place?.name ?: stringResource(R.string.weather_label)) {
        if (!isOn && !isBreezy) {
            CardGroup {
                SwitchRow(
                    setting = prefs.useInternet,
                    title = stringResource(R.string.online_switch),
                    summary = stringResource(R.string.online_needed),
                )
            }
            // This one also works without the internet
            if (otherPlace == null && Breezy.isInstalled(context)) ServiceSettings(prefs, breezy.ask)
            return@PageFrame
        }
        if (isBreezy && !Breezy.isInstalled(context)) {
            CardGroup { WarningRow(stringResource(R.string.weather_breezy_missing)) }
        } else if (isBreezy && !breezy.isGranted) {
            CardGroup {
                NoticeRow(stringResource(R.string.glance_access_title), stringResource(R.string.weather_breezy_access), stringResource(R.string.glass_access_allow), breezy.ask)
            }
        } else if (place != null) {
            when (val current = state) {
                WeatherState.Loading -> Box(Modifier.fillMaxWidth().height(160.dp), Alignment.Center) { CircularProgressIndicator() }

                is WeatherState.Failed -> CardGroup {
                    ActionRow(
                        title = describe(current.error, source, place),
                        summary = stringResource(R.string.online_try_again),
                        onClick = { attempt++ },
                    )
                }

                is WeatherState.Loaded -> key(prefs.temperatureUnit.asState().value) { ForecastView(current.forecast) }
            }
        }
        if (otherPlace == null) {
            if (isBreezy) BreezyPlaces(breezy.isGranted) else PlaceSettings()
            HomeSettings()
            UnitSettings(prefs)
            ServiceSettings(prefs, breezy.ask)
        } else if (otherPlace != ownPlace) {
            CardGroup {
                ActionRow(
                    title = stringResource(R.string.weather_use_place, otherPlace.name),
                    summary = stringResource(R.string.weather_use_place_description),
                    onClick = { placeSetting.set(otherPlace) },
                )
            }
        }
        Text(
            text = if (isBreezy) stringResource(R.string.weather_breezy_source) else stringResource(R.string.weather_source, source.label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun describe(error: Throwable, source: WeatherSource, place: Place): String = when ((error as? HttpException)?.code) {
    null -> when ((error as? Breezy.ProblemException)?.problem) {
        null -> stringResource(if (error is IOException) R.string.online_no_connection else R.string.weather_unknown_answer, source.label)
        Breezy.Problem.NOT_INSTALLED -> stringResource(R.string.weather_breezy_missing)
        Breezy.Problem.NOT_ALLOWED -> stringResource(R.string.weather_breezy_access)
        Breezy.Problem.OTHER_VERSION -> stringResource(R.string.weather_breezy_version)
        Breezy.Problem.NO_SUCH_PLACE -> stringResource(R.string.weather_breezy_no_place, place.name)
    }

    401, 403 -> stringResource(R.string.weather_wrong_key, source.label)
    402, 429 -> stringResource(R.string.weather_limit, source.label)
    else -> stringResource(R.string.weather_unknown_answer, source.label)
}

@Composable
private fun UnitSettings(prefs: UltimateSettings) {
    CardGroup {
        ChoiceRow(
            title = stringResource(R.string.weather_temperature),
            value = prefs.temperatureUnit.asState().value,
            options = remember { TemperatureUnit.entries.map { Option(it) { it.describe() } } },
            onChoose = prefs.temperatureUnit::set,
        )
    }
}

@Composable
private fun TemperatureUnit.describe() = when (this) {
    TemperatureUnit.AUTOMATIC -> stringResource(R.string.automatic)
    TemperatureUnit.CELSIUS -> "°C"
    TemperatureUnit.FAHRENHEIT -> "°F"
}

/** Where the weather comes from. People who pay for a service can use it with their own key. */
@Composable
private fun ServiceSettings(prefs: UltimateSettings, askForBreezy: () -> Unit) {
    val context = LocalContext.current
    val source = prefs.weatherSource.asState().value
    val keys = prefs.weatherKeys.asState().value
    val key = keys[source.name].orEmpty()
    val website = source.website
    var isWriting by remember { mutableStateOf(false) }

    CardGroup(title = stringResource(R.string.weather_service), footer = if (website == null) null else stringResource(R.string.weather_key_private, source.label)) {
        ChoiceRow(
            title = stringResource(R.string.weather_service_label),
            value = source,
            options = remember(source) { WeatherSource.entries.filter { it != WeatherSource.BREEZY || it == source || Breezy.isInstalled(context) }.map { Option(it) { it.describe() } } },
            onChoose = {
                prefs.weatherSource.set(it)
                if (it.needsKey && keys[it.name].isNullOrEmpty()) isWriting = true
                if (it == WeatherSource.BREEZY) askForBreezy()
            },
        )
        if (website != null) {
            SettingRow(
                title = stringResource(R.string.weather_key),
                summary = if (key.isEmpty()) stringResource(R.string.weather_key_missing) else "\u2022".repeat(8) + key.takeLast(4),
                onClick = { isWriting = true },
            )
            ActionRow(
                title = stringResource(R.string.weather_get_key),
                summary = stringResource(R.string.weather_get_key_description, source.label),
                onClick = { context.openWebsite(website) },
            )
        }
    }
    if (isWriting) {
        TextDialog(
            title = stringResource(R.string.weather_key_of, source.label),
            value = key,
            onDismiss = { isWriting = false },
            // Copying a key often brings a space or a line break along
            onConfirm = { text -> prefs.weatherKeys.set(keys + (source.name to text.filter { it in '!'..'~' })) },
            hint = stringResource(R.string.weather_key_hint),
        )
    }
}

@Composable
private fun WeatherSource.describe() = if (needsKey || this == WeatherSource.BREEZY) label else stringResource(R.string.weather_service_free, label)

@Composable
private fun ForecastView(forecast: Forecast) {
    Now(forecast)
    CardGroup(title = stringResource(R.string.weather_next_hours)) { Hours(forecast) }
    CardGroup(title = stringResource(R.string.weather_next_days)) {
        val lowest = forecast.days.minOfOrNull { it.low } ?: 0.0
        val highest = forecast.days.maxOfOrNull { it.high } ?: 0.0
        forecast.days.forEachIndexed { index, day -> DayRow(day, isToday = index == 0, lowest, highest) }
    }
}

@Composable
private fun Now(forecast: Forecast) {
    val context = LocalContext.current
    val today = forecast.today
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(forecast.sky.icon), contentDescription = null, modifier = Modifier.size(72.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(formatTemperature(context, forecast.temperature), style = MaterialTheme.typography.displayMedium)
                Text(stringResource(forecast.sky.label), style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(12.dp))
        val lines = listOfNotNull(
            stringResource(R.string.weather_feels_like, formatTemperature(context, forecast.feelsLike)),
            today?.let { stringResource(R.string.weather_high_low, formatTemperature(context, it.high), formatTemperature(context, it.low)) },
            stringResource(R.string.weather_wind_humidity, formatWind(context, forecast.wind), forecast.humidity),
            today?.let { day -> if (day.sunrise == null || day.sunset == null) null else stringResource(R.string.weather_sun, formatTime(context, day.sunrise), formatTime(context, day.sunset)) },
            stringResource(R.string.weather_updated, formatTime(context, LocalDateTime.ofInstant(Instant.ofEpochMilli(forecast.loadedAt), ZoneId.systemDefault()))),
        )
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Hours(forecast: Forecast) {
    val context = LocalContext.current
    LazyRow(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        items(forecast.hours) { hour ->
            val label = "${formatHour(context, hour.time)}, ${formatTemperature(context, hour.temperature)}, ${stringResource(hour.sky.label)}"
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.width(56.dp.growWithText()).clearAndSetSemantics { contentDescription = label },
            ) {
                Text(formatHour(context, hour.time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Image(painterResource(hour.sky.icon), contentDescription = null, modifier = Modifier.size(28.dp))
                Text(formatTemperature(context, hour.temperature), style = MaterialTheme.typography.titleSmall)
                RainChance(hour.rainChance)
            }
        }
    }
}

/** Keeps its space without rain, so the rows stay in line. */
@Composable
private fun RainChance(percent: Int, modifier: Modifier = Modifier) = Text(
    text = if (percent < 10) "" else stringResource(R.string.weather_percent, percent),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.primary,
    maxLines = 1,
    textAlign = TextAlign.Center,
    modifier = modifier,
)

/** The bar shows how the temperatures of this day compare with the other days. */
@Composable
private fun DayRow(day: Forecast.Day, isToday: Boolean, lowest: Double, highest: Double) {
    val context = LocalContext.current
    val name = if (isToday) stringResource(R.string.weather_today) else day.date.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())
    val label = "$name, ${stringResource(day.sky.label)}, ${stringResource(R.string.weather_high_low, formatTemperature(context, day.high), formatTemperature(context, day.low))}"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clearAndSetSemantics { contentDescription = label },
    ) {
        if (hasLargeText()) {
            // There's no room for the bar
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
            RainChance(day.rainChance)
            Image(painterResource(day.sky.icon), contentDescription = null, modifier = Modifier.padding(horizontal = 12.dp).size(28.dp))
            Text(formatTemperature(context, day.low), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
            Text(formatTemperature(context, day.high), style = MaterialTheme.typography.bodyLarge)
            return@Row
        }
        Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.width(64.dp))
        Image(painterResource(day.sky.icon), contentDescription = null, modifier = Modifier.size(28.dp))
        RainChance(day.rainChance, Modifier.width(48.dp))
        Text(formatTemperature(context, day.low), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(40.dp))
        val background = MaterialTheme.colorScheme.surfaceContainerHighest
        val color = MaterialTheme.colorScheme.primary
        Canvas(Modifier.weight(1f).padding(horizontal = 10.dp).height(6.dp)) {
            val round = CornerRadius(size.height / 2)
            val range = (highest - lowest).coerceAtLeast(1.0)
            val length = (size.width * (day.high - day.low) / range).toFloat().coerceIn(size.height, size.width)
            val start = (size.width * (day.low - lowest) / range).toFloat().coerceAtMost(size.width - length)
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width - length - start else start
            drawRoundRect(background, cornerRadius = round)
            drawRoundRect(color, Offset(x, 0f), Size(length, size.height), round)
        }
        Text(formatTemperature(context, day.high), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(36.dp))
    }
}

@Composable
private fun PlaceSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val prefs = ultimateSettings()
    val placeSetting = prefs.weatherPlace
    val place = placeSetting.asState().value

    var name by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf(emptyList<Place>()) }
    var message by remember { mutableStateOf<Int?>(null) }

    fun search() {
        if (name.trim().length < 2) return
        keyboard?.hide()
        message = R.string.online_loading
        scope.launch {
            val places = Online.findPlaces(context, name.trim(), Locale.getDefault().language)
            found = places.orEmpty()
            message = when {
                places == null -> R.string.online_no_connection
                places.isEmpty() -> R.string.weather_no_places
                else -> null
            }
        }
    }

    fun findMyLocation() {
        message = R.string.online_loading
        scope.launch {
            val here = MyLocation.find(context)
            message = if (here == null) R.string.weather_location_failed else null
            if (here != null) placeSetting.set(here)
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) findMyLocation() else message = R.string.weather_location_denied
    }

    CardGroup(title = stringResource(R.string.weather_place)) {
        SwitchRow(
            isOn = place?.isHere == true,
            onChange = {
                when {
                    // The place stays, it only doesn't move along any more
                    !it -> placeSetting.set(place?.copy(isHere = false))

                    MyLocation.isAllowed(context) -> findMyLocation()

                    else -> permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            title = stringResource(R.string.weather_use_location),
            summary = stringResource(R.string.weather_use_location_description),
        )
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.weather_town)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                trailingIcon = { TextButton(onClick = ::search) { Text(stringResource(R.string.weather_search)) } },
                modifier = Modifier.fillMaxWidth(),
            )
            message?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp)) }
        }
        found.forEach { result ->
            ActionRow(
                title = result.name,
                summary = result.region,
                onClick = {
                    placeSetting.set(result)
                    found = emptyList()
                    name = ""
                },
            )
        }
    }
}

/** Breezy Weather only has the weather for the places that the user has there. */
@Composable
private fun BreezyPlaces(isAllowed: Boolean) {
    val context = LocalContext.current
    val placeSetting = ultimateSettings().weatherPlace
    val chosen = placeSetting.asState().value
    var places by remember { mutableStateOf(emptyList<Place>()) }
    // The user may come back with a new one
    LifecycleResumeEffect(isAllowed) {
        val loading = lifecycleScope.launch { places = if (isAllowed) Online.loadBreezyPlaces(context).getOrDefault(emptyList()) else emptyList() }
        onPauseOrDispose { loading.cancel() }
    }
    val open = remember { context.packageManager.getLaunchIntentForPackage(Breezy.PACKAGE) }
    if (!isAllowed || open == null) return
    CardGroup(title = stringResource(R.string.weather_place)) {
        places.forEach { place ->
            SettingRow(
                title = if (place.isHere) stringResource(R.string.weather_my_location) else place.name,
                summary = if (place.isHere) place.name.takeIf { it != stringResource(R.string.weather_my_location) } else place.region,
                end = { RadioButton(selected = chosen != null && (if (place.isHere) chosen.isHere else !chosen.isHere && place.latitude == chosen.latitude && place.longitude == chosen.longitude), onClick = null) },
                onClick = { placeSetting.set(place) },
            )
        }
        ActionRow(
            title = stringResource(R.string.weather_breezy_open),
            summary = stringResource(R.string.weather_breezy_open_description),
            onClick = { context.startActivity(open) },
        )
    }
}

@Composable
private fun HomeSettings() {
    val prefs = ultimateSettings()
    val placeSetting = prefs.weatherPlace
    val place = placeSetting.asState().value
    if (place != null) {
        CardGroup {
            SwitchRow(
                setting = prefs.smartspaceWeather,
                title = stringResource(R.string.weather_show_at_home),
                summary = stringResource(R.string.weather_show_at_home_description),
            )
            ActionRow(
                title = stringResource(R.string.weather_remove_place, place.name),
                onClick = { placeSetting.set(null) },
            )
        }
    }
}
