package app.ultimatelauncher.lock

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey

/** Shows [content] only after the user has shown who they are, if there is something to protect. */
@Composable
fun LockGate(isLocked: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val activity = LocalActivity.current
    // What is chosen behind the gate must not close it again
    val wasLocked = remember { isLocked && activity != null && AppLock.isPossible(activity) }
    var isOpen by rememberSaveable { mutableStateOf(!wasLocked) }
    if (isOpen || activity == null) {
        content()
        return
    }
    val title = stringResource(R.string.app_lock_settings)
    val unlock = { AppLock.authenticate(activity, title) { isOpen = true } }
    LaunchedEffect(Unit) { unlock() }
    Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxSize()) {
        Button(onClick = unlock) { Text(text = stringResource(R.string.app_lock_unlock)) }
    }
}

/** Locks or unlocks one app, for the sheet where its name and icon can be changed. */
@Composable
fun AppLockSwitch(key: ComponentKey, modifier: Modifier = Modifier) {
    val activity = LocalContext.current as? Activity ?: return
    if (!AppLock.isPossible(activity)) return
    val adapter = ultimateSettings().lockedApps
    val lockedApps by adapter.asState()
    val title = stringResource(R.string.app_lock_app)
    SwitchRow(
        isOn = key.toString() in lockedApps,
        onChange = { isLocked ->
            if (isLocked) {
                adapter.set(lockedApps + key.toString())
            } else {
                AppLock.authenticate(activity, title) { adapter.set(lockedApps - key.toString()) }
            }
        },
        title = title,
        summary = stringResource(R.string.app_lock_app_description),
        modifier = modifier,
    )
}
