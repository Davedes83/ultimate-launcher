package app.ultimatelauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DarkIconTest {
    private fun createIcon(background: Int, symbol: Int) = AdaptiveIconDrawable(ColorDrawable(background), InsetDrawable(ColorDrawable(symbol), 0.35f))

    /** The colors in the middle and near the edge, or [at] another height. */
    private fun Drawable.draw(at: Int = 8): Pair<Int, Int> {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        setBounds(0, 0, 100, 100)
        draw(Canvas(bitmap))
        return bitmap.getPixel(50, 50) to bitmap.getPixel(50, at)
    }

    private fun makeDark(icon: Drawable): Pair<Int, Int> = DarkIcon.of(icon).also { assertNotSame(icon, it) }.draw()

    private fun assertColor(expected: Int, color: Int) = listOf<(Int) -> Int>(Color::red, Color::green, Color::blue).forEach {
        assertEquals("${Integer.toHexString(color)} instead of ${Integer.toHexString(expected)}", it(expected).toFloat(), it(color).toFloat(), 12f)
    }

    private fun assertDark(color: Int) = assertTrue(Integer.toHexString(color), Color.luminance(color) < 0.05f)

    @Test
    fun aColoredSymbolKeepsItsColor() {
        val (symbol, background) = makeDark(createIcon(Color.WHITE, 0xFFEA4335.toInt()))
        assertColor(0xFFEA4335.toInt(), symbol)
        assertDark(background)
    }

    @Test
    fun aWhiteSymbolGetsTheColorOfItsBackground() {
        val (symbol, background) = makeDark(createIcon(0xFF25D366.toInt(), Color.WHITE))
        assertTrue(Integer.toHexString(symbol), Color.green(symbol) > 200 && Color.red(symbol) < 80)
        assertDark(background)
    }

    @Test
    fun aBlackSymbolGetsLight() {
        val (symbol, background) = makeDark(createIcon(Color.WHITE, Color.BLACK))
        assertColor(Color.WHITE, symbol)
        assertDark(background)
    }

    @Test
    fun aDarkBlueSymbolGetsLightBlue() {
        val (symbol, background) = makeDark(createIcon(0xFFD8E2FF.toInt(), 0xFF2B4678.toInt()))
        assertColor(0xFF87A2D4.toInt(), symbol)
        assertDark(background)
    }

    @Test
    fun iconsWithOneLayerWorkToo() {
        val picture = LayerDrawable(arrayOf(ColorDrawable(Color.WHITE), InsetDrawable(ColorDrawable(0xFFEA4335.toInt()), 0.35f)))
        listOf(AdaptiveIconDrawable(null, picture), AdaptiveIconDrawable(picture, null)).forEach {
            val (symbol, background) = makeDark(it)
            assertColor(0xFFEA4335.toInt(), symbol)
            assertDark(background)
        }
    }

    /** Google Maps on some phones: the picture in front has its own white square around the pin. */
    @Test
    fun aFrameLikeTheBackgroundIsCutOut() {
        fun createPicture(frame: Int) = InsetDrawable(LayerDrawable(arrayOf(ColorDrawable(frame), InsetDrawable(ColorDrawable(0xFFEA4335.toInt()), 0.35f))), 0.25f)
        val (symbol, background) = makeDark(AdaptiveIconDrawable(ColorDrawable(Color.WHITE), createPicture(Color.WHITE)))
        assertColor(0xFFEA4335.toInt(), symbol)
        assertDark(background)
        val (_, frame) = DarkIcon.of(AdaptiveIconDrawable(ColorDrawable(Color.WHITE), createPicture(Color.WHITE))).draw(at = 20)
        assertDark(frame)
        // A card in another color belongs to the symbol
        val (_, card) = DarkIcon.of(AdaptiveIconDrawable(ColorDrawable(Color.WHITE), createPicture(0xFF1A73E8.toInt()))).draw(at = 20)
        assertColor(0xFF1A73E8.toInt(), card)
    }

    /** Google's clock has its blue dial in the background, with a light edge around it. */
    @Test
    fun theDialOfAClockStaysTheSame() {
        val blue = 0xFF4285F4.toInt()
        val hands = InsetDrawable(ColorDrawable(Color.TRANSPARENT), 0.35f)
        val dial = LayerDrawable(arrayOf(ColorDrawable(0xFFD0D8DC.toInt()), InsetDrawable(ColorDrawable(blue), 0.28f)))
        val clock = AdaptiveIconDrawable(dial, hands)
        val (middle, background) = DarkIcon.ofClock(clock).also { assertSame(hands, it.foreground) }.draw()
        assertColor(blue, middle)
        assertDark(background)
    }

    @Test
    fun aClockWithoutADialStaysTheSame() {
        // Black hands couldn't be seen anymore
        val clock = AdaptiveIconDrawable(ColorDrawable(Color.WHITE), InsetDrawable(ColorDrawable(Color.BLACK), 0.45f))
        assertSame(clock, DarkIcon.ofClock(clock))
    }

    @Test
    fun darkIconsStayTheSame() {
        val dark = createIcon(0xFF101418.toInt(), Color.GREEN)
        assertSame(dark, DarkIcon.of(dark))
        val made = DarkIcon.of(createIcon(Color.WHITE, Color.RED))
        assertSame("a second time", made, DarkIcon.of(made))
    }

    @Test
    fun chosenIconsStayTheSame() {
        val icon = ShapedIcon(ColorDrawable(Color.WHITE), InsetDrawable(ColorDrawable(Color.RED), 0.35f), isChosen = true)
        assertSame(icon, DarkIcon.of(icon))
    }
}
