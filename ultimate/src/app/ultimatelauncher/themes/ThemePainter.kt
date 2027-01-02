package app.ultimatelauncher.themes

import android.app.WallpaperColors
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.ColorInt
import androidx.annotation.WorkerThread
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.Family
import app.ultimatelauncher.colors.Palette
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.colors.WallpaperTextColor
import app.ultimatelauncher.colors.averageColor
import app.ultimatelauncher.dock.DockPainter
import app.ultimatelauncher.dock.DockPicture
import app.ultimatelauncher.dock.DockStyle
import app.ultimatelauncher.dock.search.SearchBarStyle
import app.ultimatelauncher.folder.FolderIconStyle
import app.ultimatelauncher.fonts.FlexFont
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.glance.GlanceDate
import app.ultimatelauncher.glance.GlancePosition
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.glass.GlassPainter
import app.ultimatelauncher.glass.GlassSample
import app.ultimatelauncher.glass.GlassSettings
import app.ultimatelauncher.glass.GlassTint
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.SeedColors
import app.ultimatelauncher.wallpaper.WallpaperLook
import app.ultimatelauncher.wallpaper.WallpaperMap
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.Utilities
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.EnumMap
import java.util.Locale

/** What is where in the picture of a home screen. The [clockSize] is 1 for the normal one. */
data class HomePlan(val columns: Int, val dock: Int, val hasSearch: Boolean, val hasTwoSearchParts: Boolean, val clockSize: Float = 1f)

/**
 * Draws a small home screen as it would be with a [theme]. The apps on it aren't the ones of the user, because
 * that would take too long for so many pictures. Without a [plan], the dock has the parts that it has now.
 */
class ThemePainter private constructor(private val context: Context, theme: Theme, isPhoneDark: Boolean, private val width: Int, private val height: Int, wantedPlan: HomePlan?) {
    private val s = UltimateSettings.get(context)
    private val plan = wantedPlan ?: HomePlan(columns = 4, dock = 4, s.hasDockSearch.value, s.hasTwoSearchParts.value)
    private val look = theme.look
    private val bitmap: Bitmap
    private val canvas: Canvas

    /** Pixels per dp of a phone that is [WIDTH] dp wide. */
    private val unit = width / WIDTH
    private val isDark = theme.isDark(s, isPhoneDark)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val glassPainter = GlassPainter(unit)
    private val blurred = EnumMap<GlassKind, Bitmap?>(GlassKind::class.java)
    private val dockPicture = theme.dockPicture
    private val hasOwnWallpaper: Boolean

    init {
        val own = theme.getWallpaper(s, isDark)
        hasOwnWallpaper = own != null
        val wallpaper = own?.load(width, height) ?: loadCurrentWallpaper()
        bitmap = if (wallpaper.isMutable && wallpaper.config == Bitmap.Config.ARGB_8888) wallpaper else wallpaper.copy(Bitmap.Config.ARGB_8888, true)
        canvas = Canvas(bitmap)
        if (isDark && look[s.dimWallpaper]) canvas.drawColor(DIM)
    }

    private val palette = findPalette()

    /** For everything that has one color, see [app.ultimatelauncher.colors.LauncherColors.plain]. */
    private val plain = if (isDark) palette.getTone(Family.NEUTRAL_VARIANT, 14f) else palette.getTone(Family.NEUTRAL, 95f)
    private val background = bitmap.copy(Bitmap.Config.ARGB_8888, false)

    /** On all glass, the texts look at this one, so they look alike. */
    private val average = background.averageColor

    /** The same everywhere, like on the real home screen. */
    private val hasDarkText = when (look[s.workspaceTextColor]) {
        WallpaperTextColor.LIGHT -> false
        WallpaperTextColor.DARK -> true
        else -> WallpaperMap.of(background, width).needsDarkText(Color.TRANSPARENT, listOfNotNull(getDockGlass(), getLook(s.widgetGlass)))
    }
    private val textColor = if (hasDarkText) DARK_TEXT else Color.WHITE

