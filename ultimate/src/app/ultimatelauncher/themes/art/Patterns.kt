package app.ultimatelauncher.themes.art

import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Polished stone with veins of metal. The last color is the metal. */
internal fun ArtTools.paintMarble() {
    val noise = Noise(random)
    val (base, second, third, metal) = colors
    val lean = between(-0.8f, 0.8f)
    pixels(most = 900) { x, y ->
        val u = x * 1.25f + y * 0.35f * lean
        val v = y * 1.05f - x * 0.3f * lean
        val warpX = noise.layers(u, v, 4)
        val warpY = noise.layers(u + 5.2f, v + 1.3f, 4)
        val cloud = noise.layers(u + 1.9f * warpX, v + 1.9f * warpY, 5)
        val stone = base.mix(second, smooth(-0.25f, 0.45f, cloud)).mix(third, smooth(0.12f, 0.6f, warpX + 0.35f * cloud) * 0.85f)
        // Where the hills cross the sea there's a thin line
        val line = abs(noise.layers(u * 0.8f + 1.5f * warpX + 11, v * 0.8f + 1.5f * warpY, 4))
        val fine = abs(noise.layers(u * 1.7f + 1.2f * warpY + 23, v * 1.7f + warpX, 4))
        val width = 0.007f + 0.022f * smooth(-0.1f, 0.6f, cloud)
        val vein = max(smooth(width * 1.5f, width * 0.5f, line), 0.7f * smooth(0.011f, 0.002f, fine) * smooth(0f, 0.3f, warpY))
        val shine = 0.5f + 0.5f * sin(38 * cloud + 14 * x)
        val halo = 0.3f * smooth(0.1f, 0f, line)
        stone.shade(-halo * 0.6f).mix(metal.shade(-0.35f + 0.85f * shine), vein)
    }
}

/** Soft folds of a shiny fabric. */
internal fun ArtTools.paintSilk() {
    val noise = Noise(random)
    val turn = between(0.5f, 1.1f) * if (chance(0.5f)) 1 else -1
    val sine = sin(turn)
    val cosine = cos(turn)
    fun height(x: Float, y: Float): Float {
        val u = x * cosine + y * sine
        val v = -x * sine + y * cosine
        val bend = noise.at(u * 0.9f, v * 0.7f) * 0.55f + noise.at(u * 1.7f + 9, v * 0.9f) * 0.22f
        return sin((v + bend) * 5.2f) * 0.55f + sin((v + bend * 1.6f) * 9.7f + 2 * u) * 0.25f + noise.at(u * 1.2f + 3, v * 2.6f) * 0.3f
    }
    pixels(most = 420) { x, y ->
        val here = height(x, y)
        val slopeX = (height(x + 0.004f, y) - here) / 0.004f
        val slopeY = (height(x, y + 0.004f) - here) / 0.004f
        val length = sqrt(slopeX * slopeX * 0.05f + slopeY * slopeY * 0.05f + 1)
        val light = (0.62f - 0.13f * slopeX - 0.15f * slopeY) / length
        val shine = max(0f, light).pow(7) * 1.5f
        along(colors, 0.1f + light * 0.72f + here * 0.12f).mix(Color.WHITE, shine.coerceAtMost(0.5f))
    }
}

