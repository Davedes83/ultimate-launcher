package app.ultimatelauncher.icons

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.UserHandle
import com.android.launcher3.icons.IconProvider.IconChangeListener
import com.android.launcher3.pm.UserCache
import com.android.launcher3.util.SafeCloseable

/** Makes icons again that show the date or time, and all of them after the icon pack was updated. */
internal class IconUpdates(
    private val context: Context,
    handler: Handler,
    private val provider: AppIconProvider,
    private val listener: IconChangeListener,
) : BroadcastReceiver(),
    SafeCloseable {

    /** Looking for these clocks takes a while, and the time changes each minute. */
    private var flatClocks: Map<UserHandle, Set<String>> = emptyMap()
    private var flatClocksOf: String? = null

    /** The day that calendars show. */
    private var day = CalendarIcons.today

    init {
        val time = IntentFilter().apply {
            listOf(Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED).forEach(::addAction)
        }
        val packages = IntentFilter().apply {
            listOf(Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_CHANGED, Intent.ACTION_PACKAGE_REMOVED).forEach(::addAction)
            addDataScheme("package")
        }
        context.registerReceiver(this, time, null, handler)
        context.registerReceiver(this, packages, null, handler)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_TIME_TICK -> {
                updateClocks()
                // Android doesn't always tell that a new day started, for example after the clock was changed
                if (day != CalendarIcons.today) updateCalendars()
            }

            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED -> {
                updateClocks()
                updateCalendars()
            }

            else -> {
                // During an update the app is gone for a moment, and all icons would change twice
                if (intent.action == Intent.ACTION_PACKAGE_REMOVED && intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
                flatClocksOf = null
                intent.data?.schemeSpecificPart?.let(provider::onPackageChanged)
            }
        }
    }

    private val users get() = UserCache.INSTANCE.get(context).userProfiles

    private fun updateClocks() {
        val pack = provider.getPackState() ?: return
        if (flatClocksOf != pack) {
            flatClocks = users.associateWith(provider::getFlatClocks)
            flatClocksOf = pack
        }
        flatClocks.forEach { (user, apps) -> apps.forEach { listener.onAppIconChanged(it, user) } }
    }

    private fun updateCalendars() {
        day = CalendarIcons.today
        val apps = provider.getCalendarApps()
        users.forEach { user -> apps.filter { provider.isInstalled(it, user) }.forEach { listener.onAppIconChanged(it, user) } }
    }

    override fun close() = context.unregisterReceiver(this)
}
