package app.ultimatelauncher.settings.pages

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import app.ultimatelauncher.LauncherFileProvider
import app.ultimatelauncher.themes.OpenThemeActivity
import java.io.File

/** The file has to stay until the other app has read it, so only the one before is deleted. */
internal fun Context.makeFileToShare(name: String): File {
    val folder = File(cacheDir, "shared")
    folder.deleteRecursively()
    folder.mkdirs()
    return File(folder, name)
}

/** Lets the user choose an app that gets the [file]. */
internal fun Context.share(file: File, type: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(type)
        .putExtra(Intent.EXTRA_STREAM, LauncherFileProvider.getAddress(this, file))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The launcher opens themes itself, but it already has this one
    val own = arrayOf(ComponentName(this, OpenThemeActivity::class.java))
    startActivity(Intent.createChooser(send, null).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, own))
}