    private fun loadCurrentWallpaper(): Bitmap {
        WallpaperPicture.load(context, width)?.let { return it.cropTo(width, height) }
        // The launcher only knows its colors, or not even these
        val known = WallpaperLook.get(context).run { mainColors + colors }.distinct().take(3)
        val colors = known.ifEmpty { listOf(ColorSource.Phone.getColor(context)) }
        val end = ColorUtils.blendARGB(colors.last(), Color.BLACK, if (colors.size == 1) 0.5f else 0.2f)
        val shades = (if (colors.size == 1) colors else colors.dropLast(1)) + end
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        paint.shader = LinearGradient(0f, 0f, width / 2f, height.toFloat(), shades.toIntArray(), null, Shader.TileMode.CLAMP)
        Canvas(result).drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        return result
    }

    private fun findPalette(): Palette {
        val source = look[s.accentColor]
        val style = look[s.colorStyle]
        if (source is ColorSource.Wallpaper && hasOwnWallpaper && Utilities.ATLEAST_O_MR1) {
            val colors = SeedColors.find(WallpaperColors.fromBitmap(bitmap))
            return Palette.of(colors.getOrNull(source.index) ?: colors.firstOrNull() ?: ColorSource.DEFAULT, style)
        }
        return Palettes.get(context).get(source, style)
    }

    // The parts of the home screen from the top to the bottom

    fun paint(): Bitmap {
        drawGlance()
        when (widgets) {
            Widgets.NONE -> Unit
            Widgets.CLOCK -> drawClock()
            Widgets.MUSIC -> drawMusic()
            Widgets.TWO -> drawTwoWidgets()
        }
        drawIcons()
        repeat(3) { index -> circle(WIDTH / 2 + (index - 1) * 12f, 500f, 2.6f, ColorUtils.setAlphaComponent(textColor, if (index == 0) 255 else 120)) }
        drawDock()
        return bitmap
    }

    private fun drawIcons() {
        val hasNames = look[s.showIconLabelsOnHomeScreen]
        val columns = plan.columns
        val rows = if (columns > 5) 3 else 2
        val top = if (rows > 2) 324f else 336f
        val distance = if (rows > 2) 64f else 92f
        val last = columns * rows - 1
        for (index in 0..last) {
            val x = columnX(index % columns, columns)
            val y = top + index / columns * distance
            if (index == last) drawFolder(x, y) else drawIcon(x, y, APPS[index % APPS.size], textColor)
            if (hasNames) drawName(x, y + iconSize / 2 + 8f, (30f + index * 7 % 16) * gridScale, textColor)
        }
    }

    private fun drawGlance() {
        val now = Date()
        val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(now)
        fun startOf(length: Float) = when (look[s.smartspacePosition]) {
            GlancePosition.START -> 24f
            GlancePosition.CENTER -> (WIDTH - length) / 2
            GlancePosition.END -> WIDTH - 24f - length
        }

        fun weather(x: Float, bottom: Float, size: Float) {
            circle(x + size * 0.5f, bottom - size * 0.36f, size * 0.42f, SUN)
            text(WEATHER, x + size * 1.35f, bottom, size, textColor)
        }

        fun lengthOfWeather(size: Float) = size * 1.35f + lengthOf(WEATHER, size)

        /** Two lines next to the [head]. */
        fun beside(length: Float, first: String, drawSecond: (Float) -> Unit, head: (Float) -> Unit) {
            val x = startOf(length + 12f + lengthOf(first, 21f))
            head(x)
            text(first, x + length + 12f, 82f, 21f, textColor)
            drawSecond(x + length + 12f)
        }

        when (look[s.glanceStyle]) {
            GlanceStyle.TWO_LINES -> {
                text(date, startOf(lengthOf(date, 25f)), 78f, 25f, textColor)
                weather(startOf(lengthOfWeather(17f)), 111f, 17f)
            }

            GlanceStyle.ONE_LINE -> {
                val length = lengthOf(date, 21f) + 14f
                val x = startOf(length + lengthOfWeather(21f))
                text(date, x, 96f, 21f, textColor)
                weather(x + length, 96f, 21f)
            }

            GlanceStyle.CLOCK -> {
                val time = GlanceDate(context, s).getShortTime(now)
                val size = 58f * plan.clockSize
                text(time, startOf(lengthOf(time, size)), 40f + size, size, textColor)
                text(date, startOf(lengthOf(date, 18f)), 71f + size, 18f, textColor)
            }

            GlanceStyle.DAY -> {
                val dates = GlanceDate(context, s)
                val day = dates.getDayNumber(now)
                beside(lengthOf(day, 58f), dates.getDayName(now), { text(dates.getMonth(now), it, 107f, 17f, textColor) }) { text(day, it, 110f, 58f, textColor) }
            }

            GlanceStyle.WEATHER -> beside(lengthOfWeather(42f), date, { text(LATER, it, 107f, 17f, textColor) }) { weather(it, 105f, 42f) }
        }
    }

