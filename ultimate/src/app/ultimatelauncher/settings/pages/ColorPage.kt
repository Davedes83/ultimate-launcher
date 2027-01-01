package app.ultimatelauncher.settings.pages

import android.graphics.Color as AndroidColor
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.Family
import app.ultimatelauncher.colors.Palette
import app.ultimatelauncher.colors.PaletteStyle
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.folder.PictureChoice
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.LinkRow
import app.ultimatelauncher.settings.ui.ObstacleFinder
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.TextRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.theme.isThemeDark
import app.ultimatelauncher.theme.rememberPalette
import app.ultimatelauncher.theme.toColorScheme
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.R
import kotlin.math.roundToInt

/** The colors that the user can set, with the titles of their screens. */
private fun getTitles(s: UltimateSettings) = mapOf(
    s.accentColor to R.string.accent_color,
    s.folderColor to R.string.folder_preview_bg_color_label,
    s.hotseatBackgroundColor to R.string.hotseat_bg_color_label,
    s.sideDockColor to R.string.side_dock_color,
    s.strokeColorStyle to R.string.qsb_hotseat_stroke_color,
    s.appDrawerBackgroundColor to R.string.app_drawer_bg_color_label,
    s.workProfileTabBackgroundColor to R.string.work_profile_tab_background_label,
    s.widgetColor to R.string.widget_color,
    s.menuColor to R.string.menu_color,
    s.everywhereColor to R.string.everywhere_color,
    s.notificationDotColor to R.string.notification_dots_color,
    s.notificationDotTextColor to R.string.notification_dots_text_color,
)

/** The row that opens the [ColorPage]. */
internal fun GroupBuilder.color(setting: Setting<ColorSource>, @StringRes title: Int, @StringRes summary: Int? = null, isVisible: Condition? = null, obstacle: ObstacleFinder? = null) = custom(title, summary, isVisible, obstacle) {
    val source by setting.asState()
    LinkRow(text(title), Route.Color(setting.key), summary = summary?.let { text(it) }, value = source.label, end = { ColorDot(source, isLikeMain = setting.defaultValue != ColorSource.Automatic) })
}

internal val ColorSource.label
    @Composable get() = when (this) {
        ColorSource.Automatic -> text(R.string.automatic)
        ColorSource.Phone -> text(R.string.color_of_phone)
        is ColorSource.Wallpaper -> if (index == 0) text(R.string.wallpaper) else text(R.string.color_of_wallpaper, index + 1)
        is ColorSource.Own -> hexCode(color)
    }

private fun hexCode(color: Int) = "#%06X".format(color and 0xFFFFFF)

