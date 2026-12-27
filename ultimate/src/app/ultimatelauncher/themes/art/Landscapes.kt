package app.ultimatelauncher.themes.art

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import app.ultimatelauncher.themes.art.ArtTools.Companion.POINTS
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Sand with the sun above it. */
internal fun ArtTools.paintDunes() {
    fillSky(colors[0], colors[1])
    sun(width * between(0.6f, 0.76f), height * between(0.22f, 0.3f), width * 0.13f, colors[1].mix(Color.WHITE, 0.6f))
    val count = 5
    repeat(count) { index ->
        val share = index / (count - 1f)
        val color = along(colors.drop(1), 0.25f + 0.75f * share)
        val base = height * (0.52f + 0.12f * index)
        val peak = if (index % 2 == 0) between(0.12f, 0.42f) else between(0.58f, 0.88f)
        val rise = height * between(0.07f, 0.12f)
        val spread = between(0.32f, 0.5f)
        val ridge = { x: Float -> base - rise * exp(-((x - peak) / spread).pow(2)) + height * 0.012f * sin(x * 7 + index) }
        layer(ridge) { top -> paint.shader = LinearGradient(0f, top, 0f, top + height * 0.3f, color.mix(Color.WHITE, 0.26f), color, Shader.TileMode.CLAMP) }
        shadeOf(ridge, peak, isRight = index % 2 == 0, color)
    }
}

/** The side of a dune where the sun doesn't get to. Its edge winds down from the peak. */
private fun ArtTools.shadeOf(ridge: (Float) -> Float, peak: Float, isRight: Boolean, color: Int) {
    val side = if (isRight) 1f else -1f
    val x = width * peak
    val y = ridge(peak)
    path.rewind()
    path.moveTo(x, y)
    path.cubicTo(x + side * width * 0.16f, y + height * 0.06f, x - side * width * 0.2f, y + height * 0.12f, x + side * width * 0.1f, y + height * 0.2f)
    path.cubicTo(x + side * width * 0.24f, y + height * 0.27f, x, y + height * 0.36f, x + side * width * 0.1f, height * 1.1f)
    path.lineTo(if (isRight) width * 1.2f else -width * 0.2f, height * 1.1f)
    val end = if (isRight) 1.2f else -0.2f
    repeat(POINTS + 1) {
        val place = end + (peak - end) * it / POINTS
        path.lineTo(place * width, ridge(place.coerceIn(0f, 1f)))
    }
    path.close()
    val dark = color.mix(Color.BLACK, 0.34f)
    paint.shader = LinearGradient(0f, y, 0f, y + height * 0.32f, dark, dark.mix(color, 0.45f), Shader.TileMode.CLAMP)
    canvas.drawPath(path, paint)
    paint.shader = null
}

/** Mountains in the mist. */
internal fun ArtTools.paintMountains() {
    fillSky(colors[0], colors[1], end = 0.62f)
    sun(width * between(0.25f, 0.75f), height * between(0.24f, 0.32f), width * 0.1f, colors[1].mix(Color.WHITE, 0.72f))
    val count = 6
    repeat(count) { index ->
        val share = (index + 0.6f) / (count - 0.4f)
        val color = along(colors.drop(1), share)
        val base = height * (0.44f + 0.095f * index)
        val heights = makeRidge(rough = 0.5f, size = height * (0.075f + 0.012f * index))
        layer({ x -> base - heights.at(x) }) { top ->
            paint.shader = LinearGradient(0f, top, 0f, top + height * 0.24f, color, color.mix(colors[1], if (index == count - 1) 0f else 0.6f), Shader.TileMode.CLAMP)
        }
    }
}

