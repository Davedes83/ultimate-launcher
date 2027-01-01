package app.ultimatelauncher.settings.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.GridSetting
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.asState
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val DISABLED_ALPHA = 0.4f

/** A text without [parts] can have a percent sign that is only a percent sign. */
@Composable
internal fun text(@StringRes id: Int, vararg parts: Any) = if (parts.isEmpty()) stringResource(id) else stringResource(id, *parts)

/** Vibrates as strongly as the user set in the settings of the phone. */
@Composable
internal fun rememberVibration(): (MSDLToken) -> Unit {
    val context = LocalContext.current
    return remember(context) { { MSDLPlayerWrapper.INSTANCE.get(context).playToken(it) } }
}

/** The parts that all settings have. [end] is on the right side, and [below] has the full width. */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    summaryColor: Color = Color.Unspecified,
    isEnabled: Boolean = true,
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) = SettingRow(
    title = { Text(title) },
    modifier = modifier,
    summary = if (summary.isNullOrEmpty()) null else ({ Text(summary, color = summaryColor) }),
    isEnabled = isEnabled,
    start = start,
    end = end,
    below = below,
    onClick = onClick,
)

/** For titles that are more than a text. Without a [color] it has the one of the card. */
@Composable
fun SettingRow(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    summary: (@Composable () -> Unit)? = null,
    isEnabled: Boolean = true,
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
    color: Color = Color.Unspecified,
    interactions: MutableInteractionSource? = null,
    onClick: (() -> Unit)? = null,
) {
    val vibrate = rememberVibration()
    val colors = MaterialTheme.colorScheme
    val clickable = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(interactions, LocalIndication.current, isEnabled) {
            vibrate(MSDLToken.TAP_LOW_EMPHASIS)
            onClick()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color.takeOrElse { colors.surfaceContainer })
            .then(modifier)
            .then(clickable)
            .heightIn(min = 64.dp)
            .padding(horizontal = 18.dp, vertical = 13.dp)
            .alpha(if (isEnabled) 1f else DISABLED_ALPHA),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            start?.invoke()
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                WithText(MaterialTheme.typography.titleSmall, colors.onSurface, title)
                if (summary != null) WithText(MaterialTheme.typography.bodySmall, colors.onSurfaceVariant, summary)
            }
            end?.invoke()
        }
        below?.invoke()
    }
}

/** A setting that does nothing because of another one. A tap shows that one, and the reason isn't gray, so it can be read. */
@Composable
internal fun UnusedRow(title: String, obstacle: Obstacle) {
    val show = LocalShowSetting.current
    SettingRow(
        title = { Text(title, Modifier.alpha(DISABLED_ALPHA)) },
        summary = { Text(text(R.string.setting_unused, text(obstacle.title))) },
        onClick = { show(obstacle) },
    )
}

@Composable
private fun WithText(style: TextStyle, color: Color, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTextStyle provides style, LocalContentColor provides color, content = content)
}

@Composable
fun SwitchRow(
    title: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    isEnabled: Boolean = true,
    start: (@Composable () -> Unit)? = null,
) {
    val vibrate = rememberVibration()
    SettingRow(
        title = title,
        modifier = Modifier
            .toggleable(isOn, enabled = isEnabled, role = Role.Switch) {
                vibrate(if (it) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF)
                onChange(it)
            }
            .then(modifier),
        summary = summary,
        isEnabled = isEnabled,
        start = start,
        end = { Toggle(isOn) },
    )
}

/** A row that opens something, with a switch next to it. */
@Composable
fun LinkSwitchRow(
    title: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    isEnabled: Boolean = true,
    isSwitchEnabled: Boolean = isEnabled,
    start: (@Composable () -> Unit)? = null,
) {
    val vibrate = rememberVibration()
    SettingRow(
        title = title,
        modifier = modifier,
        summary = summary,
        isEnabled = isEnabled,
        start = start,
        end = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                VerticalDivider(Modifier.height(32.dp))
                Toggle(
                    isOn,
                    Modifier
                        .toggleable(isOn, null, null, isSwitchEnabled, Role.Switch) {
                            vibrate(if (it) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF)
                            onChange(it)
                        }
                        .alpha(if (isSwitchEnabled) 1f else DISABLED_ALPHA)
                        .semantics { contentDescription = title }
                        .minimumInteractiveComponentSize(),
                )
            }
        },
        onClick = onClick,
    )
}

