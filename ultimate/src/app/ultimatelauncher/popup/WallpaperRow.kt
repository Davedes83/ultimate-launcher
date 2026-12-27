package app.ultimatelauncher.popup

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.util.AttributeSet
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.wallpaper.RecentWallpapers
import com.android.launcher3.R
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The last wallpapers at the top of the menu of the home screen. A tap shows one of them again. */
class WallpaperRow(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {
    private val density = resources.displayMetrics.density
    private var scope: CoroutineScope? = null
    private val accent = LauncherColors.accent(context)
    private var isBusy = false

    private inner class Picture(val file: File, position: Int) : FrameLayout(context) {
        val image = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(PLACEHOLDER)
        }
        private val mark = ImageView(context).apply {
            setImageResource(R.drawable.ic_tick)
            setColorFilter(if (ColorUtils.calculateLuminance(accent) > 0.4) Color.BLACK else Color.WHITE)
            setBackgroundResource(R.drawable.wallpaper_mark)
            background.setTint(accent)
            setPadding(5.px, 5.px, 5.px, 5.px)
        }

        init {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, CORNERS * density)
            }
            clipToOutline = true
            addView(image, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            addView(mark, LayoutParams(MARK.px, MARK.px, Gravity.CENTER))
            contentDescription = resources.getString(R.string.recent_wallpaper, position + 1)
            isClickable = true
            isFocusable = true
            setOnClickListener { use(this) }
        }

        fun setCurrent(isCurrent: Boolean) {
            mark.isVisible = isCurrent
            isSelected = isCurrent
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val scope = MainScope().also { scope = it }
        scope.launch {
            val app = context.applicationContext
            val files = withContext(Dispatchers.IO) {
                RecentWallpapers.update(app)
                RecentWallpapers.load(app)
            }
            show(files, RecentWallpapers.findCurrent(app))
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope?.cancel()
        scope = null
    }

    private suspend fun show(files: List<File>, current: String?) {
        removeAllViews()
        val pictures = files.mapIndexed { index, file ->
            Picture(file, index).also {
                it.setCurrent(file.name == current)
                addView(it, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { if (index > 0) marginStart = SPACE.px })
            }
        }
        pictures.forEach { picture ->
            val small = withContext(Dispatchers.IO) { RecentWallpapers.loadSmall(picture.file, WIDTH.px) }
            picture.image.alpha = 0f
            picture.image.setImageBitmap(small)
            picture.image.animate().alpha(1f).setDuration(FADE_MS)
        }
    }

    private fun use(picture: Picture) {
        if (isBusy || picture.isSelected) return
        isBusy = true
        scope?.launch {
            val app = context.applicationContext
            val isDone = withContext(Dispatchers.IO) {
                try {
                    RecentWallpapers.use(app, picture.file)
                    true
                } catch (e: IOException) {
                    Log.w(TAG, "Can't set the wallpaper", e)
                    false
                }
            }
            isBusy = false
            if (isDone) {
                repeat(childCount) { index -> (getChildAt(index) as Picture).run { setCurrent(this === picture) } }
            } else {
                Toast.makeText(app, R.string.wallpaper_error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val Int.px get() = (this * density).roundToInt()

    private companion object {
        const val TAG = "WallpaperRow"
        const val CORNERS = 12
        const val SPACE = 8
        const val MARK = 26

        /** About as wide as one of them is at most. */
        const val WIDTH = 110
        const val FADE_MS = 150L
        const val PLACEHOLDER = 0x22808080
    }
}
