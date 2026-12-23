package com.armsx2

import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.achievements.AchievementItem
import com.armsx2.ui.achievements.parseAchievementItems
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Nexus2 (owner, 23/12, Conquistas "Painel"): the last known achievement list of each game, one small file per serial, so
 * the Conquistas tab can show a game's achievements without that game running. The core only reports the list of the game
 * it has loaded, so it is written whenever [AchievementsProgress.snapshot] reads it (while playing, on every unlock).
 */
object RaSets {
    private const val DIR = "ra_sets"

    private fun file(serial: String): File? {
        val name = serial.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.takeIf { it.isNotEmpty() } ?: return null
        val root = MainActivityRuntime.instance?.applicationContext?.filesDir ?: return null
        return File(File(root, DIR), "$name.json")
    }

    /** Keep [items] (the core's own entries, without the client's warnings) for [serial]. Written only when it changed. */
    fun save(serial: String, items: JSONArray) {
        if (items.length() == 0) return
        val f = file(serial) ?: return
        runCatching {
            val text = JSONObject().put("items", items).toString()
            if (f.isFile && f.length() == text.toByteArray().size.toLong() && f.readText() == text) return
            f.parentFile?.mkdirs()
            // Through a second file, so a kill half way never leaves a cut list.
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    /** The stored list, or null when this game has not been opened since lists are kept. Blocking: off the main thread. */
    fun load(serial: String?): List<AchievementItem>? {
        val f = serial?.let(::file)?.takeIf { it.isFile } ?: return null
        return runCatching { parseAchievementItems(f.readText()) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    /** Signing out: the lists belong to the account that left. */
    fun clear() {
        runCatching { MainActivityRuntime.instance?.applicationContext?.filesDir?.let { File(it, DIR).deleteRecursively() } }
    }
}