    /** What is on the first page besides icons. Not always the same, or all themes would look alike. */
    private enum class Widgets { CLOCK, MUSIC, TWO, NONE }

    private val widgets = when {
        look[s.widgetGlass.kind] == GlassKind.NONE && look[s.folderPreviewBackgroundOpacity] == 0f -> Widgets.NONE

        else -> listOf(Widgets.CLOCK, Widgets.MUSIC, Widgets.TWO).filter {
            // One large clock is enough, and one large date
            it != when (look[s.glanceStyle]) {
                GlanceStyle.CLOCK, GlanceStyle.WEATHER -> Widgets.CLOCK
                GlanceStyle.DAY -> Widgets.TWO
                GlanceStyle.TWO_LINES, GlanceStyle.ONE_LINE -> null
            }
        }.let { it[(look[s.themeWallpapers]?.light?.seed ?: 0).mod(it.size)] }
    }

    /** Returns the color for texts on it. */
    @ColorInt
    private fun drawWidget(left: Float, right: Float): Int {
        return drawSurface(RectF(left, 158f, right, 282f).toPixels(), look[s.widgetCorners] * unit, getLook(s.widgetGlass), plain)
    }

    /** The color of the theme that one can see next to texts in this [color]. */
    private fun accentNextTo(@ColorInt color: Int): Int {
        val isBright = GlassLook.getBrightness(color) > 0.5f
        return palette.blackOrWhite(isBright) ?: palette[Family.PRIMARY, if (isBright) 200 else 600]
    }

    private fun drawMusic() {
        val color = drawWidget(20f, WIDTH - 20f)
        val accent = accentNextTo(color)
        val onAccent = if (GlassLook.getBrightness(accent) > 0.5f) DARK_TEXT else Color.WHITE
        roundRect(RectF(36f, 174f, 128f, 266f).toPixels(), (look[s.widgetCorners] * 0.6f).coerceAtMost(46f) * unit, accent)
        symbol(Icons.Rounded.MusicNote, 82f, 220f, 46f, onAccent)
        bar(146f, 184f, 112f, 10f, color)
        bar(146f, 202f, 74f, 7f, ColorUtils.setAlphaComponent(color, 140))
        bar(146f, 222f, 178f, 5f, ColorUtils.setAlphaComponent(color, 70))
        bar(146f, 222f, 76f, 5f, accent)
        circle(235f, 252f, 14f, accent)
        symbol(Icons.Rounded.PlayArrow, 235f, 252f, 20f, onAccent)
        symbol(Icons.Rounded.SkipPrevious, 196f, 252f, 24f, color)
        symbol(Icons.Rounded.SkipNext, 274f, 252f, 24f, color)
    }

    /** The day and a battery. */
    private fun drawTwoWidgets() {
        val middle = WIDTH / 2
        val left = drawWidget(20f, middle - 7f)
        val now = Date()
        fun centered(text: String, y: Float, size: Float, @ColorInt color: Int) = text(text, (13f + middle - lengthOf(text, size)) / 2, y, size, color)
        centered(SimpleDateFormat("EEEE", Locale.getDefault()).format(now), 189f, 15f, accentNextTo(left))
        centered(SimpleDateFormat("d", Locale.getDefault()).format(now), 256f, 62f, left)
        val right = drawWidget(middle + 7f, WIDTH - 20f)
        val ring = RectF(middle + 80f - 40f, 180f, middle + 80f + 40f, 260f).toPixels()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 9 * unit
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = ColorUtils.setAlphaComponent(right, 60)
        canvas.drawOval(ring, paint)
        paint.color = accentNextTo(right)
        canvas.drawArc(ring, -90f, 360 * BATTERY / 100f, false, paint)
        paint.style = Paint.Style.FILL
        val level = "$BATTERY%"
        text(level, middle + 80f - lengthOf(level, 20f) / 2, 227f, 20f, right)
    }

