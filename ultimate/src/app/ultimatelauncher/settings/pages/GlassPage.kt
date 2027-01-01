package app.ultimatelauncher.settings.pages

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ultimatelauncher.folder.PictureChoice
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.glass.GlassPainter
import app.ultimatelauncher.glass.GlassSample
import app.ultimatelauncher.glass.GlassSettings
import app.ultimatelauncher.glass.GlassTint
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.glass.GlassWallpaper
import app.ultimatelauncher.glass.GlassWidgets
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.search.SearchRoute
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.PageBuilder
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.themes.SameLook
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.R
import java.text.DateFormat
import java.util.Date
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What everything on the home screen is made of. */
internal fun glassPage(s: UltimateSettings) = page(R.string.glass_label) {
    val hasWidgetGlass: Condition = { s.widgetGlass.kind.asState().value != GlassKind.NONE }
    val isSame: Condition = { s.sameLook.asState().value }
    val needsWallpaper: Condition = { listOf(s.widgetGlass, s.folderGlass, s.drawerGlass, s.menuGlass).map { it.kind.asState().value }.any { it.needsWallpaper } }
    preview { GlassPreview() }
    group(isVisible = { s.solidBackgrounds.asState().value }) { custom { SolidBackgroundsRow() } }
    group(isVisible = { needsWallpaper() && rememberWallpaperAccess() != WallpaperAccess.ALLOWED }) { wallpaperAccess(needsWallpaper) }
    sameLook(s)
    group(R.string.widget_button_text) {
        glass(s, s.widgetGlass)
        switch(s.replaceWidgetBackground, R.string.glass_replaces_background, R.string.glass_replaces_background_description, isVisible = hasWidgetGlass)
    }
    group(R.string.folders_label, isVisible = { !isSame() }) { glass(s, s.folderGlass) }
    group(R.string.glass_more, isVisible = { !isSame() }) {
        link(Route.Dock, R.string.dock_label, R.string.glass_dock_description) { text(if (s.hotseatBG.asState().value) s.dockStyle.asState().value.label else R.string.glass_none) }
        link(Route.Search(SearchRoute.DOCK_SEARCH), R.string.search_dock_label, R.string.glass_search_description) { text(s.dockSearchStyle.asState().value.label) }
        link(Route.Drawer, R.string.app_drawer_label, R.string.glass_drawer_description) { text(s.drawerGlass.kind.asState().value.label) }
        link(Route.Menus, R.string.menus_label, R.string.glass_menus_description) { text(s.menuGlass.kind.asState().value.label) }
        link(Route.DynamicPanel, R.string.side_dock_label, R.string.glass_side_dock_description) { text(s.sideDockGlass.kind.asState().value.label) }
    }
    group(R.string.glass_widgets, R.string.glass_widgets_description, isVisible = hasWidgetGlass) {
        custom { WidgetSwitches(s) }
    }
}

/** One look for everything, with its settings while it's on. */
internal fun PageBuilder.sameLook(s: UltimateSettings) = group(R.string.same_look_title, R.string.same_look_footer) {
    val isOn: Condition = { s.sameLook.asState().value }
    custom(R.string.same_look, R.string.same_look_description) {
        SwitchRow(text(R.string.same_look), isOn(), { if (it) SameLook.turnOn(s) else SameLook.turnOff(s) }, summary = text(R.string.same_look_description))
        val glass = s.everywhereGlass
        val look = listOf(glass.kind, glass.tone, glass.transparency, s.everywhereColor).map { it.asState().value }
        LaunchedEffect(look) { SameLook.update(s) }
    }
    glassChoice(s, s.everywhereGlass, GlassKind.entries - GlassKind.NONE, isVisible = isOn)
}

/** The look and its color. While everything has the same look, there's only the way to change that. */
internal fun GroupBuilder.glass(s: UltimateSettings, glass: GlassSettings, hasTransparency: Boolean = true, isVisible: Condition = { true }) {
    val isSame: Condition = { s.sameLook.asState().value }
    link(Route.Glass, R.string.dock_style, R.string.same_look_is_on, isVisible = { isVisible() && isSame() }) { text(R.string.same_look_short) }
    glassChoice(s, glass, if (glass.color == null) GlassKind.forMost else GlassKind.entries, hasTransparency) { isVisible() && !isSame() }
}

