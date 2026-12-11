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
        return map[key]
    }

    /** The genre family of [serial], or null when the index has none. Reads the asset on first use. */
    fun of(context: Context, serial: String?): Family? {
        val g = serial?.let { serialRx.find(it) } ?: return null
        val key = g.groupValues[1].uppercase() + g.groupValues[2] + g.groupValues[3]
        val code = load(context)[key] ?: return null
        return Family.entries.firstOrNull { it.code == code }
    }
}