    private fun drawClock() {
        val color = drawWidget(20f, WIDTH - 20f)
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
        // Some fonts are much wider than others
        text(time, 42f, 232f, 41f * (176f / lengthOf(time, 41f)).coerceAtMost(1f), color)
        bar(43f, 250f, 92f, 7f, ColorUtils.setAlphaComponent(color, 140))
        // The weather
        val accent = accentNextTo(color)
        listOf(0.55f, 0.8f, 1f, 0.7f, 0.42f).forEachIndexed { index, value ->
            val x = 236f + index * 18f
            bar(x, 256f - 62f * value, 9f, 62f * value, if (index == 2) accent else ColorUtils.setAlphaComponent(accent, 110))
        }
    }

    private fun drawFolder(x: Float, y: Float) {
        val half = iconSize * 0.56f
        val area = RectF(x - half, y - half, x + half, y + half).toPixels()
        val opacity = look[s.folderPreviewBackgroundOpacity]
        val plain = look[s.folderColor].pick() ?: if (isDark) palette.getTone(Family.NEUTRAL, 12f) else palette[Family.SECONDARY, 200]
        val outline = shapeOf(look[s.folderShape].getPath(), area)
        val glass = getLook(s.folderGlass)
        if (glass == null) {
            fill(outline, ColorUtils.setAlphaComponent(plain, (255 * opacity).toInt()))
        } else {
            useBlur(glass.kind)
            glassPainter.draw(canvas, glass, outline, area, area.width() * 0.3f)
        }
        val style = look[s.folderIconStyle]
        val slots = if (style == FolderIconStyle.GRID) FOUR else style.getSlots(9)
        slots.withIndex().reversed().forEach { (index, slot) ->
            val size = slot.size * area.width()
            val middleX = area.left + slot.x * area.width()
            val middleY = area.top + slot.y * area.height()
            canvas.save()
            canvas.rotate(slot.rotation, middleX, middleY)
            val place = RectF(middleX - size / 2, middleY - size / 2, middleX + size / 2, middleY + size / 2)
            val app = APPS[(index + 5) % APPS.size]
            if (hasOnlySymbols) {
                val behind = ColorUtils.setAlphaComponent(glass?.over(colorBehind(area)) ?: ColorUtils.blendARGB(colorBehind(area), plain, opacity), 255)
                symbol(app.symbol, middleX / unit, middleY / unit, size / unit, symbolColorOn(behind))
            } else {
                val (back, front) = iconColors(app)
                fill(shapeOf(look[s.iconShape].getPath(), place), back)
                symbol(app.symbol, middleX / unit, middleY / unit, size / unit * 0.5f, front)
            }
            canvas.restore()
        }
    }

