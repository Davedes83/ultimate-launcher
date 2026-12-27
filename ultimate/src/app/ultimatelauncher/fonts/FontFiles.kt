package app.ultimatelauncher.fonts

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.FontVariationAxis
import android.net.Uri
import android.os.CancellationSignal
import android.provider.FontRequest
import android.provider.FontsContract
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.annotation.WorkerThread
import com.android.launcher3.R
import com.android.launcher3.Utilities
import java.io.File
import java.io.IOException

/** Makes a [Typeface] of a [LauncherFont]. */
internal class FontFiles(private val context: Context) {
    private val ownFolder = File(context.filesDir, "customFonts")

    /** Google fonts that are in use, so that they're there right after the start, and without the internet. */
    private val googleFolder = File(context.filesDir, "googleFonts")

    /** Returns null if the font isn't on the phone. */
    fun load(font: LauncherFont): Typeface? = try {
        when (font) {
            is FlexFont -> loadFlex(font)
            is PhoneFont -> Typeface.create(font.family, Typeface.NORMAL).with(font)
            is GoogleFont -> loadSaved(font)
            is OwnFont -> Typeface.Builder(getOwnFile(font.fileName)).build()?.with(font)
        }
    } catch (e: IOException) {
        Log.w(TAG, "Can't load $font", e)
        null
    } catch (e: RuntimeException) {
        Log.w(TAG, "Can't load $font", e)
        null
    }

    private fun Typeface.with(font: LauncherFont): Typeface = when {
        font.weight == LauncherFont.REGULAR && !font.isItalic -> this
        Utilities.ATLEAST_P -> Typeface.create(this, font.weight, font.isItalic)
        else -> Typeface.create(this, (if (font.weight >= 600) Typeface.BOLD else 0) or (if (font.isItalic) Typeface.ITALIC else 0))
    }

    // Our own font

    /** Android can only change the shape of a font in a file, and not of the compressed one in the app. */
    private fun loadFlex(font: FlexFont): Typeface? {
        val file = File(context.cacheDir, "font_flex_${context.resources.getResourceEntryName(R.font.googlesansflex_variable)}.ttf")
        synchronized(FLEX_LOCK) {
            if (file.length() == 0L) {
                val part = File(file.path + ".part")
                context.resources.openRawResource(R.font.googlesansflex_variable).use { input -> part.outputStream().use(input::copyTo) }
                part.renameTo(file)
            }
        }
        return Typeface.Builder(file).setFontVariationSettings(font.axes.entries.joinToString { (axis, value) -> "'$axis' $value" }).build()
    }

    // Fonts of the user

    private fun getOwnFile(name: String) = File(ownFolder, Uri.encode(name))

    /** The last one that was added is the first. */
    @WorkerThread
    fun listOwn(): List<OwnFont> = ownFolder.listFiles().orEmpty().sortedByDescending(File::lastModified).map { OwnFont(Uri.decode(it.name)) }

    /** Returns null if it isn't a font. */
    @WorkerThread
    fun addOwn(uri: Uri): OwnFont? = try {
        val name = readName(uri)
        val part = File(context.cacheDir, "new_font")
        context.contentResolver.openInputStream(uri)?.use { input -> part.outputStream().use(input::copyTo) }
        val isFont = Typeface.Builder(part).build().let { it != null && it != Typeface.DEFAULT }
        ownFolder.mkdirs()
        if (isFont && part.renameTo(getOwnFile(name))) {
            getOwnFile(name).setLastModified(System.currentTimeMillis())
            OwnFont(name)
        } else {
            part.delete()
            null
        }
    } catch (e: IOException) {
        Log.w(TAG, "Can't add $uri", e)
        null
    } catch (e: RuntimeException) {
        Log.w(TAG, "Can't add $uri", e)
        null
    }

    private fun readName(uri: Uri): String = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
        ?: uri.lastPathSegment?.substringAfterLast('/')
        ?: "font"

    fun deleteOwn(font: OwnFont) {
        getOwnFile(font.fileName).delete()
    }

    // Google fonts

    private fun getSavedFile(font: GoogleFont) = File(googleFolder, Uri.encode("${font.family} ${font.variant}"))

    private fun loadSaved(font: GoogleFont): Typeface? {
        val file = getSavedFile(font)
        val details = File(file.path + DETAILS)
        if (!file.exists() || !details.exists()) return null
        val (index, axes) = details.readText().split('\n', limit = 2)
        return Typeface.Builder(file).setTtcIndex(index.toInt()).setFontVariationSettings(axes.ifEmpty { null }).build()
    }

    /** Asks the Play services for the font, which can download it. */
    @WorkerThread
    fun download(font: GoogleFont): Array<FontsContract.FontInfo>? {
        // The Play services want the name as it is, also with spaces
        val query = "name=${font.family}&weight=${font.weight}&italic=${if (font.isItalic) 1 else 0}&besteffort=true"
        val request = FontRequest("com.google.android.gms.fonts", "com.google.android.gms", query, readCertificates())
        val result = FontsContract.fetchFonts(context, CancellationSignal(), request)
        return result.fonts.takeIf { fonts ->
            result.statusCode == FontsContract.FontFamilyResult.STATUS_OK && fonts.isNotEmpty() && fonts.all { it.resultCode == FontsContract.Columns.RESULT_CODE_OK }
        }
    }

    @WorkerThread
    fun build(fonts: Array<FontsContract.FontInfo>): Typeface? = FontsContract.buildTypeface(context, CancellationSignal(), fonts)

    fun isSaved(font: GoogleFont) = getSavedFile(font).exists()

    @WorkerThread
    fun deleteOthers(fonts: Set<GoogleFont>) {
        val names = fonts.map { getSavedFile(it).name }
        googleFolder.listFiles().orEmpty().filter { it.name.removeSuffix(DETAILS) !in names }.forEach(File::delete)
    }

    @WorkerThread
    fun save(font: GoogleFont, download: FontsContract.FontInfo) {
        try {
            googleFolder.mkdirs()
            val file = getSavedFile(font)
            val part = File(file.path + ".part")
            context.contentResolver.openInputStream(download.uri)?.use { input -> part.outputStream().use(input::copyTo) } ?: return
            File(file.path + DETAILS).writeText("${download.ttcIndex}\n${download.axes?.let(FontVariationAxis::toFontVariationSettings).orEmpty()}")
            part.renameTo(file)
        } catch (e: IOException) {
            Log.w(TAG, "Can't save $font", e)
        }
    }

    /** These make sure that no other app pretends to be the Play services. */
    @SuppressLint("Recycle")
    private fun readCertificates(): List<List<ByteArray>> {
        val sets = context.resources.obtainTypedArray(R.array.com_google_android_gms_fonts_certs)
        return try {
            List(sets.length()) { i -> context.resources.getStringArray(sets.getResourceId(i, 0)).map { Base64.decode(it, Base64.DEFAULT) } }
        } finally {
            sets.recycle()
        }
    }

    private companion object {
        const val TAG = "FontFiles"
        const val DETAILS = ".details"
        val FLEX_LOCK = Any()
    }
}
