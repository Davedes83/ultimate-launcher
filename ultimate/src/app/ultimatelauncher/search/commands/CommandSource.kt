package app.ultimatelauncher.search.commands

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.net.Uri
import android.os.Process
import android.provider.AlarmClock
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings
import android.telephony.PhoneNumberUtils
import android.text.format.DateFormat
import android.util.Log
import app.ultimatelauncher.Edition
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.modes.ModesScope
import app.ultimatelauncher.search.AppFinder
import app.ultimatelauncher.search.Calculator
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchProviderId
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.sources.ContactSource
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import java.time.LocalTime
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch

/** Turns commands such as "timer 10" or "call mum" into rows at the top of the search, in every language of [CommandWords]. */
class CommandSource : SearchSource {

    override fun isOn(settings: UltimateSettings) = settings.searchResultCommands.value

    override suspend fun find(request: SearchRequest): List<Section> {
        val now = LocalTime.now()
        val commands = CommandParser.parse(
            query = request.query,
            is24Hour = DateFormat.is24HourFormat(request.launcher),
            nowMinutes = now.hour * 60 + now.minute,
            words = CommandWords.get(request.launcher),
        )
        return listOf(Section(Place.COMMANDS, commands.flatMap { createResults(request, it) }), findModes(request), findNumber(request))
    }

