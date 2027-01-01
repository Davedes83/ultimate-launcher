package app.ultimatelauncher.settings.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.settings.GridSetting
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.asState
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R

/** A screen with settings. It only describes them, so that they can be shown and also searched. */
class Page internal constructor(@StringRes val title: Int, val groups: List<Group>)

/** Settings in one card, with a [title] above it and an explanation below it. */
class Group internal constructor(
    @StringRes val title: Int?,
    @StringRes val footer: Int?,
    val isVisible: Condition?,
    val items: List<Item>,
    /** False for things that aren't settings, for example a preview. */
    val isCard: Boolean = true,
    /** A preview that stays at the top while the page scrolls. */
    val isPinned: Boolean = false,
)

/** One setting. It can be found by its [title] and [summary] if it has a title. */
class Item internal constructor(
    @StringRes val title: Int?,
    @StringRes val summary: Int?,
    val isVisible: Condition?,
    val content: @Composable () -> Unit,
)

typealias Condition = @Composable () -> Boolean

/** The setting with this [title] makes another one useless. It's on the screen [route], or on the same one without that. */
class Obstacle(@StringRes val title: Int, val route: Route? = null)

/** Finds what is in the way of a setting now, or null if the setting works. */
typealias ObstacleFinder = @Composable () -> Obstacle?

/** For a setting that only works while [isMet], which depends on the setting with this [title]. */
fun needs(@StringRes title: Int, route: Route? = null, isMet: Condition): ObstacleFinder {
    val obstacle = Obstacle(title, route)
    return { if (isMet()) null else obstacle }
}

/** The first one that is in the way. */
infix fun ObstacleFinder.and(other: ObstacleFinder): ObstacleFinder = { this() ?: other() }

/** One of the values that the user can choose for a setting. */
class Option<T>(val value: T, val isEnabled: Boolean = true, val label: @Composable () -> String)

fun page(@StringRes title: Int, build: PageBuilder.() -> Unit) = Page(title, PageBuilder().apply(build).groups)

@DslMarker
private annotation class PageDsl

@PageDsl
class PageBuilder internal constructor() {
    internal val groups = mutableListOf<Group>()

    fun group(
        @StringRes title: Int? = null,
        @StringRes footer: Int? = null,
        isVisible: Condition? = null,
        build: GroupBuilder.() -> Unit,
    ) {
        groups += Group(title, footer, isVisible.whileMainIsOn(), GroupBuilder().apply(build).items)
    }

    /** Turns everything on the screen on and off. It has to come first. */
    fun mainSwitch(setting: Setting<Boolean>, @StringRes title: Int, @StringRes summary: Int? = null) {
        val item = Item(title, summary, null) {
            val isOn = setting.asState().value
            MainSwitch(text(title), isOn, setting::set, summary?.let { text(it) })
        }
        groups += Group(null, null, null, listOf(item), isCard = false)
        main = setting
    }

    /** Something without a card, for example a preview. */
    fun content(isVisible: Condition? = null, content: @Composable () -> Unit) {
        groups += Group(null, null, isVisible.whileMainIsOn(), listOf(Item(null, null, null, content)), isCard = false)
    }

    /** Shows what the settings change. It stays at the top while the page scrolls, and there can be only one. */
    fun preview(isVisible: Condition? = null, content: @Composable () -> Unit) {
        groups += Group(null, null, isVisible.whileMainIsOn(), listOf(Item(null, null, null, content)), isCard = false, isPinned = true)
    }

    /** Groups that are also shown while the main switch is off. */
    fun always(build: PageBuilder.() -> Unit) {
        val before = main
        main = null
        build()
        main = before
    }

    private var main: Setting<Boolean>? = null

    private fun Condition?.whileMainIsOn(): Condition? {
        val main = main ?: return this
        return { main.asState().value && this?.invoke() ?: true }
    }
}

@PageDsl
class GroupBuilder internal constructor() {
    internal val items = mutableListOf<Item>()

    /** Something that the other functions can't show. While the [obstacle] is there, it's gray and only says why. */
    fun custom(
        @StringRes title: Int? = null,
        @StringRes summary: Int? = null,
        isVisible: Condition? = null,
        obstacle: ObstacleFinder? = null,
        content: @Composable () -> Unit,
    ) {
        items += if (title == null || obstacle == null) {
            Item(title, summary, isVisible, content)
        } else {
            Item(title, summary, isVisible) {
                val found = obstacle()
                if (found == null) content() else UnusedRow(text(title), found)
            }
        }
    }

    fun switch(
        setting: Setting<Boolean>,
        @StringRes title: Int,
        @StringRes summary: Int,
        isEnabled: Condition? = null,
        isVisible: Condition? = null,
        obstacle: ObstacleFinder? = null,
    ) = custom(title, summary, isVisible, obstacle) {
        val isOn = setting.asState().value
        SwitchRow(text(title), isOn, setting::set, summary = text(summary), isEnabled = isEnabled?.invoke() ?: true)
    }