/** Shows the value at the end, and the other options in a menu on the row. */
@Composable
fun <T> ChoiceRow(
    title: String,
    value: T,
    options: List<Option<T>>,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    isEnabled: Boolean = true,
    end: (@Composable () -> Unit)? = null,
) {
    var isOpen by remember { mutableStateOf(false) }
    val vibrate = rememberVibration()
    Box {
        ValueRow(title, options.firstOrNull { it.value == value }?.label?.invoke(), modifier, summary, isEnabled, end = end, canOpen = true) { isOpen = true }
        // Next to the value
        DropdownMenu(isOpen, { isOpen = false }, Modifier.widthIn(min = 200.dp), DpOffset(18.dp, 0.dp), shape = MaterialTheme.shapes.large) {
            options.forEach { option ->
                val isChosen = option.value == value
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isChosen) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        )
                    },
                    onClick = {
                        vibrate(MSDLToken.TAP_LOW_EMPHASIS)
                        isOpen = false
                        onChoose(option.value)
                    },
                    modifier = Modifier.semantics { if (isChosen) stateDescription = "✓" },
                    enabled = option.isEnabled,
                    trailingIcon = {
                        if (isChosen) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
                    },
                )
            }
        }
    }
}

/** A row with what is chosen, at the end if it's short, and otherwise under the text. */
@Composable
internal fun ValueRow(
    title: String,
    value: String?,
    modifier: Modifier = Modifier,
    summary: String? = null,
    isEnabled: Boolean = true,
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    canOpen: Boolean = false,
    onClick: () -> Unit,
) {
    val hasValue = !value.isNullOrEmpty()
    val isLong = hasValue && (hasLargeText() || value.length > MAX_LENGTH_AT_END || value.split(' ').any { it.length > MAX_WORD_AT_END })
    SettingRow(
        title = title,
        modifier = modifier,
        summary = summary,
        isEnabled = isEnabled,
        start = start,
        end = if (end == null && (!hasValue || isLong)) {
            null
        } else {
            {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    end?.invoke()
                    if (hasValue && !isLong) ValueLabel(value, canOpen, Modifier.asEndOfRow())
                }
            }
        },
        below = if (hasValue && isLong) ({ ValueLabel(value, canOpen, Modifier.padding(top = 8.dp)) }) else null,
        onClick = onClick,
    )
}

private const val MAX_LENGTH_AT_END = 18
private const val MAX_WORD_AT_END = 12

enum class SliderUnit(internal val format: @Composable (Float) -> String) {
    NONE({ it.roundToInt().toString() }),
    PERCENT({ stringResource(R.string.n_percent, it.roundToInt()) }),

    /** 1 is 100%. */
    FACTOR({ stringResource(R.string.n_percent, (it * 100).roundToInt()) }),
    DP({ "${it.roundToInt()} dp" }),
    PX({ "${it.roundToInt()} px" }),
    MILLISECONDS({ "${it.roundToInt()} ms" }),
}

/** In milliseconds. */
private const val STEP_PAUSE = 500L

