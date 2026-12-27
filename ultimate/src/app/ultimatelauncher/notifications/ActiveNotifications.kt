package app.ultimatelauncher.notifications

import android.service.notification.StatusBarNotification
import android.util.Log
import com.android.launcher3.notification.NotificationListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The notifications that are on the phone now, as long as the user lets the launcher see them. */
object ActiveNotifications {
    private val scope = CoroutineScope(Dispatchers.IO)

    val list: StateFlow<List<StatusBarNotification>>
        field = MutableStateFlow(emptyList())

    /** A new one, or an old one that has changed. */
    @JvmStatic
    fun put(notification: StatusBarNotification) = list.update { now -> now.filter { it.key != notification.key } + notification }

    @JvmStatic
    fun remove(notification: StatusBarNotification) = list.update { now -> now.filter { it.key != notification.key } }

    @JvmStatic
    fun reload() {
        scope.launch {
            list.value = try {
                NotificationListener.getInstanceIfConnected()?.activeNotifications.orEmpty().toList()
            } catch (e: RuntimeException) {
                // Android itself sometimes fails with an old notification
                Log.w("ActiveNotifications", "No notifications", e)
                emptyList()
            }
        }
    }
}
