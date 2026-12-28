package app.ultimatelauncher.apps

import android.annotation.SuppressLint
import android.content.Context
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.widget.Toast
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.pm.UserCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The apps of the work profile. Android only lets the home screen pause them, and only while it's open. */
class WorkApps private constructor(private val context: Context) {
    private val manager = context.getSystemService(UserManager::class.java)
    private val users get() = UserCache.INSTANCE.get(context)

    /** The one who has the work apps, or null if there is no work profile. */
    private val user: UserHandle? get() = users.userProfiles.firstOrNull(::isWork)

    /** Whether there are work apps that can be paused. */
    val exist get() = Utilities.ATLEAST_P && user != null

    fun isWork(user: UserHandle) = users.getUserInfo(user).isWork

    suspend fun toggle() {
        val user = user
        if (user == null) {
            Toast.makeText(context, R.string.work_apps_none, Toast.LENGTH_SHORT).show()
            return
        }
        val pause = !manager.isQuietModeEnabled(user)
        if (!setPaused(user, pause)) return
        // Android asks for a password first if the work profile has its own one
        if (pause) Toast.makeText(context, R.string.work_apps_paused_title, Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("NewApi")
    private suspend fun setPaused(user: UserHandle, isPaused: Boolean) = withContext(Dispatchers.IO) {
        try {
            Utilities.ATLEAST_P && manager.requestQuietModeEnabled(isPaused, user)
        } catch (e: SecurityException) {
            // Another home screen is in use
            Log.w("WorkApps", "Can't pause the work apps", e)
            false
        }
    }

    /**
     * Pauses the work apps if the mode in use wants that, and brings them back afterwards. This happens once for each
     * mode, so the user can still turn them on in between. Those that the user has paused stay paused.
     */
    suspend fun followMode() {
        val settings = UltimateSettings.get(context)
        val mode = LayoutModes.getInstance(context).state.value.current
        val done = settings.workPausedBy.value
        val wanted = if (mode?.pausesWork == true) mode.id else 0
        if (wanted == done) return
        val user = user ?: return
        val arePaused = manager.isQuietModeEnabled(user)
        if (wanted != 0) {
            if (!arePaused && !setPaused(user, true)) return
            if (done == 0) settings.workComesBack.set(!arePaused)
        } else if (settings.workComesBack.value) {
            if (arePaused) setPaused(user, false)
            settings.workComesBack.reset()
        }
        settings.workPausedBy.set(wanted)
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: WorkApps? = null

        @JvmStatic
        fun getInstance(context: Context) = instance ?: synchronized(this) {
            instance ?: WorkApps(context.applicationContext).also { instance = it }
        }
    }
}