private fun GroupBuilder.glassChoice(s: UltimateSettings, glass: GlassSettings, kinds: List<GlassKind>, hasTransparency: Boolean = true, isVisible: Condition) {
    val isKind = { isRight: (GlassKind) -> Boolean -> @Composable { isVisible() && isRight(glass.kind.asState().value) } }
    custom(R.string.dock_style, isVisible = isVisible) {
        val kind by glass.kind.asState()
        val pictures = rememberGlassPictures(glass)
        val askForAccess = rememberAccessQuestion()
        val choose = { option: GlassKind ->
            glass.choose(option)
            askForAccess(option)
        }
        PictureChoice(text(R.string.dock_style), kinds, kind, choose, { text(it.label) }) { option, _ ->
            pictures.draw(this, option)
        }
    }
    glass.color?.let { color(it, R.string.glass_color, R.string.glass_color_description, isKind { it == GlassKind.COLOR }) }
    glassTone(glass, isKind { it != GlassKind.NONE && it != GlassKind.COLOR })
    if (hasTransparency) glassTransparency(s, glass, isKind { it != GlassKind.NONE })
}

/** Solid backgrounds aren't transparent at all. */
internal fun notSolid(s: UltimateSettings) = needs(R.string.ease_solid, Route.Ease) { !s.solidBackgrounds.asState().value }

/** The rows for the color of glass. */
internal fun GroupBuilder.glassTint(s: UltimateSettings, glass: GlassTint, isVisible: Condition) {
    glassTone(glass, isVisible)
    glassTransparency(s, glass, isVisible)
}

private fun GroupBuilder.glassTone(glass: GlassTint, isVisible: Condition) = choice(glass.tone, R.string.glass_tone, GlassTone.entries.map { Option(it) { text(it.label) } }, R.string.glass_tone_description, isVisible = isVisible)

private fun GroupBuilder.glassTransparency(s: UltimateSettings, glass: GlassTint, isVisible: Condition) = slider(glass.transparency, R.string.glass_transparency, 0..100, 5, SliderUnit.PERCENT, R.string.glass_transparency_description, isVisible, notSolid(s))

// Widgets that stay as they are

private class HomeWidget(val id: Int, val provider: ComponentName, val name: String, val app: String?)

@Composable
internal fun WidgetSwitches(s: UltimateSettings) {
    val context = LocalContext.current
    val widgets by produceState(emptyList<HomeWidget>()) { value = withContext(Dispatchers.IO) { findWidgets(context) } }
    // The switches change with it
    s.widgetsWithoutGlass.asState().value
    Column {
        widgets.forEach { widget ->
            SwitchRow(
                title = widget.name,
                isOn = GlassWidgets.hasGlass(context, widget.id, widget.provider),
                onChange = {
                    GlassWidgets.setGlass(context, widget.id, widget.provider, it)
                    HomeActivity.current?.recreate()
                },
                summary = widget.app,
            )
        }
    }
}

private fun findWidgets(context: Context): List<HomeWidget> {
    val manager = AppWidgetManager.getInstance(context)
    val packages = context.packageManager
    val widgets = GlassWidgets.findIds(context).mapNotNull { id ->
        val info = manager.getAppWidgetInfo(id)?.takeIf { GlassWidgets.canHaveGlass(context, it.provider) } ?: return@mapNotNull null
        val app = runCatching { packages.getApplicationLabel(packages.getApplicationInfo(info.provider.packageName, 0)).toString() }.getOrNull()
        val name = info.loadLabel(packages)
        HomeWidget(id, info.provider, name, app.takeIf { it != name })
    }
    // Widgets that are the same get a number
    return widgets.groupBy { it.provider }.values
        .flatMap { same -> if (same.size == 1) same else same.sortedBy { it.id }.mapIndexed { i, it -> HomeWidget(it.id, it.provider, "${it.name} (${i + 1})", it.app) } }
        .sortedBy { it.name.lowercase() }
}

