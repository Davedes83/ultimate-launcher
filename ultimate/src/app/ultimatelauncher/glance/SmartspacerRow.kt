package app.ultimatelauncher.glance

import android.content.Context
import android.content.Intent
import android.util.AttributeSet
import android.view.View
import androidx.core.view.updateLayoutParams
import androidx.viewpager.widget.ViewPager
import app.ultimatelauncher.settings.UltimateSettings
import com.kieronquinn.app.smartspacer.sdk.client.R as SmartspacerR
import com.kieronquinn.app.smartspacer.sdk.client.views.BcSmartspaceView
import com.kieronquinn.app.smartspacer.sdk.client.views.popup.Popup
import com.kieronquinn.app.smartspacer.sdk.client.views.popup.PopupFactory
import com.kieronquinn.app.smartspacer.sdk.model.SmartspaceConfig
import com.kieronquinn.app.smartspacer.sdk.model.SmartspaceTarget
import com.kieronquinn.app.smartspacer.sdk.model.UiSurface

/** What the app Smartspacer has for the first row of the home screen, with the menus of the launcher. */
class SmartspacerRow(context: Context, attrs: AttributeSet?) : BcSmartspaceView(context, attrs) {

    /** The home screen starts again when the user chooses another number. */
    override val config = SmartspaceConfig(UltimateSettings.get(context).smartspacerMaxCount.value, UiSurface.HOMESCREEN, context.packageName)

    init {
        popupFactory = object : PopupFactory {
            override fun createPopup(
                context: Context,
                anchorView: View,
                target: SmartspaceTarget,
                backgroundColor: Int,
                textColour: Int,
                launchIntent: (Intent?) -> Unit,
                dismissAction: ((SmartspaceTarget) -> Unit)?,
                aboutIntent: Intent?,
                feedbackIntent: Intent?,
                settingsIntent: Intent?,
            ): Popup {
                fun option(intent: Intent?, label: Int, icon: Int) = intent?.let { createGlanceOption(context, label, icon) { launchIntent(it) } }
                val menu = showGlanceMenu(
                    anchorView,
                    listOfNotNull(
                        option(aboutIntent, SmartspacerR.string.smartspace_long_press_popup_about, SmartspacerR.drawable.ic_smartspace_long_press_about),
                        createGlanceSettingsOption(context),
                        option(feedbackIntent, SmartspacerR.string.smartspace_long_press_popup_feedback, SmartspacerR.drawable.ic_smartspace_long_press_feedback),
                        dismissAction?.let {
                            createGlanceOption(context, SmartspacerR.string.smartspace_long_press_popup_dismiss, SmartspacerR.drawable.ic_smartspace_long_press_dismiss) { it(target) }
                        },
                    ),
                )
                return object : Popup {
                    override fun dismiss() {
                        menu?.close(true)
                    }
                }
            }
        }
    }

    private val pager get() = findViewById<ViewPager>(SmartspacerR.id.smartspace_card_pager)

    override fun canScrollHorizontally(direction: Int) = pager.canScrollHorizontally(direction)

    override fun onFinishInflate() {
        super.onFinishInflate()
        pager.updateLayoutParams<LayoutParams> {
            width = LayoutParams.MATCH_PARENT
            height = LayoutParams.MATCH_PARENT
        }
    }
}
