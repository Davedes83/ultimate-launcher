package app.ultimatelauncher.search

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_AUDIO
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VIDEO
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import com.android.launcher3.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Which files the user lets the launcher see. Since Android 13 there's one permission for each kind, and one for everything. */
data class FileAccess(val everything: Boolean, val pictures: Pictures, val sound: Boolean) {
    enum class Pictures { NONE, CHOSEN, ALL }

    val isAny get() = everything || sound || pictures != Pictures.NONE

    companion object {
        /** Google Play only lets file managers ask for everything. */
        val canAskForEverything = BuildConfig.FLAVOR_channel != "play"

        private var known: MutableStateFlow<FileAccess>? = null

        /** What was allowed when it was last [checked][check]. */
        fun of(context: Context): StateFlow<FileAccess> = open(context).asStateFlow()

        private fun open(context: Context) = known ?: MutableStateFlow(read(context)).also { known = it }

        /** Has to be called when the user could have changed something. */
        fun check(context: Context) {
            open(context).value = read(context)
        }

        private fun read(context: Context): FileAccess {
            fun has(permission: String) = ContextCompat.checkSelfPermission(context, permission) == PERMISSION_GRANTED
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                val isAllowed = has(READ_EXTERNAL_STORAGE)
                return FileAccess(isAllowed, if (isAllowed) Pictures.ALL else Pictures.NONE, isAllowed)
            }
            if (canAskForEverything && Environment.isExternalStorageManager()) return FileAccess(true, Pictures.ALL, true)
            val pictures = when {
                has(READ_MEDIA_IMAGES) && has(READ_MEDIA_VIDEO) -> Pictures.ALL
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && has(READ_MEDIA_VISUAL_USER_SELECTED) -> Pictures.CHOSEN
                else -> Pictures.NONE
            }
            return FileAccess(false, pictures, has(READ_MEDIA_AUDIO))
        }
    }
}
