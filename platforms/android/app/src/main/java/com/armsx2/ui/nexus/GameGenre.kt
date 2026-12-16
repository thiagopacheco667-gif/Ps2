package com.armsx2.ui.nexus

import android.content.Context
import androidx.compose.ui.graphics.Color

/**
 * A game's genre family and its colour (owner's request: the game's colour follows its genre —
 * action red, adventure blue, and so on).
 *
 * Source: Wikidata (genre, P136, of every item whose platform is PlayStation 2), matched to the
 * GameDB's serials by English title the same way covers are grouped across regions. Built offline
 * into assets/genre_index.txt as "SLUS21065c" (serial letters + 5 digits, then the family code).
 * A game Wikidata does not cover has no genre: the caller falls back, nothing is guessed.
 */
object GameGenre {
    enum class Family(val code: Char, val labelKey: String, val color: Color) {
        Action('a', "nexus.genre.action", Color(0xFFFF4D5E)),
        Adventure('v', "nexus.genre.adventure", Color(0xFF5AA9FF)),
        Rpg('r', "nexus.genre.rpg", Color(0xFFA47BFF)),
        Racing('c', "nexus.genre.racing", Color(0xFFFF8F3F)),
        Sports('s', "nexus.genre.sports", Color(0xFF3DDC97)),
        Fighting('f', "nexus.genre.fighting", Color(0xFFFF5C9A)),
        Shooter('t', "nexus.genre.shooter", Color(0xFFFFC44D)),
        Horror('h', "nexus.genre.horror", Color(0xFF9AA3D9)),
        Music('m', "nexus.genre.music", Color(0xFFF468E6)),
        Platform('p', "nexus.genre.platform", Color(0xFFC6E35A)),
        Strategy('z', "nexus.genre.strategy", Color(0xFF2DD4CF)),
    }

    private val serialRx = Regex("""([A-Za-z]{4})[\s_-]?(\d{3})\.?(\d{2})""")
    @Volatile private var index: Map<String, Char>? = null

    private fun load(context: Context): Map<String, Char> {
        index?.let { return it }
        val m = HashMap<String, Char>(8192)
        runCatching {
            context.assets.open("genre_index.txt").bufferedReader().useLines { lines ->
                for (l in lines) if (l.length >= 10) m[l.substring(0, 9)] = l[9]
            }
        }
        index = m
        return m
    }

    @Volatile private var years: Map<String, Int>? = null

    /** First release year of [serial] (Wikidata P577, earliest date of the item), or null when not
     *  known. assets/year_index.txt, built offline like the genres: "SLUS210652004". */
    fun yearOf(context: Context, serial: String?): Int? {
        val g = serial?.let { serialRx.find(it) } ?: return null
        val key = g.groupValues[1].uppercase() + g.groupValues[2] + g.groupValues[3]
        val map = years ?: HashMap<String, Int>(8192).also { m ->
            runCatching {
                context.assets.open("year_index.txt").bufferedReader().useLines { lines ->
                    for (l in lines) if (l.length >= 13) l.substring(9, 13).toIntOrNull()?.let { m[l.substring(0, 9)] = it }
                }
            }
            years = m
        }
        return map[key] ?: discYears(context)[key]
    }

    // Owner, 16/12: every game should show its year. When the index has none, the year the disc was mastered
    // (ISO 9660 primary volume descriptor, "volume creation date") stands in — read once per game from plain
    // .iso files, off the main thread, and kept in the app's preferences.
    @Volatile private var discYearMap: MutableMap<String, Int>? = null
    private const val DISC_YEARS = "nexus.discYears"

    private fun discYears(context: Context): MutableMap<String, Int> {
        discYearMap?.let { return it }
        val m = java.util.concurrent.ConcurrentHashMap<String, Int>()
        runCatching {
            context.getSharedPreferences("ARMSX2", Context.MODE_PRIVATE).getString(DISC_YEARS, "").orEmpty()
                .split(';').forEach { e -> val p = e.split(':'); if (p.size == 2) p[1].toIntOrNull()?.let { m[p[0]] = it } }
        }
        discYearMap = m
        return m
    }

    /** Reads the mastering year of every plain .iso in [games] that has no year yet. Returns true when any was learnt. */
    fun learnDiscYears(context: Context, games: List<com.armsx2.GameInfo>): Boolean {
        val known = discYears(context)
        var learnt = false
        for (g in games) {
            val m = g.serial?.let { serialRx.find(it) } ?: continue
            val key = m.groupValues[1].uppercase() + m.groupValues[2] + m.groupValues[3]
            if (yearOf(context, g.serial) != null) continue
            if (!g.extension.equals("ISO", ignoreCase = true)) continue
            val y = runCatching {
                context.contentResolver.openInputStream(g.uri)?.use { input ->
                    var skip = 0x8000L + 813L
                    while (skip > 0) { val n = input.skip(skip); if (n <= 0) break; skip -= n }
                    val b = ByteArray(4); var off = 0
                    while (off < 4) { val n = input.read(b, off, 4 - off); if (n <= 0) break; off += n }
                    String(b, Charsets.US_ASCII).toIntOrNull()
                }
            }.getOrNull()
            if (y != null && y in 1999..2014) { known[key] = y; learnt = true }
        }
        if (learnt) runCatching {
            context.getSharedPreferences("ARMSX2", Context.MODE_PRIVATE).edit()
                .putString(DISC_YEARS, known.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
        }
        return learnt
    }

    /** The genre family of [serial], or null when the index has none. Reads the asset on first use. */
    fun of(context: Context, serial: String?): Family? {
        val g = serial?.let { serialRx.find(it) } ?: return null
        val key = g.groupValues[1].uppercase() + g.groupValues[2] + g.groupValues[3]
        val code = load(context)[key] ?: return null
        return Family.entries.firstOrNull { it.code == code }
    }
}
