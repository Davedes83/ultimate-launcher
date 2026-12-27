package app.ultimatelauncher.themes

import app.ultimatelauncher.settings.Setting

/** Chooses by chance, but nothing comes twice before everything else was there. The [used] setting remembers the last ones. */
internal class TakeTurns(private val used: Setting<String>) {

    /** @param getId must be another one for each of the [all], without a comma. */
    fun <T> next(all: Collection<T>, getId: (T) -> String): T {
        val last = used.value.split(',').filter { it.isNotEmpty() }
        val chosen = all.filter { getId(it) !in last }.ifEmpty { all.filter { getId(it) != last.last() } }.ifEmpty { all }.random()
        val isNewRound = getId(chosen) in last
        used.set((if (isNewRound) listOf(getId(chosen)) else last + getId(chosen)).joinToString(","))
        return chosen
    }
}
