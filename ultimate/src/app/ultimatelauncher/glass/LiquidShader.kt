package app.ultimatelauncher.glass

import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * Bends the wallpaper like a drop of glass with a round edge: in the middle it's as it is, and at the
 * edge there is what lies further inside, turned around and with a bit of a rainbow.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class LiquidShader(private val density: Float) {

    val shader = RuntimeShader(CODE)

    /** @param tint how much of the color of the [look] it gets, from 0 to 1. */
    fun update(wallpaper: BitmapShader, area: RectF, radius: Float, look: GlassLook, tint: Float) {
        val side = minOf(area.width(), area.height())
        // The edge has to end before the middle, where the direction to the nearest edge changes
        val edge = (EDGE * density).coerceAtMost(side * 0.42f)
        wallpaper.filterMode = BitmapShader.FILTER_MODE_LINEAR
        shader.setInputShader("wallpaper", wallpaper)
        shader.setFloatUniform("center", area.centerX(), area.centerY())
        shader.setFloatUniform("halfSize", area.width() / 2, area.height() / 2)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("edge", edge)
        shader.setFloatUniform("bend", edge * BEND)
        val color = look.color
        shader.setFloatUniform("tint", Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f, tint)
        shader.setFloatUniform("glow", if (look.isDark) 0.16f else 0.26f)
    }

    private companion object {
        /** In dp. */
        const val EDGE = 26f
        const val BEND = 2f

        const val CODE = """
            uniform shader wallpaper;
            uniform float2 center;
            uniform float2 halfSize;
            uniform float radius;
            uniform float edge;
            uniform float bend;
            uniform float4 tint;
            uniform float glow;

            half4 main(float2 position) {
                float2 fromCenter = position - center;
                // The bent zone can be wider than the round corners, so the corners for it are rounder
                float corner = max(radius, edge);
                float2 q = abs(fromCenter) - halfSize + corner;
                float outside = length(max(q, 0.0));
                float inside = corner - outside - min(max(q.x, q.y), 0.0);
                float2 outward = outside > 0.0 ? max(q, 0.0) / outside : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
                outward *= float2(fromCenter.x < 0.0 ? -1.0 : 1.0, fromCenter.y < 0.0 ? -1.0 : 1.0);

                // A quarter of a circle: flat inside, and steep at the very edge
                float t = clamp(1.0 - inside / edge, 0.0, 1.0);
                float slope = 1.0 - sqrt(max(1.0 - t * t, 0.0));
                float2 move = -outward * slope * bend;
                half3 color = half3(
                    wallpaper.eval(position + move * 0.93).r,
                    wallpaper.eval(position + move).g,
                    wallpaper.eval(position + move * 1.07).b);

                // Colors are stronger in glass
                half grey = dot(color, half3(0.2126, 0.7152, 0.0722));
                color = clamp(mix(half3(grey), color, 1.3), 0.0, 1.0);
                color = mix(color, half3(tint.rgb), half(tint.a));

                // The light comes from the top left, and leaves the glass at the bottom right
                float facing = dot(outward, float2(-0.6, -0.8));
                float light = t * t * t * glow * (0.35 + max(facing, 0.0) + 0.55 * max(-facing, 0.0));
                float shade = t * t * 0.10 * (1.0 - abs(facing));
                color = clamp(color + half(light) - half(shade), 0.0, 1.0);
                return half4(color, 1.0);
            }
        """
    }
}