    private fun drawDock() {
        val hasBackground = look[s.hotseatBG]
        val style = look[s.dockStyle]
        val hasSearch = plan.hasSearch
        val iconY = if (hasSearch) 612f else 668f
        val area = RectF(14f, iconY - 44f, WIDTH - 14f, 722f).toPixels()
        val radius = look[s.hotseatBackgroundCornerRadius] * unit
        val glass = style.glass?.let { getLook(s.dockGlass, it) }
        var color = textColor
        if (hasBackground) {
            when {
                glass != null -> color = drawSurface(area, radius, glass, 0)

                style == DockStyle.COLOR -> {
                    val chosen = look[s.hotseatBackgroundColor].pick() ?: plain
                    // The other ones don't touch the edges of the screen
                    area.set(0f, area.top - 4 * unit, width.toFloat(), height.toFloat())
                    color = drawSurface(area, radius, null, ColorUtils.setAlphaComponent(chosen, look[s.hotseatBGAlpha] * 255 / 100))
                }

                else -> {
                    if (style == DockStyle.SHELF) area.set(area.left, (iconY + 14f) * unit, area.right, (iconY + 38f) * unit)
                    val colors = style.getColors(palette, isDark)
                    val painter = DockPainter(style, unit, colors)
                    if (style == DockStyle.PICTURE) painter.picture = dockPicture?.let { BitmapFactory.decodeFile(it.path) } ?: DockPicture.load(context)
                    val opacity = look[s.hotseatBGAlpha] / 100f
                    painter.draw(canvas, area, radius, opacity, look[s.dockShadow])
                    colors.getOrNull(colors.size / 2)?.let { color = readableOn(ColorUtils.blendARGB(colorBehind(area), it, opacity)) }
                }
            }
        }
        repeat(plan.dock) { drawIcon(columnX(it, plan.dock), iconY, APPS[(it + 7) % APPS.size], color) }
        if (!hasSearch) return
        val end = WIDTH - 32f
        val firstEnd = if (plan.hasTwoSearchParts) 32f + (end - 40f) * s.firstSearchShare.value / 100 else end
        drawSearch(32f, firstEnd, color, isInDock = hasBackground)
        if (firstEnd < end) drawSearch(firstEnd + 8f, end, color, isInDock = hasBackground)
    }

    private fun drawSearch(left: Float, right: Float, dockColor: Int, isInDock: Boolean) {
        val area = RectF(left, 658f, right, 706f).toPixels()
        val style = look[s.dockSearchStyle]
        val radius = area.height() / 2 * look[s.hotseatQsbCornerRadius]
        val glass = style.glass?.let { getLook(s.dockSearchGlass, it) }
        val isLikeDock = style == SearchBarStyle.DOCK && isInDock && look[s.dockStyle].glass != null
        val color = when {
            isLikeDock -> dockColor.also { roundRect(area, radius, ColorUtils.setAlphaComponent(it, 34)) }
            else -> drawSurface(area, radius, glass, ColorUtils.setAlphaComponent(palette[Family.NEUTRAL_VARIANT, if (isDark) 900 else 50], look[s.hotseatQsbAlpha] * 255 / 100))
        }
        val line = look[s.hotseatQsbStrokeWidth] / context.resources.displayMetrics.density * unit
        if (line > 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = line
            area.inset(line / 2, line / 2)
            roundRect(area, radius, look[s.strokeColorStyle].let { palette.blackOrWhiteFor(it, GlassLook.getBrightness(color) > 0.5f) ?: it.pick(keepAlpha = true) ?: color })
            paint.style = Paint.Style.FILL
        }
        symbol(Icons.Rounded.Search, left + 22f, 682f, 22f, color)
        bar(left + 42f, 678f, (right - left - 60f).coerceIn(20f, 84f), 8f, ColorUtils.setAlphaComponent(color, 120))
    }

    /** @param textColor of texts in the same place. */
    private fun drawIcon(x: Float, y: Float, app: App, @ColorInt textColor: Int) {
        val half = iconSize / 2
        val area = RectF(x - half, y - half, x + half, y + half).toPixels()
        val (back, front) = iconColors(app)
        if (!hasOnlySymbols) fill(shapeOf(look[s.iconShape].getPath(), area), back)
        symbol(app.symbol, x, y, iconSize * (if (hasOnlySymbols) 0.68f else 0.5f), if (hasOnlySymbols) symbolColorNextTo(textColor) else front)
    }

    private val hasOnlySymbols = look[s.themedIcons] && look[s.transparentIconBackground]

    /** For symbols without a background, next to texts in the color [text]. */
    private fun symbolColorNextTo(@ColorInt text: Int) = palette.blackOrWhite(text == Color.WHITE) ?: palette[Family.PRIMARY, if (text == Color.WHITE) (if (isDark) 300 else 50) else (if (isDark) 900 else 600)]

    private fun symbolColorOn(@ColorInt background: Int) = symbolColorNextTo(readableOn(background))

    private fun iconColors(app: App): Pair<Int, Int> = when {
        !look[s.themedIcons] -> app.color to Color.WHITE
        isDark -> palette[Family.SECONDARY, 800] to (palette.blackOrWhite(true) ?: palette[Family.PRIMARY, 200])
        else -> palette[Family.PRIMARY, 100] to (palette.blackOrWhite(false) ?: palette[Family.PRIMARY, 700])
    }