    private fun createResults(request: SearchRequest, command: Command): List<RowResult> = when (command) {
        is Command.Timer -> listOf(
            createRow(
                title = request.getString(R.string.command_timer, formatDuration(command.seconds)),
                subtitle = command.label.ifEmpty { null },
                icon = R.drawable.ic_timer,
                intent = Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, command.seconds)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, command.label)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
            ),
        )

        is Command.Alarm -> listOf(
            createRow(
                title = request.getString(R.string.command_alarm, formatTime(request.launcher, command.hour, command.minute)),
                subtitle = command.label.ifEmpty { null },
                icon = R.drawable.ic_alarm,
                intent = Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, command.hour)
                    .putExtra(AlarmClock.EXTRA_MINUTES, command.minute)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, command.label)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
            ),
        )

        Command.ShowTimers -> listOf(
            createRow(
                title = request.getString(R.string.command_timers),
                subtitle = request.getString(R.string.command_timers_hint),
                icon = R.drawable.ic_timer,
                intent = Intent(AlarmClock.ACTION_SHOW_TIMERS),
            ),
        )

        Command.ShowAlarms -> listOf(
            createRow(
                title = request.getString(R.string.command_alarms),
                subtitle = request.getString(R.string.command_alarms_hint),
                icon = R.drawable.ic_alarm,
                intent = Intent(AlarmClock.ACTION_SHOW_ALARMS),
            ),
        )

        is Command.Call -> createPhoneResults(request, command.target) { name, number ->
            createRow(
                title = request.getString(R.string.command_call, name),
                subtitle = number.takeIf { it != name },
                icon = R.drawable.ic_phone,
                intent = ContactSource.createCallIntent(request.launcher, number),
            )
        }

        is Command.Text -> createTextResults(request, command.target)

        is Command.Navigate -> listOf(
            createRow(
                title = request.getString(R.string.command_navigate, command.place),
                icon = R.drawable.ic_navigation,
                intent = createNavigationIntent(request.launcher, command.place),
            ),
        )

        is Command.AppInfo -> findApps(request, command.app).map { app ->
            createRow(
                title = request.getString(R.string.command_app_info, app.title.toString()),
                icon = R.drawable.ic_info_no_shadow,
                intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, getPackageUri(app)),
            )
        }

        is Command.Uninstall -> findApps(request, command.app).filter { it.isUninstallable(request.launcher) }.map { app ->
            createRow(
                title = request.getString(R.string.command_uninstall, app.title.toString()),
                icon = R.drawable.ic_uninstall_no_shadow,
                intent = Intent(Intent.ACTION_DELETE, getPackageUri(app)),
            )
        }
    }

    /** "work" or "mode work". */
    private fun findModes(request: SearchRequest): Section {
        val modes = LayoutModes.getInstance(request.launcher)
        val state = modes.state.value
        val hasWord = request.query.startsWith("mode", ignoreCase = true)
        val name = if (hasWord) request.query.drop("mode".length).trim() else request.query
        val found = if (!hasWord && name.length < 2) emptyList() else state.modes.filter { it.id != state.currentId && it.name.startsWith(name, ignoreCase = true) }
        val rows = found.map { mode ->
            RowResult(
                key = "mode:${mode.id}",
                title = request.getString(R.string.command_mode, mode.name),
                icon = ResultIcon.Symbol(R.drawable.ic_modes),
                action = ResultAction.Run("mode:${mode.id}") { ModesScope.launch { modes.switchTo(mode.id) } },
            )
        }
        return Section(if (hasWord) Place.COMMANDS else Place.POSSIBLE_COMMANDS, rows)
    }

    /** A number that could be of a phone, without a word in front of it. */
    private fun findNumber(request: SearchRequest): Section {
        val text = request.query
        val isNumber = PHONE_NUMBER.matches(text) &&
            text.count(Char::isDigit) in PHONE_NUMBER_LENGTH &&
            !DATE.matches(text) &&
            Calculator().calculate(text) == null
        return Section(Place.POSSIBLE_COMMANDS, if (isNumber) createResults(request, Command.Call(text)) else emptyList())
    }

    private fun createRow(title: String, icon: Int, intent: Intent, subtitle: String? = null) = RowResult(
        key = "command:$title:${intent.dataString.orEmpty()}",
        title = title,
        subtitle = subtitle,
        icon = ResultIcon.Symbol(icon),
        action = ResultAction.Open(intent),
    )

    private fun createTextResults(request: SearchRequest, target: String): List<RowResult> {
        fun create(name: String, number: String, message: String) = createRow(
            title = request.getString(R.string.command_text, name),
            subtitle = message.ifEmpty { number.takeIf { it != name } },
            icon = R.drawable.ic_message,
            intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)).putExtra("sms_body", message),
        )

        // The whole text can be a name, or a name and a message
        val results = createPhoneResults(request, target) { name, number -> create(name, number, "") }
        val message = target.substringAfter(' ', "").trim()
        if (results.isNotEmpty() || message.isEmpty()) return results
        return createPhoneResults(request, target.substringBefore(' ')) { name, number -> create(name, number, message) }
    }

    private fun createPhoneResults(
        request: SearchRequest,
        target: String,
        create: (name: String, number: String) -> RowResult,
    ): List<RowResult> {
        if (target.all { it.isDigit() || it in "+*# -()" }) {
            return listOf(create(target, PhoneNumberUtils.stripSeparators(target)))
        }
        if (Edition.isPlay) return emptyList()
        if (!ContactSource.mayRead(request.launcher)) {
            return listOf(
                createRow(
                    title = request.getString(R.string.command_contacts_permission),
                    subtitle = request.getString(R.string.command_contacts_permission_hint),
                    icon = R.drawable.ic_phone,
                    intent = SettingsActivity.createIntent(request.launcher, Route.SearchResult(SearchProviderId.CONTACTS)),
                ),
            )
        }
        return findNumbers(request.launcher, target).map { (name, number) -> create(name, number) }
    }

    private fun findNumbers(context: Context, name: String): List<Pair<String, String>> {
        val uri = Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(name))
        val order = "${Phone.IS_SUPER_PRIMARY} DESC, ${Phone.STARRED} DESC, ${Phone.DISPLAY_NAME}"
        val numbers = mutableListOf<Pair<String, String>>()
        try {
            context.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, order)?.use { cursor ->
                while (cursor.moveToNext() && numbers.size < MAX_CONTACTS) {
                    val contact = cursor.getString(0) ?: continue
                    val number = cursor.getString(1) ?: continue
                    // The same number is often saved by more than one app
                    if (numbers.none { PhoneNumberUtils.compare(it.second, number) }) numbers += contact to number
                }
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Couldn't read the contacts", e)
        }
        return numbers
    }

    private fun createNavigationIntent(context: Context, place: String): Intent {
        val navigation = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(place)))
        if (navigation.resolveActivity(context.packageManager) != null) return navigation
        return Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place)))
    }

    private fun findApps(request: SearchRequest, name: String) = AppFinder(request.launcher).find(request.apps, name)
        .filter { it.user == Process.myUserHandle() && it.targetPackage != null }
        .distinctBy { it.targetPackage }
        .take(MAX_APPS)

    private fun getPackageUri(app: AppInfo) = Uri.fromParts("package", app.targetPackage, null)

    private fun AppInfo.isUninstallable(context: Context) = try {
        val flags = context.packageManager.getApplicationInfo(targetPackage!!, 0).flags
        flags and ApplicationInfo.FLAG_SYSTEM == 0
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun formatDuration(seconds: Int): String {
        val parts = listOf(
            Measure(seconds / 3600, MeasureUnit.HOUR),
            Measure(seconds / 60 % 60, MeasureUnit.MINUTE),
            Measure(seconds % 60, MeasureUnit.SECOND),
        ).filter { it.number.toInt() > 0 }
        return MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.WIDE).formatMeasures(*parts.toTypedArray())
    }

    private fun formatTime(context: Context, hour: Int, minute: Int): String {
        val time = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return DateFormat.getTimeFormat(context).format(time.time)
    }

    private companion object {
        const val TAG = "CommandSource"
        const val MAX_CONTACTS = 3
        const val MAX_APPS = 3
        val PHONE_NUMBER = Regex("""\+?[\d ()-]+""")
        val PHONE_NUMBER_LENGTH = 7..15
        val DATE = Regex("""\d{4}-\d\d?-\d\d?|\d\d?-\d\d?-\d{4}""")
    }
}
