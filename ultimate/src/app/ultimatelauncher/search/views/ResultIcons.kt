package app.ultimatelauncher.search.views

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.LruCache
import android.util.Size
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.search.ResultIcon
import com.android.launcher3.R
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

/** Shows the icons of results. Pictures are loaded in the background, and kept for a while. */
class ResultIcons(private val context: Context, private val scope: CoroutineScope) {
    private val resources = context.resources
    private val accent = LauncherColors.accent(context)
    private val pale = ColorUtils.setAlphaComponent(accent, 0x28)
    private val size = resources.getDimensionPixelSize(R.dimen.search_row_icon)
    private val padding = resources.getDimensionPixelSize(R.dimen.search_row_symbol_padding)
    private val loaded = LruCache<ResultIcon, Drawable>(MAX_LOADED)

    /** On a button, symbols have no circle. */
    fun show(view: ImageView, icon: ResultIcon, isButton: Boolean = false) {
        (view.getTag(R.id.icon) as? Job)?.cancel()
        view.setTag(R.id.icon, null)
        when (icon) {
            is ResultIcon.Symbol -> showSymbol(view, icon.id, isButton)

            is ResultIcon.Drawing -> showPicture(view, AppCompatResources.getDrawable(context, icon.id), padding)

            else -> {
                val picture = loaded[icon]
                if (picture != null) {
                    showPicture(view, picture)
                    return
                }
                when (icon) {
                    is ResultIcon.Thumbnail -> showSymbol(view, icon.symbol, isButton)
                    is ResultIcon.Person -> showPicture(view, Letter(icon.name))
                    else -> showPicture(view, null)
                }
                val job = scope.launch {
                    val drawable = load(icon) ?: return@launch
                    loaded.put(icon, drawable)
                    showPicture(view, drawable)
                }
                view.setTag(R.id.icon, job)
            }
        }
    }

    private fun showSymbol(view: ImageView, @DrawableRes symbol: Int, isButton: Boolean) {
        view.setImageResource(symbol)
        view.imageTintList = ColorStateList.valueOf(accent)
        if (isButton) return
        view.setBackgroundResource(R.drawable.search_circle)
        view.backgroundTintList = ColorStateList.valueOf(pale)
        view.setPadding(padding, padding, padding, padding)
    }

    private fun showPicture(view: ImageView, picture: Drawable?, space: Int = 0) {
        view.imageTintList = null
        view.setImageDrawable(picture)
        if (view.id != R.id.icon) return
        view.background = null
        view.setPadding(space, space, space, space)
    }

    private suspend fun load(icon: ResultIcon): Drawable? = try {
        runInterruptible(Dispatchers.IO) {
            when (icon) {
                is ResultIcon.Thumbnail -> loadThumbnail(icon.uri)
                is ResultIcon.Person -> icon.photo?.let(::loadPhoto)
                is ResultIcon.Package -> context.packageManager.getApplicationIcon(icon.packageName)
                is ResultIcon.Other -> icon.icon.loadDrawable(context)
                is ResultIcon.Symbol, is ResultIcon.Drawing -> null
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // The file or the app can be gone, or it isn't a picture
        Log.w(TAG, "No picture: ${e.message}")
        null
    }

    private fun loadThumbnail(uri: Uri): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val picture = context.contentResolver.loadThumbnail(uri, Size(size, size), null)
        // Cut to a square, so it isn't stretched
        val side = minOf(picture.width, picture.height)
        val square = Bitmap.createBitmap(picture, (picture.width - side) / 2, (picture.height - side) / 2, side, side)
        return RoundedBitmapDrawableFactory.create(resources, square).apply { cornerRadius = side * THUMBNAIL_CORNER }
    }

    private fun loadPhoto(uri: Uri): Drawable? {
        val photo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ -> decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
        } else {
            context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream) ?: return null
        }
        return RoundedBitmapDrawableFactory.create(resources, photo).apply { isCircular = true }
    }

    /** The first letter of a name in a circle. */
    private inner class Letter(name: String) : Drawable() {
        private val letter = name.trim().firstOrNull { it.isLetterOrDigit() }?.toString()?.uppercase(Locale.getDefault()) ?: "?"
        private val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pale }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textAlign = Paint.Align.CENTER
        }

        override fun draw(canvas: Canvas) {
            val x = bounds.exactCenterX()
            val y = bounds.exactCenterY()
            canvas.drawCircle(x, y, bounds.width() / 2f, circle)
            text.textSize = bounds.width() * LETTER_SIZE
            canvas.drawText(letter, x, y - (text.ascent() + text.descent()) / 2, text)
        }

        override fun getIntrinsicWidth() = size

        override fun getIntrinsicHeight() = size

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(filter: ColorFilter?) = Unit

        @Deprecated("Android doesn't use it any more")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private companion object {
        const val TAG = "ResultIcons"
        const val MAX_LOADED = 60
        const val THUMBNAIL_CORNER = 0.22f
        const val LETTER_SIZE = 0.45f
    }
}
