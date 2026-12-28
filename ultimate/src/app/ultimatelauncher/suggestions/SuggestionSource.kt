package app.ultimatelauncher.suggestions

import android.Manifest
import android.app.prediction.AppPredictionManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import com.android.launcher3.R
import com.android.launcher3.Utilities

/** Who chooses the suggested apps. The [id] is in the settings and in old backups. */
enum class SuggestionSource(val id: String, @StringRes val label: Int) {
    SYSTEM("system", R.string.prediction_mode_system) {
        /** Only for launchers that came with the phone, or got this permission with a computer. */
        override fun isAvailable(context: Context) = Utilities.ATLEAST_Q &&
            context.getSystemService(AppPredictionManager::class.java) != null &&
            context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
    },
    OWN("lawnchair", R.string.suggestion_source_own),
    OFF("none", R.string.prediction_mode_none),
    ;

    open fun isAvailable(context: Context) = true

    companion object {
        fun parse(id: String): SuggestionSource = entries.firstOrNull { it.id == id } ?: OWN
    }
}