/** [onChange] is only called when the finger is lifted, because a change can redraw the home screen. */
@Composable
fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    unit: SliderUnit,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    isEnabled: Boolean = true,
    onReset: (() -> Unit)? = null,
) {
    var position by remember(value) { mutableFloatStateOf(value) }
    val vibrate = rememberVibration()
    val label = unit.format(position)

    fun move(to: Float) {
        val new = snap(to, range, step)
        if (new == position) return
        vibrate(if (new == range.start || new == range.endInclusive) MSDLToken.DRAG_THRESHOLD_INDICATOR_LIMIT else MSDLToken.DRAG_INDICATOR_DISCRETE)
        position = new
    }

    // Several taps on a button are one change, also if the user leaves the screen right after them
    var stepped by remember { mutableStateOf<Float?>(null) }
    val save by rememberUpdatedState {
        stepped?.let(onChange)
        stepped = null
    }
    LaunchedEffect(stepped) {
        if (stepped != null) {
            delay(STEP_PAUSE)
            save()
        }
    }
    DisposableEffect(Unit) { onDispose { save() } }
    val reset = @Composable {
        if (onReset != null) {
            IconButton(onReset, Modifier.size(36.dp)) { Icon(Icons.Rounded.Restore, text(R.string.settings_reset_one, title), Modifier.size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    // Next to a large text there's no room for the value
    val isBelow = hasLargeText()
    SettingRow(
        title = title,
        modifier = modifier,
        summary = summary,
        isEnabled = isEnabled,
        end = if (isBelow) {
            null
        } else {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    reset()
                    ValueLabel(label, canOpen = false)
                }
            }
        },
        below = {
            if (isBelow) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    ValueLabel(label, canOpen = false)
                    reset()
                }
            }
            StepSlider(
                value = position,
                range = range,
                onMove = ::move,
                onRelease = {
                    stepped = null
                    if (position != value) onChange(position)
                },
                onStep = {
                    move(position + it * step)
                    stepped = position
                },
                isEnabled = isEnabled,
                modifier = Modifier.semantics {
                    contentDescription = title
                    stateDescription = label
                },
            )
        },
    )
}

@Composable
fun SliderRow(title: String, value: Int, range: IntRange, modifier: Modifier = Modifier, summary: String? = null, step: Int = 1, unit: SliderUnit = SliderUnit.NONE, onReset: (() -> Unit)? = null, onChange: (Int) -> Unit) = SliderRow(
    title = title,
    value = value.toFloat(),
    range = range.first.toFloat()..range.last.toFloat(),
    step = step.toFloat(),
    unit = unit,
    onChange = { onChange(it.roundToInt()) },
    modifier = modifier,
    summary = summary,
    onReset = onReset,
)

/** A slider for the grid that the home screen has now. */
@Composable
internal fun GridSlider(setting: GridSetting, title: String, range: IntRange, summary: String? = null) {
    val grid = InvariantDeviceProfile.INSTANCE.get(LocalContext.current).closestProfile
    val value = setting.asState().value
    SliderRow(title, value, range, summary = summary) { setting.set(it, grid) }
}

@Composable
fun WarningRow(text: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onErrorContainer
    Row(
        modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 18.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.WarningAmber, null, tint = color)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

/** Something that the user should know and can change with the button. */
@Composable
fun NoticeRow(title: String, text: String, button: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().background(colors.primaryContainer).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
        Button(onClick, Modifier.padding(top = 8.dp)) { Text(button) }
    }
}

/** The switch at the top of a screen that turns all of it on and off. */
@Composable
fun MainSwitch(title: String, isOn: Boolean, onChange: (Boolean) -> Unit, summary: String? = null, isEnabled: Boolean = true) {
    val vibrate = rememberVibration()
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(if (isOn) colors.primary.copy(alpha = 0.16f) else Color.Transparent)
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .card(background)
            .toggleable(isOn, enabled = isEnabled, role = Role.Switch) {
                vibrate(if (it) MSDLToken.SWITCH_ON else MSDLToken.SWITCH_OFF)
                onChange(it)
            }
            .heightIn(min = 76.dp)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .alpha(if (isEnabled) 1f else DISABLED_ALPHA),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Toggle(isOn)
    }
}

/** The nearest value that can be chosen. The end can always be reached, also if it isn't on a step. */
internal fun snap(value: Float, range: ClosedFloatingPointRange<Float>, step: Float): Float {
    if (step <= 0f || value >= range.endInclusive) return value.coerceIn(range)
    val steps = ((value - range.start) / step).roundToInt()
    // Otherwise 0.1 + 0.2 isn't 0.3
    val snapped = (range.start.toBigDecimalText() + step.toBigDecimalText() * steps.toBigDecimal()).toFloat()
    return snapped.coerceIn(range)
}

private fun Float.toBigDecimalText() = toString().toBigDecimal()

