package app.ultimatelauncher.glance.view

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import app.ultimatelauncher.fonts.TextRole
import kotlin.math.min
import kotlin.math.roundToInt

/** A symbol and a text. A tap on either of them does the same. */
@SuppressLint("ViewConstructor")
class GlancePartView(context: Context, shadow: HomeShadow, textSp: Float, symbolDp: Float, role: TextRole) : LinearLayout(context) {
    private val density = resources.displayMetrics.density
    private val symbol = GlanceSymbolView(context, shadow, (symbolDp * density).roundToInt())
    private val text = GlanceText(context, shadow, textSp, role)

    init {
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        symbol.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        text.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(symbol)
        addView(text)
        symbol.updateLayoutParams<MarginLayoutParams> { marginEnd = (min(symbolDp * SPACE, MAX_SPACE_DP) * density).roundToInt() }
    }

    fun show(part: GlancePart) {
        if (text.text.toString() != part.text) text.text = part.text
        symbol.show(part.symbol)
        symbol.isVisible = part.symbol != null
        contentDescription = part.label ?: part.text
        val tap = part.tap
        if (tap == null) {
            setOnClickListener(null)
            isClickable = false
        } else {
            setOnClickListener { tap.run(context) }
        }
    }

    fun setNeedsHalo(needsHalo: Boolean) {
        symbol.setNeedsHalo(needsHalo)
        text.setNeedsHalo(needsHalo)
    }

    private companion object {
        /** Between the two, in relation to the size of the symbol. */
        const val SPACE = 0.3f
        const val MAX_SPACE_DP = 7f
    }
}
