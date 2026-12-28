package app.ultimatelauncher.settings.ui

import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.apps.UsageAccess

class PermissionAccess internal constructor(val isGranted: Boolean, val ask: () -> Unit)

/** [onAnswer] gets if the user allowed it. After two refusals Android doesn't ask any more, and then its settings open. */
@Composable
fun rememberPermission(vararg permissions: String, onAnswer: (Boolean) -> Unit = {}): PermissionAccess {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun isGranted() = permissions.all { ContextCompat.checkSelfPermission(context, it) == PERMISSION_GRANTED }
    fun wasRefusedOnce() = activity != null && permissions.any { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }

    var isGranted by remember { mutableStateOf(isGranted()) }
    var wasRefused by remember { mutableStateOf(false) }
    val question = rememberLauncherForActivityResult(RequestMultiplePermissions()) { answers ->
        isGranted = isGranted()
        val isAllowed = answers.values.any { it }
        if (!isAllowed && !wasRefused && !wasRefusedOnce()) context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        onAnswer(isAllowed)
    }
    // It could be changed in the settings of the phone
    LifecycleResumeEffect(Unit) {
        isGranted = isGranted()
        onPauseOrDispose { }
    }
    return PermissionAccess(isGranted) {
        wasRefused = wasRefusedOnce()
        question.launch(arrayOf(*permissions))
    }
}

/** If the user turned on "Usage access" for the launcher. */
@Composable
fun rememberUsageAccess(): Boolean {
    val context = LocalContext.current
    var isGranted by remember { mutableStateOf(UsageAccess.isGranted(context)) }
    LifecycleResumeEffect(Unit) {
        isGranted = UsageAccess.isGranted(context)
        onPauseOrDispose { }
    }
    return isGranted
}
