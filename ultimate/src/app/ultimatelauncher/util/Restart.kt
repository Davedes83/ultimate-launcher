package app.ultimatelauncher.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlin.system.exitProcess

/** Ends the launcher and starts it again, for changes that can't be made while it runs. */
object Restart {
    /** Set if the launcher starts itself again, so that this doesn't count as pressing Home. */
    const val IS_RESTART = "is_restart"
    private const val DELAY = 100L

    fun start(context: Context): Nothing {
        // It mustn't be the way that app icons open it: some phones with Android 8 to 10 stop a home screen that is opened like that
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(IS_RESTART, true)
        context.startActivity(home)
        // Android opens it in a moment, when the old launcher is gone
        val again = PendingIntent.getActivity(context, 0, home, PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, System.currentTimeMillis() + DELAY, again)
        exitProcess(0)
    }
}
