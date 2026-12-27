package app.ultimatelauncher.apps

import android.view.View
import com.android.launcher3.util.LauncherBindableItemsContainer.ItemOperator

/** A view on the home screen with icons of its own. They get notification dots, and their apps close into them. */
interface ItemHost {
    fun mapOverItems(op: ItemOperator): View?

    companion object {
        /** Looks for a match in the [view], which can be a widget that shows an [ItemHost]. */
        @JvmStatic
        fun mapOver(view: View, op: ItemOperator): View? = find(view)?.mapOverItems(op)

        fun find(view: View): ItemHost? = (view as? CustomWidget)?.content as? ItemHost
    }
}

/** A widget that the launcher draws itself. */
interface CustomWidget {
    val content: View?
}
