package app.ultimatelauncher.recents

import android.content.Context
import com.android.quickstep.util.GroupTask
import com.android.quickstep.views.TaskView
import com.android.systemui.shared.recents.model.Task

/** The apps that stay in the list of recent apps when the others are cleared or swiped away. */
object KeptTasks {
    private const val KEY = "task_lock_list_with_userid"

    private fun openFile(context: Context) = context.applicationContext.getSharedPreferences("tasklockstate", Context.MODE_PRIVATE)

    private fun read(context: Context): Set<String> = openFile(context).getStringSet(KEY, null).orEmpty()

    /** For example "{com.app/.Main#0}", with the number of the user. */
    private fun Task.createName() = key.component?.toShortString()?.let { "${it.removeSuffix("}")}#${key.userId}}" }

    fun isEmpty(context: Context) = read(context).isEmpty()

    fun contains(context: Context, task: Task) = task.createName() in read(context)

    /** Two apps next to each other stay as soon as one of them does. */
    fun contains(context: Context, group: GroupTask) = group.tasks.any { contains(context, it) }

    @JvmStatic
    fun contains(context: Context, view: TaskView) = view.groupTask?.let { contains(context, it) } ?: false

    fun set(context: Context, task: Task, isKept: Boolean) {
        val name = task.createName() ?: return
        openFile(context).edit().putStringSet(KEY, if (isKept) read(context) + name else read(context) - name).apply()
    }
}
