package app.ultimatelauncher.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CompletableDeferred

/** Opens another screen and waits for its answer, for parts of the launcher that aren't a screen themselves. It shows nothing. */
class ResultActivity : ComponentActivity() {
    private val id by lazy { intent.getIntExtra(ID, 0) }
    private val screen = registerForActivityResult(StartActivityForResult(), ::answer)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After a rotation, the other screen is still open
        if (savedInstanceState != null) return
        val target = IntentCompat.getParcelableExtra(intent, SCREEN, Intent::class.java)
        try {
            if (target != null) screen.launch(target) else answer(NOTHING)
        } catch (_: ActivityNotFoundException) {
            answer(NOTHING)
        } catch (_: SecurityException) {
            answer(NOTHING)
        }
    }

    private fun answer(result: ActivityResult) {
        waiting.remove(id)?.complete(result)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) waiting.remove(id)?.complete(NOTHING)
    }

    companion object {
        private const val SCREEN = "screen"
        private const val ID = "id"
        private val NOTHING = ActivityResult(RESULT_CANCELED, null)

        private val waiting = HashMap<Int, CompletableDeferred<ActivityResult>>()
        private var lastId = 0

        /** Opens the [screen], and returns what it gives back. */
        suspend fun open(activity: Activity, screen: Intent): ActivityResult {
            val id = ++lastId
            val answer = CompletableDeferred<ActivityResult>()
            waiting[id] = answer
            activity.startActivity(Intent(activity, ResultActivity::class.java).putExtra(SCREEN, screen).putExtra(ID, id))
            return try {
                answer.await()
            } finally {
                waiting.remove(id)
            }
        }
    }
}
