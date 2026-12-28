package app.ultimatelauncher.themes.art

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Northern lights over a dark land. */
internal fun ArtTools.paintAurora() {
    fillSky(colors[0], colors[1])
    paint.color = Color.WHITE
    repeat(170) {
        paint.alpha = random.nextInt(30, 200)
        canvas.drawCircle(between(0f, width), between(0f, height * 0.75f), width * between(0.0006f, 0.0022f), paint)
    }
    paint.alpha = 255
    val lights = colors.drop(2)
    repeat(4) { curtain(lights[it % lights.size], height * (0.16f + 0.12f * it), between(0f, 6.28f)) }
    val ground = colors[0].mix(Color.BLACK, 0.55f)
    repeat(2) { index ->
        val heights = makeRidge(0.46f, height * 0.035f)
        layer({ x -> height * (0.84f + 0.07f * index) - heights.at(x) }) { paint.color = ground.mix(colors[1], 0.18f * (1 - index)) }
    }
}

private fun ArtTools.curtain(color: Int, middle: Float, start: Float) {
    val strip = Bitmap.createBitmap(1, 64, Bitmap.Config.ARGB_8888)
    // Bright at the lower edge, and it fades to the top
    repeat(64) { y ->
        val place = y / 63f
        val strength = if (place < 0.86f) (place / 0.86f).pow(2.2f) else 1 - ((place - 0.86f) / 0.14f).pow(1.4f)
        strip.setPixel(0, y, color.mix(Color.WHITE, 0.25f * strength).withAlpha(strength))
    }
    val light = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
    val step = max(1f, width / 360)
    val area = RectF()
    var x = 0f
    while (x < width) {
        val place = x / width
        val low = middle + height * (0.09f * sin(place * 4.2f + start) + 0.035f * sin(place * 11 + start * 2))
        val high = height * (0.2f + 0.08f * sin(place * 6 + start * 3) + 0.03f * sin(place * 37 + start))
        val strength = 0.36f + 0.2f * sin(place * 9 + start) + 0.12f * sin(place * 53 + start * 5)
        light.alpha = (255 * strength.coerceIn(0.05f, 0.75f)).toInt()
        area.set(x, low - high, x + step, low + height * 0.02f)
        canvas.drawBitmap(strip, null, area, light)
        x += step
    }
}

/** A planet with rings in front of colored clouds of dust. */
internal fun ArtTools.paintPlanet() {
    fillSky(colors[0], colors[1])
    dust(colors[2], colors[3], strength = if (isDark) 0.75f else 0.6f)
    stars(320, strength = if (isDark) 1f else 0.8f)
    val isLeft = chance(0.5f)
    val x = width * if (isLeft) between(0.18f, 0.38f) else between(0.62f, 0.82f)
    val y = height * between(0.27f, 0.36f)
    val radius = width * between(0.24f, 0.31f)
    val color = colors[4]
    cloud(x, y, radius * 2.6f, color, 0.4f)
    canvas.save()
    canvas.rotate(if (isLeft) between(12f, 26f) else between(-26f, -12f), x, y)
    rings(x, y, radius, color, isFront = false)
    planet(x, y, radius, color)
    rings(x, y, radius, color, isFront = true)
    canvas.restore()
    // Two moons
    planet(width * if (isLeft) between(0.72f, 0.84f) else between(0.16f, 0.28f), height * between(0.54f, 0.62f), width * 0.06f, colors[3])
    planet(width * between(0.4f, 0.6f), height * between(0.1f, 0.16f), width * 0.022f, colors[2])
}

private fun ArtTools.dust(first: Int, second: Int, strength: Float) {
    val noise = Noise(random)
    pixels(most = 220) { x, y ->
        val warp = noise.layers(x * 1.6f + 7, y * 1.6f, 3)
        val density = smooth(-0.15f, 0.75f, noise.layers(x * 1.9f + warp * 1.6f, y * 1.9f + warp, 5))
        val mix = smooth(-0.35f, 0.35f, noise.layers(x * 1.1f + 31, y * 1.1f + warp, 2))
        first.mix(second, mix).withAlpha(density * strength)
    }
}

