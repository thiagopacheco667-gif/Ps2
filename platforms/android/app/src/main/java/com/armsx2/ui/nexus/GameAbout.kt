package com.armsx2.ui.nexus

import android.content.Context

/**
 * What the library says about a game: a short synopsis and who made it.
 *
 * Built offline into assets/about_index.txt from Wikidata (every PS2 item: developer P178, publisher
 * P123, and its Portuguese and English Wikipedia articles) and the first sentences of the article —
 * Portuguese when there is one, English otherwise (Wikipedia text, CC BY-SA). Matched to the GameDB's
 * serials by English title like the genres. A game with no article has no synopsis: nothing is
 * written for it. Lines: "T<tab>id<tab>lang<tab>credits<tab>synopsis" and "S<tab>serial<tab>id".
 */
object GameAbout {
    data class About(val synopsis: String?, val lang: String?, val credits: String?)

    private val serialRx = Regex("""([A-Za-z]{4})[\s_-]?(\d{3})\.?(\d{2})""")
    @Volatile private var bySerial: Map<String, About>? = null

    private fun load(context: Context): Map<String, About> {
        bySerial?.let { return it }
        val texts = HashMap<String, About>(2048)
        val out = HashMap<String, About>(6144)
        runCatching {
            context.assets.open("about_index.txt").bufferedReader().useLines { lines ->
                for (l in lines) {
                    if (l.startsWith("T\t")) {
                        val p = l.split('\t', limit = 5)
                        if (p.size == 5) texts[p[1]] = About(short(p[4]), p[2].ifBlank { null }, p[3].ifBlank { null })
                    } else if (l.startsWith("S\t")) {
                        val p = l.split('\t')
                        if (p.size == 3) texts[p[2]]?.let { out[p[1]] = it }
                    }
                }
            }
        }
        bySerial = out
        return out
    }

    /**
     * The synopsis as the library shows it (owner: at most three lines): the article's first sentence,
     * without its bracketed asides ("Bully (released in PAL regions as …) is …"), and no longer than
     * about three lines' worth, cut at a word with an ellipsis only when it must.
     */
    private fun short(raw: String): String? {
        var t = raw.replace(Regex("""\s*\([^()]*\)"""), "").replace(Regex("""\s+"""), " ").trim()
        if (t.isEmpty()) return null
        Regex("""^(.+?[.!?])\s+(?=[A-ZÀ-Ý])""").find(t)?.let { t = it.groupValues[1] }
        if (t.length > 160) t = t.substring(0, 160).substringBeforeLast(' ').trimEnd(',', ';', ':') + "…"
        return t
    }

    /** The game's synopsis and credits, or null. Reads the asset on first use: call off the main thread. */
    fun of(context: Context, serial: String?): About? {
        val g = serial?.let { serialRx.find(it) } ?: return null
        return load(context)[g.groupValues[1].uppercase() + g.groupValues[2] + g.groupValues[3]]
    }
}
