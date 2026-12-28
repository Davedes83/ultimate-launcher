package app.ultimatelauncher.themes.art

import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import app.ultimatelauncher.themes.art.ArtTools.Companion.POINTS
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal fun ArtTools.paintMesh() {
    fillSky(colors[0], colors[1])
    // One in each part of the screen, so that no part stays empty
    val places = listOf(0.15f to 0.08f, 0.9f to 0.22f, 0.2f to 0.42f, 0.85f to 0.58f, 0.1f to 0.78f, 0.75f to 0.95f)
    val order = places.indices.shuffled(random)
    places.forEachIndexed { index, (x, y) ->
        val color = colors[order[index] % colors.size]
        cloud(width * (x + between(-0.15f, 0.15f)), height * (y + between(-0.06f, 0.06f)), width * between(0.75f, 1.1f), color, 0.95f)
    }
}

internal fun ArtTools.paintWaves() {
    fillSky(colors[0], colors[1])
    val count = 7
    repeat(count) { index ->
        val share = index / (count - 1f)
        val color = along(colors.drop(1), share)
        val base = height * (0.36f + 0.095f * index)
        val size = height * between(0.018f, 0.04f)
        val start = between(0f, 6.28f)
        val speed = between(0.7f, 1.3f)
        layer({ x -> base + size * sin(start + x * speed * 2 * PI.toFloat()) + size * 0.5f * sin(start * 2 + x * speed * 1.7f * 2 * PI.toFloat()) }) { top ->
            paint.shader = LinearGradient(0f, top, 0f, top + height * 0.22f, color.mix(Color.WHITE, 0.2f), color, Shader.TileMode.CLAMP)
            paint.setShadowLayer(width * 0.05f, 0f, -width * 0.012f, 0x3A000000)
        }
    }
}

internal fun ArtTools.paintOrbs() {
    fillSky(colors[0], colors[1])
    val balls = colors.drop(2)
    val places = listOf(Triple(0.82f, 0.14f, 0.2f), Triple(0.1f, 0.3f, 0.3f), Triple(0.72f, 0.44f, 0.11f), Triple(0.95f, 0.62f, 0.27f), Triple(0.28f, 0.66f, 0.15f), Triple(0.5f, 0.93f, 0.34f))
    places.forEachIndexed { index, (x, y, size) ->
        ball(width * (x + between(-0.08f, 0.08f)), height * (y + between(-0.03f, 0.03f)), width * size * between(0.85f, 1.15f), balls[index % balls.size])
    }
}

private fun ArtTools.ball(x: Float, y: Float, radius: Float, color: Int) {
    cloud(x + radius * 0.12f, y + radius * 0.5f, radius * 1.7f, colors[0].mix(Color.BLACK, 0.7f), 0.5f)
    paint.shader = RadialGradient(
        x - radius * 0.35f,
        y - radius * 0.42f,
        radius * 1.6f,
        intArrayOf(color.mix(Color.WHITE, 0.62f), color.mix(Color.WHITE, 0.16f), color, color.mix(colors[0], 0.62f)),
        floatArrayOf(0f, 0.28f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
    )
    canvas.drawCircle(x, y, radius, paint)
    // Light from behind on the lower edge
    paint.shader = RadialGradient(x - radius * 0.1f, y - radius * 0.14f, radius * 1.2f, intArrayOf(0, 0, color.mix(Color.WHITE, 0.55f).withAlpha(0.55f)), floatArrayOf(0f, 0.84f, 1f), Shader.TileMode.CLAMP)
    canvas.drawCircle(x, y, radius, paint)
    paint.shader = null
}

internal fun ArtTools.paintPaper() {
    paint.color = colors[0]
    canvas.drawRect(0f, 0f, width, height, paint)
    val count = 6
    val x = width * between(0.42f, 0.58f)
    val y = height * between(0.44f, 0.56f)
    val waves = List(3) { between(0f, 6.28f) }
    repeat(count) { index ->
        val share = (index + 1f) / count
        val color = along(colors, share)
        val above = along(colors, index / count.toFloat())
        hole(x, y, 1.02f - 0.8f * share.pow(0.85f), waves.map { it + index * 0.32f })
        paint.color = color
        canvas.drawPath(path, paint)
        // The sheet above throws a shadow into the hole
        canvas.save()
        canvas.clipPath(path)
        paint.color = above
        paint.setShadowLayer(width * 0.045f, 0f, width * 0.02f, 0x73000000)
        path.fillType = Path.FillType.EVEN_ODD
        path.addRect(-width, -height, 2 * width, 2 * height, Path.Direction.CW)
        canvas.drawPath(path, paint)
        paint.clearShadowLayer()
        canvas.restore()
    }
}

private fun ArtTools.hole(x: Float, y: Float, size: Float, waves: List<Float>) {
    path.rewind()
    path.fillType = Path.FillType.WINDING
    repeat(POINTS * 2) {
        val angle = it * PI.toFloat() / POINTS
        val radius = size * (1 + 0.13f * sin(angle * 2 + waves[0]) + 0.09f * sin(angle * 3 + waves[1]) + 0.05f * sin(angle * 5 + waves[2]))
        val pointX = x + width * 0.72f * radius * cos(angle)
        val pointY = y + height * 0.6f * radius * sin(angle)
        if (it == 0) path.moveTo(pointX, pointY) else path.lineTo(pointX, pointY)
    }
    path.close()
}

internal fun ArtTools.paintMosaic() {
    paint.color = colors[0]
    canvas.drawRect(0f, 0f, width, height, paint)
    val side = width / 4
    val rows = (height / side).toInt() + 1
    // The rest is the same at the top and at the bottom
    val start = (height - rows * side) / 2
    repeat(rows) { row -> repeat(4) { column -> tile(column * side, start + row * side, side) } }
}

private fun ArtTools.tile(x: Float, y: Float, side: Float) {
    val (back, front) = colors.shuffled(random)
    paint.color = back
    // Without a thin line between two of them
    canvas.drawRect(x, y, x + side + 1, y + side + 1, paint)
    paint.color = front
    canvas.save()
    canvas.clipRect(x, y, x + side + 1, y + side + 1)
    canvas.rotate(90f * random.nextInt(4), x + side / 2, y + side / 2)
    when (random.nextInt(6)) {
        0 -> canvas.drawCircle(x, y, side, paint)

        1 -> canvas.drawCircle(x + side / 2, y, side / 2, paint)

        2 -> {
            canvas.drawCircle(x, y, side, paint)
            paint.color = back
            canvas.drawCircle(x, y, side * 0.5f, paint)
        }

        3 -> canvas.drawCircle(x + side / 2, y + side / 2, side * 0.32f, paint)

        4 -> {
            path.rewind()
            path.moveTo(x, y)
            path.lineTo(x + side + 1, y)
            path.lineTo(x, y + side + 1)
            path.close()
            canvas.drawPath(path, paint)
        }

        else -> {
            canvas.drawCircle(x, y, side / 2, paint)
            canvas.drawCircle(x + side, y + side, side / 2, paint)
        }
    }
    canvas.restore()
}