/** @param isLikeMain is true for something that has the main color until the user chooses another one. */
@Composable
private fun ColorDot(source: ColorSource, isLikeMain: Boolean) {
    val isDark = isThemeDark()
    val palette = rememberPalette()
    val color = (if (isLikeMain) palette.blackOrWhiteFor(source, isDark) else null) ?: source.getColor(LocalContext.current, isDark)
    val modifier = Modifier.size(32.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
    if (color == 0) {
        Icon(Icons.Rounded.AutoAwesome, null, modifier.padding(6.dp), MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        Box(modifier.background(Color(color)))
    }
}

/** Colors of the phone, the wallpaper and the user for one setting. */
@Composable
fun ColorPage(key: String) {
    val s = ultimateSettings()
    val (setting, title) = remember(key) { getTitles(s).entries.firstOrNull { it.key.key == key } } ?: return
    val isMainColor = setting == s.accentColor
    val chosen by setting.asState()
    PageFrame(text(title)) {
        if (isMainColor) {
            val style by s.colorStyle.asState()
            MainColorPreview(Palettes.get(LocalContext.current).get(chosen, style))
        }
        CardGroup(footer = text(R.string.colors_following_description)) {
            FollowingColors(chosen, canBeAutomatic = setting.defaultValue == ColorSource.Automatic, isPalette = isMainColor, onChoose = setting::set)
            if (isMainColor) Styles(chosen, s.colorStyle)
        }
        CardGroup(title = text(R.string.colors_ready_made)) { ReadyMadeColors(chosen, setting::set) }
        CardGroup(title = text(R.string.colors_own)) { OwnColor(chosen, setting::set) }
    }
}

// Colors that change with the phone or the wallpaper

@Composable
internal fun FollowingColors(chosen: ColorSource, canBeAutomatic: Boolean, isPalette: Boolean, onChoose: (ColorSource) -> Unit, title: String = text(R.string.colors_following)) {
    val context = LocalContext.current
    val isDark = isThemeDark()
    val count = rememberWallpaperColors().size
    val options = buildList {
        if (canBeAutomatic) add(ColorSource.Automatic)
        add(ColorSource.Phone)
        repeat(count) { add(ColorSource.Wallpaper(it)) }
    }
    PictureChoice(title, options, chosen, onChoose, { it.label }) { option, colors ->
        val color = option.getColor(context, isDark)
        when {
            color == 0 -> drawAutomatic(colors)
            isPalette -> drawPalette(Palettes.get(context).get(option, PaletteStyle.BALANCED))
            else -> drawCircle(Color(color))
        }
    }
}

@Composable
private fun Styles(source: ColorSource, setting: Setting<PaletteStyle>) {
    val palettes = Palettes.get(LocalContext.current)
    val chosen by setting.asState()
    PictureChoice(text(R.string.color_style_label), PaletteStyle.entries, chosen, setting::set, { text(it.title) }) { style, _ ->
        drawPalette(palettes.get(source, style))
    }
}

/** The colors can change while the screen is open. */
@Composable
private fun rememberWallpaperColors(): List<Int> {
    val look = WallpaperLook.get(LocalContext.current)
    var colors by remember { mutableStateOf(look.colors) }
    DisposableEffect(look) {
        val listener = WallpaperLook.Listener { colors = look.colors }
        look.addListener(listener)
        onDispose { look.removeListener(listener) }
    }
    return colors
}

private fun DrawScope.drawAutomatic(colors: List<Color>) {
    drawCircle(Brush.sweepGradient(colors.drop(1) + colors[1]))
    drawCircle(colors.first(), size.minDimension * 0.22f)
}

/** The three main colors, like in the settings of Android. */
private fun DrawScope.drawPalette(palette: Palette) {
    drawArc(Color(palette[Family.PRIMARY, 300]), 180f, 180f, useCenter = true)
    drawArc(Color(palette[Family.SECONDARY, 200]), 90f, 90f, useCenter = true)
    drawArc(Color(palette[Family.TERTIARY, 300]), 0f, 90f, useCenter = true)
    drawCircle(Color(palette.blackOrWhite(isWhite = false) ?: palette[Family.PRIMARY, 600]), size.minDimension * 0.2f)
}

// Ready-made colors

private val READY_MADE = listOf(
    0xFFE53935, 0xFFEC407A, 0xFFAB47BC, 0xFF7E57C2, 0xFF5C6BC0, 0xFF2F6BFF,
    0xFF29B6F6, 0xFF26C6DA, 0xFF26A69A, 0xFF43A047, 0xFF9CCC65, 0xFFD4E157,
    0xFFFFEE58, 0xFFFFCA28, 0xFFFFA726, 0xFFFF7043, 0xFF8D6E63, 0xFF78909C,
    0xFFFFFFFF, 0xFFD6D6D6, 0xFF9E9E9E, 0xFF616161, 0xFF2B2B2B, 0xFF000000,
).map { ColorSource.Own(it.toInt()) }

private const val COLUMNS = 6

@Composable
private fun ReadyMadeColors(chosen: ColorSource, onChoose: (ColorSource) -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(20.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        READY_MADE.chunked(COLUMNS).forEach { colors ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                colors.forEach { source ->
                    Box(Modifier.weight(1f), Alignment.Center) { Swatch(source, source == chosen) { onChoose(source) } }
                }
            }
        }
    }
}

@Composable
private fun Swatch(source: ColorSource.Own, isChosen: Boolean, onChoose: () -> Unit) {
    val color = Color(source.color)
    Box(
        modifier = Modifier
            .widthIn(max = 56.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .selectable(isChosen, role = Role.RadioButton, onClick = onChoose)
            .semantics { contentDescription = hexCode(source.color) },
        contentAlignment = Alignment.Center,
    ) {
        if (isChosen) Icon(Icons.Rounded.Check, null, tint = if (color.luminance() > 0.4f) Color.Black else Color.White)
    }
}

// Any color

/** Hue from 0 to 360, saturation and brightness from 0 to 1. */
private data class Hsv(val hue: Float, val saturation: Float, val brightness: Float) {
    fun toColor() = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness))

    companion object {
        fun of(color: Int) = FloatArray(3).let {
            AndroidColor.colorToHSV(color, it)
            Hsv(it[0], it[1], it[2])
        }
    }
}