/** Fir trees in the mist, row behind row. */
internal fun ArtTools.paintForest() {
    fillSky(colors[0], colors[1], end = 0.6f)
    if (isDark) stars(150, bottom = 0.4f, strength = 0.8f)
    sun(width * between(0.22f, 0.78f), height * between(0.16f, 0.26f), width * between(0.07f, 0.11f), colors[1].shade(0.7f))
    // Two mountains far away
    repeat(2) { index ->
        val heights = makeRidge(rough = 0.5f, size = height * 0.09f)
        val color = colors[1].mix(colors[2], 0.35f + 0.25f * index)
        layer({ x -> height * (0.43f + 0.06f * index) - heights.at(x) }) { top -> paint.shader = LinearGradient(0f, top, 0f, top + height * 0.2f, color, colors[1], Shader.TileMode.CLAMP) }
    }
    val count = 5
    repeat(count) { index ->
        val share = index / (count - 1f)
        val color = along(colors.drop(2), share)
        val base = height * (0.55f + 0.115f * index)
        val heights = makeRidge(rough = 0.42f, size = height * 0.03f)
        val size = height * (0.055f + 0.05f * index)
        // The mist is closer to the ground, so the tops of the trees are darker
        paint.shader = LinearGradient(0f, base - size, 0f, base + height * 0.1f, color, color.mix(colors[1], 0.55f * (1 - share)), Shader.TileMode.CLAMP)
        path.rewind()
        var x = -0.05f
        while (x < 1.05f) {
            addFir(x * width, base - heights.at(x) + size * 0.12f, size * between(0.6f, 1.15f))
            x += size / width * between(0.16f, 0.4f)
        }
        canvas.drawPath(path, paint)
        val shader = paint.shader
        layer({ base - heights.at(it) }) { paint.shader = shader }
        if (index < count - 1) {
            val mist = colors[1].shade(0.1f)
            paint.shader = LinearGradient(0f, base - size * 0.2f, 0f, base + height * 0.1f, mist.withAlpha(0f), mist.withAlpha(0.5f * (1 - share * 0.6f)), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, base - size * 0.2f, width, height, paint)
            paint.shader = null
        }
    }
}

private fun ArtTools.addFir(x: Float, bottom: Float, size: Float) {
    val steps = 11
    val half = size * between(0.17f, 0.23f)
    val left = mutableListOf<Pair<Float, Float>>()
    val right = mutableListOf<Pair<Float, Float>>()
    repeat(steps) { index ->
        val place = (index + 1f) / steps
        val y = bottom - size * 0.96f * (1 - place)
        val reach = half * place.pow(0.85f)
        left += x - reach * between(0.75f, 1.1f) to y + size * 0.015f
        left += x - reach * 0.42f to y - size * 0.012f
        right += x + reach * between(0.75f, 1.1f) to y + size * 0.015f
        right += x + reach * 0.42f to y - size * 0.012f
    }
    path.moveTo(x, bottom - size)
    left.forEach { path.lineTo(it.first, it.second) }
    path.lineTo(x - size * 0.02f, bottom + size * 0.05f)
    path.lineTo(x + size * 0.02f, bottom + size * 0.05f)
    right.reversed().forEach { path.lineTo(it.first, it.second) }
    path.close()
}

/** The eighties: a striped sun above a shining grid. */
internal fun ArtTools.paintNeon() {
    val (skyTop, skyBottom, sunTop, sunBottom, ground) = colors
    val horizon = height * 0.6f
    fillSky(skyTop, skyBottom, end = 0.6f)
    stars(200, bottom = 0.45f, strength = if (isDark) 1f else 0.7f)
    val x = width / 2
    val radius = width * between(0.3f, 0.36f)
    val y = horizon - radius * between(0.62f, 0.95f)
    cloud(x, y, radius * 2.6f, sunBottom, 0.6f)
    canvas.save()
    path.rewind()
    path.addCircle(x, y, radius, Path.Direction.CW)
    canvas.clipPath(path)
    // The gaps get wider to the bottom
    var top = y - radius * 0.05f
    var gap = radius * 0.02f
    while (top < y + radius) {
        canvas.clipOutRect(0f, top, width, top + gap)
        top += gap + radius * 0.13f
        gap *= 1.35f
    }
    paint.color = Color.BLACK
    paint.shader = LinearGradient(0f, y - radius, 0f, y + radius, sunTop, sunBottom, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, y - radius, width, y + radius, paint)
    paint.shader = null
    canvas.restore()
    // Mountains with a light behind them
    repeat(2) { index ->
        val heights = makeRidge(rough = 0.55f, size = height * (0.085f - 0.03f * index))
        // Lower in the middle, where the sun is
        val ridge = { place: Float -> horizon - (heights.at(place) + height * 0.02f).coerceAtLeast(0f) * (0.25f + 1.6f * abs(place - 0.5f)) }
        layer(ridge) { paint.color = ground.mix(skyBottom, 0.35f - 0.22f * index) }
        path.rewind()
        repeat(POINTS * 2 + 1) {
            val place = it / (POINTS * 2f)
            if (it == 0) path.moveTo(0f, ridge(0f)) else path.lineTo(place * width, ridge(place))
        }
        glow(sunBottom.shade(0.2f), width * 0.0028f, 0.5f)
    }
    paint.shader = LinearGradient(0f, horizon, 0f, height, ground.mix(sunBottom, 0.3f), ground, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, horizon, width, height, paint)
    paint.shader = null
    val line = sunBottom.shade(0.12f)
    canvas.save()
    canvas.clipRect(0f, horizon, width, height)
    for (index in -16..16) {
        path.rewind()
        path.moveTo(x + index * width * 0.035f, horizon)
        path.lineTo(x + index * width * 0.36f, height)
        glow(line, width * 0.0032f, 0.7f)
    }
    repeat(17) {
        val place = ((it + 0.3f) / 16).pow(2.3f)
        path.rewind()
        path.moveTo(0f, horizon + (height - horizon) * place)
        path.lineTo(width, horizon + (height - horizon) * place)
        glow(line, width * (0.0016f + 0.0026f * place), 0.35f + 0.5f * place)
    }
    canvas.restore()
    path.rewind()
    path.moveTo(0f, horizon)
    path.lineTo(width, horizon)
    glow(line.shade(0.5f), width * 0.004f, 1f)
}