/** Triangles, as if the picture was folded out of paper. */
internal fun ArtTools.paintFacets() {
    val columns = 6
    val side = width / columns
    val rows = (height / side).toInt() + 2
    val points = List(rows + 2) { row ->
        List(columns + 3) { column ->
            val shift = if (row % 2 == 0) 0f else 0.5f
            (column - 1 + shift + between(-0.34f, 0.34f)) * side to (row - 0.5f + between(-0.34f, 0.34f)) * side
        }
    }
    val noise = Noise(random)
    val lean = between(-0.35f, 0.35f)
    fill(colors[0])
    fun triangle(first: Pair<Float, Float>, second: Pair<Float, Float>, third: Pair<Float, Float>) {
        val x = (first.first + second.first + third.first) / 3 / width
        val y = (first.second + second.second + third.second) / 3 / height
        val color = along(colors, y + lean * (x - 0.5f) + 0.28f * noise.at(x * 2.2f, y * 3.4f))
        path.rewind()
        path.moveTo(first.first, first.second)
        path.lineTo(second.first, second.second)
        path.lineTo(third.first, third.second)
        path.close()
        // Each one gets more or less light
        paint.color = color.shade(between(-0.2f, 0.24f))
        canvas.drawPath(path, paint)
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = width * 0.0012f
        canvas.drawPath(path, paint)
        paint.style = android.graphics.Paint.Style.FILL
    }
    for (row in 0..rows) {
        for (column in 0..columns + 1) {
            val (upper, lower) = points[row] to points[row + 1]
            if (row % 2 == 0) {
                triangle(upper[column], upper[column + 1], lower[column])
                triangle(upper[column + 1], lower[column], lower[column + 1])
            } else {
                triangle(upper[column], lower[column], lower[column + 1])
                triangle(upper[column], upper[column + 1], lower[column + 1])
            }
        }
    }
}

/** The lines of a map with mountains. */
internal fun ArtTools.paintContours() {
    val noise = Noise(random)
    val back = colors.take(2)
    val lines = colors.drop(2)
    val levels = 15
    fun height(x: Float, y: Float) = (0.5f + 0.72f * (noise.at(x * 1.35f, y * 1.35f) * 0.75f + noise.at(x * 2.9f + 5, y * 2.9f) * 0.25f)) * levels
    pixels(most = 1080) { x, y ->
        val here = height(x, y)
        val slope = hypot(height(x + 0.002f, y) - here, height(x, y + 0.002f) - here) / 0.002f
        val level = floor(here)
        val nearest = floor(here + 0.5f)
        // How far it is to the line, in parts of the width of the picture
        val distance = abs(here - nearest) / max(slope, 0.4f)
        val isThick = nearest.toInt() % 5 == 0
        val width = if (isThick) 0.0042f else 0.0022f
        val fill = along(back, level / levels).shade(if (isDark) 0.035f * (level % 2) else -0.018f * (level % 2))
        // A bit of light next to a line makes it look raised
        val shade = 0.16f * smooth(0.03f, 0f, distance) * (if (here > nearest) 1 else -1)
        fill.shade(shade * if (isDark) 0.6f else 0.45f).mix(along(lines, nearest / levels), smooth(width, width * 0.35f, distance) * if (isThick) 1f else 0.75f)
    }
}

/** A window of colored glass. The first color is the metal between the pieces. */
internal fun ArtTools.paintWindow() {
    val columns = 6
    val noise = Noise(random)
    val rows = (columns * height / width).toInt() + 3
    val glass = colors.drop(1)
    class Piece(val x: Float, val y: Float, val color: Int)
    val pieces = List(rows + 2) { row ->
        List(columns + 4) { column ->
            Piece((column - 1 + between(0.08f, 0.92f)) / columns, (row - 1 + between(0.08f, 0.92f)) / columns, glass[random.nextInt(glass.size)].shade(between(-0.22f, 0.22f)))
        }
    }
    val lightX = between(0.25f, 0.75f)
    val lightY = height / width * between(0.25f, 0.45f)
    pixels(most = 1080) { x, y ->
        var first = Float.MAX_VALUE
        var second = Float.MAX_VALUE
        var nearest = pieces[0][0]
        var other = nearest
        val row = (y * columns).toInt() + 1
        val column = (x * columns).toInt() + 1
        for (i in max(0, row - 2)..minOf(rows + 1, row + 2)) {
            for (j in max(0, column - 2)..minOf(columns + 3, column + 2)) {
                val piece = pieces[i][j]
                val distance = (piece.x - x) * (piece.x - x) + (piece.y - y) * (piece.y - y)
                if (distance < first) {
                    second = first
                    other = nearest
                    first = distance
                    nearest = piece
                } else if (distance < second) {
                    second = distance
                    other = piece
                }
            }
        }
        // The way to the line in the middle between both
        val edge = (second - first) / (2 * hypot(nearest.x - other.x, nearest.y - other.y).coerceAtLeast(0.0001f))
        val light = 1 - smooth(0f, 1.25f, hypot(x - lightX, y - lightY))
        val texture = noise.layers(x * 7 + nearest.x * 40, y * 7, 3)
        val color = nearest.color.shade((light - 0.42f) * 0.75f + texture * 0.2f - 0.22f * smooth(0.03f, 0f, edge))
        val metal = colors[0].shade(0.3f * smooth(0.0065f, 0.001f, edge))
        metal.mix(color, smooth(0.0065f, 0.0085f, edge))
    }
}