private fun ArtTools.planet(x: Float, y: Float, radius: Float, color: Int) {
    val bands = 13
    canvas.save()
    path.rewind()
    path.addCircle(x, y, radius, android.graphics.Path.Direction.CW)
    canvas.clipPath(path)
    repeat(bands) {
        val top = y - radius + 2 * radius * it / bands
        paint.color = color.shade(between(-0.16f, 0.2f))
        canvas.drawRect(x - radius, top, x + radius, top + 2 * radius / bands + 1, paint)
    }
    // Makes the edges of the bands soft, and the ball round
    paint.color = Color.BLACK
    paint.shader = LinearGradient(0f, y - radius, 0f, y + radius, color.withAlpha(0.5f), color.shade(-0.2f).withAlpha(0.5f), Shader.TileMode.CLAMP)
    canvas.drawCircle(x, y, radius, paint)
    val night = colors[0].shade(-0.7f)
    paint.shader = RadialGradient(
        x - radius * 0.5f,
        y - radius * 0.55f,
        radius * 1.75f,
        intArrayOf(Color.WHITE.withAlpha(0.42f), Color.WHITE.withAlpha(0.05f), night.withAlpha(0.25f), night.withAlpha(0.88f)),
        floatArrayOf(0f, 0.4f, 0.64f, 1f),
        Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(x, y, radius, paint)
    paint.shader = null
    canvas.restore()
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = radius * 0.012f
    paint.color = color.shade(0.6f).withAlpha(0.4f)
    canvas.drawCircle(x, y, radius, paint)
    paint.style = Paint.Style.FILL
}

/** The far half has to be painted before the planet, and the near half after it. */
private fun ArtTools.rings(x: Float, y: Float, radius: Float, color: Int, isFront: Boolean) {
    canvas.save()
    if (isFront) canvas.clipRect(-width * 2, y, width * 3, height * 2) else canvas.clipRect(-width * 2, -height, width * 3, y)
    paint.style = Paint.Style.STROKE
    val count = 46
    repeat(count) {
        val place = it / (count - 1f)
        // With a gap like the one of Saturn
        val density = (0.5f + 0.35f * sin(place * 23) * sin(place * 71)) * (if (place in 0.6f..0.68f) 0.08f else 1f) * smooth(0f, 0.12f, place) * smooth(1f, 0.86f, place)
        val size = radius * (1.32f + 0.95f * place)
        paint.strokeWidth = radius * 0.95f / count * 1.15f
        paint.color = color.shade(0.35f).mix(colors[3], place * 0.6f).withAlpha(density * if (isFront) 0.95f else 0.6f)
        canvas.drawOval(x - size, y - size * 0.24f, x + size, y + size * 0.24f, paint)
    }
    paint.style = Paint.Style.FILL
    canvas.restore()
}

/** A galaxy with two arms. */
internal fun ArtTools.paintGalaxy() {
    fillSky(colors[0], colors[1])
    val noise = Noise(random)
    val ratio = height / width
    val middleX = between(0.38f, 0.62f)
    val middleY = ratio * between(0.34f, 0.44f)
    val turn = between(0f, 6.28f)
    val tilt = between(0.5f, 0.68f)
    val lean = between(-0.7f, 0.7f)
    val direction = if (chance(0.5f)) 1 else -1
    fun density(x: Float, y: Float): Triple<Float, Float, Float> {
        val dx = x - middleX
        val dy = y - middleY
        val u = dx * cos(lean) + dy * sin(lean)
        val v = (-dx * sin(lean) + dy * cos(lean)) / tilt
        val distance = hypot(u, v) + 0.0001f
        val angle = atan2(v, u) * direction
        val wave = noise.layers(x * 5, y * 5, 4)
        val arm = 0.5f + 0.5f * cos(2 * (angle - 2.6f * ln(distance + 0.05f)) + turn + wave * 1.5f)
        val disc = exp(-distance * 3.1f)
        val light = disc * (0.16f + 1.05f * arm.pow(2.2f)) * (0.75f + 0.8f * wave)
        return Triple(light.coerceAtLeast(0f), exp(-distance * distance * 60) + 0.45f * exp(-distance * 9), distance)
    }
    pixels(most = 540) { x, y ->
        val (light, core, distance) = density(x, y)
        val color = colors[2].mix(colors[3], smooth(0.12f, 0.55f, distance + noise.at(x * 6, y * 6) * 0.12f)).mix(colors[4], core * 1.2f)
        color.withAlpha(light * (if (isDark) 1.75f else 1.5f) + core)
    }
    stars(420, strength = if (isDark) 1f else 0.9f)
    // More of them in the arms
    repeat(900) {
        val x = between(0f, 1f)
        val y = between(0f, ratio)
        val (light, _, distance) = density(x, y)
        if (chance(light * 2.6f)) {
            paint.color = Color.WHITE.mix(if (chance(0.3f)) colors[4] else colors[2], 0.3f).withAlpha(between(0.25f, 0.95f) * smooth(0.02f, 0.1f, distance))
            canvas.drawCircle(x * width, y * width, width * between(0.0006f, 0.0021f), paint)
        }
    }
}

/** Lights at night that are out of focus. */
internal fun ArtTools.paintLights() {
    fillSky(colors[0], colors[1])
    val lights = colors.drop(2)
    repeat(5) { cloud(width * between(0f, 1f), height * between(0.1f, 1f), width * between(0.5f, 0.9f), lights[it % lights.size], if (isDark) 0.32f else 0.4f) }
    repeat(64) {
        // The large ones are far out of focus, so they're weak
        val size = random.nextFloat().pow(1.6f)
        val radius = width * (0.018f + 0.13f * size)
        val x = width * between(-0.05f, 1.05f)
        val y = height * (0.04f + 0.96f * (1 - random.nextFloat().pow(1.5f)))
        val color = lights[random.nextInt(lights.size)].shade(if (isDark) between(0f, 0.35f) else between(0.2f, 0.75f))
        val strength = (if (isDark) 0.5f else 0.62f) * (1 - 0.72f * size) * between(0.5f, 1f)
        paint.shader = RadialGradient(
            x,
            y,
            radius,
            intArrayOf(color.withAlpha(strength * 0.62f), color.withAlpha(strength * 0.72f), color.shade(0.3f).withAlpha(strength), color.withAlpha(0f)),
            floatArrayOf(0f, 0.8f, 0.94f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(x, y, radius, paint)
        paint.shader = null
    }
}

/** Glass ribbons that turn around themselves. */
internal fun ArtTools.paintRibbons() {
    fillSky(colors[0], colors[1])
    val lights = colors.drop(2)
    val rise = between(-0.28f, 0.28f)
    repeat(5) { index ->
        val color = lights[index % lights.size]
        ribbon(color, lights[(index + 1) % lights.size], middle = 0.24f + 0.15f * index + between(-0.03f, 0.03f), rise * between(0.6f, 1.3f), thickness = between(0.07f, 0.15f))
    }
}

private fun ArtTools.ribbon(first: Int, second: Int, middle: Float, rise: Float, thickness: Float) {
    val rows = 96
    val strips = 24
    // From one side of the ribbon to the other, for each angle in which one can look at it
    val pictures = List(strips) { angle ->
        val turn = angle / (strips - 1f)
        val picture = Bitmap.createBitmap(1, rows, Bitmap.Config.ARGB_8888)
        repeat(rows) { row ->
            val place = row / (rows - 1f)
            val edge = abs(place * 2 - 1)
            val color = first.mix(second, place).shade(0.5f * edge.pow(7) + 0.22f * turn - (if (isDark) 0.2f else 0.02f))
            val strength = (0.3f + 0.25f * turn + 0.45f * place + 0.4f * edge.pow(6)) * smooth(1f, 0.965f, edge)
            picture.setPixel(0, row, color.withAlpha(strength * 0.9f))
        }
        picture
    }
    val start = between(0f, 6.28f)
    val twist = between(1.4f, 2.6f)
    val wave = between(3f, 5f)
    val area = RectF()
    val step = max(1f, width / 720)
    var x = 0f
    paint.color = Color.BLACK
    while (x < width) {
        val place = x / width
        val y = height * (middle + rise * (place - 0.5f) + 0.045f * sin(place * wave + start) + 0.02f * sin(place * wave * 2.1f + start * 2))
        val turn = sin(place * twist * PI.toFloat() + start * 1.7f)
        val half = height * thickness * (0.16f + 0.84f * abs(turn)) / 2
        area.set(x, y - half, x + step, y + half)
        canvas.save()
        if (turn < 0) canvas.scale(1f, -1f, x, y)
        canvas.drawBitmap(pictures[((0.5f + 0.5f * sin(place * 5 + start)) * (strips - 1)).toInt()], null, area, paint)
        canvas.restore()
        x += step
    }
}
