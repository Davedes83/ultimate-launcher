package app.ultimatelauncher

import android.content.Context
import com.android.launcher3.util.SandboxContext

/** The context of the whole app, for things that exist only once. Previews of the home screen have their own one. */
internal fun Context.findApp(): Context = when (val app = applicationContext ?: this) {
    is SandboxContext -> app.baseContext.findApp()
    else -> app
}