// Pictures

/** As sharp as the picture for liquid glass on the home screen. */
private val PREVIEW_WIDTH = GlassWallpaper.Blur.LIGHT.width

/** A piece of each kind of glass, with the color that is chosen now. */
internal class GlassPictures(density: Float, private val tint: GlassTint, private val context: Context) {
    private val isPlain get() = (tint as? GlassSettings)?.kind?.value?.isPlain == true
    private val sample = GlassSample.create(SIZE, SIZE)
    private val image = sample.asImageBitmap()
    private val painters = GlassKind.entries.associateWith { kind -> GlassPainter(density * 0.6f).apply { picture = GlassSample.blur(sample, kind, SIZE) } }

    fun draw(scope: DrawScope, kind: GlassKind) = with(scope) {
        val inset = size.width * 0.17f
        drawInFront(kind, RectF(inset, inset, size.width - inset, size.height - inset), size.width * 0.19f)
    }

    fun drawDock(scope: DrawScope, kind: GlassKind) = with(scope) {
        val area = RectF(size.width * 0.08f, size.height * 0.3f, size.width * 0.92f, size.height * 0.7f)
        drawInFront(kind, area, area.height() * 0.4f)
        val icon = size.width * 0.18f
        repeat(3) {
            drawRoundRect(Color.White, Offset(size.width * (0.17f + it * 0.24f), (size.height - icon) / 2), Size(icon, icon), CornerRadius(icon * 0.34f), alpha = 0.9f)
        }
    }

    private fun DrawScope.drawInFront(kind: GlassKind, area: RectF, corners: Float) {
        clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.width * 0.24f))) }) {
            drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
            val look = tint.getChosenLook(context, kind)
            if (kind == GlassKind.NONE) {
                drawRoundRect(if (look.isDark) Color(0xFF26282D) else Color(0xFFF1F2F5), Offset(area.left, area.top), Size(area.width(), area.height()), CornerRadius(corners))
            } else {
                val painter = painters.getValue(kind)
                painter.pictureMatrix.setScale(size.width / SIZE, size.height / SIZE)
                // The transparency of glass would hardly leave anything of the colors, and choosing them changes it
                val shown = if (kind.isPlain && !isPlain) look.copy(transparency = 0f) else look
                drawIntoCanvas { painter.draw(it.nativeCanvas, shown, area, corners) }
            }
        }
    }

    private companion object {
        const val SIZE = 168
    }
}

@Composable
internal fun rememberGlassPictures(tint: GlassTint): GlassPictures {
    // They have to be drawn again after a change
    tint.tone.asState().value
    tint.transparency.asState().value
    (tint as? GlassSettings)?.color?.asState()?.value
    val density = LocalDensity.current.density
    val context = LocalContext.current
    return remember(tint, density) { GlassPictures(density, tint, context) }
}

/** @property isReal false if the launcher can't see the wallpaper, so glass can't blur or bend it either. */
private class PreviewWallpaper(val picture: Bitmap, val isReal: Boolean)

private fun loadPreviewWallpaper(context: Context): PreviewWallpaper {
    val real = WallpaperPicture.load(context, PREVIEW_WIDTH)
    return PreviewWallpaper(real ?: GlassSample.create(PREVIEW_WIDTH, PREVIEW_WIDTH * 4 / 3), isReal = real != null)
}

