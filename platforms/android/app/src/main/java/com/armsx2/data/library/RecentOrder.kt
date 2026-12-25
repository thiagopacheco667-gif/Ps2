package com.armsx2.data.library

/**
 * Nexus2: which games count as recently played, and in what order. A game is in when it was played or launched (and not
 * removed from the list since), newest first; entries of the old saved list with no time stamp keep their order, after
 * the stamped ones. Two files of the same disc show once. Pure, so it is tested without a device.
 */
internal object RecentOrder {
    const val LIMIT = 12

    fun <T> order(
        games: List<T>,
        listed: List<String>,
        key: (T) -> String,
        serial: (T) -> String?,
        playedAt: (T) -> Long,
        removedAt: (T) -> Long,
    ): List<T> {
        val position = listed.withIndex().associate { it.value to it.index }
        return games
            .map { it to playedAt(it) }
            .filter { (game, at) -> key(game) in position || at > removedAt(game) }
            // Same time (two copies of one disc share the serial's stamp): the one in the saved list wins.
            .sortedWith(compareByDescending<Pair<T, Long>> { it.second }.thenBy { position[key(it.first)] ?: Int.MAX_VALUE })
            .map { it.first }
            .distinctBy { serial(it)?.takeIf(String::isNotEmpty) ?: key(it) }
            .take(LIMIT)
    }
}
