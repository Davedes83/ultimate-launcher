package app.ultimatelauncher.glance.cards

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.os.BatteryManager
import androidx.core.content.getSystemService
import app.ultimatelauncher.glance.GlanceCard
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceSource
import app.ultimatelauncher.glance.GlanceSymbol
import app.ultimatelauncher.glance.GlanceTap
import app.ultimatelauncher.glance.listenTo
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** While the phone charges, and when the battery is almost empty. */
class BatteryCards(private val context: Context, settings: UltimateSettings) : GlanceSource(settings.smartspaceBatteryStatus, R.string.smartspace_battery_status, R.string.smartspace_battery_description) {

    private val battery = context.getSystemService<BatteryManager>()

    override fun getNews(): Flow<GlanceNews> = context.listenTo(Intent.ACTION_BATTERY_CHANGED).map { GlanceNews(describe(it)) }

    private fun describe(news: Intent): GlanceCard? {
        val level = 100 * news.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / news.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val isCharging = news.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING
        val isLow = level <= LOW
        if (level >= 100 || !isCharging && !isLow) return null
        val percent = context.getString(R.string.n_percent, level)
        val left = if (isCharging) getMinutesLeft() else 0
        return GlanceCard(
            id = "battery",
            rank = if (isLow) GlanceRank.LOW_BATTERY else GlanceRank.BATTERY,
            title = context.getString(if (isCharging) R.string.smartspace_battery_charging else R.string.smartspace_battery_low),
            text = if (left > 0) context.getString(R.string.battery_charging_percentage_charging_time, level, formatMinutes(left)) else percent,
            symbol = GlanceSymbol(Icon.createWithResource(context, if (isCharging) R.drawable.ic_charging else R.drawable.ic_battery_low)),
            tap = GlanceTap.open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)),
        )
    }

    /** 0 if the phone doesn't know it yet. */
    private fun getMinutesLeft(): Int {
        if (!Utilities.ATLEAST_P) return 0
        val left = runCatching { battery?.computeChargeTimeRemaining() }.getOrNull() ?: 0
        return ceil(left / 60_000.0).toInt().coerceAtLeast(0)
    }

    private fun formatMinutes(minutes: Int): String {
        val parts = listOfNotNull(
            Measure(minutes / 60, MeasureUnit.HOUR).takeIf { minutes >= 60 },
            Measure(minutes % 60, MeasureUnit.MINUTE).takeIf { minutes < 60 || minutes % 60 > 0 },
        )
        return MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.SHORT).formatMeasures(*parts.toTypedArray())
    }

    private companion object {
        /** In percent. */
        const val LOW = 15
    }
}
