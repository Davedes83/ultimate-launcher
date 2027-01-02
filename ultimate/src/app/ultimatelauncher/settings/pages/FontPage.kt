package app.ultimatelauncher.settings.pages

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ultimatelauncher.fonts.FlexFont
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.GoogleFont
import app.ultimatelauncher.fonts.GoogleFonts
import app.ultimatelauncher.fonts.LauncherFont
import app.ultimatelauncher.fonts.OwnFont
import app.ultimatelauncher.fonts.PhoneFont
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.LOW
import app.ultimatelauncher.settings.ui.LinkRow
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.MoreMenu
import app.ultimatelauncher.settings.ui.ObstacleFinder
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.RadioRow
import app.ultimatelauncher.settings.ui.SearchField
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SliderRow
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ui.words
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The fonts that the user can set, with the titles of their screens. */
private fun getTitles(s: UltimateSettings) = mapOf(
    s.mainFont to R.string.font_main,
    s.fontWorkspace to R.string.font_for_names,
    s.fontHeading to R.string.font_for_headings,
    s.fontHeadingMedium to R.string.font_for_buttons,
    s.fontBody to R.string.font_for_text,
    s.fontBodyMedium to R.string.font_for_important_text,
)

/** The fonts of Android that look different from each other. */
private val PHONE_FONTS = mapOf(
    PhoneFont.DEFAULT to R.string.font_of_phone,
    "sans-serif-condensed" to R.string.font_condensed,
    "serif" to R.string.font_serif,
    "monospace" to R.string.font_monospace,
    "casual" to R.string.font_casual,
    "cursive" to R.string.font_cursive,
)

private val WEIGHTS = mapOf(
    100 to R.string.font_weight_thin,
    200 to R.string.font_weight_extra_light,
    300 to R.string.font_weight_light,
    400 to R.string.font_weight_regular,
    500 to R.string.font_weight_medium,
    600 to R.string.font_weight_semi_bold,
    700 to R.string.font_weight_bold,
    800 to R.string.font_weight_extra_bold,
    900 to R.string.font_weight_extra_black,
)

/** The row that opens the [FontPage]. */
internal fun GroupBuilder.font(setting: Setting<LauncherFont>, @StringRes title: Int, @StringRes summary: Int? = null, isVisible: Condition? = null, obstacle: ObstacleFinder? = null) = custom(title, summary, isVisible, obstacle) {
    val font by setting.asState()
    LinkRow(text(title), Route.Font(setting.key), summary = summary?.let { text(it) }, value = font.label, end = { Sample(font) })
}

private val LauncherFont.label
    @Composable get() = if (this is PhoneFont) PHONE_FONTS[family]?.let { text(it) } ?: family else family

@Composable
private fun getWeightName(weight: Int) = WEIGHTS[weight]?.let { text(it) } ?: weight.toString()

/** Returns null as long as the font isn't loaded. */
@Composable
private fun rememberFont(font: LauncherFont): FontFamily? {
    val fonts = Fonts.get(LocalContext.current)
    var family by remember(font) { mutableStateOf<FontFamily?>(null) }
    LaunchedEffect(font) {
        // Don't download the fonts that only fly by
        if (font is GoogleFont) delay(200)
        fonts.load(font) { typeface -> family = typeface?.let(::FontFamily) }
    }
    return family
}

@Composable
private fun Sample(font: LauncherFont) = Text("Abc", fontFamily = rememberFont(font), fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)

/** All fonts, and how thick, wide and round the chosen one is. */
@Composable
fun FontPage(key: String) {
    val s = ultimateSettings()
    val context = LocalContext.current
    val (setting, title) = remember(key) { getTitles(s).entries.firstOrNull { it.key.key == key } } ?: return
    val chosen by setting.asState()
    val google by produceState<GoogleFonts.Lists?>(null) { value = withContext(Dispatchers.IO) { GoogleFonts.load(context) } }
    val own = rememberOwnFonts(onAdd = setting::set)
    var query by rememberSaveable { mutableStateOf("") }

    ListPageFrame(text(title), actions = { MoreMenu(R.string.action_reset to setting::reset) }) { padding ->
        val isTyping = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        // A phone that is held sideways has no room for a preview that stays
        val isPinned = LocalConfiguration.current.screenHeightDp >= LOW
        val preview: @Composable () -> Unit = { PreviewWithReset(chosen, isForEverything = setting == s.mainFont, setting::set) }
        LazyColumn(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
            item(key = "search") { SearchField(query, { query = it }, text(R.string.font_search)) }
            if (query.isBlank() || !isTyping) {
                if (isPinned) stickyHeader(key = "preview") { preview() } else item(key = "preview") { preview() }
            }
            if (query.isBlank()) {
                item(key = "shape") { FontShape(chosen, setting::set) }
                item(key = "own title") { GroupTitle(text(R.string.fonts_own)) }
                item(key = "own") { OwnFontRows(own, chosen, setting::set) }
                fonts("phone", R.string.fonts_phone, listOf(FlexFont()) + PHONE_FONTS.keys.map { PhoneFont(it) }, chosen, setting::set)
                google?.let {
                    fonts("popular", R.string.fonts_popular, it.popular, chosen, setting::set)
                    fonts("google", R.string.fonts_google, it.all, chosen, setting::set)
                }
            } else {
                val searched = words(query)
                val found = google?.all.orEmpty().filter { font -> words(font.family).let { names -> searched.all { word -> names.any { it.startsWith(word) } } } }
                cardItems(found, { "found ${it.family}" }) { FontRow(it, chosen, setting::set) }
            }
            item(key = "end") { Box(Modifier.size(24.dp)) }
        }
    }
}

