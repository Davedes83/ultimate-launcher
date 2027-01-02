package app.ultimatelauncher.closing

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.annotation.RequiresApi
import androidx.core.animation.doOnEnd
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.lock.AppLock
import app.ultimatelauncher.settings.UltimateSettings
import com.android.app.animation.Interpolators
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Utilities
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.ItemInfoWithIcon
import com.android.launcher3.util.Executors
import com.android.launcher3.util.RunnableList
import com.android.launcher3.views.BaseDragLayer

/**
 * Since Android 14 a launcher can't change how another app opens. If the user has turned off Android's own animation, a
 * card in the color of the app covers the home screen instead, and the app opens when it's almost done.
 */
class OwnOpening(private val home: HomeActivity) {
    private var cover: Cover? = null

    /**
     * Runs [open], now or after the animation.
     *
     * @return what [open] returns, or a list that runs together with that one.
     */
    fun play(view: View?, intent: Intent?, item: ItemInfo?, open: () -> RunnableList?): RunnableList? {
        clear()
        val effect = findEffect(home)
        // An app that has to be unlocked every time would ask again if it opened later
        if (effect == null || !Utilities.ATLEAST_U || AppLock.isProtected(home, intent, item)) return open()
        val result = RunnableList()
        cover = Cover(home, effect, view, intent?.component ?: item?.targetComponent, item, result, open).apply { show() }
        return result
    }

    /** The app is in front of the home screen now, or the user doesn't want to open it anymore. Returns false if there was nothing to do. */
    fun clear(): Boolean {
        val wasShown = cover?.remove() == true
        cover = null
        return wasShown
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    @SuppressLint("ViewConstructor")
    private class Cover(
        private val home: HomeActivity,
        private val effect: OpeningEffect,
        view: View?,
        private val app: ComponentName?,
        item: ItemInfo?,
        private val result: RunnableList,
        private val open: () -> RunnableList?,
    ) : View(home) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LauncherColors.background(home) }
        private val icon: Drawable? = (item as? ItemInfoWithIcon)?.newIcon(home)
        private val density = resources.displayMetrics.density
        private val start = view?.let(::findPlace)
        private val card = RectF()
        private var progress = 0f
        private var isOpen = false
        private val animator = ValueAnimator.ofFloat(0f, 1f)
        private val fadeOut = Runnable { animate().alpha(0f).setDuration(FADE_OUT).withEndAction { remove() } }

        init {
            // Nothing below it can be tapped
            isClickable = true
        }

        fun show() {
            loadColor()
            // It would stay in front of the card
            home.hideKeyboard()
            home.dragLayer.addView(this, BaseDragLayer.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { ignoreInsets = true })
            animator.apply {
                duration = DURATION
                interpolator = Interpolators.FAST_OUT_SLOW_IN
                addUpdateListener {
                    progress = it.animatedValue as Float
                    alpha = when (effect) {
                        OpeningEffect.ICON -> (progress * 6).coerceAtMost(1f)
                        OpeningEffect.ZOOM -> (progress * 2).coerceAtMost(1f)
                        OpeningEffect.FADE -> progress
                        else -> 1f
                    }
                    invalidate()
                    if ((DURATION - it.currentPlayTime) * ValueAnimator.getDurationScale() <= HEAD_START) openApp()
                }
                doOnEnd { openApp() }
                start()
            }
        }

        private fun openApp() {
            if (isOpen || parent == null) return
            isOpen = true
            val opened = open()
            if (opened == null) {
                result.executeAllAndDestroy()
                remove()
            } else {
                opened.add(result::executeAllAndDestroy)
                // An app that doesn't fill the screen leaves the home screen visible
                postDelayed(fadeOut, UNTIL_HIDDEN)
            }
        }

        fun remove(): Boolean {
            if (parent == null) return false
            removeCallbacks(fadeOut)
            animate().cancel()
            home.dragLayer.removeView(this)
            animator.cancel()
            if (!isOpen) result.executeAllAndDestroy()
            return true
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val p = progress
            var corners = 0f
            var iconSize = ICON_SIZE * density
            card.set(0f, 0f, w, h)
            when (effect) {
                OpeningEffect.ICON -> {
                    val from = start ?: RectF(w / 2, h / 2, w / 2, h / 2)
                    card.set(from.left * (1 - p), from.top * (1 - p), from.right + (w - from.right) * p, from.bottom + (h - from.bottom) * p)
                    corners = from.width() / 2 * (1 - p) + CORNERS * density * p
                    iconSize = from.width() + (iconSize - from.width()) * p
                }
                OpeningEffect.ZOOM -> {
                    val scale = 0.7f + 0.3f * p
                    card.inset(w * (1 - scale) / 2, h * (1 - scale) / 2)
                    corners = CORNERS * density
                    iconSize *= scale
                }
                OpeningEffect.SLIDE_UP -> card.offset(0f, h * (1 - p))
                OpeningEffect.SLIDE_IN -> card.offset(w * (1 - p), 0f)
                OpeningEffect.FADE -> Unit
                OpeningEffect.NONE -> return
            }
            // The phone has round corners itself, so nothing may be left open at the end
            if (p >= 1f) corners = 0f
            canvas.drawRoundRect(card, corners, corners, paint)
            icon?.let {
                val x = card.centerX()
                val y = card.centerY()
                val half = iconSize / 2
                it.setBounds((x - half).toInt(), (y - half).toInt(), (x + half).toInt(), (y + half).toInt())
                it.draw(canvas)
            }
        }

