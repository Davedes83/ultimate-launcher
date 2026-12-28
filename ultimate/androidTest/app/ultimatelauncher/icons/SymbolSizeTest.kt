package app.ultimatelauncher.icons

import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import app.ultimatelauncher.context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The symbols of the icon pack Monocons were much smaller than those of other apps. */
class SymbolSizeTest {
    private fun createIcon(space: Float) = AdaptiveIconDrawable(ColorDrawable(Color.WHITE), InsetDrawable(ColorDrawable(Color.BLACK), space))

    @Test
    fun smallSymbolsGetLarger() {
        val size = SymbolSize.measure(createIcon(0.35f))!!
        assertEquals(0.45f, size, 0.03f)
        assertEquals(0.6f, size * SymbolSize.findScale(size), 0.01f)
        assertEquals("not without a limit", 1.5f, SymbolSize.findScale(0.1f))
    }

    @Test
    fun othersStayTheSame() {
        val size = SymbolSize.measure(createIcon(0.28f))!!
        assertTrue("$size", size > 0.6f)
        assertEquals(1f, SymbolSize.findScale(size))
    }

    @Test
    fun largeSymbolsDontGetCutOff() {
        assertEquals(1.4f, SymbolSize.limit(1.4f, 0.45f))
        assertEquals(1f, SymbolSize.limit(1.4f, 0.9f))
        assertEquals("smaller is always possible", 0.7f, SymbolSize.limit(0.7f, 0.9f))
    }

    @Test
    fun anAppWithoutIconsIsNoProblem() {
        val pack = IconPacks.INSTANCE.get(context)[context.packageName]!!
        assertFalse(pack.hasSymbols)
        assertEquals(1f, pack.symbolScale)
    }

    @Test
    fun picturesHaveNoSymbol() {
        assertNull(SymbolSize.measure(createIcon(0f)))
        assertNull(SymbolSize.measure(AdaptiveIconDrawable(ColorDrawable(Color.WHITE), null)))
    }
}
