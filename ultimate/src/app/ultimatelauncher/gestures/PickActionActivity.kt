package app.ultimatelauncher.gestures

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.SettingsFile
import app.ultimatelauncher.settings.pages.ActionListPage
import app.ultimatelauncher.settings.pages.finishWith
import app.ultimatelauncher.settings.pages.pickAction
import app.ultimatelauncher.theme.EdgeToEdge
import app.ultimatelauncher.theme.UltimateTheme
import com.android.launcher3.R
import kotlinx.coroutines.launch

/**
 * The list of actions as a screen of its own. The home screen opens it for the swipes on an icon. Android opens it for
 * the widget that puts an icon for an action on the home screen.
 */
class PickActionActivity : ComponentActivity() {

    private val isForNewIcon get() = intent.action == Intent.ACTION_CREATE_SHORTCUT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UltimateTheme {
                EdgeToEdge()
                ActionListPage(
                    title = intent.getStringExtra(TITLE) ?: getString(R.string.actions_label),
                    firstPackage = intent.getStringExtra(PACKAGE),
                    hasNothing = !isForNewIcon,
                    onChoose = { if (isForNewIcon) addIcon(it) else finishWith(it) },
                )
            }
        }
    }

    private fun addIcon(action: Action) {
        lifecycleScope.launch {
            val shortcut = ShortcutInfo.Builder(this@PickActionActivity, ActionIcons.getId(action))
                .setShortLabel(action.getName(this@PickActionActivity).ifEmpty { getString(R.string.actions_label) })
                .setIcon(ActionPictures.loadIcon(this@PickActionActivity, action))
                .setIntent(ActionIcons.getIntent(this@PickActionActivity, action))
                .build()
            setResult(RESULT_OK, getSystemService(ShortcutManager::class.java).createShortcutResultIntent(shortcut))
            finish()
        }
    }

    companion object {
        private const val TITLE = "title"
        private const val PACKAGE = "package"

        /** Lets the user choose an action. Null if they went back. The widgets of [firstPackage] are at the top of their list. */
        suspend fun pick(activity: Activity, title: String, firstPackage: String?): Action? = pickAction(
            activity,
            Intent(activity, PickActionActivity::class.java).putExtra(TITLE, title).putExtra(PACKAGE, firstPackage),
        )
    }
}

/** Icons on the home screen that run an action. */
object ActionIcons {
    private const val ID_START = "gesture:"
    private const val RUN = "app.ultimatelauncher.RUN_ACTION"
    private const val ACTION = "action"

    /** Icons of versions before 0.15. */
    private const val OLD_ACTION = "app.lawnchair.EXTRA_HANDLER"

    /** The home screen has to come first, because an action can need it. */
    private var waiting: Action? = null

    fun getId(action: Action) = ID_START + SettingsFile.JSON.encodeToString(action)

    fun getIntent(context: Context, action: Action): Intent = Intent(context, RunActionActivity::class.java)
        .setAction(RUN)
        .putExtra(ACTION, SettingsFile.JSON.encodeToString(action))

    /** They don't get the small icon of the launcher in their corner. */
    @JvmStatic
    fun isOne(context: Context, shortcut: ShortcutInfo) = shortcut.`package` == context.packageName && shortcut.id.startsWith(ID_START)

    internal fun open(activity: Activity) {
        val text = activity.intent.run { getStringExtra(ACTION) ?: getStringExtra(OLD_ACTION) } ?: return
        runOnHomeScreen(activity, SettingsFile.JSON.decodeFromString<Action>(text))
    }

    /** Goes back to the home screen first. */
    fun runOnHomeScreen(context: Context, action: Action) {
        waiting = action
        context.startActivity(
            Intent(context, HomeActivity::class.java)
                .setAction(RUN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }

    /** Runs the action of an icon that was just tapped. */
    fun runWaiting(launcher: HomeActivity) {
        val action = waiting ?: return
        waiting = null
        launcher.gestures.run(action)
    }
}

/** Has no screen. Only the launcher itself and Android can open it, so other apps can't use the actions. */
class RunActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ActionIcons.open(this)
        finish()
    }
}
