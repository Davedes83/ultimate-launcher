package app.ultimatelauncher.drawer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import app.ultimatelauncher.colors.LauncherColors
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.Themes
import kotlin.math.exp
import kotlin.math.min

/**
 * The letters at the edge of the app drawer. They stay in the lower part of the screen, where the
 * thumb is. While a finger moves over them, they make room for it in a wave.
 */
class AlphabetStripView(context: Context) : View(context) {

    class Letter(val text: String, val position: Int)

    /** Called for every letter that the finger reaches. */
    var onLetter: (Letter) -> Unit = {}
    var onRelease: () -> Unit = {}

    var letters: List<Letter> = emptyList()
        set(value) {
            if (value.map { it.text } != field.map { it.text }) invalidate()
            field = value
        }

    private val density = resources.displayMetrics.density
    private val textColor = findDrawerTextColor(context) ?: Themes.getAttrColor(context, android.R.attr.textColorPrimary)
    private val accentColor = LauncherColors.button(context)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val isRtl get() = layoutDirection == LAYOUT_DIRECTION_RTL

    private var touchY = 0f
    private var touchedIndex = -1

    /** How far the letters have moved for the finger, from 0 to 1. */
    private var wave = 0f
        set(value) {
            field = value
            invalidate()
        }
    private val waveAnimation = SpringAnimation(this, WAVE).apply {
        spring = SpringForce().setStiffness(500f).setDampingRatio(0.8f)
        minimumVisibleChange = 0.005f
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private val letterHeight get() = if (letters.isEmpty()) 0f else min(MAX_LETTER_HEIGHT_DP * density, height / letters.size.toFloat())
    private val lettersTop get() = height - letterHeight * letters.size

    /** Whether a touch at this place, relative to this view, is meant for the letters. */
    fun isOverLetters(x: Float, y: Float): Boolean {
        val edge = TOUCH_WIDTH_DP * density
        return visibility == VISIBLE && letters.isNotEmpty() &&
            y in (lettersTop - letterHeight / 2)..height.toFloat() &&
            if (isRtl) x in 0f..edge else x in (width - edge)..width.toFloat()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!isOverLetters(event.x, event.y)) return false
                parent.requestDisallowInterceptTouchEvent(true)
                touchY = event.y
                waveAnimation.animateToFinalPosition(1f)
                selectAt(event.y)
            }

            MotionEvent.ACTION_MOVE -> selectAt(event.y)

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touchedIndex = -1
                waveAnimation.animateToFinalPosition(0f)
                onRelease()
            }
        }
        return true
    }

    private fun selectAt(y: Float) {
        touchY = y
        invalidate()
        if (letters.isEmpty()) return
        val index = ((y - lettersTop) / letterHeight).toInt().coerceIn(letters.indices)
        if (index == touchedIndex) return
        touchedIndex = index
        performHapticFeedback(
            if (Utilities.ATLEAST_U) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK,
        )
        onLetter(letters[index])
    }

    override fun onDraw(canvas: Canvas) {
        if (letters.isEmpty()) return
        val step = letterHeight
        val top = lettersTop
        val baseSize = min(BASE_TEXT_DP * density, step * 0.85f)
        val edgeX = LETTER_CENTER_DP * density
        val waveRadius = WAVE_RADIUS_DP * density
        letters.forEachIndexed { i, letter ->
            val centerY = top + step * (i + 0.5f)
            val distance = (centerY - touchY) / waveRadius
            val strength = wave * exp(-distance * distance)
            val x = edgeX + strength * WAVE_WIDTH_DP * density
            val isTouched = i == touchedIndex
            paint.color = if (isTouched) accentColor else ColorUtils.setAlphaComponent(textColor, (150 + 105 * strength.coerceIn(0f, 1f)).toInt())
            paint.isFakeBoldText = isTouched
            paint.textSize = baseSize * (1 + strength * (if (isTouched) 1.4f else 0.6f))
            canvas.drawText(
                letter.text,
                if (isRtl) x else width - x,
                centerY - (paint.ascent() + paint.descent()) / 2,
                paint,
            )
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!Utilities.ATLEAST_Q || letters.isEmpty()) return
        // Otherwise the back gesture would take touches at the edge. Android allows 200 dp of this,
        // so the lowest letters get it.
        val edge = (TOUCH_WIDTH_DP * density).toInt()
        val exclusionTop = maxOf(0, height - (200 * density).toInt())
        systemGestureExclusionRects = listOf(
            if (isRtl) Rect(0, exclusionTop, edge, height) else Rect(width - edge, exclusionTop, width, height),
        )
    }

    companion object {
        /** Leaves room for the wave. Only the edge reacts to touches. */
        const val WIDTH_DP = 140
        private const val TOUCH_WIDTH_DP = 26
        private const val LETTER_CENTER_DP = 11
        private const val MAX_LETTER_HEIGHT_DP = 19
        private const val BASE_TEXT_DP = 11
        private const val WAVE_RADIUS_DP = 62
        private const val WAVE_WIDTH_DP = 64

        private val WAVE = object : FloatPropertyCompat<AlphabetStripView>("wave") {
            override fun getValue(view: AlphabetStripView) = view.wave
            override fun setValue(view: AlphabetStripView, value: Float) {
                view.wave = value
            }
        }
    }
}