    /** More columns leave less room for each icon. */
    private val gridScale = (4.6f / plan.columns).coerceAtMost(1f)
    private val iconSize = ICON * gridScale * look[s.homeIconSizeFactor].coerceIn(0.6f, 1.4f)

    private fun drawName(x: Float, y: Float, length: Float, @ColorInt color: Int) {
        val size = look[s.homeIconLabelSizeFactor].coerceIn(0.6f, 1.4f)
        bar(x - length * size / 2, y, length * size, 6f * size, ColorUtils.setAlphaComponent(color, 200))
    }

    // Colors and glass

    private fun ColorSource.pick(keepAlpha: Boolean = false): Int? = when (this) {
        ColorSource.Automatic -> null
        is ColorSource.Own -> get(isDark)
        else -> getColor(context, isDark)
    }?.let { if (keepAlpha) it else it or Color.BLACK }

    private fun isDark(tone: GlassTone) = if (tone == GlassTone.AUTO) isDark else tone == GlassTone.DARK

    private fun getLook(glass: GlassTint, kind: GlassKind): GlassLook {
        val isDark = isDark(look[glass.tone])
        val transparency = look[glass.transparency] / 100f
        return if (kind == GlassKind.THEME) GlassLook.ofTheme(palette, isDark, transparency) else GlassLook(kind, isDark, transparency)
    }

    private fun getDockGlass() = look[s.dockStyle].glass?.takeIf { look[s.hotseatBG] }?.let { getLook(s.dockGlass, it) }

    private fun getLook(glass: GlassSettings): GlassLook? = when (val kind = look[glass.kind]) {
        GlassKind.NONE -> null

        GlassKind.COLOR -> {
            val own = glass.color?.let { setting: Setting<ColorSource> -> look[setting].pick() }
            GlassLook.ofColor(own ?: plain, look[glass.transparency] / 100f)
        }

        else -> getLook(glass, kind)
    }

    /** Draws the [glass], or the [plain] color without one. Returns the color of text on it. */
    @ColorInt
    private fun drawSurface(area: RectF, radius: Float, glass: GlassLook?, @ColorInt plain: Int): Int {
        if (glass == null) {
            roundRect(area, radius, plain)
            return readableOn(ColorUtils.compositeColors(plain, colorBehind(area)))
        }
        useBlur(glass.kind)
        glassPainter.draw(canvas, glass, area, radius)
        return SymbolColor.findTextColor(glass, ColorUtils.setAlphaComponent(glass.over(average), 255), hasDarkText)
    }

    private fun useBlur(kind: GlassKind) {
        glassPainter.picture = blurred.getOrPut(kind) { GlassSample.blur(background, kind, width) }
        glassPainter.pictureMatrix.reset()
    }

    /** A few points are enough. */
    private fun colorBehind(area: RectF): Int {
        val colors = List(9) {
            val x = (area.left + area.width() * (it % 3 + 0.5f) / 3).toInt().coerceIn(0, width - 1)
            val y = (area.top + area.height() * (it / 3 + 0.5f) / 3).toInt().coerceIn(0, height - 1)
            background.getPixel(x, y)
        }
        return Color.rgb(colors.sumOf(Color::red) / 9, colors.sumOf(Color::green) / 9, colors.sumOf(Color::blue) / 9)
    }

    private fun readableOn(@ColorInt color: Int) = if (GlassLook.getBrightness(color) > 0.55f) DARK_TEXT else Color.WHITE

    // Drawing, with all places and sizes in dp

    private fun columnX(column: Int, columns: Int): Float {
        val distance = (WIDTH - 16f) / columns
        return 8f + distance * (column + 0.5f)
    }

    private fun RectF.toPixels() = RectF(left * unit, top * unit, right * unit, bottom * unit)

    private fun shapeOf(outline: Path, area: RectF): Path = outline.apply {
        transform(
            Matrix().apply {
                setScale(area.width() / 100, area.height() / 100)
                postTranslate(area.left, area.top)
            },
        )
    }

