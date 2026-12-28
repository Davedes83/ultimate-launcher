package app.ultimatelauncher.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.annotation.WorkerThread
import com.android.launcher3.Utilities
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/** Reads a [picture] that the user has chosen. It can be larger than this size, but not much smaller unless it always was. */
@WorkerThread
@Throws(IOException::class)
fun decodePicture(context: Context, picture: Uri, width: Int, height: Int): Bitmap? {
    if (!Utilities.ATLEAST_P) {
        return context.contentResolver.openInputStream(picture)?.use { BitmapFactory.decodeStream(it) }
    }
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, picture)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetSampleSize(max(1, min(info.size.width / width, info.size.height / height)))
    }
}
