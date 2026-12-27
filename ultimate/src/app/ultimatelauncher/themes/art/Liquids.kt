package app.ultimatelauncher.themes.art

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// Pictures with many clear lines and edges, because these show how liquid glass bends what is behind it

private const val TURN = 2 * PI.toFloat()

/** Bands of light that start in one point and turn on their way out. All colors after the first one are bands. */
internal fun ArtTools.paintPrism() {
    val back = colors[0]
    val bands = colors.drop(1)
    val x0 = 1.16f
    val y0 = 0.8f * height / width
    val first = between(0f, bands.size.toFloat())
    val wave = between(0f, TURN)
    val isMirrored = chance(0.5f)
    pixels(1080) { column, y ->
        val x = if (isMirrored) 1 - column else column
        val distance = hypot(x0 - x, y - y0)
        val angle = atan2(y - y0, x0 - x)
        val place = first + angle * BANDS + 1.25f * sin(distance * 2.3f + wave) + 0.35f * sin(distance * 5.1f + angle * 3 + wave) + 0.8f * distance
        val part = place - floor(place)
        val color = bands[floor(place).toInt().mod(bands.size)]
        val next = bands[(floor(place).toInt() + 1).mod(bands.size)]
        val shadow = smooth(0.35f, 1f, part)
        val lit = color.mix(next, 0.55f * part).shade((if (isDark) 0.24f else 0.45f) * exp(-5 * part))
        val body = if (isDark) lit.mix(back.mix(color, 0.12f), 0.93f * shadow) else lit.mix(color.mix(next, 0.5f).shade(-0.12f), 0.55f * shadow)
        // Never thinner than a dot of the screen
        val dot = 0.0036f * BANDS / max(distance, 0.05f)
        val edge = part / (0.018f + dot)
        // Finer lines inside of a band, like the edges of cut glass. They show best how other glass bends the picture
        var fine = 0f
        repeat(3) {
            val aside = (part - 0.16f - 0.1f * it) / (0.006f + 0.55f * dot)
            fine += (0.5f - 0.15f * it) * exp(-aside * aside)
        }
        body.mix(Color.WHITE, exp(-edge * edge) * (if (isDark) 0.8f else 0.95f) + fine * (if (isDark) 0.55f else 0.8f)).mix(back, 0.05f)
    }
    cloud(if (isMirrored) width * (1 - x0) else width * x0, y0 * width, width * 0.6f, Color.WHITE, if (isDark) 0.5f else 0.9f)
}

/** How many bands there are for each radian. */
private const val BANDS = 7.6f

// Rain

/** Drops on a window, with lights far behind it. */
internal fun ArtTools.paintRain() {
    fillSky(colors[0], colors[1])
    val lights = colors.drop(2)
    repeat(6) { cloud(width * between(0f, 1f), height * between(0.1f, 1f), width * between(0.5f, 0.95f), lights[it % lights.size], if (isDark) 0.42f else 0.5f) }
    repeat(46) {
        val size = random.nextFloat().pow(1.3f)
        val radius = width * (0.045f + 0.12f * size)
        val x = width * between(-0.05f, 1.05f)
        val y = height * (0.06f + 0.94f * (1 - random.nextFloat().pow(1.3f)))
        val color = lights[random.nextInt(lights.size)].shade(if (isDark) between(0f, 0.3f) else between(0.1f, 0.5f))
        val strength = 0.72f * (1 - 0.55f * size) * between(0.6f, 1f)
        paint.shader = RadialGradient(x, y, radius, intArrayOf(color.withAlpha(strength * 0.8f), color.withAlpha(strength * 0.75f), color.withAlpha(0f)), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, radius, paint)
        paint.shader = null
    }
    val behind = Bitmap.createScaledBitmap(picture, max(1, picture.width / LESS), max(1, picture.height / LESS), true)
    // A bit of mist
    fill((if (isDark) colors[1].mix(Color.WHITE, 0.25f) else Color.WHITE).withAlpha(if (isDark) 0.1f else 0.3f))
    val drops = ArrayList<RectF>()
    fun add(x: Float, y: Float, radius: Float, tall: Float) {
        if (drops.any { hypot(it.centerX() - x, it.centerY() - y) < (it.width() / 2 + radius) * 1.04f }) return
        drops += RectF(x - radius, y - radius, x + radius, y + radius)
        drop(behind, x, y, radius, tall)
    }
    // The ones that run down leave small ones behind them
    val columns = listOf(0.08f, 0.22f, 0.38f, 0.55f, 0.72f, 0.88f).shuffled(random)
    columns.forEachIndexed { index, column ->
        val x = width * (column + between(-0.05f, 0.05f))
        val top = height * (between(-0.06f, 0.12f) + if (index < 3) 0f else 0.4f)
        val bottom = top + height * between(0.18f, 0.42f)
        val radius = width * between(0.026f, 0.04f)
        val start = between(0f, TURN)
        val steps = ((bottom - top) / (width * 0.045f)).toInt()
        fun bend(step: Int) = width * 0.012f * sin(step * 0.9f + start)
        add(x + bend(steps), bottom, radius, 1.22f)
        repeat(steps - 1) {
            val share = it / steps.toFloat()
            add(x + bend(it), top + (bottom - top) * share, radius * (0.1f + 0.32f * share * between(0.5f, 1.1f)), 1.15f)
        }
    }
    repeat(900) {
        val size = random.nextFloat().pow(if (it < 140) 1.6f else 5f)
        add(width * between(0f, 1f), height * between(0f, 1f), width * (0.0045f + 0.045f * size), between(1f, 1.12f))
    }
}

