package app.ultimatelauncher.settings.pages

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.Edition
import app.ultimatelauncher.apps.WorkApps
import app.ultimatelauncher.modes.BluetoothTrigger
import app.ultimatelauncher.modes.LayoutMode
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.modes.ModeSwitcher
import app.ultimatelauncher.modes.ModesScope
import app.ultimatelauncher.modes.TimeTrigger
import app.ultimatelauncher.modes.WifiName
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.OptionSheet
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.ReorderGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.Sheet
import app.ultimatelauncher.settings.ui.SheetOption
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.TextRow
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch

/** The list of modes. */
@Composable
fun ModesPage() {
    val context = LocalContext.current
    val navController = LocalNavigation.current
    var isAdding by remember { mutableStateOf(false) }
    val modes = remember { LayoutModes.getInstance(context) }
    val state by modes.state.collectAsState()

    PageFrame(
        title = text(R.string.modes_label),
    ) {
        CardGroup(footer = text(R.string.modes_description)) {
            ActionRow(
                title = text(R.string.mode_add),
                onClick = { isAdding = true },
            )
        }
        ReorderGroup(
            items = state.modes,
            key = { it.id },
            onReorder = { list -> ModesScope.launch { modes.reorder(list.map { it.id }) } },
            title = text(R.string.modes_label),
        ) { mode, handle ->
            val current = text(R.string.mode_in_use).takeIf { mode.id == state.currentId }
            SettingRow(
                title = mode.name,
                summary = listOfNotNull(current, getTriggerSummary(context, mode)).joinToString(" \u2022 ").ifEmpty { text(R.string.mode_by_hand) },
                end = handle,
                onClick = { navController.navigate(Route.Mode(mode.id)) },
            )
        }
    }
    if (isAdding) {
        AddModeSheet({ isAdding = false }) { name, isCopy ->
            ModesScope.launch { navController.navigate(Route.Mode(modes.create(name, isCopy))) }
        }
    }
}

/** Settings of one mode. */
@Composable
fun ModePage(modeId: Int) {
    val context = LocalContext.current
    val navController = LocalNavigation.current
    val scope = rememberCoroutineScope()
    val modes = remember { LayoutModes.getInstance(context) }
    val state by modes.state.collectAsState()
    val mode = state.modes.firstOrNull { it.id == modeId } ?: return

    fun edit(change: (LayoutMode) -> LayoutMode) {
        scope.launch { modes.edit(modeId, change) }
    }

    PageFrame(
        title = mode.name,
    ) {
        CardGroup {
            if (state.currentId == modeId) {
                SettingRow(text(R.string.mode_in_use))
            } else {
                ActionRow(
                    title = text(R.string.mode_use_now),
                    onClick = { ModesScope.launch { modes.switchTo(modeId) } },
                )
            }
            TextRow(
                value = mode.name,
                onChange = { name -> if (name.isNotBlank()) edit { it.copy(name = name.trim()) } },
                title = text(R.string.mode_name),
            )
            WallpaperPreference(mode, modes)
        }
        CardGroup(
            title = text(R.string.mode_automatic),
            footer = text(R.string.mode_automatic_description),
        ) {
            TimePreferences(mode.time) { new -> edit { it.copy(time = new) } }
            BluetoothPreference(mode.bluetooth) { new -> edit { it.copy(bluetooth = new) } }
            if (!Edition.isPlay) WifiPreference(mode.wifiName) { new -> edit { it.copy(wifiName = new) } }
        }
        if (remember { WorkApps.getInstance(context).exist }) {
            CardGroup {
                SwitchRow(
                    title = text(R.string.mode_pauses_work),
                    isOn = mode.pausesWork,
                    onChange = { isOn -> edit { it.copy(pausesWork = isOn) } },
                    summary = text(R.string.mode_pauses_work_description),
                )
            }
        }
        if (state.modes.size > 1) {
            CardGroup {
                ActionRow(
                    title = text(R.string.mode_delete),
                    question = text(R.string.mode_delete_confirmation, mode.name),
                    onClick = {
                        navController.popBackStack()
                        ModesScope.launch { modes.delete(modeId) }
                    },
                )
            }
        }
    }
}

