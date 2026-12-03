package com.armsx2

import android.content.Context

/**
 * Official PS2 disc label scans, fetched by serial the way covers are.
 *
 * Source: the "NTSC Hi-Res 8-bit" item on the Internet Archive (ntsc-hi-res-8-bit): 1,825 NTSC disc
 * scans at 256x256 (Kirkland and ABeezy's scans, renamed for OPL by its uploader) plus a
 * "+Region Update" of 778 PAL/other-region discs at 128x128. The Archive serves a single file from
 * inside each zip, so nothing is hosted or bundled by us — only the list of which serials exist
 * (assets/disc_art_index.txt), so a game with no scan never sends a request.
 *
 * Index line: normalised serial (letters + 5 digits) + source (m = 256 NTSC set, r = region set),
 * then a tab and the file name only when it is not the standard "ABCD_123.45_ICO.png".
 */
object DiscArt {
    private const val BASE = "https://archive.org/download/ntsc-hi-res-8-bit/"
    private const val MAIN = "NTSC%20Hi-Res%208-bit.zip/NTSC%20Hi-Res%208-bit%2F256x256%20named%2F"
    private const val REGION = "%2BRegion%20Update.zip/%2BRegion%20Update%2Fsyntax_X%2FART%2F"
    private val serialRx = Regex("""([A-Za-z]{4})[\s_-]?(\d{3})\.?(\d{2})""")

    @Volatile private var index: Map<String, Pair<Char, String?>>? = null

    private fun load(context: Context): Map<String, Pair<Char, String?>> {
        index?.let { return it }
        val m = HashMap<String, Pair<Char, String?>>(3000)
        runCatching {
            context.assets.open("disc_art_index.txt").bufferedReader().useLines { lines ->
                for (line in lines) {
                    if (line.length < 10) continue
                    val tab = line.indexOf('\t')
                    val head = if (tab >= 0) line.substring(0, tab) else line
                    m[head.substring(0, 9)] = head[9] to (if (tab >= 0) line.substring(tab + 1) else null)
                }
            }
        }
        index = m
        return m
    }

    /** URL of this game's official disc scan, or null when the set has none for it. */
    fun urlFor(context: Context, serial: String?): String? {
        val g = serial?.let { serialRx.find(it) } ?: return null
        val key = g.groupValues[1].uppercase() + g.groupValues[2] + g.groupValues[3]
        val (src, name) = load(context)[key] ?: return null
        val file = name ?: "${key.substring(0, 4)}_${key.substring(4, 7)}.${key.substring(7)}_ICO.png"
        return BASE + (if (src == 'm') MAIN else REGION) + android.net.Uri.encode(file)
    }
}