/** Draws the [ArtTools.path] as a line that shines. */
private fun ArtTools.glow(color: Int, size: Float, strength: Float) {
    paint.style = Paint.Style.STROKE
    listOf(7f to 0.1f, 3.4f to 0.18f, 1f to 0.95f).forEach { (width, opacity) ->
        paint.strokeWidth = size * width
        paint.color = color.withAlpha(opacity * strength)
        canvas.drawPath(path, paint)
    }
    paint.style = Paint.Style.FILL
}

/** The sun goes down over the sea. */
internal fun ArtTools.paintSea() {
    val (skyTop, skyBottom, light, near, deep) = colors
    val horizon = height * between(0.46f, 0.54f)
    fillSky(skyTop, skyBottom, end = horizon / height)
    if (isDark) stars(160, bottom = 0.3f, strength = 0.7f)
    val x = width * between(0.3f, 0.7f)
    val radius = width * between(0.09f, 0.13f)
    val y = horizon - radius * between(0.35f, 1.7f)
    cloud(x, y, width * 0.95f, light, 0.6f)
    // Clouds in long stripes, lit from below
    val noise = Noise(random)
    canvas.save()
    canvas.clipRect(0f, 0f, width, horizon)
    paint.color = light.shade(0.5f)
    canvas.drawCircle(x, y, radius, paint)
    pixels(most = 360) { u, v ->
        val place = v * width / horizon
        val density = noise.layers(u * 1.5f + noise.at(u * 2, v * 4) * 0.25f, v * 6.5f, 5)
        val strength = smooth(0.04f, 0.42f, density) * smooth(0f, 0.25f, place) * smooth(1.02f, 0.86f, place)
        skyTop.mix(light, 0.25f + 0.75f * smooth(0.55f, 0.1f, density) * place).withAlpha(strength * 0.72f)
    }
    canvas.restore()
    paint.color = Color.BLACK
    paint.shader = LinearGradient(0f, horizon, 0f, height, intArrayOf(near, near.mix(deep, 0.55f), deep), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, horizon, width, height, paint)
    paint.shader = null
    // An island far away
    val heights = makeRidge(rough = 0.5f, size = height * 0.03f)
    val islandX = if (x > width / 2) between(0.02f, 0.16f) else between(0.84f, 0.98f)
    val island = { place: Float -> horizon - (heights.at(place) + height * 0.028f).coerceAtLeast(0f) * exp(-((place - islandX) / 0.17f).pow(2)) }
    path.rewind()
    path.moveTo(0f, horizon)
    repeat(POINTS + 1) { path.lineTo(width * it / POINTS, island(it / POINTS.toFloat())) }
    path.lineTo(width, horizon)
    path.close()
    paint.color = near.mix(deep, 0.7f)
    canvas.drawPath(path, paint)
    // Each wave shows a bit of the sky or of the sun
    paint.strokeCap = Paint.Cap.ROUND
    paint.style = Paint.Style.STROKE
    repeat(2600) {
        val place = random.nextFloat().pow(1.7f)
        val lineY = horizon + (height - horizon) * place
        val isSun = it % 5 < 3
        val spread = radius * (0.75f + 3.2f * place)
        val lineX = if (isSun) x + spread * (random.nextFloat() + random.nextFloat() + random.nextFloat() - 1.5f) * 0.9f else between(0f, width)
        val length = width * (0.006f + 0.07f * place) * between(0.4f, 1.3f)
        paint.strokeWidth = width * (0.0009f + 0.0062f * place)
        paint.color = if (isSun) light.shade(between(0.15f, 0.6f)).withAlpha(between(0.2f, 0.75f) * (1 - 0.55f * place)) else (if (chance(0.55f)) deep.shade(-0.25f) else skyBottom).withAlpha(between(0.05f, 0.24f))
        canvas.drawLine(lineX - length / 2, lineY, lineX + length / 2, lineY, paint)
    }
    paint.style = Paint.Style.FILL
    paint.strokeCap = Paint.Cap.BUTT
}