@Composable
private fun AddModeSheet(onDismiss: () -> Unit, onAdd: (name: String, isCopy: Boolean) -> Unit) = Sheet(text(R.string.mode_add), onDismiss) { close ->
    var name by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val add = { isCopy: Boolean ->
        close()
        onAdd(name.trim(), isCopy)
    }
    Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text(text(R.string.mode_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            OutlinedButton({ add(false) }, enabled = name.isNotBlank()) { Text(text(R.string.mode_add_empty)) }
            Button({ add(true) }, enabled = name.isNotBlank()) { Text(text(R.string.mode_add_copy)) }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun WallpaperPreference(mode: LayoutMode, modes: LayoutModes) {
    val context = LocalContext.current

    fun set(picture: Uri?) {
        ModesScope.launch {
            if (!modes.setWallpaper(mode.id, picture)) {
                Toast.makeText(context, R.string.mode_wallpaper_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) set(it) }
    val state by modes.state.collectAsState()
    // Otherwise the launcher can't bring back the wallpaper from before
    val needsOthers = !modes.canReadWallpaper
    val description = when {
        mode.hasWallpaper && needsOthers && state.modes.any { !it.hasWallpaper } -> R.string.mode_wallpaper_set_needs_others
        mode.hasWallpaper -> R.string.mode_wallpaper_set
        needsOthers && state.modes.any { it.hasWallpaper } -> R.string.mode_wallpaper_description_needed
        else -> R.string.mode_wallpaper_description
    }
    SettingRow(
        title = text(R.string.mode_wallpaper),
        summary = text(description),
        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        end = if (mode.hasWallpaper) ({ RemoveButton { set(null) } }) else null,
    )
}

@Composable
private fun TimePreferences(trigger: TimeTrigger?, onChange: (TimeTrigger?) -> Unit) {
    val context = LocalContext.current
    SwitchRow(
        isOn = trigger != null,
        onChange = { onChange(if (it) TimeTrigger() else null) },
        title = text(R.string.mode_time),
        summary = trigger?.let { getTimeSummary(context, it) } ?: text(R.string.mode_time_description),
    )
    if (trigger == null) return
    ActionRow(
        title = text(R.string.mode_time_start),
        summary = formatTime(context, trigger.start),
        onClick = { pickTime(context, trigger.start) { onChange(trigger.copy(start = it)) } },
    )
    ActionRow(
        title = text(R.string.mode_time_end),
        summary = formatTime(context, trigger.end),
        onClick = { pickTime(context, trigger.end) { onChange(trigger.copy(end = it)) } },
    )
    SettingRow(
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DayOfWeek.entries.forEach { day ->
                    FilledTonalIconToggleButton(
                        checked = day.value in trigger.days,
                        onCheckedChange = { isOn ->
                            val days = if (isOn) trigger.days + day.value else trigger.days - day.value
                            if (days.isNotEmpty()) onChange(trigger.copy(days = days))
                        },
                    ) { Text(text = day.getDisplayName(TextStyle.NARROW, Locale.getDefault())) }
                }
            }
        },
    )
}

@Composable
private fun BluetoothPreference(trigger: BluetoothTrigger?, onChange: (BluetoothTrigger?) -> Unit) {
    val context = LocalContext.current
    var devices by remember { mutableStateOf<List<BluetoothTrigger>?>(null) }
    SettingRow(
        title = text(R.string.mode_bluetooth),
        summary = trigger?.name ?: text(R.string.mode_bluetooth_description),
        end = if (trigger != null) ({ RemoveButton { onChange(null) } }) else null,
        onClick = { devices = ModeSwitcher.getConnectedDevices(context) },
    )
    val connected = devices ?: return
    val close = { devices = null }
    if (connected.isEmpty()) {
        AlertDialog(
            onDismissRequest = close,
            title = { Text(text(R.string.mode_bluetooth)) },
            text = { Text(text(R.string.mode_bluetooth_none)) },
            confirmButton = { TextButton(close) { Text(text(android.R.string.ok)) } },
        )
    } else {
        val options = connected.map { device -> SheetOption(device.name, null, device == trigger) { onChange(device) } }
        OptionSheet(text(R.string.mode_bluetooth), options, close)
    }
}

@Composable
private fun WifiPreference(wifiName: String?, onChange: (String?) -> Unit) {
    val context = LocalContext.current

    fun useCurrentNetwork() {
        lateinit var wifi: WifiName
        var isDone = false

        fun finish() {
            if (isDone) return
            isDone = true
            wifi.stop()
            val name = wifi.name
            if (name != null) {
                onChange(name)
            } else {
                Toast.makeText(context, R.string.mode_wifi_unknown, Toast.LENGTH_LONG).show()
            }
        }
        wifi = WifiName(context, ::finish)
        wifi.start()
        if (wifi.isKnown) finish()
    }

    val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            useCurrentNetwork()
        } else {
            Toast.makeText(context, R.string.mode_wifi_no_permission, Toast.LENGTH_LONG).show()
        }
    }
    SettingRow(
        title = text(R.string.mode_wifi),
        summary = wifiName ?: text(R.string.mode_wifi_description),
        onClick = { request.launch(permissions) },
        end = if (wifiName != null) ({ RemoveButton { onChange(null) } }) else null,
    )
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painter = painterResource(R.drawable.ic_close), contentDescription = text(R.string.mode_trigger_remove))
    }
}

private fun pickTime(context: Context, minutes: Int, onPick: (Int) -> Unit) {
    val listener = TimePickerDialog.OnTimeSetListener { _, hour, minute -> onPick(hour * 60 + minute) }
    TimePickerDialog(context, listener, minutes / 60, minutes % 60, DateFormat.is24HourFormat(context)).show()
}

private fun formatTime(context: Context, minutes: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minutes / 60)
        set(Calendar.MINUTE, minutes % 60)
    }
    return DateFormat.getTimeFormat(context).format(time.time)
}

private fun getTimeSummary(context: Context, trigger: TimeTrigger): String {
    val times = "${formatTime(context, trigger.start)} \u2013 ${formatTime(context, trigger.end)}"
    if (trigger.days == TimeTrigger.ALL_DAYS) return times
    val days = trigger.days.sorted().joinToString { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    return "$times, $days"
}

private fun getTriggerSummary(context: Context, mode: LayoutMode): String? = listOfNotNull(
    mode.time?.let { getTimeSummary(context, it) },
    mode.bluetooth?.name,
    mode.wifiName,
).joinToString(" \u2022 ").ifEmpty { null }