    fun <T> choice(
        setting: Setting<T>,
        @StringRes title: Int,
        options: List<Option<T>>,
        @StringRes summary: Int? = null,
        isEnabled: Condition? = null,
        isVisible: Condition? = null,
        obstacle: ObstacleFinder? = null,
    ) = custom(title, summary, isVisible, obstacle) {
        val value = setting.asState().value
        ChoiceRow(text(title), value, options, setting::set, summary = summary?.let { text(it) }, isEnabled = isEnabled?.invoke() ?: true)
    }

    /** [step] is the distance between the values that can be chosen. */
    fun slider(
        setting: Setting<Int>,
        @StringRes title: Int,
        range: IntRange,
        step: Int = 1,
        unit: SliderUnit = SliderUnit.NONE,
        @StringRes summary: Int? = null,
        isVisible: Condition? = null,
        obstacle: ObstacleFinder? = null,
    ) = custom(title, summary, isVisible, obstacle) {
        val value = setting.asState().value
        SliderRow(text(title), value, range, summary = summary?.let { text(it) }, step = step, unit = unit, onReset = setting.takeReset(value)) { setting.set(it) }
    }

    fun slider(
        setting: Setting<Float>,
        @StringRes title: Int,
        range: ClosedFloatingPointRange<Float>,
        step: Float,
        unit: SliderUnit = SliderUnit.FACTOR,
        @StringRes summary: Int? = null,
        isVisible: Condition? = null,
        obstacle: ObstacleFinder? = null,
    ) = custom(title, summary, isVisible, obstacle) {
        val value = setting.asState().value
        SliderRow(text(title), value, range, step, unit, setting::set, summary = summary?.let { text(it) }, onReset = setting.takeReset(value))
    }

    /** Returns null if there's nothing to reset. */
    private fun <T> Setting<T>.takeReset(value: T): (() -> Unit)? = if (value == defaultValue) null else ::reset

    /** A number of columns or rows that is different for each grid of the home screen until the user sets it. */
    fun slider(setting: GridSetting, @StringRes title: Int, range: IntRange, @StringRes summary: Int? = null, isVisible: Condition? = null, obstacle: ObstacleFinder? = null) = custom(title, summary, isVisible, obstacle) {
        GridSlider(setting, text(title), range, summary?.let { text(it) })
    }

    /** Two sliders on a phone that folds, and otherwise one. */
    fun foldingSlider(folded: Setting<Int>, unfolded: Setting<Int>, @StringRes title: Int, range: IntRange, @StringRes summary: Int) {
        if (!isFoldable) return slider(folded, title, range, summary = summary)
        custom(title) {
            val value = folded.asState().value
            SliderRow(stringResource(R.string.state_folded, text(title)), value, range) { folded.set(it) }
        }
        custom(title) {
            val value = unfolded.asState().value
            SliderRow(stringResource(R.string.state_unfolded, text(title)), value, range) { unfolded.set(it) }
        }
        warning(R.string.foldable_columns_error) { folded.asState().value > unfolded.asState().value }
    }

    fun foldingSlider(folded: GridSetting, unfolded: GridSetting, @StringRes title: Int, range: IntRange, @StringRes summary: Int) {
        if (!isFoldable) return slider(folded, title, range, summary)
        custom(title) { GridSlider(folded, stringResource(R.string.state_folded, text(title)), range) }
        custom(title) { GridSlider(unfolded, stringResource(R.string.state_unfolded, text(title)), range) }
        warning(R.string.foldable_columns_error) { folded.asState().value > unfolded.asState().value }
    }

    /** Shown while [isVisible], for example because two settings don't fit together. */
    fun warning(@StringRes text: Int, isVisible: Condition) = custom(isVisible = isVisible) { WarningRow(text(text)) }

    /** Opens another screen. The [value] is what is chosen there. */
    fun link(
        to: Route,
        @StringRes title: Int,
        @StringRes summary: Int? = null,
        end: (@Composable () -> Unit)? = null,
        isVisible: Condition? = null,
        obstacle: ObstacleFinder? = null,
        value: (@Composable () -> String?)? = null,
    ) = custom(title, summary, isVisible, obstacle) {
        LinkRow(text(title), to, summary = summary?.let { text(it) }, value = value?.invoke(), end = end)
    }

    /** Does something, after a question if there's a [question]. */
    fun action(
        @StringRes title: Int,
        @StringRes summary: Int? = null,
        @StringRes question: Int? = null,
        isVisible: Condition? = null,
        onClick: (Context) -> Unit,
    ) = custom(title, summary, isVisible) {
        val context = LocalContext.current
        ActionRow(text(title), summary = summary?.let { text(it) }, question = question?.let { text(it) }, onClick = { onClick(context) })
    }

    private val isFoldable get() = InvariantDeviceProfile.deviceType == InvariantDeviceProfile.TYPE_MULTI_DISPLAY
}