/** A widget and a folder in front of the wallpaper, as they look on the home screen. */
@Composable
internal fun GlassPreview() {
    val context = LocalContext.current
    val s = ultimateSettings()
    val access = rememberWallpaperAccess()
    val wallpaper by produceState<PreviewWallpaper?>(null, access) {
        value = withContext(Dispatchers.IO) { loadPreviewWallpaper(context) }
    }
    val widget = rememberPreviewGlass(s.widgetGlass, wallpaper)
    val folder = rememberPreviewGlass(s.folderGlass, wallpaper)
    val corners = if (s.roundedWidgets.asState().value) s.widgetCorners.asState().value else s.widgetCorners.defaultValue
    val texts = rememberTextMeasurer()
    val time = remember { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date()) }
    val date = remember { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()) }
    val smooth = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val icons = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.error)
    Canvas(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(212.dp).clip(MaterialTheme.shapes.extraLarge)) {
        val picture = wallpaper?.picture ?: return@Canvas
        // The part in the middle, as large as on the home screen
        val scale = max(size.width / PREVIEW_WIDTH, size.height / picture.height)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate((size.width - picture.width * scale) / 2, (size.height - picture.height * scale) / 2)
        }
        drawIntoCanvas { it.nativeCanvas.drawBitmap(picture, matrix, smooth) }
        val space = 24.dp.toPx()
        val folderSize = 96.dp.toPx()
        val widgetArea = RectF(space, space * 1.2f, size.width - folderSize - 2 * space, size.height - space * 1.2f)
        widget.draw(this, widgetArea, corners.dp.toPx(), matrix)
        drawTexts(texts, widgetArea, time, date, widget.textColor)
        val folderTop = (size.height - folderSize) / 2
        val folderArea = RectF(size.width - folderSize - space, folderTop, size.width - space, folderTop + folderSize)
        folder.draw(this, folderArea, 30.dp.toPx(), matrix)
        drawIcons(folderArea, icons)
    }
}

private fun DrawScope.drawTexts(texts: TextMeasurer, area: RectF, time: String, date: String, color: Color) {
    val large = texts.measure(time, TextStyle(fontSize = 38.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    val small = texts.measure(date, TextStyle(fontSize = 15.sp), maxLines = 1)
    val top = area.centerY() - (large.size.height + small.size.height) / 2
    drawText(large, color, Offset(area.centerX() - large.size.width / 2, top))
    drawText(small, color, Offset(area.centerX() - small.size.width / 2, top + large.size.height))
}

private fun DrawScope.drawIcons(area: RectF, colors: List<Color>) {
    val icon = area.width() * 0.3f
    colors.forEachIndexed { index, color ->
        val x = area.left + area.width() * if (index % 2 == 0) 0.3f else 0.7f
        val y = area.top + area.height() * if (index < 2) 0.3f else 0.7f
        drawRoundRect(color, Offset(x - icon / 2, y - icon / 2), Size(icon, icon), CornerRadius(icon * 0.34f))
    }
}

private class PreviewGlass(private val look: GlassLook?, private val picture: Bitmap?, private val painter: GlassPainter, private val plainColor: Color, val textColor: Color) {

    fun draw(scope: DrawScope, area: RectF, corners: Float, matrix: Matrix) = with(scope) {
        if (look == null) {
            drawRoundRect(plainColor, Offset(area.left, area.top), Size(area.width(), area.height()), CornerRadius(corners))
        } else {
            painter.picture = picture
            painter.pictureMatrix.set(matrix)
            drawIntoCanvas { painter.draw(it.nativeCanvas, look, area, corners) }
        }
    }
}

@Composable
private fun rememberPreviewGlass(glass: GlassSettings, wallpaper: PreviewWallpaper?): PreviewGlass {
    val context = LocalContext.current
    val kind by glass.kind.asState()
    glass.tone.asState().value
    glass.transparency.asState().value
    glass.color?.asState()?.value
    val density = LocalDensity.current.density
    val painter = remember { GlassPainter(density).apply { colors = GlassSample.COLORS } }
    val blurred by produceState<Bitmap?>(null, wallpaper, kind) {
        value = wallpaper?.takeIf { it.isReal }?.let { withContext(Dispatchers.Default) { GlassSample.blur(it.picture, kind, PREVIEW_WIDTH) } }
    }
    val look = glass.getLook(context)
    val textColor = look?.let { if (wallpaper?.isReal == true) SymbolColor.findTextColor(context, it) else it.textColor }
    return PreviewGlass(look, blurred, painter, MaterialTheme.colorScheme.surfaceContainerHigh, textColor?.let(::Color) ?: MaterialTheme.colorScheme.onSurface)
}