    private fun fill(path: Path, @ColorInt color: Int) {
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private fun roundRect(area: RectF, radius: Float, @ColorInt color: Int) {
        val fitting = radius.coerceAtMost(minOf(area.width(), area.height()) / 2)
        paint.color = color
        canvas.drawRoundRect(area, fitting, fitting, paint)
    }

    private fun bar(x: Float, y: Float, width: Float, height: Float, @ColorInt color: Int) = roundRect(RectF(x, y, x + width, y + height).toPixels(), minOf(width, height) / 2 * unit, color)

    private fun circle(x: Float, y: Float, radius: Float, @ColorInt color: Int) {
        paint.color = color
        canvas.drawCircle(x * unit, y * unit, radius * unit, paint)
    }

    private val typeface by lazy {
        val font = if (look[s.hasSeveralFonts]) look[s.fontHeading] else TextRole.HEADING.of(look[s.mainFont])
        val fonts = Fonts.get(context)
        // One that has to be downloaded first can't be shown here
        fonts.getNow(font) ?: fonts.getNow(FlexFont())
    }

    private fun lengthOf(text: String, size: Float): Float {
        paint.typeface = typeface
        paint.textSize = size * unit
        return paint.measureText(text) / unit
    }

    private fun text(text: String, x: Float, y: Float, size: Float, @ColorInt color: Int) {
        paint.color = color
        paint.typeface = typeface
        paint.textSize = size * unit
        canvas.drawText(text, x * unit, y * unit, paint)
    }

    private fun symbol(symbol: ImageVector, x: Float, y: Float, size: Float, @ColorInt color: Int) {
        val path = Path()
        symbol.root.findPaths().forEach { path.addPath(it.pathData.toPath().asAndroidPath()) }
        val scale = size / symbol.viewportWidth * unit
        path.transform(
            Matrix().apply {
                setScale(scale, scale)
                postTranslate((x - size / 2) * unit, (y - size / 2) * unit)
            },
        )
        fill(path, color)
    }

    private fun VectorGroup.findPaths(): List<VectorPath> = flatMap { node ->
        when (node) {
            is VectorPath -> listOf(node)
            is VectorGroup -> node.findPaths()
        }
    }

    private class App(val symbol: ImageVector, @param:ColorInt val color: Int)

    companion object {
        /** Of the phone in the picture, in dp. */
        private const val WIDTH = 360f

        /** Height of a picture for each pixel of its width. */
        const val RATIO = 740f / 360f
        private const val ICON = 56f
        private const val DARK_TEXT = 0xFF1B1D22.toInt()

        /** In percent. */
        private const val BATTERY = 76
        private const val WEATHER = "21°"
        private const val LATER = "24° / 13°"
        private const val SUN = 0xFFFFC23C.toInt()

        /** Like the one on the real wallpaper. */
        private const val DIM = 0x52000000

        private val FOUR = List(4) { FolderIconStyle.Slot(0.5f + (it % 2 - 0.5f) * 0.38f, 0.5f + (it / 2 - 0.5f) * 0.38f, 0.32f) }

        private val APPS = with(Icons.Rounded) {
            listOf(
                App(CameraAlt, 0xFF5B6472.toInt()),
                App(Photo, 0xFFF2A33A.toInt()),
                App(LocationOn, 0xFF34A36B.toInt()),
                App(MusicNote, 0xFFE4476B.toInt()),
                App(PlayArrow, 0xFFE33B32.toInt()),
                App(Settings, 0xFF7A8290.toInt()),
                App(ShoppingCart, 0xFF8A5BE0.toInt()),
                App(Call, 0xFF2FB65A.toInt()),
                App(ChatBubble, 0xFF2F7BF0.toInt()),
                App(Language, 0xFF1FA7C4.toInt()),
                App(Email, 0xFF4464E0.toInt()),
            )
        }

        @WorkerThread
        fun paint(context: Context, theme: Theme, isPhoneDark: Boolean, width: Int, plan: HomePlan? = null): Bitmap = ThemePainter(context.applicationContext, theme, isPhoneDark, width, (width * RATIO).toInt(), plan).paint()
    }
}