/** Mountains with snow, and a lake in which one sees them again. */
internal fun ArtTools.paintLake() {
    val (skyTop, skyBottom, far, near, trees) = colors
    val shore = height * 0.58f
    fillSky(skyTop, skyBottom, end = 0.58f)
    if (isDark) stars(260, bottom = 0.45f)
    sun(width * between(0.2f, 0.8f), height * between(0.13f, 0.22f), width * between(0.05f, 0.08f), skyBottom.shade(0.75f))
    repeat(3) { index ->
        val heights = makeRidge(rough = 0.54f, size = height * (0.15f - 0.045f * index))
        val base = shore - height * (0.13f - 0.05f * index)
        val color = far.mix(near, index / 2f)
        val ridge = { x: Float -> base - heights.at(x) }
        layer(ridge) { top -> paint.shader = LinearGradient(0f, top, 0f, shore, color, color.mix(skyBottom, 0.45f), Shader.TileMode.CLAMP) }
        if (index < 2) snow(ridge, base - height * 0.05f, color)
    }
    paint.color = trees.mix(near, 0.25f)
    path.rewind()
    var x = -0.02f
    while (x < 1.02f) {
        addFir(x * width, shore + height * 0.004f, height * between(0.018f, 0.045f))
        x += between(0.008f, 0.028f)
    }
    canvas.drawPath(path, paint)
    canvas.drawRect(0f, shore - height * 0.006f, width, shore + 1, paint)
    // By day the water has the color of the sky
    mirror(shore, skyBottom, if (isDark) trees else skyTop.mix(near, 0.45f))
    // Larger trees at both sides, close to us
    for (isLeft in listOf(true, false)) {
        path.rewind()
        repeat(7) {
            val place = random.nextFloat() * 0.3f
            addFir(width * if (isLeft) place - 0.06f else 1.06f - place, height * 1.03f, height * between(0.16f, 0.34f) * (1.15f - place * 2.2f))
        }
        paint.color = trees.shade(-0.25f)
        canvas.drawPath(path, paint)
    }
}

private fun ArtTools.snow(ridge: (Float) -> Float, line: Float, color: Int) {
    val noise = Noise(random)
    val points = POINTS * 3
    path.rewind()
    path.moveTo(0f, ridge(0f))
    for (it in 0..points) path.lineTo(width * it / points, ridge(it / points.toFloat()))
    for (it in points downTo 0) {
        val x = it / points.toFloat()
        val top = ridge(x)
        path.lineTo(width * x, top + (line - top).coerceAtLeast(0f) * (0.45f + 0.75f * noise.layers(x * 26, line / height * 9, 3)).coerceIn(0f, 1f))
    }
    path.close()
    paint.color = color.mix(if (isDark) colors[1].shade(0.55f) else Color.WHITE, if (isDark) 0.55f else 0.85f)
    canvas.drawPath(path, paint)
}

private fun ArtTools.mirror(shore: Float, light: Int, dark: Int) {
    // The part above the shore again, upside down and a bit out of focus
    val columns = (width / 2).toInt().coerceAtLeast(1)
    val rows = ((height - shore) / 5).toInt().coerceAtLeast(1)
    val mirrored = Bitmap.createBitmap(columns, rows, Bitmap.Config.ARGB_8888)
    Canvas(mirrored).apply {
        scale(1f, -1f, 0f, rows / 2f)
        drawBitmap(picture, Rect(0, (2 * shore - height).toInt(), picture.width, shore.toInt()), Rect(0, 0, columns, rows), paint)
    }
    paint.color = Color.BLACK
    canvas.drawBitmap(mirrored, null, RectF(0f, shore, width, height), paint)
    paint.shader = LinearGradient(0f, shore, 0f, height, dark.withAlpha(0.1f), dark.withAlpha(0.55f), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, shore, width, height, paint)
    paint.shader = null
    repeat(260) {
        val place = random.nextFloat().pow(1.6f)
        val y = shore + (height - shore) * place
        val length = width * between(0.03f, 0.22f) * (0.3f + place)
        val x = between(-0.1f, 1.1f) * width
        paint.color = light.shade(0.3f).withAlpha(between(0.03f, 0.16f))
        canvas.drawOval(x - length, y - height * 0.0005f, x + length, y + height * (0.0004f + 0.0016f * place), paint)
    }
}