/** How much smaller the picture is that one sees through the drops. */
private const val LESS = 6

/** @param behind what is behind the window. A drop turns it upside down. */
private fun ArtTools.drop(behind: Bitmap, x: Float, y: Float, radius: Float, tall: Float) {
    val uneven = 0.06f * sin(x * 7 + y)
    path.rewind()
    repeat(37) { step ->
        val angle = step / 36f * TURN
        val up = max(0f, -sin(angle))
        val size = radius * (1 + uneven * cos(angle * 2) + 0.03f * sin(angle * 3 + x))
        val pointX = x + size * cos(angle) * (1 - 0.72f * up * (tall - 1))
        val pointY = y + size * sin(angle) * tall
        if (step == 0) path.moveTo(pointX, pointY) else path.lineTo(pointX, pointY)
    }
    path.close()
    val part = min(width * 0.62f, radius * 9 + width * 0.12f)
    val centerX = x.coerceIn(part / 2, width - part / 2)
    val centerY = y.coerceIn(part / 2, height - part / 2)
    val zoom = 2.7f * radius / part
    paint.color = Color.BLACK
    paint.shader = BitmapShader(behind, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(
            Matrix().apply {
                setScale(width / behind.width, height / behind.height)
                postTranslate(-centerX, -centerY)
                postScale(-zoom, -zoom)
                postTranslate(x, y)
            },
        )
    }
    if (radius > width * 0.008f) paint.setShadowLayer(radius * 0.6f, 0f, radius * 0.22f, if (isDark) 0x99000000.toInt() else 0x591E2846)
    canvas.drawPath(path, paint)
    paint.clearShadowLayer()
    val dark = if (isDark) 0xFF00000A.toInt() else 0xFF1E2850.toInt()
    // The sky is at the bottom of a drop
    paint.shader = LinearGradient(
        0f,
        y - radius * tall,
        0f,
        y + radius * tall,
        intArrayOf(dark.withAlpha(if (isDark) 0.62f else 0.34f), dark.withAlpha(0f), Color.WHITE.withAlpha(0.05f), Color.WHITE.withAlpha(if (isDark) 0.45f else 0.75f)),
        floatArrayOf(0f, 0.45f, 0.75f, 1f),
        Shader.TileMode.CLAMP,
    )
    canvas.drawPath(path, paint)
    paint.shader = RadialGradient(x, y - radius * 0.05f, radius * 1.12f, intArrayOf(dark.withAlpha(0f), dark.withAlpha(0f), dark.withAlpha(if (isDark) 0.5f else 0.26f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    canvas.drawPath(path, paint)
    paint.shader = null
    if (radius < width * 0.006f) return
    // Light on its surface
    paint.color = Color.WHITE.withAlpha(0.92f)
    canvas.save()
    canvas.rotate(-34f, x - radius * 0.34f, y - radius * 0.46f * tall)
    canvas.drawOval(x - radius * 0.51f, y - radius * (0.46f * tall + 0.1f), x - radius * 0.17f, y - radius * (0.46f * tall - 0.1f), paint)
    canvas.restore()
    paint.color = Color.WHITE.withAlpha(if (isDark) 0.5f else 0.85f)
    stroke(radius * 0.07f) { canvas.drawArc(x - radius * 0.8f, y - radius * 0.8f * tall, x + radius * 0.8f, y + radius * 0.8f * tall, 29f, 103f, false, paint) }
}

private inline fun ArtTools.stroke(thickness: Float, draw: () -> Unit) {
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = thickness
    paint.strokeCap = Paint.Cap.ROUND
    draw()
    paint.style = Paint.Style.FILL
}

private inline fun ArtTools.blur(size: Float, draw: () -> Unit) {
    paint.maskFilter = BlurMaskFilter(max(size, 0.1f), BlurMaskFilter.Blur.NORMAL)
    draw()
    paint.maskFilter = null
}

// A pond

/** Fish from above, in clear water with leaves and flowers on it. */
internal fun ArtTools.paintKoi() {
    val (deep, light, patches, body, leaf) = colors
    val flower = colors.getOrNull(5) ?: patches.shade(0.5f)
    canvas.save()
    if (chance(0.5f)) canvas.scale(-1f, 1f, width / 2, 0f)
    fillSky(deep, light)
    cloud(width * 0.85f, height * 0.1f, width * 0.8f, light, 0.7f)
    cloud(width * 0.1f, height * 0.42f, width * 0.9f, light, 0.6f)
    cloud(width * 0.95f, height * 0.6f, width * 0.8f, deep, 0.8f)
    cloud(width * 0.2f, height * 0.85f, width * 0.9f, deep, 0.6f)
    val fish = listOf(Fish(0.30f, 0.20f, 0.62f, 0.55f), Fish(0.78f, 0.37f, 0.56f, 2.6f), Fish(0.24f, 0.56f, 0.60f, -0.7f), Fish(0.74f, 0.70f, 0.66f, 3.7f), Fish(0.40f, 0.90f, 0.52f, 0.2f))
    val looks = FishLook.entries.shuffled(random)
    fish.forEachIndexed { index, it ->
        val placed = Fish((it.x + between(-0.04f, 0.04f)) * width, (it.y + between(-0.015f, 0.015f)) * height, it.length * width, it.direction + between(-0.25f, 0.25f), if (chance(0.5f)) 1f else -1f)
        draw(placed, looks[index], patches, body, deep)
    }
    bendLight(light)
    listOf(PointF(0.58f, 0.1f) to 0.18f, PointF(0.12f, 0.76f) to 0.17f).forEach { (place, size) ->
        repeat(4) {
            paint.color = Color.WHITE.withAlpha((if (isDark) 0.3f else 0.75f) * (1 - it / 4.5f))
            stroke(width * (0.006f - 0.001f * it)) { canvas.drawCircle(place.x * width, place.y * height, width * size * 0.25f * (it + 1), paint) }
        }
    }
    listOf(floatArrayOf(0.96f, 0.15f, 0.19f), floatArrayOf(0.72f, 0.005f, 0.13f), floatArrayOf(0.03f, 0.36f, 0.16f), floatArrayOf(1f, 0.52f, 0.13f), floatArrayOf(0.05f, 0.975f, 0.22f), floatArrayOf(0.3f, 1f, 0.12f)).forEach { (x, y, size) ->
        lilyPad(x * width, y * height, size * width * between(0.9f, 1.1f), between(0f, TURN), leaf, deep)
    }
    // Not behind the clock or the battery
    lily(width * 0.88f, height * 0.165f, width * 0.1f, flower)
    lily(width * 0.09f, height * 0.95f, width * 0.085f, flower)
    canvas.restore()
}

/** The net of bright lines that small waves make on the ground. */
private fun ArtTools.bendLight(light: Int) {
    val noise = Noise(random)
    val cells = Cells(random)
    val color = if (isDark) light.mix(Color.WHITE, 0.55f) else Color.WHITE
    val most = if (isDark) 0.42f else 0.85f
    pixels(540) { x, y ->
        fun line(scale: Float, thin: Float): Float {
            val bendX = 0.45f * noise.at(x * scale * 0.8f, y * scale * 0.8f + scale)
            val bendY = 0.45f * noise.at(x * scale * 0.8f + 7, y * scale * 0.8f + scale)
            return exp(-thin * cells.at(x * scale + bendX, y * scale + bendY))
        }
        val here = 0.45f + 0.55f * smooth(-0.35f, 0.5f, noise.at(x * 1.3f + 3, y * 1.3f))
        color.withAlpha(((0.8f * line(4.2f, 9f) + 0.45f * line(7.5f, 11f)) * here).coerceAtMost(1f) * most)
    }
}

/** A plane with one point in each cell. */
private class Cells(random: Random) {
    private val places = FloatArray(SIZE * SIZE * 2) { 0.1f + 0.8f * random.nextFloat() }

    /** How much closer the closest point is than the second one. It's 0 on the lines between them. */
    fun at(x: Float, y: Float): Float {
        val column = floor(x).toInt()
        val row = floor(y).toInt()
        var first = Float.MAX_VALUE
        var second = Float.MAX_VALUE
        for (i in column - 1..column + 1) {
            for (j in row - 1..row + 1) {
                val index = ((j and (SIZE - 1)) * SIZE + (i and (SIZE - 1))) * 2
                val sideX = i + places[index] - x
                val sideY = j + places[index + 1] - y
                // The root is only needed at the end
                val distance = sideX * sideX + sideY * sideY
                if (distance < first) {
                    second = first
                    first = distance
                } else if (distance < second) {
                    second = distance
                }
            }
        }
        return sqrt(second) - sqrt(first)
    }

    private companion object {
        const val SIZE = 32
    }
}

/** @property x of the middle, like [y]. */
private class Fish(val x: Float, val y: Float, val length: Float, val direction: Float, private val bend: Float = 1f) {

    /** @param place from 0 at the head to 1 at the tail. */
    private fun spine(place: Float): PointF {
        val along = (place - 0.45f) * length
        val aside = bend * sin(place * 3.6f - 0.6f) * length * 0.12f
        return PointF(x - cos(direction) * along - sin(direction) * aside, y - sin(direction) * along + cos(direction) * aside)
    }

    /** A point next to the spine. */
    fun at(place: Float, side: Float): PointF {
        val before = spine(place - 0.01f)
        val after = spine(place + 0.01f)
        val step = hypot(after.x - before.x, after.y - before.y)
        return spine(place).apply { offset(-(after.y - before.y) / step * side * length, (after.x - before.x) / step * side * length) }
    }

    private fun halfWidth(place: Float) = 0.115f * if (place < 0.22f) sqrt(1 - ((0.22f - place) / 0.22f).pow(2)) else 1 - 0.82f * ((place - 0.22f) / 0.66f).pow(1.35f)

    val outline = Path().apply {
        // More points at the head, which is round
        val places = List(41) { 0.88f * (it / 40f).pow(1.5f) }
        places.forEachIndexed { index, place -> at(place, halfWidth(place)).let { if (index == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
        places.asReversed().forEach { place -> at(place, -halfWidth(place)).let { lineTo(it.x, it.y) } }
        close()
    }

    val tail = Path().apply {
        startAt(0.84f, 0.02f)
        bendTo(0.95f, 0.05f, 1.1f, 0.135f)
        bendTo(1.02f, 0.05f, 0.97f, 0.004f)
        bendTo(1.03f, -0.05f, 1.12f, -0.115f)
        bendTo(0.95f, -0.05f, 0.84f, -0.02f)
        close()
    }

    val fins = listOf(makeFin(0.25f, 0.095f, 0.125f, 1), makeFin(0.25f, 0.095f, 0.125f, -1), makeFin(0.55f, 0.07f, 0.07f, 1), makeFin(0.55f, 0.07f, 0.07f, -1))

    private fun makeFin(place: Float, side: Float, size: Float, sign: Int) = Path().apply {
        startAt(place, side * sign)
        bendTo(place + 0.02f, (side + size * 0.75f) * sign, place + size * 0.75f, (side + size) * sign)
        bendTo(place + size * 1.15f, (side + size * 0.55f) * sign, place + 0.085f, side * 0.85f * sign)
        close()
    }

    /** A line along the body. */
    fun makeLine(from: Float, to: Float, side: (Float) -> Float) = Path().apply {
        repeat(21) { step ->
            val share = step / 20f
            at(from + (to - from) * share, side(share)).let { if (step == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }
        }
    }

    private fun Path.startAt(place: Float, side: Float) = at(place, side).let { moveTo(it.x, it.y) }

    private fun Path.bendTo(place: Float, side: Float, endPlace: Float, endSide: Float) {
        val control = at(place, side)
        val end = at(endPlace, endSide)
        quadTo(control.x, control.y, end.x, end.y)
    }
}

/** A spot of another color, compared to the length of the fish. */
private class Spot(val place: Float, val side: Float, val size: Float, val isBlack: Boolean = false)

private enum class FishLook(vararg val spots: Spot, val hasLightBody: Boolean = true) {
    THREE(Spot(0.1f, 0f, 0.1f), Spot(0.36f, 0.02f, 0.13f), Spot(0.66f, -0.01f, 0.1f)),
    RED(Spot(0.3f, 0.03f, 0.07f), Spot(0.62f, -0.02f, 0.06f), hasLightBody = false),
    BLACK(Spot(0.07f, 0f, 0.07f), Spot(0.28f, 0.05f, 0.09f, isBlack = true), Spot(0.5f, -0.03f, 0.12f), Spot(0.76f, 0f, 0.07f)),
    TWO(Spot(0.22f, -0.02f, 0.14f), Spot(0.58f, 0.03f, 0.12f)),
    LONG(Spot(0.12f, 0.03f, 0.08f), Spot(0.42f, -0.02f, 0.15f), Spot(0.74f, 0.01f, 0.08f)),
}

private fun ArtTools.draw(fish: Fish, look: FishLook, patches: Int, body: Int, water: Int) = with(fish) {
    // It swims far above the ground
    canvas.save()
    canvas.translate(width * 0.022f, width * 0.045f)
    blur(width * 0.024f) {
        paint.color = water.shade(-0.6f).withAlpha(if (isDark) 0.55f else 0.3f)
        (fins + tail + outline).forEach { canvas.drawPath(it, paint) }
    }
    canvas.restore()
    val thin = if (look.hasLightBody) body.shade(0.1f) else body.mix(patches, 0.65f)
    paint.color = thin.withAlpha(0.66f)
    (fins + tail).forEach { canvas.drawPath(it, paint) }
    paint.color = thin.shade(-0.18f).withAlpha(0.35f)
    for (line in -3..3) stroke(width * 0.0018f) { canvas.drawPath(makeLine(0.86f, 1.05f - 0.012f * (3 - abs(line))) { line * (0.005f + 0.029f * it * it) }, paint) }
    paint.color = if (look.hasLightBody) body else patches
    canvas.drawPath(outline, paint)
    canvas.save()
    canvas.clipPath(outline)
    look.spots.forEach { spot ->
        paint.color = if (spot.isBlack) {
            water.shade(-0.7f)
        } else if (look.hasLightBody) {
            patches
        } else {
            body
        }
        val middle = at(spot.place, spot.side)
        val start = between(0f, TURN)
        path.rewind()
        repeat(41) { step ->
            val angle = step / 40f * TURN
            val size = spot.size * length * (1 + 0.18f * sin(angle * 2 + start) + 0.12f * sin(angle * 3 + start * 2) + 0.05f * sin(angle * 7 + start))
            if (step == 0) path.moveTo(middle.x + cos(angle) * size, middle.y + sin(angle) * size) else path.lineTo(middle.x + cos(angle) * size, middle.y + sin(angle) * size)
        }
        canvas.drawPath(path, paint)
    }
    // Round, with the light from above
    blur(length * 0.05f) {
        paint.color = water.shade(-0.5f).withAlpha(if (isDark) 0.55f else 0.38f)
        stroke(length * 0.055f) { canvas.drawPath(outline, paint) }
        paint.color = Color.WHITE.withAlpha(0.42f)
        stroke(length * 0.035f) { canvas.drawPath(makeLine(0.08f, 0.68f) { 0.028f }, paint) }
    }
    canvas.restore()
    paint.color = body.shade(-0.25f).withAlpha(0.5f)
    stroke(length * 0.012f) { canvas.drawPath(makeLine(0.34f, 0.64f) { -0.004f }, paint) }
    paint.color = 0xE60F0F14.toInt()
    listOf(at(0.075f, 0.052f), at(0.075f, -0.052f)).forEach { canvas.drawCircle(it.x, it.y, length * 0.011f, paint) }
}

/** @param direction of the gap in it. */
private fun ArtTools.lilyPad(x: Float, y: Float, radius: Float, direction: Float, color: Int, water: Int) {
    val gap = 0.2f
    path.rewind()
    path.moveTo(x, y)
    repeat(61) {
        val angle = direction + gap + (TURN - 2 * gap) * it / 60
        val size = radius * (1 + 0.012f * sin(angle * 9))
        path.lineTo(x + cos(angle) * size, y + sin(angle) * size)
    }
    path.close()
    paint.color = Color.BLACK
    paint.setShadowLayer(width * 0.035f, width * 0.015f, width * 0.035f, water.shade(-0.7f).withAlpha(if (isDark) 0.7f else 0.4f))
    paint.shader = RadialGradient(x - radius * 0.3f, y - radius * 0.35f, radius * 1.5f, intArrayOf(color.shade(0.28f), color, color.shade(-0.28f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    canvas.drawPath(path, paint)
    paint.shader = null
    paint.clearShadowLayer()
    paint.color = color.shade(0.45f).withAlpha(0.5f)
    stroke(width * 0.003f) { canvas.drawPath(path, paint) }
    repeat(13) {
        val angle = direction + gap + 0.12f + (TURN - 2 * gap - 0.24f) * it / 12
        path.rewind()
        path.moveTo(x, y)
        path.quadTo(x + cos(angle + 0.08f) * radius * 0.5f, y + sin(angle + 0.08f) * radius * 0.5f, x + cos(angle) * radius * 0.93f, y + sin(angle) * radius * 0.93f)
        stroke(width * 0.0022f) { canvas.drawPath(path, paint) }
    }
}

private fun ArtTools.lily(x: Float, y: Float, radius: Float, color: Int) {
    listOf(Triple(1f, 9, -0.12f), Triple(0.8f, 8, 0.12f), Triple(0.55f, 7, 0.35f)).forEachIndexed { ring, (size, count, light) ->
        val length = radius * size
        repeat(count) {
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(ring * 14f + it * 360f / count)
            path.rewind()
            path.moveTo(0f, 0f)
            path.cubicTo(length * 0.3f, -length * 0.34f, length * 0.75f, -length * 0.26f, length, 0f)
            path.cubicTo(length * 0.75f, length * 0.26f, length * 0.3f, length * 0.34f, 0f, 0f)
            paint.color = Color.BLACK
            paint.shader = LinearGradient(0f, 0f, length, 0f, color.shade((light + 0.35f).coerceAtMost(0.8f)), color.shade(light), Shader.TileMode.CLAMP)
            paint.setShadowLayer(width * 0.01f, 0f, 0f, 0x47000000)
            canvas.drawPath(path, paint)
            canvas.restore()
        }
    }
    paint.shader = null
    paint.clearShadowLayer()
    val gold = 0xFFFFCD5F.toInt()
    cloud(x, y, radius * 0.35f, gold, 1f)
    paint.color = gold
    canvas.drawCircle(x, y, radius * 0.13f, paint)
}