/** A huge flower made of paper. The last color is its middle. */
internal fun ArtTools.paintFlower() {
    fillSky(colors[0], colors[1])
    val x = width * between(0.35f, 0.65f)
    val y = height * between(0.4f, 0.56f)
    val petals = colors.drop(2)
    val rings = 7
    var turn = between(0f, 360f)
    repeat(rings) { index ->
        val share = index / (rings - 1f)
        val length = width * (1.12f - 0.98f * share.pow(0.8f))
        val count = 13 - index / 2
        val color = along(petals, share)
        repeat(count) {
            canvas.save()
            canvas.rotate(turn + 360f * it / count + between(-3f, 3f), x, y)
            petal(x, y, length * between(0.95f, 1.05f), length * 2.5f / count * (1.05f + 0.35f * share), color.shade(between(-0.04f, 0.06f)))
            canvas.restore()
        }
        turn += 360f / count / 2 + between(-4f, 4f)
    }
    cloud(x, y, width * 0.2f, petals.last().shade(0.4f), 0.75f)
}

private fun ArtTools.petal(x: Float, y: Float, length: Float, wide: Float, color: Int) {
    path.rewind()
    path.moveTo(x, y)
    path.cubicTo(x - wide * 0.55f, y - length * 0.3f, x - wide * 0.72f, y - length * 0.86f, x, y - length)
    path.cubicTo(x + wide * 0.72f, y - length * 0.86f, x + wide * 0.55f, y - length * 0.3f, x, y)
    path.close()
    paint.color = Color.BLACK
    paint.setShadowLayer(width * 0.03f, 0f, 0f, Color.BLACK.withAlpha(if (isDark) 0.55f else 0.26f))
    paint.shader = LinearGradient(0f, y, 0f, y - length, intArrayOf(color.shade(-0.42f), color, color.shade(0.32f)), floatArrayOf(0.1f, 0.62f, 1f), Shader.TileMode.CLAMP)
    canvas.drawPath(path, paint)
    paint.clearShadowLayer()
    // One half gets less light
    path.rewind()
    path.moveTo(x, y)
    path.cubicTo(x + wide * 0.55f, y - length * 0.3f, x + wide * 0.72f, y - length * 0.86f, x, y - length)
    path.close()
    paint.shader = LinearGradient(x, 0f, x + wide * 0.5f, 0f, Color.BLACK.withAlpha(0.13f), Color.BLACK.withAlpha(0f), Shader.TileMode.CLAMP)
    canvas.drawPath(path, paint)
    paint.shader = null
}

/** Large leaves that grow into the picture from its edges. */
internal fun ArtTools.paintLeaves() {
    fillSky(colors[0], colors[1])
    val greens = colors.drop(2)
    cloud(width * 0.5f, height * 0.42f, width * 0.95f, colors[1].shade(0.25f), 0.6f)
    val count = 26
    repeat(count) { index ->
        val share = index / (count - 1f)
        val isLeft = index % 2 == 0
        // The ones in the back reach further into the middle
        val y = height * ((index / 2 * 0.381966f + between(0f, 0.06f)) % 1f)
        val x = if (isLeft) -width * between(0.02f, 0.12f) else width * (1 + between(0.02f, 0.12f))
        val length = width * (0.85f - 0.32f * share) * between(0.85f, 1.15f)
        val angle = (if (isLeft) 90f else -90f) + between(-48f, 48f)
        val color = along(greens, share + between(-0.12f, 0.12f))
        canvas.save()
        canvas.rotate(angle, x, y)
        if (index % 3 == 2) frond(x, y, length, color) else leaf(x, y, length, length * between(0.3f, 0.4f), color)
        canvas.restore()
    }
}

