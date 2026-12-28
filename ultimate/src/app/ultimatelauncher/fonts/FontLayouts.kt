package app.ultimatelauncher.fonts

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.TextView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.views.DoubleShadowBubbleTextView

/** Gives every text of a layout the font the user has chosen, while Android makes the views. */
object FontLayouts : LayoutInflater.Factory2 {
    override fun onCreateView(parent: View?, name: String, context: Context, attributes: AttributeSet): View? {
        val text: TextView? = when (name) {
            "TextView" -> TextView(context, attributes)
            "Button" -> Button(context, attributes)
            BubbleTextView::class.java.name -> BubbleTextView(context, attributes)
            DoubleShadowBubbleTextView::class.java.name -> DoubleShadowBubbleTextView(context, attributes)
            else -> null
        }
        return text?.also { Fonts.apply(it, attributes) }
    }

    override fun onCreateView(name: String, context: Context, attributes: AttributeSet) = onCreateView(null, name, context, attributes)
}
