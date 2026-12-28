package app.ultimatelauncher

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Lets another app read a file that the user shares with it. */
class LauncherFileProvider : FileProvider() {
    companion object {
        fun getAddress(context: Context, file: File): Uri = getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