        /** Where the icon is, or null if the [view] is in another window. */
        private fun findPlace(view: View): RectF? {
            if (generateSequence(view.parent) { it.parent }.none { it === home.dragLayer }) return null
            val place = RectF(0f, 0f, view.width.toFloat(), view.height.toFloat())
            (view as? BubbleTextView)?.icon?.bounds?.let {
                place.left = (view.width - it.width()) / 2f
                place.top = view.paddingTop.toFloat()
                place.right = place.left + it.width()
                place.bottom = place.top + it.height()
            }
            val corners = floatArrayOf(place.left, place.top, place.right, place.bottom)
            home.dragLayer.getDescendantCoordRelativeToSelf(view, corners)
            return RectF(corners[0], corners[1], corners[2], corners[3])
        }

        /** The first time, the color can arrive when it would be seen changing. Then it's for the next time. */
        private fun loadColor() {
            val app = app ?: return
            val isNight = resources.configuration.isNightModeActive
            if (isNight != areColorsForNight) colors.clear()
            areColorsForNight = isNight
            colors[app]?.let {
                paint.color = it
                return
            }
            val context = home.applicationContext
            Executors.UI_HELPER_EXECUTOR.execute {
                val color = findColor(context, app) ?: return@execute
                Executors.MAIN_EXECUTOR.execute {
                    colors[app] = color
                    if (progress < LATEST_COLOR) {
                        paint.color = color
                        invalidate()
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "OwnOpening"
        private const val DURATION = 300L

        /** How long before the end the app opens, because that takes a moment too. */
        private const val HEAD_START = 80f
        private const val UNTIL_HIDDEN = 600L
        private const val FADE_OUT = 150L
        private const val ICON_SIZE = 96
        private const val CORNERS = 28
        private const val LATEST_COLOR = 0.3f

        private val colors = mutableMapOf<ComponentName, Int>()
        private var areColorsForNight = false

        /** Null if the app should just open. */
        private fun findEffect(context: Context): OpeningEffect? {
            val s = UltimateSettings.get(context)
            val effect = s.openingEffect.value
            return effect.takeIf { s.ownOpening.value && it != OpeningEffect.NONE && !LessMotion.isOn(context) && isAndroidsOff(context) && ValueAnimator.areAnimatorsEnabled() }
        }

        /** Whether the user has turned off Android's animation between apps. */
        fun isAndroidsOff(context: Context) = Settings.Global.getFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f

        /** The color that Android shows while the app starts. */
        private fun findColor(context: Context, app: ComponentName): Int? = try {
            val info = context.packageManager.getActivityInfo(app, 0)
            val theme = context.createPackageContext(app.packageName, 0).apply { setTheme(info.themeResource) }.theme
            theme.findColor(android.R.attr.windowSplashScreenBackground) ?: theme.findColor(android.R.attr.windowBackground) ?: theme.findColor(android.R.attr.colorBackground)
        } catch (e: Exception) {
            // The app can be in another profile, or its theme can be broken
            Log.d(TAG, "No color for $app", e)
            null
        }

        /** Backgrounds are often more than a color, for example with the icon in the middle, so this looks at a corner. */
        private fun Resources.Theme.findColor(attribute: Int): Int? {
            val values = obtainStyledAttributes(intArrayOf(attribute))
            val background = try {
                values.getDrawable(0) ?: return null
            } finally {
                values.recycle()
            }
            val metrics = resources.displayMetrics
            val corner = createBitmap(1, 1)
            background.setBounds(0, 0, metrics.widthPixels, metrics.heightPixels)
            background.draw(Canvas(corner))
            val color = corner[0, 0]
            // An app without a background is see-through
            return color.takeIf { Color.alpha(it) == 0xFF }
        }
    }
}
