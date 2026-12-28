package app.ultimatelauncher.recents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.annotation.Keep
import com.android.quickstep.TaskOverlayFactory
import com.android.quickstep.views.TaskContainer
import com.android.systemui.shared.recents.model.Task

/** Connects the [buttons][RecentsButtons] with the app that's in the middle. It's found by its name in config.xml. */
@Keep
class RecentsOverlays(@Suppress("UNUSED_PARAMETER") context: Context) : TaskOverlayFactory() {
    override fun createOverlay(container: TaskContainer): TaskOverlay<*> = Overlay(container)

    private class Overlay(container: TaskContainer) : TaskOverlay<RecentsButtons>(container) {
        override fun initOverlay(task: Task, thumbnail: Bitmap?, matrix: Matrix, isRotated: Boolean) {
            super.initOverlay(task, thumbnail, matrix, isRotated)
            if (thumbnail == null) return
            actionsView.setCallbacks(Actions(task))
            actionsView.showKept(KeptTasks.contains(mApplicationContext, task))
        }

        private inner class Actions(private val task: Task) :
            TaskOverlay<RecentsButtons>.OverlayUICallbacksImpl(isRealSnapshot, task),
            RecentsButtons.Callbacks {
            // The whole picture, not just the part that can be seen
            override fun share() = withPicture { mImageApi.startShareActivity(null) }

            override fun openLens() = withPicture { mImageApi.startLensActivity() }

            /** Some apps don't allow pictures of them. */
            private fun withPicture(block: () -> Unit) = if (mIsAllowedByPolicy) endLiveTileMode(block) else showBlockedByPolicyMessage()

            override fun switchKeep() {
                val isKept = !KeptTasks.contains(mApplicationContext, task)
                KeptTasks.set(mApplicationContext, task, isKept)
                actionsView.showKept(isKept)
            }
        }
    }
}
