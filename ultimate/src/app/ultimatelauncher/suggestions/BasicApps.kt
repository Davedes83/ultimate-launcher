package app.ultimatelauncher.suggestions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.MediaStore
import androidx.annotation.WorkerThread
import androidx.core.net.toUri
import app.ultimatelauncher.apps.MainApps
import com.android.launcher3.model.data.AppInfo

/** What almost everyone needs, for a phone that is new to the launcher. */
internal object BasicApps {

    @WorkerThread
    fun find(context: Context, apps: List<AppInfo>): List<String> {
        val main = MainApps(context, apps)
        return INTENTS.mapNotNull { context.packageManager.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }
            .mapNotNull { main.find(it)?.toComponentKey()?.toString() }
    }

    private val INTENTS = listOf(
        Intent(Intent.ACTION_DIAL),
        Intent(Intent.ACTION_SENDTO, "smsto:".toUri()),
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        Intent(Intent.ACTION_VIEW, "https://example.com".toUri()).addCategory(Intent.CATEGORY_BROWSABLE),
        Intent(Intent.ACTION_VIEW, "geo:0,0".toUri()),
        Intent(AlarmClock.ACTION_SHOW_ALARMS),
        Intent(Intent.ACTION_SENDTO, "mailto:".toUri()),
    )
}
