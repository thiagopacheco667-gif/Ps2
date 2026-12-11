package com.armsx2.ui.nexus

import android.content.Context
import com.armsx2.GameInfo

/**
 * A game's ART for the library's presentation: its title screen (the game's own art and logo), from
 * the libretro thumbnail set for PlayStation 2 (github.com/libretro-thumbnails/Sony_-_PlayStation_2,
 * "Named_Titles", the set RetroArch and other frontends fetch). Images there are named by the
 * Redump title ("Bully (USA)"), so assets/art_index.txt maps each GameDB serial to its file — built
 * offline from the set's file list and the GameDB's English title and region (6,862 serials).
 *
 * A serial not in the index tries the dump's own file name (Redump-named dumps match the set as
 * they are). When neither exists the caller keeps the blurred cover. Nothing is bundled but the list.
 */
object GameArt {
    private const val BASE = "https://raw.githubusercontent.com/libretro-thumbnails/Sony_-_PlayStation_2/master/Named_Titles/"
    private val serialRx = Regex("""([A-Za-z]{4})[\s_-]?(\d{3})\.?(\d{2})""")
    @Volatile private var index: Map<String, String>? = null

    private fun load(context: Context): Map<String, String> {
        index?.let { return it }
        val m = HashMap<String, String>(8192)
        runCatching {
            context.assets.open("art_index.txt").bufferedReader().useLines { lines ->
                for (l in lines) {
                    val tab = l.indexOf('\t')
                    if (tab == 9) m[l.substring(0, 9)] = l.substring(10)
                }
            }
        }
        index = m
        return m
    }

    /** The title-screen URLs to try for [game], best first (index, then the file name). */
    fun urlsFor(context: Context, game: GameInfo): List<String> {
        val out = ArrayList<String>(2)
        game.serial?.let { serialRx.find(it) }?.let { g ->
            load(context)[g.groupValues[1].uppercase() + g.groupValues[2] + g.groupValues[3]]?.let { out += BASE + encode(it) + ".png" }
        }
        // libretro names replace &*/:`<>?\| with "_".
        game.fileName?.substringBeforeLast('.')?.replace(Regex("""[&*/:`<>?\\|]"""), "_")
            ?.takeIf { it.contains(" (") }
            ?.let { BASE + encode(it) + ".png" }
            ?.takeIf { it !in out }?.let { out += it }
        return out
    }

    /** In-game scenes (libretro "Named_Snaps") for the same game, best first: the library's wide art
     *  (owner's choice 11/12), shown with a slow zoom. Same names as the title screens. */
    fun snapsFor(context: Context, game: GameInfo): List<String> =
        urlsFor(context, game).map { it.replace("/Named_Titles/", "/Named_Snaps/") }

    private fun encode(name: String) = android.net.Uri.encode(name)
}