private fun ArtTools.leaf(x: Float, y: Float, length: Float, wide: Float, color: Int) {
    val bend = between(-0.12f, 0.12f) * length
    fun half(side: Float) {
        path.rewind()
        path.moveTo(x, y)
        path.cubicTo(x + side * wide * 0.8f, y - length * 0.18f, x + side * wide * 0.62f + bend * 0.5f, y - length * 0.72f, x + bend, y - length)
        path.quadTo(x + bend * 0.25f, y - length * 0.5f, x, y)
        path.close()
    }
    paint.color = color
    paint.setShadowLayer(width * 0.035f, 0f, width * 0.012f, Color.BLACK.withAlpha(if (isDark) 0.6f else 0.3f))
    for (side in listOf(-1f, 1f)) {
        half(side)
        val tone = if (side < 0) color.shade(0.12f) else color.shade(-0.14f)
        paint.shader = LinearGradient(x, y, x + side * wide * 0.7f, y - length, tone.shade(-0.18f), tone.shade(0.16f), Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.clearShadowLayer()
        paint.shader = null
        canvas.save()
        canvas.clipPath(path)
        paint.style = android.graphics.Paint.Style.STROKE
        paint.color = tone.shade(0.28f).withAlpha(0.35f)
        paint.strokeWidth = width * 0.0025f
        repeat(11) {
            val start = y - length * (0.06f + 0.085f * it)
            val place = (y - start) / length
            path.rewind()
            path.moveTo(x + bend * place * place, start)
            path.quadTo(x + side * wide * 0.3f + bend * place, start - length * 0.05f, x + side * wide * 0.7f + bend * place, start - length * 0.17f)
            canvas.drawPath(path, paint)
        }
        paint.style = android.graphics.Paint.Style.FILL
        canvas.restore()
    }
    paint.style = android.graphics.Paint.Style.STROKE
    paint.color = color.shade(0.35f).withAlpha(0.8f)
    paint.strokeWidth = width * 0.005f
    path.rewind()
    path.moveTo(x, y)
    path.quadTo(x + bend * 0.25f, y - length * 0.5f, x + bend, y - length)
    canvas.drawPath(path, paint)
    paint.style = android.graphics.Paint.Style.FILL
}

/** A palm leaf. */
private fun ArtTools.frond(x: Float, y: Float, length: Float, color: Int) {
    val bend = between(-0.3f, 0.3f) * length
    val count = 22
    fun stem(place: Float) = x + bend * place * place to y - length * place
    paint.setShadowLayer(width * 0.02f, 0f, width * 0.01f, Color.BLACK.withAlpha(if (isDark) 0.5f else 0.25f))
    repeat(count) { index ->
        val place = 0.14f + 0.86f * index / count
        val (startX, startY) = stem(place)
        val size = length * 0.46f * sin(PI.toFloat() * (0.18f + 0.78f * place)).coerceAtLeast(0.1f)
        for (side in listOf(-1f, 1f)) {
            canvas.save()
            canvas.rotate(side * (68f - 40f * place) + bend / length * 60 * place, startX, startY)
            path.rewind()
            path.moveTo(startX, startY)
            path.quadTo(startX - size * 0.075f, startY - size * 0.45f, startX, startY - size)
            path.quadTo(startX + size * 0.075f, startY - size * 0.45f, startX, startY)
            path.close()
            paint.color = color.shade((if (side < 0) 0.1f else -0.1f) + 0.12f * place)
            canvas.drawPath(path, paint)
            canvas.restore()
        }
    }
    paint.clearShadowLayer()
}