@Composable
private fun OwnColor(chosen: ColorSource, onChoose: (ColorSource) -> Unit) {
    val context = LocalContext.current
    var color by remember { mutableStateOf(Hsv.of(chosen.getColor(context, isDark = false).takeIf { it != 0 } ?: ColorSource.DEFAULT)) }
    // Something else on the screen can change it. A gray keeps its hue, which a color code doesn't have.
    if (chosen is ColorSource.Own && chosen.color != color.toColor()) color = Hsv.of(chosen.color)
    var isMoving by remember { mutableStateOf<Hsv?>(null) }
    val shown = isMoving ?: color
    fun apply() {
        val new = isMoving ?: return
        isMoving = null
        color = new
        onChoose(ColorSource.Own(new.toColor()))
    }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 20.dp, vertical = 16.dp)) {
        Box(Modifier.fillMaxWidth().height(56.dp).clip(MaterialTheme.shapes.large).background(Color(shown.toColor())))
        Spacer(Modifier.height(8.dp))
        val hues = remember { List(7) { Color.hsv(it * 60f % 360, 1f, 1f) } }
        GradientSlider(text(R.string.hsb_hue), shown.hue / 360, hues, "${shown.hue.roundToInt()}°", { isMoving = shown.copy(hue = it * 360) }, ::apply)
        val saturations = listOf(shown.copy(saturation = 0f), shown.copy(saturation = 1f)).map { Color(it.toColor()) }
        GradientSlider(text(R.string.hsb_saturation), shown.saturation, saturations, percent(shown.saturation), { isMoving = shown.copy(saturation = it) }, ::apply)
        val brightnesses = listOf(Color.Black, Color(shown.copy(brightness = 1f).toColor()))
        GradientSlider(text(R.string.hsb_brightness), shown.brightness, brightnesses, percent(shown.brightness), { isMoving = shown.copy(brightness = it) }, ::apply)
    }
    TextRow(
        title = text(R.string.color_code),
        value = hexCode(shown.toColor()),
        onChange = { code -> parseCode(code)?.let { onChoose(ColorSource.Own(it)) } },
        isValid = { parseCode(it) != null },
    )
}

@Composable
private fun percent(value: Float) = text(R.string.n_percent, (value * 100).roundToInt())

/** With or without the # at the start. */
private fun parseCode(code: String): Int? = code.trim().removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)?.let { it or AndroidColor.BLACK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradientSlider(label: String, value: Float, colors: List<Color>, valueText: String, onChange: (Float) -> Unit, onFinish: () -> Unit) = Column {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(valueText, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val state = remember { SliderState(value) }
    state.value = value
    Slider(
        state = state,
        onValueChange = onChange,
        onValueChangeFinished = onFinish,
        modifier = Modifier.semantics { contentDescription = label },
        track = {
            Box(Modifier.fillMaxWidth().height(20.dp).clip(CircleShape).background(Brush.horizontalGradient(colors)))
        },
    )
}

// Preview of the main color

/** A piece of the launcher with the light and the dark theme. */
@Composable
private fun MainColorPreview(palette: Palette) {
    val isBlack by ultimateSettings().pureBlack.asState()
    val schemes = remember(palette, isBlack) { listOf(palette.toColorScheme(isDark = false, isBlack), palette.toColorScheme(isDark = true, isBlack)) }
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(188.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge)
            .clip(MaterialTheme.shapes.extraLarge),
    ) {
        schemes.forEach { colors ->
            Canvas(Modifier.weight(1f).fillMaxWidth().height(188.dp)) {
                fun box(color: Color, x: Dp, y: Dp, width: Float, height: Dp, corner: Dp) = drawRoundRect(color, Offset(x.toPx(), y.toPx()), Size(width, height.toPx()), CornerRadius(corner.toPx()))
                val space = 16.dp
                val inner = size.width - 2 * space.toPx()
                drawRect(colors.surface)
                // The search, with its symbol
                box(colors.surfaceContainerHigh, space, space, inner, 36.dp, 18.dp)
                drawCircle(colors.primary, 6.dp.toPx(), Offset(34.dp.toPx(), 34.dp.toPx()), style = Stroke(2.dp.toPx()))
                // Icons in the colors of the launcher
                val step = inner / 3
                repeat(3) {
                    val middle = Offset(space.toPx() + step * (it + 0.5f), 86.dp.toPx())
                    drawCircle(colors.primaryContainer, 18.dp.toPx(), middle)
                    drawCircle(colors.onPrimaryContainer, 7.dp.toPx(), middle)
                }
                // A row of the settings, a button and a switch
                box(colors.surfaceContainer, space, 120.dp, inner, 52.dp, 18.dp)
                box(colors.primary, 28.dp, 134.dp, 56.dp.toPx(), 24.dp, 12.dp)
                val end = size.width - 28.dp.toPx()
                drawRoundRect(colors.primary, Offset(end - 40.dp.toPx(), 134.dp.toPx()), Size(40.dp.toPx(), 24.dp.toPx()), CornerRadius(12.dp.toPx()))
                drawCircle(colors.onPrimary, 8.dp.toPx(), Offset(end - 12.dp.toPx(), 146.dp.toPx()))
            }
        }
    }
}
