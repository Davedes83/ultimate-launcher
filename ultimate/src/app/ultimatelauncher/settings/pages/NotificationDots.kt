package app.ultimatelauncher.settings.pages

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.bundleOf
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.settings.ui.QuestionDialog
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import com.android.launcher3.notification.NotificationListener
import com.android.launcher3.util.SettingsCache
import com.android.launcher3.util.SettingsCache.NOTIFICATION_BADGING_URI
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** The access to notifications that dots on icons need. */
object NotificationAccess {
    /** If the user turned on notification dots in the settings of the phone. */
    fun areDotsOn(context: Context): Flow<Boolean> = callbackFlow {
        val cache = SettingsCache.INSTANCE.get(context)
        val listener = SettingsCache.OnChangeListener { trySend(it) }
        trySend(cache.getValue(NOTIFICATION_BADGING_URI))
        cache.register(NOTIFICATION_BADGING_URI, listener)
        awaitClose { cache.unregister(NOTIFICATION_BADGING_URI, listener) }
    }

    /** If the launcher may see which apps have notifications. */
    fun isAllowed(context: Context): Boolean {
        val allowed = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        val own = ComponentName(context, NotificationListener::class.java)
        return allowed.split(':').any { ComponentName.unflattenFromString(it) == own }
    }
}

@Composable
internal fun areDotsOn(): Boolean {
    val context = LocalContext.current
    return remember { NotificationAccess.areDotsOn(context) }.collectAsStateWithLifecycle(false).value
}

@Composable
internal fun canSeeNotifications(): Boolean {
    val context = LocalContext.current
    var isAllowed by remember { mutableStateOf(NotificationAccess.isAllowed(context)) }
    LifecycleResumeEffect(Unit) {
        isAllowed = NotificationAccess.isAllowed(context)
        onPauseOrDispose { }
    }
    return isAllowed
}

@Composable
internal fun NotificationDotsRow() {
    val context = LocalContext.current
    val areOn = areDotsOn()
    val needsAccess = areOn && !canSeeNotifications()
    var isAsking by remember { mutableStateOf(false) }
    SettingRow(
        title = text(R.string.notification_dots),
        summary = text(
            when {
                needsAccess -> R.string.missing_notification_access_label
                areOn -> R.string.notification_dots_desc_on
                else -> R.string.notification_dots_desc_off
            },
        ),
        end = if (needsAccess) ({ Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.error) }) else null,
        onClick = { if (needsAccess) isAsking = true else context.openSetting("android.settings.NOTIFICATION_SETTINGS", "notification_badging") },
    )
    if (isAsking) NotificationAccessQuestion { isAsking = false }
}

/** Explains why the launcher needs to see notifications before Android's settings open. */
@Composable
fun NotificationAccessQuestion(onDismiss: () -> Unit) {
    val context = LocalContext.current
    QuestionDialog(
        title = text(R.string.missing_notification_access_label),
        question = text(R.string.missing_notification_access_desc, text(R.string.derived_app_name)),
        onDismiss = onDismiss,
        onConfirm = {
            context.openSetting(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, ComponentName(context, NotificationListener::class.java).flattenToString())
        },
        confirmLabel = text(R.string.open_permission_settings),
    )
}

private const val SETTING_ARGUMENTS = ":settings:fragment_args"
private const val SETTING_KEY = ":settings:fragment_args_key"

/** Android's settings light up the one with the [key]. */
private fun Context.openSetting(action: String, key: String) = startActivity(
    Intent(action)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra(SETTING_KEY, key)
        .putExtra(SETTING_ARGUMENTS, bundleOf(SETTING_KEY to key)),
)

/** The same for a screen that some phones don't have. Their normal settings open instead. */
internal fun Context.openPhoneSetting(action: String, key: String) = try {
    openSetting(action, key)
} catch (_: ActivityNotFoundException) {
    openSetting(Settings.ACTION_SETTINGS, key)
}