/** Houses with lights in their windows. The last color is the light. */
internal fun ArtTools.paintCity() {
    val (skyTop, skyBottom, far, near, light) = colors
    fillSky(skyTop, skyBottom, end = 0.75f)
    if (isDark) stars(170, bottom = 0.4f, strength = 0.8f)
    sun(width * between(0.2f, 0.8f), height * between(0.15f, 0.25f), width * between(0.07f, 0.12f), if (isDark) light.shade(0.65f) else skyBottom.shade(0.7f))
    val count = 4
    repeat(count) { index ->
        val share = index / (count - 1f)
        val color = far.mix(near, share)
        val base = height * (0.52f + 0.13f * index)
        var x = -width * between(0f, 0.08f)
        while (x < width) {
            val houseWidth = width * between(0.09f, 0.17f) * (0.75f + 0.55f * share)
            val top = base - height * between(-0.05f, 0.14f)
            house(x, top, houseWidth, color, skyBottom, light, share)
            x += houseWidth * between(0.92f, 1.12f)
        }
        if (index < count - 1) {
            paint.shader = LinearGradient(0f, base, 0f, base + height * 0.25f, skyBottom.withAlpha(0f), skyBottom.withAlpha(0.42f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, base, width, height, paint)
            paint.shader = null
        }
    }
}

private fun ArtTools.house(x: Float, top: Float, size: Float, color: Int, haze: Int, light: Int, share: Float) {
    val tone = color.shade(between(-0.12f, 0.1f))
    paint.color = Color.BLACK
    paint.shader = LinearGradient(0f, top, 0f, top + height * 0.4f, tone, tone.mix(haze, 0.3f * (1 - share)), Shader.TileMode.CLAMP)
    path.rewind()
    path.addRect(x, top, x + size, height, Path.Direction.CW)
    when (random.nextInt(6)) {
        // A pointed roof
        0 -> path.addPath(
            Path().apply {
                moveTo(x, top + 1)
                lineTo(x + size / 2, top - size * 0.45f)
                lineTo(x + size, top + 1)
                close()
            },
        )

        // Steps
        1 -> repeat(2) { path.addRect(x + size * (0.16f + 0.16f * it), top - size * 0.2f * (it + 1), x + size * (0.84f - 0.16f * it), top + 1, Path.Direction.CW) }

        // An aerial
        2 -> {
            path.addRect(x + size * 0.3f, top - size * 0.12f, x + size * 0.7f, top + 1, Path.Direction.CW)
            path.addRect(x + size * 0.485f, top - size * 0.75f, x + size * 0.515f, top, Path.Direction.CW)
        }

        3 -> path.addPath(
            Path().apply {
                moveTo(x, top + 1)
                lineTo(x + size, top - size * 0.3f)
                lineTo(x + size, top + 1)
                close()
            },
        )
    }
    canvas.drawPath(path, paint)
    paint.shader = null
    // One side in the shadow
    paint.color = Color.BLACK.withAlpha(0.1f)
    canvas.drawRect(x + size * 0.72f, top, x + size, height, paint)
    val columns = random.nextInt(4, 8)
    val space = size / (columns + 0.6f)
    val rows = ((height - top) / (space * 1.5f)).toInt()
    val busy = between(0.12f, 0.5f)
    val isOffice = chance(0.3f)
    repeat(rows) { row ->
        val isRowLit = chance(busy)
        repeat(columns) { column ->
            val isLit = if (isOffice) isRowLit && chance(0.85f) else chance(busy)
            paint.color = if (isLit) light.shade(between(-0.12f, 0.35f)).withAlpha((0.3f + 0.6f * share) * if (isDark) 1f else 0.8f) else haze.withAlpha(0.09f)
            val left = x + space * (column + 0.5f)
            val y = top + space * (0.7f + row * 1.5f)
            canvas.drawRect(left, y, left + space * 0.62f, y + space * 0.85f, paint)
        }
    }
}

/** Hot-air balloons over a land with hills. */
internal fun ArtTools.paintBalloons() {
    val (skyTop, skyBottom, first, second, third) = colors
    fillSky(skyTop, skyBottom, end = 0.8f)
    if (isDark) stars(170, bottom = 0.5f, strength = 0.8f)
    sun(width * between(0.2f, 0.8f), height * between(0.5f, 0.58f), width * 0.09f, skyBottom.shade(0.78f))
    val noise = Noise(random)
    pixels(most = 300) { x, y ->
        val density = noise.layers(x * 1.3f, y * 3.6f, 5)
        skyBottom.shade(0.55f).withAlpha(smooth(0.05f, 0.5f, density) * (if (isDark) 0.16f else 0.55f) * smooth(1.7f, 0.9f, y))
    }
    repeat(5) { index ->
        val heights = makeRidge(rough = 0.36f, size = height * 0.045f)
        val color = skyBottom.mix(third, 0.2f + 0.16f * index).shade(-0.09f * index)
        layer({ x -> height * (0.68f + 0.075f * index) - heights.at(x) }) { top -> paint.shader = LinearGradient(0f, top, 0f, top + height * 0.16f, color, color.mix(skyBottom, 0.6f), Shader.TileMode.CLAMP) }
    }
    val looks = listOf(first to second, second to third, third to first, first to skyBottom.shade(0.6f), second to skyBottom.shade(0.6f))
    // From the smallest to the largest one
    listOf(0.5f to 0.4f, 0.14f to 0.5f, 0.86f to 0.46f, 0.7f to 0.19f, 0.27f to 0.27f).forEachIndexed { index, (x, y) ->
        val look = looks[(index + random.nextInt(2)) % looks.size]
        balloon(width * (x + between(-0.07f, 0.07f)), height * (y + between(-0.03f, 0.03f)), width * (0.045f + 0.034f * index) * between(0.9f, 1.15f), look.first, look.second)
    }
}

private fun ArtTools.balloon(x: Float, y: Float, radius: Float, first: Int, second: Int) {
    val neck = y + radius * 1.5f
    path.rewind()
    path.moveTo(x - radius * 0.2f, neck)
    path.cubicTo(x - radius * 0.55f, y + radius * 0.95f, x - radius, y + radius * 0.6f, x - radius, y)
    path.cubicTo(x - radius, y - radius * 0.56f, x - radius * 0.56f, y - radius, x, y - radius)
    path.cubicTo(x + radius * 0.56f, y - radius, x + radius, y - radius * 0.56f, x + radius, y)
    path.cubicTo(x + radius, y + radius * 0.6f, x + radius * 0.55f, y + radius * 0.95f, x + radius * 0.2f, neck)
    path.close()
    val outline = Path(path)
    canvas.save()
    canvas.clipPath(outline)
    // The stripes get narrower to the sides, because it's round
    val stripes = 12
    repeat(stripes) {
        val from = -cos(PI.toFloat() * it / stripes)
        val to = -cos(PI.toFloat() * (it + 1) / stripes)
        paint.color = if (it % 2 == 0) first else second
        path.rewind()
        path.moveTo(x, y - radius * 1.02f)
        path.quadTo(x + from * radius * 1.32f, y - radius * 0.25f, x + from * radius * 0.92f, y + radius * 0.45f)
        path.lineTo(x + from * radius * 0.2f, neck)
        path.lineTo(x + to * radius * 0.2f, neck)
        path.lineTo(x + to * radius * 0.92f, y + radius * 0.45f)
        path.quadTo(x + to * radius * 1.32f, y - radius * 0.25f, x, y - radius * 1.02f)
        path.close()
        canvas.drawPath(path, paint)
    }
    paint.color = second.shade(-0.12f)
    canvas.drawRect(x - radius, y + radius * 0.16f, x + radius, y + radius * 0.3f, paint)
    paint.shader = RadialGradient(x - radius * 0.4f, y - radius * 0.45f, radius * 2.1f, intArrayOf(Color.WHITE.withAlpha(0.42f), Color.WHITE.withAlpha(0f), Color.BLACK.withAlpha(0.42f)), floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP)
    canvas.drawPath(outline, paint)
    paint.shader = null
    canvas.restore()
    val basket = radius * 0.17f
    val basketTop = neck + radius * 0.34f
    paint.color = second.shade(-0.55f)
    paint.strokeWidth = radius * 0.022f
    for (side in listOf(-1f, 1f)) canvas.drawLine(x + side * radius * 0.19f, neck, x + side * basket, basketTop, paint)
    canvas.drawRoundRect(x - basket, basketTop, x + basket, basketTop + radius * 0.26f, radius * 0.05f, radius * 0.05f, paint)
}
