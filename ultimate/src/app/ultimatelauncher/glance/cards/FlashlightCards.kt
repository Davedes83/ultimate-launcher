package app.ultimatelauncher.glance.cards

import android.content.Context
import android.graphics.drawable.Icon
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.getSystemService
import app.ultimatelauncher.glance.GlanceCard
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/** Reminds the user that the flashlight is on. A tap turns it off. */
class FlashlightCards(private val context: Context, settings: UltimateSettings) : GlanceSource(settings.smartspaceTorch, R.string.smartspace_torch, R.string.smartspace_torch_description) {

    private val cameras = context.getSystemService<CameraManager>()

    override fun getNews(): Flow<GlanceNews> {
        val cameras = cameras ?: return emptyFlow()
        return callbackFlow {
            val lit = mutableSetOf<String>()
            fun update(id: String, isOn: Boolean) {
                if (isOn) lit += id else lit -= id
                trySend(GlanceNews(if (lit.isEmpty()) null else createCard(cameras, lit.toList())))
            }
            // Android tells how all of them are right after this
            val callback = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(id: String, isOn: Boolean) = update(id, isOn)

                override fun onTorchModeUnavailable(id: String) = update(id, false)
            }
            cameras.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
            awaitClose { cameras.unregisterTorchCallback(callback) }
        }
    }

    private fun createCard(cameras: CameraManager, lit: List<String>) = GlanceCard(
        id = "flashlight",
        rank = GlanceRank.FLASHLIGHT,
        title = context.getString(R.string.torch_status_on),
        text = context.getString(R.string.torch_action_off),
        symbol = GlanceSymbol(Icon.createWithResource(context, R.drawable.ic_flashlight)),
        tap = {
            lit.forEach { id ->
                try {
                    cameras.setTorchMode(id, false)
                } catch (e: CameraAccessException) {
                    Log.w("FlashlightCards", "Can't turn off camera $id", e)
                }
            }
        },
    )
}
