package com.armsx2.data.library

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentOrderTest {
    private data class G(val key: String, val serial: String?, val playedAt: Long = 0, val removedAt: Long = 0)

    private fun order(listed: List<String>, vararg games: G) =
        RecentOrder.order(games.toList(), listed, G::key, G::serial, G::playedAt, G::removedAt).map { it.key }

    @Test fun everyPlayedGameShows_newestFirst_neverPlayedOut() =
        // Only "a" is in the saved list; "b" and "c" were played by another path (disc swap, Save Manager).
        assertEquals(listOf("c", "a", "b"), order(listOf("a"), G("a", "1", 20), G("b", "2", 10), G("c", "3", 30), G("d", "4")))

    @Test fun removedGameStaysOutUntilPlayedAgain() {
        assertEquals(emptyList<String>(), order(emptyList(), G("a", "1", playedAt = 10, removedAt = 20)))
        assertEquals(listOf("a"), order(emptyList(), G("a", "1", playedAt = 30, removedAt = 20)))
    }

    @Test fun oldEntriesWithNoStampKeepTheirOrder_afterStamped() =
        assertEquals(listOf("c", "b", "a"), order(listOf("b", "a"), G("a", null), G("b", null), G("c", "3", 5)))

    @Test fun twoCopiesOfOneDiscShowOnce() =
        assertEquals(listOf("chd"), order(listOf("chd"), G("iso", "1", 10), G("chd", "1", 10)))
}
