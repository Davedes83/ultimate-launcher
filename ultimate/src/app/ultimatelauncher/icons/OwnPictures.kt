package app.ultimatelauncher.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.net.Uri
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/** Icons that the user made from pictures. Each is a file with a small copy of the picture. */
object OwnPictures {
    private const val SIZE = 384

    /**
     * The part of a layer of an icon that is outside of the icon, on each side. It's a little less than that, or
     * there would be a white line along dark pictures when their size is rounded down.
     */
    private val HIDDEN_PART = AdaptiveIconDrawable.getExtraInsetFraction() / (1 + 2 * AdaptiveIconDrawable.getExtraInsetFraction()) - .01f

    private fun getFolder(context: Context) = File(context.filesDir, "icons")

    /** Copies a picture. Null if it can't be read. */
    fun add(context: Context, picture: Uri): PackIcon? {
        val source = try {
            read(context, picture)
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        } ?: return null

        // A photo fills the icon. A picture with a shape of its own must not lose a part of it.
        val sizes = listOf(source.width, source.height).map { it.toFloat() }
        val scale = SIZE / if (source.hasSeeThroughEdge()) sizes.reduce(::max) else sizes.reduce(::min)
        val (width, height) = sizes.map { it * scale }
        val icon = createBitmap(SIZE, SIZE)
        val left = (SIZE - width) / 2
        val top = (SIZE - height) / 2
        Canvas(icon).drawBitmap(source, null, RectF(left, top, left + width, top + height), Paint(Paint.FILTER_BITMAP_FLAG))

        val folder = getFolder(context).apply { mkdirs() }
        val name = "${System.currentTimeMillis()}.png"
        File(folder, name).outputStream().use { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return PackIcon(PackIcon.PICTURES, name)
    }

    private fun read(context: Context, picture: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, picture)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(max(1, min(info.size.width, info.size.height) / SIZE))
            }
        }
        return context.contentResolver.openInputStream(picture)?.use(BitmapFactory::decodeStream)
    }

    fun load(context: Context, name: String): Drawable? {
        val bitmap = BitmapFactory.decodeFile(File(getFolder(context), name).path) ?: return null
        val picture = BitmapDrawable(context.resources, bitmap)
        if (bitmap.hasSeeThroughEdge()) return FlatIcon(picture, keepsShape = true)
        return ShapedIcon(ColorDrawable(Color.WHITE), InsetDrawable(picture, HIDDEN_PART))
    }

    private fun Bitmap.hasSeeThroughEdge(): Boolean {
        if (!hasAlpha()) return false
        val x = listOf(0, width / 2, width - 1)
        val y = listOf(0, height / 2, height - 1)
        return x.any { column -> y.any { row -> (column != width / 2 || row != height / 2) && Color.alpha(this[column, row]) < 128 } }
    }

    fun deleteUnused(context: Context, used: Collection<PackIcon>) {
        val names = used.filter { it.pack == PackIcon.PICTURES }.map { it.name }
        getFolder(context).listFiles()?.filter { it.name !in names }?.forEach { it.delete() }
    }
}