private fun LazyListScope.fonts(key: String, @StringRes title: Int, fonts: List<LauncherFont>, chosen: LauncherFont, onChoose: (LauncherFont) -> Unit) {
    item(key = "$key title") { GroupTitle(text(title)) }
    cardItems(fonts, { "$key ${it.family}" }) { FontRow(it, chosen, onChoose) }
}

@Composable
private fun FontRow(font: LauncherFont, chosen: LauncherFont, onChoose: (LauncherFont) -> Unit, end: @Composable () -> Unit = {}) {
    val isChosen = font.family == chosen.family && font::class == chosen::class
    RadioRow(
        title = font.label,
        isChosen = isChosen,
        onChoose = { if (!isChosen) onChoose(font.with(weight = chosen.weight)) },
        end = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sample(font)
                end()
            }
        },
    )
}

// Fonts of the user

private class OwnFontList(val fonts: List<OwnFont>, val add: () -> Unit, val delete: (OwnFont) -> Unit)

@Composable
private fun rememberOwnFonts(onAdd: (OwnFont) -> Unit): OwnFontList {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fonts = Fonts.get(context)
    var version by remember { mutableIntStateOf(0) }
    val list by produceState(emptyList<OwnFont>(), version) { value = withContext(Dispatchers.IO) { fonts.listOwn() } }
    val picker = rememberLauncherForActivityResult(OpenDocument()) { file ->
        if (file != null) {
            scope.launch {
                addFont(context, file)?.let(onAdd)
                version++
            }
        }
    }
    return OwnFontList(
        fonts = list,
        // Not every phone knows that a file is a font
        add = { picker.launch(arrayOf("*/*")) },
        delete = {
            fonts.deleteOwn(it)
            version++
        },
    )
}

private suspend fun addFont(context: Context, file: Uri): OwnFont? {
    val font = withContext(Dispatchers.IO) { Fonts.get(context).addOwn(file) }
    if (font == null) Toast.makeText(context, R.string.font_invalid, Toast.LENGTH_LONG).show()
    return font
}

@Composable
private fun OwnFontRows(own: OwnFontList, chosen: LauncherFont, onChoose: (LauncherFont) -> Unit) = CardGroup {
    ActionRow(text(R.string.pref_fonts_add_fonts), own.add, summary = text(R.string.font_files), start = { Icon(Icons.Rounded.Add, null) })
    own.fonts.forEach { font ->
        FontRow(font, chosen, onChoose) {
            IconButton({ own.delete(font) }) { Icon(Icons.Rounded.Delete, text(R.string.action_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

// The chosen font

@Composable
private fun FontShape(font: LauncherFont, onChange: (LauncherFont) -> Unit) = CardGroup(Modifier.padding(top = 8.dp)) {
    if (font is FlexFont) {
        SliderRow(text(R.string.font_thickness), font.weight, 100..900, summary = text(R.string.font_thickness_description), step = 50) { onChange(font.with(weight = it)) }
        SliderRow(text(R.string.font_width), font.width, FlexFont.WIDTHS, summary = text(R.string.font_width_description), step = 5, unit = SliderUnit.PERCENT) { onChange(font.copy(width = it)) }
        SliderRow(text(R.string.font_roundness), font.roundness, 0..100, summary = text(R.string.font_roundness_description), step = 10, unit = SliderUnit.PERCENT) { onChange(font.copy(roundness = it)) }
    } else if (font.weights.size > 1) {
        ChoiceRow(text(R.string.font_thickness), font.weight, font.weights.map { Option(it) { getWeightName(it) } }, { onChange(font.with(weight = it)) }, summary = text(R.string.font_thickness_description))
    }
    if (font.canBeItalic) SwitchRow(text(R.string.font_variant_italic), font.isItalic, { onChange(font.with(isItalic = it)) }, summary = text(R.string.font_italic_description))
}

/** Stays above the list, so that one sees every font on it. */
@Composable
private fun PreviewWithReset(font: LauncherFont, isForEverything: Boolean, onChange: (LauncherFont) -> Unit) = Column(
    // Otherwise a tap would go to the fonts behind it
    Modifier.background(MaterialTheme.colorScheme.background).pointerInput(Unit) { }.padding(bottom = 8.dp),
) {
    Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { GroupTitle(text(R.string.preview_label)) }
        TextButton({ onChange(PhoneFont()) }, enabled = font != PhoneFont()) { Text(text(R.string.font_reset_to_phone)) }
    }
    FontPreview(font, isForEverything)
}

/** A piece of the home screen with the font. */
@Composable
private fun FontPreview(font: LauncherFont, isForEverything: Boolean) {
    @Composable
    fun Sample(text: String, role: TextRole, size: TextUnit, modifier: Modifier = Modifier) = Text(
        text = text,
        modifier = modifier,
        fontFamily = rememberFont(if (isForEverything) role.of(font) else font),
        fontSize = size,
        lineHeight = size * 1.25f,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    val colors = MaterialTheme.colorScheme
    CardGroup {
        Column(Modifier.fillMaxWidth().background(colors.surfaceContainer).padding(20.dp), Arrangement.spacedBy(4.dp)) {
            Sample("12:45", TextRole.HEADING, 56.sp)
            Sample(text(R.string.font_preview_text), TextRole.BODY, 16.sp)
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceEvenly) {
                val apps = listOf(R.string.font_preview_camera, R.string.font_preview_music, R.string.font_preview_photos, R.string.font_preview_mail)
                val circles = listOf(colors.primary, colors.tertiary, colors.secondary, colors.primaryContainer)
                apps.zip(circles).forEach { (name, color) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(color))
                        Box(Modifier.height(8.dp))
                        Sample(text(name), TextRole.ICON, 13.sp)
                    }
                }
            }
        }
    }
}
