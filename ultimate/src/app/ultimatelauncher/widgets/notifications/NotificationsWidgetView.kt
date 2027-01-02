package app.ultimatelauncher.widgets.notifications

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.text.format.DateUtils
import android.util.AttributeSet
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isInvisible
import androidx.core.view.updateLayoutParams
import app.lawnchair.widget.notifications.NotificationsWidgetProvider
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.colors.LauncherDrawables
import app.ultimatelauncher.glass.applyWidgetGlass
import app.ultimatelauncher.notifications.ActiveNotifications
import app.ultimatelauncher.settings.pages.NotificationAccess
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.notification.NotificationListener
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lists the newest notifications, as many as fit. A tap opens one. */
class NotificationsWidgetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private class Item(val sbn: StatusBarNotification, val title: CharSequence, val text: CharSequence, val icon: Drawable?)

    private var scope: CoroutineScope? = null
    private var items: List<Item> = emptyList()

    /** The icons of apps, by package and user. They're loaded again each time that the user comes back. */
    private val icons = ConcurrentHashMap<Pair<String, UserHandle>, Drawable>()

    /** Notifications can change many times a minute, so this only listens while someone can see it. */
    private fun startListening() {
        if (scope != null) return
        icons.clear()
        scope = MainScope().also {
            it.launch {
                ActiveNotifications.list.collect { notifications ->
                    items = withContext(Dispatchers.Default) { loadItems(notifications) }
                    showItems()
                }
            }
        }
    }

    private fun stopListening() {
        scope?.cancel()
        scope = null
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopListening()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        // The times changed, and the user may be back from allowing access
        if (visibility == VISIBLE && isAttachedToWindow) {
            showItems()
            startListening()
        } else {
            stopListening()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (h != oldh) post(::showItems)
    }

    private fun loadItems(notifications: List<StatusBarNotification>): List<Item> = notifications
        .filter { it.isClearable && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
        .sortedByDescending { it.postTime }
        .take(MAX_ITEMS)
        .mapNotNull { sbn ->
            val extras = sbn.notification.extras
            val text = extras.getCharSequence(Notification.EXTRA_TEXT) ?: ""
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)
            if (title.isNullOrBlank() && text.isBlank()) return@mapNotNull null
            Item(sbn, title?.takeIf { it.isNotBlank() } ?: findAppName(sbn), text, loadIcon(sbn))
        }

    private fun findAppName(sbn: StatusBarNotification): CharSequence = with(context.packageManager) {
        runCatching { getApplicationLabel(getApplicationInfo(sbn.packageName, 0)) }.getOrDefault(sbn.packageName)
    }

    private fun loadIcon(sbn: StatusBarNotification): Drawable? = icons[sbn.packageName to sbn.user] ?: try {
        val packageManager = context.packageManager
        val icon = packageManager.getApplicationIcon(sbn.packageName)
        // Android's own notifications can be for all users. Asking for the badge of that "user" isn't allowed
        val isProfile = sbn.user in context.getSystemService(UserManager::class.java).userProfiles
        (if (isProfile) packageManager.getUserBadgedIcon(icon, sbn.user) else icon).also { icons[sbn.packageName to sbn.user] = it }
    } catch (_: PackageManager.NameNotFoundException) {
        // Apps in a work profile only
        sbn.notification.smallIcon?.loadDrawable(context)
    }

    private fun showItems() {
        if (height == 0) return
        removeAllViews()
        when {
            !NotificationAccess.isAllowed(context) ->
                addMessage(R.string.notifications_widget_no_access) { openAccessSettings() }

            items.isEmpty() -> addMessage(R.string.notifications_widget_empty, null)

            else -> items.take(maxRows).forEach(::addRow)
        }
        // A bit lower, if that makes room for one more or if the widget itself is lower
        val rowHeight = (height / childCount).coerceAtMost(usualRowHeight)
        children.forEach { it.updateLayoutParams<LayoutParams> { height = rowHeight - bottomMargin } }
    }

    private val usualRowHeight get() = resources.getDimensionPixelSize(R.dimen.notifications_widget_row_height)

    /** With large text, two lines need more room. */
    private val maxRows: Int get() {
        val lowest = resources.getDimensionPixelSize(R.dimen.notifications_widget_lowest_row) * resources.configuration.fontScale.coerceAtLeast(1f)
        return (height / lowest.coerceAtMost(usualRowHeight.toFloat())).toInt().coerceAtLeast(1)
    }

    private fun createRow() = LayoutInflater.from(context).inflate(R.layout.notifications_widget_row, this, false).apply {
        background = LauncherDrawables.ownWidget(context, R.drawable.notifications_widget_row)
        val secondary = LauncherColors.secondaryText(context)
        findViewById<TextView>(R.id.notification_title).setTextColor(LauncherColors.text(context))
        findViewById<TextView>(R.id.notification_text).setTextColor(secondary)
        findViewById<TextView>(R.id.notification_time).setTextColor(secondary)
        findViewById<ImageView>(R.id.notification_dismiss).imageTintList = ColorStateList.valueOf(secondary)
        applyWidgetGlass(NotificationsWidgetProvider.componentName, resources.getDimension(R.dimen.notifications_widget_row_radius))
    }

    private fun addMessage(text: Int, onClick: (() -> Unit)?) {
        val row = createRow()
        val title = row.findViewById<TextView>(R.id.notification_title)
        title.setText(text)
        row.findViewById<ImageView>(R.id.notification_icon).apply {
            setImageResource(R.drawable.ic_notifications)
            imageTintList = title.textColors
        }
        row.findViewById<View>(R.id.notification_text).visibility = GONE
        row.findViewById<View>(R.id.notification_dismiss).isInvisible = true
        if (onClick != null) row.setOnClickListener { onClick() }
        addView(row)
    }

    private fun addRow(item: Item) {
        val row = createRow()
        row.findViewById<ImageView>(R.id.notification_icon).setImageDrawable(item.icon)
        row.findViewById<TextView>(R.id.notification_title).text = item.title
        row.findViewById<TextView>(R.id.notification_text).apply {
            text = item.text
            if (item.text.isBlank()) visibility = GONE
        }
        row.findViewById<TextView>(R.id.notification_time).text =
            DateUtils.getRelativeTimeSpanString(item.sbn.postTime, System.currentTimeMillis(), 0, DateUtils.FORMAT_ABBREV_ALL)
        row.findViewById<View>(R.id.notification_dismiss).setOnClickListener { dismiss(item.sbn) }
        row.setOnClickListener { open(item.sbn, row) }
        addView(row)
    }

    private fun open(sbn: StatusBarNotification, view: View) {
        val intent = sbn.notification.contentIntent ?: return
        val options = ActivityOptions.makeClipRevealAnimation(view, 0, 0, view.width, view.height)
        if (Utilities.ATLEAST_U) {
            options.pendingIntentBackgroundActivityStartMode = ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }
        try {
            intent.send(context, 0, null, null, null, null, options.toBundle())
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "The notification can't be opened any more", e)
        }
        if (sbn.notification.flags and Notification.FLAG_AUTO_CANCEL != 0) dismiss(sbn)
    }

    private fun dismiss(sbn: StatusBarNotification) {
        NotificationListener.getInstanceIfConnected()?.cancelNotification(sbn.key)
    }

    private fun openAccessSettings() {
        val listener = ComponentName(context, NotificationListener::class.java).flattenToString()
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .putExtra(":settings:fragment_args_key", listener)
            .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", listener) })
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No settings for notification access", e)
        }
    }

    companion object {
        private const val TAG = "NotificationsWidget"
        private const val MAX_ITEMS = 12
    }
}
