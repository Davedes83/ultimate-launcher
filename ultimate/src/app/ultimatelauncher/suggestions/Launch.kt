package app.ultimatelauncher.suggestions

/** An app that was opened. The [app] is a [com.android.launcher3.util.ComponentKey] as a text. */
class Launch(val app: String, val moment: Moment) {
    val time get() = moment.time

    /** Android only knows that the app was opened, but not what was going on around it. */
    val isFromAndroid get() = moment.sound == null

    fun toLine() = listOf(time, app, moment.sound ?: UNKNOWN, moment.hasPower ?: UNKNOWN).joinToString("\t")

    companion object {
        private const val UNKNOWN = "?"

        fun parse(line: String): Launch? {
            val parts = line.split('\t')
            if (parts.size != 4) return null
            val time = parts[0].toLongOrNull() ?: return null
            // The same few apps come again and again
            return Launch(parts[1].intern(), Moment(time, parts[2].takeIf { it != UNKNOWN }?.intern(), parts[3].toBooleanStrictOrNull()))
        }
    }
}