@Composable
fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    question: String? = null,
    isEnabled: Boolean = true,
    start: (@Composable () -> Unit)? = null,
) {
    var isAsking by remember { mutableStateOf(false) }
    SettingRow(title, modifier, summary, isEnabled = isEnabled, start = start, onClick = { if (question == null) onClick() else isAsking = true })
    if (isAsking && question != null) {
        QuestionDialog(title, question, onDismiss = { isAsking = false }, onConfirm = onClick)
    }
}

@Composable
fun QuestionDialog(
    title: String,
    question: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmLabel: String = stringResource(android.R.string.ok),
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(question) },
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm()
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** One of several rows of which one is chosen. */
@Composable
fun RadioRow(
    title: String,
    isChosen: Boolean,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    isEnabled: Boolean = true,
    end: (@Composable () -> Unit)? = null,
) {
    val vibrate = rememberVibration()
    SettingRow(
        title = title,
        modifier = Modifier
            .selectable(isChosen, enabled = isEnabled, role = Role.RadioButton) {
                vibrate(MSDLToken.TAP_LOW_EMPHASIS)
                onChoose()
            }
            .then(modifier),
        summary = summary,
        isEnabled = isEnabled,
        start = { RadioButton(isChosen, onClick = null, enabled = isEnabled) },
        end = end,
    )
}

/** Shows a text, and lets the user write another one. The [hint] is shown while writing. */
@Composable
fun TextRow(
    title: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    hint: String? = null,
    isEnabled: Boolean = true,
    isValid: (String) -> Boolean = { true },
) {
    var isOpen by remember { mutableStateOf(false) }
    SettingRow(
        title = title,
        modifier = modifier,
        summary = value.ifEmpty { placeholder },
        summaryColor = if (value.isEmpty()) Color.Unspecified else MaterialTheme.colorScheme.primary,
        isEnabled = isEnabled,
        onClick = { isOpen = true },
    )
    if (isOpen) TextDialog(title, value, { isOpen = false }, onChange, placeholder, hint, isValid)
}

@Composable
fun TextDialog(
    title: String,
    value: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    placeholder: String? = null,
    hint: String? = null,
    isValid: (String) -> Boolean = { true },
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(0, value.length))) }
    val focus = remember { FocusRequester() }
    val isAllowed = isValid(field.text)
    fun confirm() {
        if (!isAllowed) return
        onDismiss()
        onConfirm(field.text.trim())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { field = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = placeholder?.let { { Text(it) } },
                supportingText = hint?.let { { Text(it) } },
                isError = !isAllowed && field.text.isNotEmpty(),
                singleLine = true,
                keyboardActions = KeyboardActions { confirm() },
            )
        },
        confirmButton = { TextButton(::confirm, enabled = isAllowed) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
fun SwitchRow(setting: Setting<Boolean>, title: String, modifier: Modifier = Modifier, summary: String? = null, isEnabled: Boolean = true) {
    val isOn = setting.asState().value
    SwitchRow(title, isOn, setting::set, modifier, summary, isEnabled)
}

@Composable
fun <T> ChoiceRow(setting: Setting<T>, title: String, options: List<Option<T>>, modifier: Modifier = Modifier, summary: String? = null, isEnabled: Boolean = true) {
    val value = setting.asState().value
    ChoiceRow(title, value, options, setting::set, modifier, summary, isEnabled)
}

/** Opens another screen. The [value] is what is chosen there. */
@Composable
fun LinkRow(title: String, to: Route, modifier: Modifier = Modifier, summary: String? = null, value: String? = null, end: (@Composable () -> Unit)? = null) {
    val navigation = LocalNavigation.current
    ValueRow(
        title = title,
        value = value,
        modifier = modifier,
        summary = summary,
        end = end ?: if (value.isNullOrEmpty()) ({ Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }) else null,
        onClick = { navigation.navigate(to) },
    )
}

/** A [MainSwitch] and what it turns on, which is only shown while it's on. */
@Composable
fun MainSwitchContent(setting: Setting<Boolean>, title: String, summary: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val isOn = setting.asState().value
    Column(verticalArrangement = Arrangement.spacedBy(GROUP_SPACE)) {
        MainSwitch(title, isOn, setting::set, summary)
        Conditional({ isOn }) { Column(verticalArrangement = Arrangement.spacedBy(GROUP_SPACE), content = content) }
    }
}
