package app.ultimatelauncher.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A backup that was opened, with what the user wants to know before it's restored. */
class Backup private constructor(
    val source: Uri,
    val info: BackupInfo,
    /** The first page without the wallpaper. */
    val picture: Bitmap?,
    val wallpaper: Bitmap?,
    val hasVideo: Boolean,
    val layout: LayoutSummary?,
    /** It's from another launcher, which only has a home screen for this one. */
    val isFromOther: Boolean = false,
    /** The name of that launcher, if it's known. */
    val launcher: String? = null,
) {
    companion object {
        private const val TEMPORARY = "backup_"

        /** Another backup may still be in use. */
        private const val MAX_AGE_OF_LEFTOVERS = 60 * 60_000L

        /** Throws an [IOException] if this isn't a backup. */
        suspend fun open(context: Context, source: Uri): Backup = withContext(Dispatchers.IO) {
            var info: BackupInfo? = null
            var picture: Bitmap? = null
            var wallpaper: Bitmap? = null
            var hasVideo = false
            withTemporaryFolder(context) { folder ->
                read(context, source) { name, input ->
                    when (name) {
                        BackupFiles.INFO -> info = BackupInfo.read(input)
                        BackupFiles.OLD_INFO -> info = BackupInfo.readOld(input)
                        BackupFiles.PICTURE, BackupFiles.OLD_PICTURE -> picture = BitmapFactory.decodeStream(input)
                        BackupFiles.WALLPAPER, BackupFiles.OLD_WALLPAPER -> wallpaper = decodeForScreen(context, input.readBytes())
                        BackupFiles.VIDEO -> hasVideo = true
                        BackupFiles.LAYOUT -> File(folder, name).outputStream().use(input::copyTo)
                    }
                }
                val layout = File(folder, BackupFiles.LAYOUT)
                val other = if (info == null) OtherLayout(context, source, File(folder, "other").apply { mkdirs() }) else null
                if (other != null) {
                    layout.delete()
                    other.write(layout)
                }
                Backup(
                    source,
                    info ?: BackupInfo(parts = setOf(BackupPart.HOME), grid = other?.grid),
                    picture,
                    wallpaper,
                    hasVideo,
                    if (layout.exists()) LayoutPreparer(context, keepsMissingApps = true).summarize(layout) else null,
                    other != null,
                    other?.launcher,
                )
            }
        }

        internal inline fun <T> withTemporaryFolder(context: Context, block: (File) -> T): T {
            deleteLeftovers(context)
            val folder = File(context.cacheDir, "$TEMPORARY${UUID.randomUUID()}").apply { mkdirs() }
            try {
                return block(folder)
            } finally {
                folder.deleteRecursively()
            }
        }

        /** The launcher stops right after it has restored a backup, and Android can stop it at any time. */
        private fun deleteLeftovers(context: Context) {
            val oldest = System.currentTimeMillis() - MAX_AGE_OF_LEFTOVERS
            context.cacheDir.listFiles().orEmpty().filter { it.name.startsWith(TEMPORARY) && it.lastModified() < oldest }.forEach { it.deleteRecursively() }
        }

        /** Goes through the files in a backup. The stream must not be closed. */
        internal inline fun read(context: Context, source: Uri, onFile: (name: String, input: InputStream) -> Unit) {
            val input = context.contentResolver.openInputStream(source) ?: throw IOException("Can't read $source")
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    onFile(entry.name, zip)
                }
            }
        }

        /** The picture can be much larger than the screen. */
        private fun decodeForScreen(context: Context, bytes: ByteArray): Bitmap? {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            val screen = context.resources.displayMetrics
            options.inJustDecodeBounds = false
            options.inSampleSize = Integer.highestOneBit((minOf(options.outWidth / screen.widthPixels, options.outHeight / screen.heightPixels)).coerceAtLeast(1))
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        }
    }
}
