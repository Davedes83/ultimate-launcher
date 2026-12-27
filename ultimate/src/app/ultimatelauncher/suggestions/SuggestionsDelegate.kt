package app.ultimatelauncher.suggestions

import android.content.Context
import androidx.annotation.WorkerThread
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.logger.LauncherAtom
import com.android.launcher3.logging.StatsLogManager.EventEnum
import com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_FOLDER_CONVERTED_TO_ICON
import com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_HOTSEAT_PREDICTION_PINNED
import com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_ITEM_DROPPED_ON_REMOVE
import com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_ITEM_DROP_COMPLETED
import com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_ITEM_DROP_FOLDER_CREATED
import com.android.launcher3.model.PredictedItemFactory
import com.android.launcher3.model.QuickstepModelDelegate
import com.android.launcher3.pm.UserCache
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import com.android.quickstep.logging.StatsLogCompatManager
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** Gives our [Suggestions] to the parts of Launcher3 that show some: the dock, the app drawer and the list of widgets. */
@Suppress("VisibleForTests")
class SuggestionsDelegate @Inject constructor(
    @ApplicationContext context: Context,
    private val idp: InvariantDeviceProfile,
    userCache: UserCache,
    itemParserFactory: PredictedItemFactory.Factory,
    @Named("ICONS_DB") dbFileName: String?,
) : QuickstepModelDelegate(context, idp, userCache, itemParserFactory, dbFileName),
    StatsLogCompatManager.StatsLogConsumer {

    private val settings by lazy { UltimateSettings.get(context) }
    private val suggestions by lazy { Suggestions.get(context) }

    /** Runs while the launcher uses this. A preview has a delegate of its own, which only shows what is saved. */
    private var updates: CoroutineScope? = null

    @WorkerThread
    override fun recreatePredictors() {
        updates?.cancel()
        updates = null
        StatsLogCompatManager.LOGS_CONSUMER.remove(this)
        if (!mActive) return
        val scope = CoroutineScope(MODEL_EXECUTOR.asCoroutineDispatcher()).also { updates = it }
        scope.launch {
            merge(settings.enableGlobalPrediction.flow.drop(1), settings.suggestionSource.flow.drop(1)).collect { recreatePredictors() }
        }
        when {
            suggestions.isOn -> {
                destroyAll()
                StatsLogCompatManager.LOGS_CONSUMER.add(this)
                suggestions.start()
                scope.launch { suggestions.now.collect { it?.let(::show) } }
            }

            settings.enableGlobalPrediction.value && settings.suggestionSource.value == SuggestionSource.SYSTEM -> {
                suggestions.stop()
                super.recreatePredictors()
            }

            else -> {
                destroyAll()
                suggestions.stop()
                show(emptyList())
            }
        }
    }

    /** Apps may have changed since the last time. */
    @WorkerThread
    override fun modelLoadComplete() {
        super.modelLoadComplete()
        if (mActive && suggestions.isOn) suggestions.refresh()
    }

    @WorkerThread
    override fun validateData() {
        super.validateData()
        if (mActive) suggestions.onReturn()
    }

    @WorkerThread
    override fun destroy() {
        updates?.cancel()
        updates = null
        StatsLogCompatManager.LOGS_CONSUMER.remove(this)
        super.destroy()
    }

    private fun destroyAll() = listOf(mAllPredictionAppsState, mHotseatPredictionState, mWidgetsRecommendationState).forEach { it.destroyPredictor() }

    private fun show(apps: List<Suggestion>) {
        val keys = apps.map { it.app }
        mModel.enqueueModelUpdateTask(AppSuggestionsTask(mAllPredictionAppsState, keys, idp.numDatabaseAllAppsColumns))
        mModel.enqueueModelUpdateTask(AppSuggestionsTask(mHotseatPredictionState, keys, idp.numDatabaseHotseatIcons, isDock = true))
        mModel.enqueueModelUpdateTask(WidgetSuggestionsTask(mWidgetsRecommendationState, keys))
    }

    /** The dock only suggests apps that aren't in it. */
    override fun consume(event: EventEnum?, item: LauncherAtom.ItemInfo?) {
        if (event in DOCK_CHANGES) MODEL_EXECUTOR.execute { if (updates != null) suggestions.now.value?.let(::show) }
    }

    private companion object {
        val DOCK_CHANGES: Set<EventEnum> = setOf(
            LAUNCHER_ITEM_DROP_COMPLETED,
            LAUNCHER_ITEM_DROP_FOLDER_CREATED,
            LAUNCHER_FOLDER_CONVERTED_TO_ICON,
            LAUNCHER_ITEM_DROPPED_ON_REMOVE,
            LAUNCHER_HOTSEAT_PREDICTION_PINNED,
        )
    }
}
